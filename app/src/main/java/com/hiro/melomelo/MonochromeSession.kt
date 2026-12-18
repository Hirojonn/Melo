package com.hiro.melomelo

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.webkit.JavascriptInterface
import android.webkit.WebView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Monochrome (Conductor) playback sessions.
 *
 * Catalogue search is anonymous, but `/v2/play` now requires a session
 * (`401 SESSION_REQUIRED` without one) minted by exchanging a Cloudflare
 * Turnstile token at `POST https://conductor.monochrome.st/session`.
 * The token is obtained from a hidden WebView rendering the site's own
 * Turnstile widget (sitekey from monochrome.st's web client). Sessions
 * are cached in prefs until shortly before their stated expiry.
 *
 * If Cloudflare demands a human interaction the invisible widget may
 * never call back; the mint then times out and callers fall back to the
 * YouTube stream instead of failing playback outright.
 */
internal object MonochromeSession {
    private const val TAG = "MonoResolve"
    private const val PREFS = "melo_mono_session"
    private const val KEY_SESSION = "session"
    private const val KEY_EXPIRES_MS = "expires_ms"
    private const val SESSION_URL = "https://conductor.monochrome.st/session"
    private const val TURNSTILE_SITEKEY = "0x4AAAAAAGmew3RJQYpSCpQZ"
    private const val FALLBACK_TTL_MS = 30 * 60_000L

    @Volatile
    private var memorySession: String? = null

    @Volatile
    private var memoryExpiresMs: Long = 0L

    suspend fun session(context: Context): String {
        val now = System.currentTimeMillis()
        memorySession?.takeIf { memoryExpiresMs > now + 60_000 }?.let { return it }
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.getString(KEY_SESSION, null)?.takeIf { it.isNotBlank() }?.let { cached ->
            val expires = prefs.getLong(KEY_EXPIRES_MS, 0L)
            if (expires > now + 60_000) {
                memorySession = cached
                memoryExpiresMs = expires
                return cached
            }
        }
        val token = try {
            mintTurnstileToken(context.applicationContext)
        } catch (error: Exception) {
            Log.d(TAG, "turnstile mint failed: ${error.message}")
            null
        } ?: run {
            Log.d(TAG, "turnstile mint timed out (human interaction likely required)")
            throw IllegalStateException("Monochrome session challenge timed out")
        }
        val minted = postSession(token)
        memorySession = minted.first
        memoryExpiresMs = minted.second
        prefs.edit()
            .putString(KEY_SESSION, minted.first)
            .putLong(KEY_EXPIRES_MS, minted.second)
            .apply()
        Log.d(TAG, "session minted, expires in ${(minted.second - now) / 1000}s")
        return minted.first
    }

    /** Exchanges a Turnstile token for a playback session. Returns (session, expiryEpochMs). */
    private suspend fun postSession(token: String): Pair<String, Long> = withContext(Dispatchers.IO) {
        val connection = (URL(SESSION_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 15_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "Melo/1.0 (Android)")
        }
        try {
            val body = JSONObject().put("token", token).toString()
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val text = (if (code in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("Monochrome session HTTP $code: $text")
            }
            val json = JSONObject(text)
            val session = json.optString("session").takeIf { it.isNotBlank() }
                ?: throw IllegalStateException("Monochrome session missing in response")
            val rawExpires = json.optLong("expires", 0L)
            val expiresMs = when {
                rawExpires > 1_000_000_000_000L -> rawExpires // epoch ms
                rawExpires > 1_000_000_000L -> rawExpires * 1000 // epoch s
                rawExpires > 0L -> System.currentTimeMillis() + rawExpires * 1000 // TTL s
                else -> System.currentTimeMillis() + FALLBACK_TTL_MS
            }
            session to expiresMs
        } finally {
            connection.disconnect()
        }
    }

    /**
     * Renders the Turnstile widget in a hidden WebView and waits for its
     * callback token. Returns null on timeout (human interaction required).
     */
    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun mintTurnstileToken(context: Context): String? =
        withTimeoutOrNull(15_000) {
            withContext(Dispatchers.Main) {
                suspendCancellableCoroutine<String> { continuation ->
                    val webView = WebView(context)
                    var resumed = false
                    val handler = Handler(Looper.getMainLooper())
                    val timeout = Runnable {
                        if (!resumed) {
                            resumed = true
                            runCatching { webView.destroy() }
                            continuation.resumeWithException(IllegalStateException("Turnstile timeout"))
                        }
                    }
                    webView.addJavascriptInterface(
                        object {
                            @JavascriptInterface
                            fun onToken(token: String) {
                                if (!resumed && token.isNotBlank()) {
                                    resumed = true
                                    handler.removeCallbacks(timeout)
                                    runCatching { webView.destroy() }
                                    continuation.resume(token)
                                }
                            }
                        },
                        "MonoBridge",
                    )
                    webView.settings.javaScriptEnabled = true
                    webView.settings.domStorageEnabled = true
                    val html = """
                        <!doctype html><html><head>
                        <meta name="viewport" content="width=device-width, initial-scale=1">
                        <script src="https://challenges.cloudflare.com/turnstile/v0/api.js?render=explicit"></script>
                        </head><body>
                        <div id="ts"></div>
                        <script>
                        window.onload = function() {
                          try {
                            turnstile.render('#ts', {
                              sitekey: '$TURNSTILE_SITEKEY',
                              appearance: 'interaction-only',
                              callback: function(t) { MonoBridge.onToken(t); }
                            });
                          } catch (e) { }
                        };
                        </script>
                        </body></html>
                    """.trimIndent()
                    webView.loadDataWithBaseURL("https://monochrome.st", html, "text/html", "utf-8", null)
                    handler.postDelayed(timeout, 14_000)
                    continuation.invokeOnCancellation {
                        handler.removeCallbacks(timeout)
                        runCatching { webView.destroy() }
                    }
                }
            }
        }
}
