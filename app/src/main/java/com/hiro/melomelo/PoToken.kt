package com.hiro.melomelo

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.util.Log
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal class PoTokenException(message: String) : Exception(message)

/**
 * BotGuard PO-token minting in a hidden WebView, adapted from BitChord's
 * PoTokenWebView/PoTokenGenerator (GPL-3.0, kushagrasinghx/BitChord):
 * fetch a BotGuard challenge, run it, exchange for an integrity token, then
 * mint per-identifier PoTokens. One minter per visitor session.
 */
internal object PoTokenManager {
    private val mutex = Mutex()
    private var minter: WebViewMinter? = null
    private var sessionVisitor: String? = null
    private var streamingToken: String? = null

    /** (player-request token, streaming token) for [videoId] under [visitorData], or null. */
    suspend fun tokens(context: Context, videoId: String, visitorData: String): Pair<String, String>? =
        mutex.withLock {
            try {
                var current = minter
                if (current == null || current.isExpired || current.isDead || sessionVisitor != visitorData) {
                    current?.close()
                    val created = WebViewMinter.create(context.applicationContext)
                    streamingToken = created.mint(visitorData)
                    minter = created
                    sessionVisitor = visitorData
                    current = created
                }
                val videoToken = current.mint(videoId)
                val streamToken = streamingToken ?: return@withLock null
                streamToken to videoToken
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("PoToken", "mint failed", e)
                runCatching { minter?.close() }
                minter = null
                streamingToken = null
                sessionVisitor = null
                null
            }
        }
}

internal class WebViewMinter private constructor(
    context: Context,
    private val initContinuation: Continuation<WebViewMinter>,
) {
    private val webView = WebView(context.applicationContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val initResumed = AtomicBoolean(false)
    private val pending = mutableMapOf<String, Continuation<String>>()
    private val requestCounter = java.util.concurrent.atomic.AtomicLong()

    @Volatile
    var isDead: Boolean = false
        private set

    @Volatile
    private var expiryMs: Long = Long.MAX_VALUE

    val isExpired: Boolean get() = System.currentTimeMillis() > expiryMs

    init {
        webView.settings.apply {
            javaScriptEnabled = true
            userAgentString = USER_AGENT
            blockNetworkLoads = true
        }
        webView.addJavascriptInterface(this, JS_INTERFACE)
        webView.webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(message: ConsoleMessage): Boolean {
                val text = message.message()
                if (text.contains("Uncaught") && !initResumed.get()) {
                    failInit(PoTokenException(text))
                }
                return true
            }
        }
        webView.webViewClient = object : WebViewClient() {
            override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                isDead = true
                val error = PoTokenException("WebView render process gone (didCrash=${detail?.didCrash()})")
                failInit(error)
                failAllPending(error)
                return true
            }
        }
    }

    private fun loadPage() {
        val html = PO_TOKEN_HTML.replaceFirst(
            "</script>",
            "\n$JS_INTERFACE.downloadAndRunBotguard()</script>",
        )
        webView.loadDataWithBaseURL("https://www.youtube.com", html, "text/html", "utf-8", null)
    }

    @JavascriptInterface
    fun downloadAndRunBotguard() {
        scope.launch {
            botGuardPost("https://www.youtube.com/api/jnn/v1/Create", "[ \"$REQUEST_KEY\" ]")
                .onSuccess { responseBody ->
                    runCatching { parseChallengeData(responseBody) }
                        .onSuccess { challengeData ->
                            webView.evaluateJavascript(
                                """try {
                                    data = $challengeData
                                    runBotGuard(data).then(function (result) {
                                        this.webPoSignalOutput = result.webPoSignalOutput
                                        $JS_INTERFACE.onRunBotguardResult(result.botguardResponse)
                                    }, function (error) {
                                        $JS_INTERFACE.onJsInitializationError(error + "\n" + error.stack)
                                    })
                                } catch (error) {
                                    $JS_INTERFACE.onJsInitializationError(error + "\n" + error.stack)
                                }""",
                                null,
                            )
                        }
                        .onFailure { failInit(it) }
                }
                .onFailure { failInit(it) }
        }
    }

    @JavascriptInterface
    fun onRunBotguardResult(botguardResponse: String) {
        scope.launch {
            botGuardPost(
                "https://www.youtube.com/api/jnn/v1/GenerateIT",
                "[ \"$REQUEST_KEY\", \"$botguardResponse\" ]",
            ).onSuccess { responseBody ->
                runCatching { parseIntegrityTokenData(responseBody) }
                    .onSuccess { (integrityToken, lifetimeSeconds) ->
                        expiryMs = System.currentTimeMillis() + lifetimeSeconds * 1000 - 10 * 60_000
                        webView.evaluateJavascript(
                            """try {
                                this.integrityToken = $integrityToken
                                createPoTokenMinter(webPoSignalOutput, integrityToken).then(function() {
                                    $JS_INTERFACE.onMinterCreated()
                                }).catch(function(error) {
                                    $JS_INTERFACE.onJsInitializationError(error + "\n" + (error.stack || ''))
                                })
                            } catch (error) {
                                $JS_INTERFACE.onJsInitializationError(error + "\n" + (error.stack || ''))
                            }""",
                            null,
                        )
                    }
                    .onFailure { failInit(it) }
            }.onFailure { failInit(it) }
        }
    }

    @JavascriptInterface
    fun onMinterCreated() {
        if (initResumed.compareAndSet(false, true)) {
            initContinuation.resume(this)
        }
    }

    @JavascriptInterface
    fun onJsInitializationError(error: String) {
        failInit(PoTokenException(error))
    }

    @JavascriptInterface
    fun onObtainPoTokenResult(requestKey: String, poTokenU8: String) {
        val continuation = synchronized(pending) { pending.remove(requestKey) } ?: return
        runCatching { u8ToBase64(poTokenU8) }
            .onSuccess { continuation.resume(it) }
            .onFailure { continuation.resumeWithException(it) }
    }

    @JavascriptInterface
    fun onObtainPoTokenError(requestKey: String, error: String) {
        val continuation = synchronized(pending) { pending.remove(requestKey) } ?: return
        continuation.resumeWithException(PoTokenException(error))
    }

    suspend fun mint(identifier: String): String {
        check(!isDead) { "PoToken WebView is dead" }
        val requestKey = "$identifier#${requestCounter.incrementAndGet()}"
        val minted = withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { continuation ->
                synchronized(pending) { pending[requestKey] = continuation }
                continuation.invokeOnCancellation {
                    synchronized(pending) { pending.remove(requestKey) }
                }
                webView.evaluateJavascript(
                    """(function() {
                        var requestKey = "$requestKey"
                        try {
                            var u8Identifier = ${stringToU8(identifier)}
                            obtainPoToken(u8Identifier).then(function(poTokenU8) {
                                $JS_INTERFACE.onObtainPoTokenResult(requestKey, poTokenU8.join(","))
                            }).catch(function(error) {
                                $JS_INTERFACE.onObtainPoTokenError(requestKey, error + "\n" + (error.stack || ''))
                            })
                        } catch (error) {
                            $JS_INTERFACE.onObtainPoTokenError(requestKey, error + "\n" + (error.stack || ''))
                        }
                    })()""",
                    null,
                )
            }
        }
        return minted
    }

    fun close() {
        scope.cancel()
        val destroy = {
            runCatching {
                webView.clearHistory()
                webView.clearCache(true)
                webView.loadUrl("about:blank")
                webView.removeAllViews()
                webView.destroy()
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            destroy()
        } else {
            Handler(Looper.getMainLooper()).post { destroy() }
        }
    }

    private fun failInit(error: Throwable) {
        isDead = true
        if (initResumed.compareAndSet(false, true)) {
            runCatching { initContinuation.resumeWithException(error) }
        }
    }

    private fun failAllPending(error: Throwable) {
        val callbacks = synchronized(pending) {
            val copy = pending.values.toList()
            pending.clear()
            copy
        }
        callbacks.forEach { runCatching { it.resumeWithException(error) } }
    }

    private suspend fun botGuardPost(url: String, data: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15_000
                    readTimeout = 15_000
                    doOutput = true
                    setRequestProperty("User-Agent", USER_AGENT)
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("Content-Type", "application/json+protobuf")
                    setRequestProperty("x-goog-api-key", GOOGLE_API_KEY)
                    setRequestProperty("x-user-agent", "grpc-web-javascript/0.1")
                }
                try {
                    connection.outputStream.use { it.write(data.toByteArray(Charsets.UTF_8)) }
                    val code = connection.responseCode
                    val body = (if (code == 200) connection.inputStream else connection.errorStream)
                        ?.bufferedReader()?.use { reader -> reader.readText() }.orEmpty()
                    check(code == 200 && body.isNotEmpty()) { "BotGuard HTTP $code" }
                    body
                } finally {
                    connection.disconnect()
                }
            }
        }

    companion object {
        private const val JS_INTERFACE = "PoTokenWebView"
        private val GOOGLE_API_KEY = BuildConfig.YOUTUBE_PO_TOKEN_API_KEY
        private val REQUEST_KEY = BuildConfig.YOUTUBE_PO_TOKEN_REQUEST_KEY
        private const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) " +
            "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.3"
        private const val INIT_TIMEOUT_MS = 45_000L
        private const val GENERATE_TIMEOUT_MS = 15_000L

        suspend fun create(context: Context): WebViewMinter {
            val appContext = context.applicationContext
            return withTimeoutOrNull(INIT_TIMEOUT_MS) {
                withContext(Dispatchers.Main) {
                    suspendCancellableCoroutine { continuation ->
                        val minter = WebViewMinter(appContext, continuation)
                        minter.loadPage()
                    }
                }
            } ?: throw PoTokenException("PoToken WebView init timed out")
        }
    }
}

// ---- Challenge/token parsing (adapted from BitChord's JavaScriptUtil, GPL-3.0) ----

private fun parseChallengeData(raw: String): String {
    val scrambled = JSONArray(raw)
    val challengeData: JSONArray = if (scrambled.length() > 1 && scrambled.opt(1) is String) {
        JSONArray(descramble(scrambled.optString(1)))
    } else {
        scrambled.optJSONArray(0) ?: scrambled
    }
    fun findString(array: JSONArray?): String? {
        array ?: return null
        for (i in 0 until array.length()) {
            val value = array.opt(i)
            if (value is String) return value
        }
        return null
    }
    val interpreter = JSONObject()
        .put(
            "privateDoNotAccessOrElseSafeScriptWrappedValue",
            findString(challengeData.optJSONArray(1)) ?: JSONObject.NULL,
        )
        .put(
            "privateDoNotAccessOrElseTrustedResourceUrlWrappedValue",
            findString(challengeData.optJSONArray(2)) ?: JSONObject.NULL,
        )
    return JSONObject()
        .put("messageId", challengeData.optString(0))
        .put("interpreterJavascript", interpreter)
        .put("interpreterHash", challengeData.optString(3))
        .put("program", challengeData.optString(4))
        .put("globalName", challengeData.optString(5))
        .put("clientExperimentsStateBlob", challengeData.optString(7))
        .toString()
}

private fun parseIntegrityTokenData(raw: String): Pair<String, Long> {
    val array = JSONArray(raw)
    val token = array.optString(0)
    val lifetimeSeconds = array.optLong(1, 0)
    return base64ToU8(token) to lifetimeSeconds
}

private fun descramble(scrambledChallenge: String): String =
    base64ToBytes(scrambledChallenge).map { (it + 97).toByte() }.toByteArray().decodeToString()

private fun base64ToU8(base64: String): String = newUint8Array(base64ToBytes(base64))

private fun base64ToBytes(base64: String): ByteArray {
    val normalized = base64.replace('-', '+').replace('_', '/').replace('.', '=')
    return Base64.decode(normalized, Base64.DEFAULT)
}

private fun newUint8Array(contents: ByteArray): String =
    "new Uint8Array([" + contents.joinToString(",") { it.toUByte().toString() } + "])"

private fun stringToU8(identifier: String): String =
    newUint8Array(identifier.toByteArray(Charsets.UTF_8))

private fun u8ToBase64(poToken: String): String {
    val bytes = poToken.split(",").map { it.trim().toInt().toByte() }.toByteArray()
    return Base64.encodeToString(bytes, Base64.NO_WRAP).replace("+", "-").replace("/", "_")
}
