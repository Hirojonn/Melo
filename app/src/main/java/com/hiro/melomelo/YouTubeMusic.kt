package com.hiro.melomelo

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.math.abs

/** Encrypted storage for the signed-in YouTube Music session cookies. */
internal object YtAuthStore {
    private const val FILE = "yt_auth"
    private const val KEY_COOKIE = "cookie"
    private const val KEY_SAPISID = "sapisid"
    private const val KEY_EMAIL = "email"

    private fun prefs(context: Context): SharedPreferences =
        EncryptedSharedPreferences.create(
            context,
            FILE,
            MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )

    fun save(context: Context, cookieHeader: String, sapisid: String) {
        runCatching {
            prefs(context).edit()
                .putString(KEY_COOKIE, cookieHeader)
                .putString(KEY_SAPISID, sapisid)
                .apply()
        }
    }

    fun saveEmail(context: Context, email: String) {
        runCatching { prefs(context).edit().putString(KEY_EMAIL, email).apply() }
    }

    fun email(context: Context): String? =
        runCatching { prefs(context).getString(KEY_EMAIL, null) }.getOrNull()

    fun cookieHeader(context: Context): String? =
        runCatching { prefs(context).getString(KEY_COOKIE, null) }.getOrNull()

    fun sapisid(context: Context): String? =
        runCatching { prefs(context).getString(KEY_SAPISID, null) }.getOrNull()

    fun isSignedIn(context: Context): Boolean = !sapisid(context).isNullOrBlank()

    fun clear(context: Context) {
        runCatching { prefs(context).edit().clear().apply() }
    }

    fun authHeaders(context: Context?): Map<String, String> {
        if (context == null) return emptyMap()
        val cookie = cookieHeader(context) ?: return emptyMap()
        val headers = mutableMapOf(
            "Cookie" to cookie,
            "X-Goog-AuthUser" to "0",
        )
        sapisid(context)?.takeIf { it.isNotBlank() }?.let { sapisid ->
            val timestamp = System.currentTimeMillis() / 1000
            val origin = "https://music.youtube.com"
            val hash = MessageDigest.getInstance("SHA-1")
                .digest("$timestamp $sapisid $origin".toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            headers["Authorization"] = "SAPISIDHASH ${timestamp}_$hash"
        }
        return headers
    }
}

internal data class YtTrack(
    val videoId: String,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val artworkUrl: String,
    val isSong: Boolean = false,
)

/**
 * Minimal YouTube Music catalogue search. Direct YouTube streams are
 * PO-token gated, so playback is resolved through enabled lossless addons
 * by matching title/artist/duration.
 */
internal object YouTubeMusic {
    private val API_KEY = BuildConfig.YOUTUBE_API_KEY
    private const val TIMEOUT_MS = 15_000
    private val durationPattern = Regex("""^(\d+):(\d{2})(?::(\d{2}))?$""")
    private val typeLabels = setOf("Song", "Video", "Podcast", "Single", "EP", "Album")

    suspend fun search(query: String, context: Context? = null): Result<List<YtTrack>> = runCatching {
        val body = JSONObject()
            .put(
                "context",
                JSONObject().put(
                    "client",
                    JSONObject()
                        .put("clientName", "WEB_REMIX")
                        .put("clientVersion", "1.20240101.01.01")
                        .put("hl", "en")
                        .put("gl", "US"),
                ),
            )
            .put("query", query)
            // Songs-only filter tab (InnerTubeX/BitChord use the same segment;
            // verified live: the previous long params were ignored and the
            // response fell back to videos/live/covers shelves).
            .put("params", "EgWKAQIIAw==")
            .toString()
        val json = JSONObject(
            postJson("https://music.youtube.com/youtubei/v1/search", body, YtAuthStore.authHeaders(context)),
        )
        json.optJSONObject("responseContext")?.optString("visitorData")
            ?.takeIf { it.isNotBlank() }?.let { lastVisitorData = it }
        val results = mutableListOf<YtTrack>()
        val seen = mutableSetOf<String>()
        collectItems(json, results, seen)
        // Rank exact title/artist matches first so originals beat covers/remixes
        // even when the catalogue interleaves them.
        val normalizedQuery = normalize(query)
        val queryTokens = normalizedQuery.split(" ").filter { it.isNotBlank() }.toSet()
        val ranked = results.sortedByDescending { track ->
            var score = 0
            val normalizedTitle = normalize(track.title)
            if (normalizedTitle == normalizedQuery) score += 4
            if (normalizedTitle.contains(normalizedQuery)) score += 2
            val titleTokens = normalizedTitle.split(" ").toSet()
            score += minOf(2, titleTokens.intersect(queryTokens).size)
            val artistTokens = normalize(track.artist).split(" ").filter { it.isNotBlank() }.toSet()
            score += minOf(2, artistTokens.intersect(queryTokens).size)
            // Exact song: the query minus this track's artist tokens is
            // exactly the title — the original recording beats covers and
            // same-title uploads by other artists.
            val queryWithoutArtist = queryTokens - artistTokens
            if (
                artistTokens.intersect(queryTokens).isNotEmpty() &&
                queryWithoutArtist.isNotEmpty() &&
                titleTokens.containsAll(queryWithoutArtist) &&
                titleTokens.size <= queryWithoutArtist.size + 1
            ) {
                score += 5
            }
            // Cover/instrumental/karaoke uploads lose to studio originals
            // unless the user actually searched for those words.
            val junkWords = listOf("instrumental", "karaoke", "cover", "backing track", "8d audio", "slowed", "sped up")
            if (junkWords.any { normalizedTitle.contains(it) } &&
                junkWords.none { normalizedQuery.contains(it) }
            ) {
                score -= 3
            }
            if (track.isSong) score += 4
            // "CoverArtist – Title" naming: plain exact titles (the original
            // recording's row) should outrank prefixed cover uploads.
            if (track.title.contains(" – ") || track.title.contains(" - ")) score -= 3
            // Regional viral filler (Indic-script titles/artists) must not
            // crowd out the actual song the user searched for.
            if (containsIndicScript(track.title) || containsIndicScript(track.artist)) score -= 6
            score
        }
        ranked.take(24)
    }.onFailure { error -> Log.e("YTSearch", "search failed", error) }

    private fun collectItems(node: Any?, out: MutableList<YtTrack>, seen: MutableSet<String>) {
        when (node) {
            is JSONObject -> {
                val item = node.optJSONObject("musicResponsiveListItemRenderer")
                if (item != null) {
                    parseItem(item)?.let { track ->
                        if (seen.add(track.videoId)) out += track
                    }
                }
                val keys = node.keys()
                while (keys.hasNext()) collectItems(node.opt(keys.next()), out, seen)
            }
            is org.json.JSONArray -> for (i in 0 until node.length()) collectItems(node.opt(i), out, seen)
        }
    }

    private fun parseItem(item: JSONObject): YtTrack? {
        val flexColumns = item.optJSONArray("flexColumns") ?: return null
        if (flexColumns.length() == 0) return null
        val titleRuns = flexColumns.optJSONObject(0)
            ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            ?.optJSONObject("text")?.optJSONArray("runs") ?: return null
        if (titleRuns.length() == 0) return null
        val firstRun = titleRuns.optJSONObject(0) ?: return null
        val videoId = firstRun.optJSONObject("navigationEndpoint")
            ?.optJSONObject("watchEndpoint")?.optString("videoId")?.takeIf { it.isNotBlank() }
            ?: return null
        val title = firstRun.optString("text").trim()
        if (title.isEmpty()) return null

        val secondRuns = if (flexColumns.length() > 1) {
            flexColumns.optJSONObject(1)
                ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                ?.optJSONObject("text")?.optJSONArray("runs")
        } else {
            null
        }
        val parts = secondRuns?.let { runs ->
            (0 until runs.length()).mapNotNull { runs.optJSONObject(it)?.optString("text") }
                .joinToString("") { it }
                .split("•")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        }.orEmpty()

        // Mixed results stay music-only (as in BitChord): drop Video/Episode rows.
        val rowType = parts.firstOrNull()?.lowercase()
        if (rowType == "video" || rowType == "episode") return null

        // Duration can live in the fixed column, column 1, or a later column
        // depending on the shelf (songs vs videos) — search every run's text.
        val allTexts = mutableListOf<String>()
        for (columnIndex in 0 until flexColumns.length()) {
            val runs = flexColumns.optJSONObject(columnIndex)
                ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                ?.optJSONObject("text")?.optJSONArray("runs") ?: continue
            for (runIndex in 0 until runs.length()) {
                runs.optJSONObject(runIndex)?.optString("text")?.let { allTexts += it }
            }
        }
        val fixedRuns = item.optJSONArray("fixedColumns")
            ?.optJSONObject(0)
            ?.optJSONObject("musicResponsiveListItemFixedColumnRenderer")
            ?.optJSONObject("text")?.optJSONArray("runs")
        val fixedDuration = fixedRuns?.optJSONObject(0)?.optString("text")
        val durationText = fixedDuration?.takeIf { durationPattern.matches(it.trim()) }
            ?: parts.lastOrNull { durationPattern.matches(it) }
            ?: allTexts.firstOrNull { durationPattern.matches(it.trim()) }
        // Song rows in this response shape carry play counts instead of a
        // duration — accept them with unknown duration and rank them up.
        val durationMs = durationText?.let(::parseDurationMs) ?: 0L
        // Songs-filter rows have no "Song" label; their shape is
        // title | artist • album • duration | plays (3 flex columns).
        val isSong = parts.firstOrNull() == "Song" || flexColumns.length() > 2

        val artist = parts
            .filter { it !in typeLabels && it != durationText && !it.contains("views", ignoreCase = true) }
            .firstOrNull()
            .orEmpty()

        // Prefer the row's own thumbnail (largest variant), upscaled;
        // fall back to a hi-res ytimg frame instead of the 480px default.
        val thumbnails = item.optJSONObject("thumbnail")
            ?.optJSONObject("musicThumbnailRenderer")
            ?.optJSONObject("thumbnail")
            ?.optJSONArray("thumbnails")
        val thumbUrl = thumbnails
            ?.let { it.optJSONObject(it.length() - 1)?.optString("url") }
            ?.takeIf { it.isNotBlank() }

        return YtTrack(
            videoId = videoId,
            title = title,
            artist = artist,
            durationMs = durationMs,
            artworkUrl = thumbUrl?.let(::upscaleArtworkUrl)
                ?: "https://i.ytimg.com/vi/$videoId/hq720.jpg",
            isSong = isSong,
        )
    }

    /** Bumps googleusercontent size suffixes (e.g. =w60-h60, =s60) to 800px. */
    internal fun upscaleArtworkUrl(url: String): String {
        if (url.isBlank()) return url
        var result = Regex("=w\\d+-h\\d+").replace(url, "=w800-h800")
        result = Regex("=s\\d+(?=[^0-9]|$)").replace(result, "=s800")
        return result
    }

    /** True for Devanagari/Gurmukhi/Bengali/Tamil/Telugu/Kannada/Malayalam/Gujarati/Oriya/Sinhala script. */
    internal fun containsIndicScript(text: String): Boolean =
        Regex("[\\u0900-\\u097F\\u0980-\\u09FF\\u0A00-\\u0A7F\\u0A80-\\u0AFF\\u0B80-\\u0BFF\\u0C00-\\u0C7F\\u0C80-\\u0CFF\\u0D00-\\u0D7F\\u0D80-\\u0DFF]")
            .containsMatchIn(text)

    /**
     * YouTube Music "start radio" for [videoId] (watch-next radio playlist):
     * related songs in radio order. Uses the RDAMVM playlist id with the
     * /next endpoint and parses playlistPanelVideoRenderer items.
     */
    suspend fun radio(videoId: String, context: Context?): List<YtTrack> = runCatching {
        val body = JSONObject()
            .put(
                "context",
                JSONObject().put(
                    "client",
                    JSONObject()
                        .put("clientName", "WEB_REMIX")
                        .put("clientVersion", "1.20240101.01.01")
                        .put("hl", "en")
                        .put("gl", "US"),
                ),
            )
            .put("playlistId", "RDAMVM$videoId")
            .toString()
        val json = JSONObject(
            postJson("https://music.youtube.com/youtubei/v1/next", body, YtAuthStore.authHeaders(context)),
        )
        val out = mutableListOf<YtTrack>()
        val seen = mutableSetOf<String>()
        collectPanels(json, out, seen)
        out
    }.getOrDefault(emptyList())

    private fun collectPanels(node: Any?, out: MutableList<YtTrack>, seen: MutableSet<String>) {
        when (node) {
            is JSONObject -> {
                val panel = node.optJSONObject("playlistPanelVideoRenderer")
                if (panel != null) {
                    parsePanel(panel)?.let { track ->
                        if (seen.add(track.videoId)) out += track
                    }
                }
                val keys = node.keys()
                while (keys.hasNext()) collectPanels(node.opt(keys.next()), out, seen)
            }
            is org.json.JSONArray -> for (i in 0 until node.length()) collectPanels(node.opt(i), out, seen)
        }
    }

    private fun parsePanel(item: JSONObject): YtTrack? {
        val videoId = item.optJSONObject("navigationEndpoint")
            ?.optJSONObject("watchEndpoint")?.optString("videoId")
            ?.takeIf { it.isNotBlank() } ?: return null
        val title = item.optJSONObject("title")
            ?.optJSONArray("runs")
            ?.let { runs ->
                (0 until runs.length()).joinToString("") { runs.optJSONObject(it)?.optString("text").orEmpty() }
            }
            ?.trim()
            .orEmpty()
        if (title.isEmpty()) return null
        val artist = item.optJSONObject("shortBylineText")
            ?.optJSONArray("runs")
            ?.let { runs ->
                (0 until runs.length()).joinToString("") { runs.optJSONObject(it)?.optString("text").orEmpty() }
            }
            ?.split("•")?.firstOrNull()?.trim().orEmpty()
        val durationMs = item.optJSONObject("lengthText")
            ?.optJSONArray("runs")?.optJSONObject(0)?.optString("text")
            ?.let(::parseDurationMs) ?: 0L
        val thumbnails = item.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
        val thumbUrl = thumbnails
            ?.let { it.optJSONObject(it.length() - 1)?.optString("url") }
            ?.takeIf { it.isNotBlank() }
        return YtTrack(
            videoId = videoId,
            title = title,
            artist = artist,
            durationMs = durationMs,
            artworkUrl = thumbUrl?.let(::upscaleArtworkUrl)
                ?: "https://i.ytimg.com/vi/$videoId/hq720.jpg",
            isSong = true,
        )
    }

    private fun parseDurationMs(text: String): Long? {
        val match = durationPattern.matchEntire(text.trim()) ?: return null
        val values = match.groupValues.drop(1).filter { it.isNotEmpty() }.map { it.toLong() }
        val seconds = if (values.size == 3) {
            values[0] * 3600 + values[1] * 60 + values[2]
        } else {
            values[0] * 60 + values[1]
        }
        return seconds * 1000
    }

    /** Best lossless-addon candidate for a YouTube track, or null. */
    fun bestMatch(yt: YtTrack, candidates: List<AddonTrack>): AddonTrack? {
        val ytTitle = normalize(yt.title)
        val ytTokens = ytTitle.split(" ").filter { it.isNotBlank() }.toSet()
        val ytArtistTokens = normalize(yt.artist).split(" ").filter { it.isNotBlank() }.toSet()
        return candidates
            .filter { candidate ->
                val candidateTitle = normalize(candidate.title)
                val titleOk = candidateTitle.isNotEmpty() &&
                    (candidateTitle == ytTitle || ytTitle.contains(candidateTitle) || candidateTitle.contains(ytTitle))
                if (!titleOk) return@filter false
                val candidateArtistTokens = normalize(candidate.artist).split(" ").filter { it.isNotBlank() }.toSet()
                val artistOk = ytArtistTokens.isEmpty() || candidateArtistTokens.isEmpty() ||
                    ytArtistTokens.intersect(candidateArtistTokens).isNotEmpty()
                if (!artistOk) return@filter false
                // Exact-title matches tolerate YT intro/outro differences
                // (live/radio edits); near-title matches stay stricter.
                val durationTolerance = if (candidateTitle == ytTitle) 15_000L else 8_000L
                yt.durationMs <= 0 || candidate.durationMs <= 0 ||
                    abs(yt.durationMs - candidate.durationMs) <= durationTolerance
            }
            .minByOrNull { candidate ->
                if (yt.durationMs > 0 && candidate.durationMs > 0) {
                    abs(yt.durationMs - candidate.durationMs)
                } else {
                    Long.MAX_VALUE
                }
            }
    }

    internal fun normalize(text: String): String =
        text.lowercase()
            .replace(Regex("""[\[\(\{][^\]\)\}]*[\]\)\}]"""), " ")
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()

    internal data class ResolvedStream(val url: String)

    @Volatile
    private var lastVisitorData: String? = null

    @Volatile
    private var cachedSignatureTimestamp: Int? = null

    // Resolved stream URLs stay valid for hours. Keeping them for a short
    // window makes repeats, prefetched picks and app restarts start at once.
    private const val STREAM_CACHE_TTL_MS = 25 * 60_000L
    private val streamCache =
        java.util.concurrent.ConcurrentHashMap<String, Pair<String, Long>>()
    private val prefetching = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    /** Warm the stream cache in the background so a later tap starts at once. */
    suspend fun prefetchStream(videoId: String, context: Context?) {
        if (videoId.isBlank()) return
        val cached = streamCache[videoId]
        if (cached != null && cached.second > System.currentTimeMillis()) return
        if (!prefetching.add(videoId)) return
        try {
            resolveStream(videoId, context)
        } finally {
            prefetching.remove(videoId)
        }
    }

    /** Current player signature timestamp (from the live player JS), cached per process. */
    private suspend fun signatureTimestamp(videoId: String): Int {
        cachedSignatureTimestamp?.let { return it }
        val sts = runCatching {
            val watchHtml = httpGetText("https://www.youtube.com/watch?v=$videoId")
            val playerPath = Regex("""/s/player/[^"\s]+?\.js""").find(watchHtml)?.value
                ?: throw IllegalStateException("player JS path not found")
            val playerJs = httpGetText("https://www.youtube.com$playerPath")
            Regex("""signatureTimestamp\s*:\s*(\d+)""").find(playerJs)?.groupValues?.get(1)?.toInt()
        }.getOrNull()
        return (sts ?: 20000).also { cachedSignatureTimestamp = it }
    }

    private suspend fun httpGetText(url: String): String = withContext(Dispatchers.IO) {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty(
                "User-Agent",
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/141.0.0.0 Safari/537.36",
            )
        }
        try {
            val code = connection.responseCode
            val text = (if (code in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            check(code in 200..299) { "HTTP $code" }
            text
        } finally {
            connection.disconnect()
        }
    }

    internal const val VR_USER_AGENT =
        "com.google.android.apps.youtube.vr.oculus/1.65.10 " +
            "(Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"

    /**
     * Direct YouTube stream URL for [videoId], BitChord-style: try the
     * ANDROID_VR client first (mints direct googlevideo URLs without a PO
     * token), then ANDROID_MUSIC with the signed-in session. Each candidate
     * is probed with a range read before it is handed to the player.
     */
    suspend fun resolveStream(videoId: String, context: Context?): Result<ResolvedStream> {
        streamCache[videoId]?.let { (url, expiresAt) ->
            if (expiresAt > System.currentTimeMillis()) {
                return Result.success(ResolvedStream(url))
            }
            streamCache.remove(videoId, url to expiresAt)
        }
        // Race every resolver in parallel (WEB_REMIX + PO token, both
        // ANDROID_VR clients, ANDROID_MUSIC, NewPipe): the first verified
        // stream wins. The old sequential cascade waited for each failing
        // client in turn, which made the first play take many seconds.
        val resolved = try {
            coroutineScope {
                val candidates = mutableListOf<Deferred<ResolvedStream?>>()
                if (context != null) {
                    candidates += async { resolveWebRemix(videoId, context).getOrNull() }
                }
                candidates += async {
                    resolveWithClient(
                        videoId = videoId,
                        clientName = "ANDROID_VR",
                        clientVersion = "1.65.10",
                        clientNumber = "28",
                        userAgent = VR_USER_AGENT,
                        apiKey = BuildConfig.YOUTUBE_VR_IOS_API_KEY,
                        extraHeaders = mapOf("User-Agent" to VR_USER_AGENT),
                        deviceMake = "Apple",
                        deviceModel = "iPhone16,2",
                        osName = "iOS",
                        osVersion = "18.5.0",
                    ).getOrNull()
                }
                candidates += async {
                    resolveWithClient(
                        videoId = videoId,
                        clientName = "ANDROID_VR",
                        clientVersion = "1.43.32",
                        clientNumber = "28",
                        userAgent = "com.google.android.apps.youtube.vr.oculus/1.43.32 " +
                            "(Linux; U; Android 12; en_US; Quest 3; Build/SQ3A.220605.009.A1; Cronet/107.0.5284.2)",
                        apiKey = BuildConfig.YOUTUBE_VR_QUEST_API_KEY,
                        extraHeaders = mapOf(
                            "User-Agent" to "com.google.android.apps.youtube.vr.oculus/1.43.32 " +
                                "(Linux; U; Android 12; en_US; Quest 3; Build/SQ3A.220605.009.A1; Cronet/107.0.5284.2)",
                        ),
                        deviceMake = "Oculus",
                        deviceModel = "Quest 3",
                    ).getOrNull()
                }
                candidates += async {
                    resolveWithClient(
                        videoId = videoId,
                        clientName = "ANDROID_MUSIC",
                        clientVersion = "7.27.52",
                        clientNumber = "67",
                        userAgent = "com.google.android.apps.youtube.music/7.27.52 (Linux; U; Android 14) gzip",
                        apiKey = API_KEY,
                        extraHeaders = YtAuthStore.authHeaders(context),
                        deviceMake = "Google",
                        deviceModel = "Pixel 8",
                        androidSdkVersion = 34,
                    ).getOrNull()
                }
                candidates += async { resolveNewPipe(videoId).getOrNull() }
                var winner: ResolvedStream? = null
                val remaining = candidates.toMutableList()
                while (winner == null && remaining.isNotEmpty()) {
                    val finished = select<Deferred<ResolvedStream?>> {
                        remaining.forEach { deferred -> deferred.onAwait { deferred } }
                    }
                    remaining.remove(finished)
                    winner = finished.await()
                }
                candidates.forEach { it.cancel() }
                winner
            }
        } catch (error: kotlinx.coroutines.CancellationException) {
            throw error
        } catch (error: Exception) {
            null
        }
        return if (resolved != null) {
            if (streamCache.size >= 96) streamCache.clear()
            streamCache[videoId] = resolved.url to (System.currentTimeMillis() + STREAM_CACHE_TTL_MS)
            Result.success(resolved)
        } else {
            Result.failure(IllegalStateException("YouTube playback unavailable for this track."))
        }
    }

    /**
     * NewPipeExtractor failsafe (BitChord's last resort): full extraction
     * incl. signature/n deciphering via its own JS engine. Slow (seconds)
     * but reached only when every InnerTube client above was refused.
     */
    private suspend fun resolveNewPipe(videoId: String): Result<ResolvedStream> = runCatching {
        ensureNewPipeInit()
        val url = withContext(Dispatchers.IO) {
            val extractor = ServiceList.YouTube.getStreamExtractor(
                "https://www.youtube.com/watch?v=$videoId",
            )
            extractor.fetchPage()
            val streams = extractor.audioStreams
                .filter { !it.url.isNullOrBlank() }
                .sortedByDescending { it.bitrate }
            streams.firstOrNull()?.url
                ?: throw IllegalStateException("NewPipe found no audio streams")
        }
        if (probeAudio(url, VR_USER_AGENT)) {
            ResolvedStream(url)
        } else {
            throw IllegalStateException("NewPipe stream refused by CDN")
        }
    }.onFailure { error -> Log.e("YTResolve", "NewPipe resolve failed", error) }

    private val newPipeInitialized = java.util.concurrent.atomic.AtomicBoolean(false)

    private fun ensureNewPipeInit() {
        if (newPipeInitialized.compareAndSet(false, true)) {
            NewPipe.init(HttpDownloader())
        }
    }

    /** Minimal downloader for NewPipeExtractor over HttpURLConnection (no OkHttp dependency). */
    private class HttpDownloader : Downloader() {
        override fun execute(request: Request): Response {
            val url = request.url()
            // The `next` endpoint (up-next/autoplay) costs seconds and is never
            // read by extraction — answer it with a well-formed empty envelope.
            if (url.contains("/youtubei/v1/next")) {
                return Response(
                    200,
                    "OK",
                    emptyMap(),
                    """{"responseContext":{},"contents":{},"currentVideoEndpoint":{},"trackingParams":""}""",
                    url,
                )
            }
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 15_000
                requestMethod = request.httpMethod()
                instanceFollowRedirects = true
            }
            var hasUserAgent = false
            request.headers().forEach { (name, values) ->
                if (name.equals("User-Agent", ignoreCase = true)) hasUserAgent = true
                values.forEach { value -> connection.addRequestProperty(name, value) }
            }
            if (!hasUserAgent) {
                connection.setRequestProperty(
                    "User-Agent",
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                        "(KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36",
                )
            }
            request.dataToSend()?.let { data ->
                connection.doOutput = true
                connection.outputStream.use { it.write(data) }
            }
            val code = connection.responseCode
            if (code == 429) {
                connection.disconnect()
                throw ReCaptchaException("reCaptcha Challenge requested", url)
            }
            val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader()?.use { it.readText() }
            val headers = connection.headerFields
                .filterKeys { it != null }
                .mapKeys { it.key.orEmpty() }
            connection.disconnect()
            return Response(code, connection.responseMessage ?: "", headers, body, url)
        }
    }

    /**
     * WEB_REMIX player request carrying BotGuard PO tokens (visitor-bound in
     * `serviceIntegrityDimensions`, per-video token appended as `pot=`),
     * mirroring BitChord/InnerTubeX's token placement.
     */
    private suspend fun resolveWebRemix(videoId: String, context: Context): Result<ResolvedStream> = runCatching {
        val visitorData = lastVisitorData ?: StringBuilder().apply {
            val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
            repeat(44) { append(alphabet[kotlin.random.Random.nextInt(alphabet.length)]) }
        }.toString()
        val tokens = PoTokenManager.tokens(context, videoId, visitorData)
            ?: throw IllegalStateException("PO token minting failed")
        val userAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36"
        val client = JSONObject()
            .put("clientName", "WEB_REMIX")
            .put("clientVersion", "1.20260707.12.00")
            .put("visitorData", visitorData)
            .put("hl", "en")
            .put("gl", "US")
        val body = JSONObject()
            .put("context", JSONObject().put("client", client))
            .put(
                "playbackContext",
                JSONObject().put(
                    "contentPlaybackContext",
                    JSONObject()
                        .put("html5Preference", "HTML5_PREF_WANTS")
                        .put("referer", "https://music.youtube.com/watch?v=$videoId")
                        .put("signatureTimestamp", signatureTimestamp(videoId))
                        .put(
                            "serviceIntegrityDimensions",
                            JSONObject().put("poToken", tokens.first),
                        ),
                ),
            )
            .put("videoId", videoId)
            .put("racyCheckOk", true)
            .put("contentCheckOk", true)
            .toString()
        val headers = YtAuthStore.authHeaders(context).toMutableMap().apply {
            put("User-Agent", userAgent)
            put("Origin", "https://music.youtube.com")
            put("Referer", "https://music.youtube.com/")
            put("X-YouTube-Client-Name", "67")
            put("X-YouTube-Client-Version", "1.20260707.12.00")
        }
        val json = JSONObject(
            postJson(
                "https://www.youtube.com/youtubei/v1/player?key=$API_KEY",
                body,
                headers,
            ),
        )
        val candidates = mutableListOf<Pair<Int, String>>()
        for (field in listOf("adaptiveFormats", "formats")) {
            val formats = json.optJSONObject("streamingData")?.optJSONArray(field) ?: continue
            for (i in 0 until formats.length()) {
                val format = formats.optJSONObject(i) ?: continue
                if (!format.optString("mimeType").startsWith("audio/")) continue
                if (format.optBoolean("isDrc", false)) continue
                val rawUrl = format.optString("url").takeIf { it.isNotBlank() } ?: continue
                val url = if (rawUrl.contains("pot=")) {
                    rawUrl
                } else {
                    rawUrl + (if (rawUrl.contains('?')) "&" else "?") + "pot=" + tokens.second
                }
                candidates += format.optInt("bitrate", 0) to url
            }
        }
        candidates.sortByDescending { it.first }
        Log.d(
            "YTResolve",
            "WEB_REMIX candidates=${candidates.size} " +
                "adaptive=${json.optJSONObject("streamingData")?.optJSONArray("adaptiveFormats")?.length() ?: -1} " +
                "formats=${json.optJSONObject("streamingData")?.optJSONArray("formats")?.length() ?: -1}",
        )
        // Media fetch must carry only UA/Origin/Referer (BitChord's mediaHeaders):
        // googlevideo URL-inspects the minting client, and Cookie/Authorization
        // headers on the media request get it refused.
        val mediaHeaders = mapOf(
            "User-Agent" to userAgent,
            "Origin" to "https://music.youtube.com",
            "Referer" to "https://music.youtube.com/",
        )
        for ((_, url) in candidates.take(3)) {
            val probed = probeAudio(url, userAgent, mediaHeaders)
            Log.d("YTResolve", "probe ok=$probed host=${runCatching { java.net.URL(url).host }.getOrNull()}")
            if (probed) return@runCatching ResolvedStream(url)
        }
        throw IllegalStateException(
            json.optJSONObject("playabilityStatus")?.optString("status") ?: "UNPLAYABLE",
        )
    }.onFailure { error -> Log.e("YTResolve", "WEB_REMIX+PO resolve failed", error) }

    private suspend fun resolveWithClient(
        videoId: String,
        clientName: String,
        clientVersion: String,
        clientNumber: String,
        userAgent: String,
        apiKey: String,
        extraHeaders: Map<String, String>,
        deviceMake: String,
        deviceModel: String,
        osName: String? = null,
        osVersion: String? = null,
        androidSdkVersion: Int? = null,
    ): Result<ResolvedStream> = runCatching {
        val client = JSONObject()
            .put("clientName", clientName)
            .put("clientVersion", clientVersion)
            .put("deviceMake", deviceMake)
            .put("deviceModel", deviceModel)
            .put("hl", "en")
            .put("gl", "US")
        if (osName != null) client.put("osName", osName)
        if (osVersion != null) client.put("osVersion", osVersion)
        if (androidSdkVersion != null) client.put("androidSdkVersion", androidSdkVersion)
        val body = JSONObject()
            .put("context", JSONObject().put("client", client))
            .put(
                "playbackContext",
                JSONObject().put(
                    "contentPlaybackContext",
                    JSONObject().put("signatureTimestamp", 20000),
                ),
            )
            .put("videoId", videoId)
            .put("racyCheckOk", true)
            .put("contentCheckOk", true)
            .toString()
        val headers = extraHeaders.toMutableMap().apply {
            put("User-Agent", userAgent)
            put("X-YouTube-Client-Name", clientNumber)
            put("X-YouTube-Client-Version", clientVersion)
        }
        val json = JSONObject(
            postJson(
                "https://www.youtube.com/youtubei/v1/player?key=$apiKey",
                body,
                headers,
                apiKeyHeader = apiKey,
                origin = null,
            ),
        )
        val formats = json.optJSONObject("streamingData")?.optJSONArray("adaptiveFormats")
            ?: throw IllegalStateException(
                json.optJSONObject("playabilityStatus")?.optString("status") ?: "UNPLAYABLE",
            )
        val audioFormats = (0 until formats.length()).mapNotNull { index ->
            val format = formats.optJSONObject(index) ?: return@mapNotNull null
            if (!format.optString("mimeType").startsWith("audio/")) return@mapNotNull null
            if (format.optBoolean("isDrc", false)) return@mapNotNull null
            val url = format.optString("url").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            format.optInt("bitrate", 0) to url
        }.sortedByDescending { it.first }
        var lastProbeFailed = false
        for ((_, url) in audioFormats.take(3)) {
            if (probeAudio(url, userAgent)) return@runCatching ResolvedStream(url)
            lastProbeFailed = true
        }
        throw IllegalStateException(
            if (lastProbeFailed) "Stream URL refused by CDN" else "No playable audio format",
        )
    }.onFailure { error -> Log.e("YTResolve", "$clientName resolve failed", error) }

    /** True when [url] serves audio bytes (used to gate lossless upgrade swaps). */
    internal suspend fun probeUrl(url: String, userAgent: String = VR_USER_AGENT): Boolean =
        probeAudio(url, userAgent)

    /**
     * Loose addon probe: range-read enough to prove the URL is reachable,
     * without trusting the server's MIME (Monochrome commonly declares
     * application/octet-stream for real FLAC). The final lossless check
     * is made against ExoPlayer's actual decoded format in the standby.
     */
    internal suspend fun probeUrlLoose(url: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("User-Agent", VR_USER_AGENT)
                setRequestProperty("Range", "bytes=0-65535")
                setRequestProperty("Icy-MetaData", "1")
            }
            try {
                val code = connection.responseCode
                if (code !in 200..299 && code != 206) return@runCatching false
                connection.inputStream.use { stream ->
                    val buf = ByteArray(256)
                    stream.read(buf) > 0
                }
            } finally {
                connection.disconnect()
            }
        }.getOrDefault(false)
    }

    /** Range-reads the head of [url] with the minting client's UA; true only on real audio bytes. */
    private suspend fun probeAudio(
        url: String,
        userAgent: String,
        headers: Map<String, String> = emptyMap(),
    ): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = TIMEOUT_MS
                    readTimeout = TIMEOUT_MS
                    setRequestProperty("User-Agent", userAgent)
                    headers.forEach { (name, value) -> setRequestProperty(name, value) }
                    setRequestProperty("Range", "bytes=0-16383")
                }
                try {
                    val code = connection.responseCode
                    val type = connection.getHeaderField("Content-Type").orEmpty()
                    val ok = (code in 200..299) && type.startsWith("audio/")
                    Log.d("YTResolve", "probe code=$code type=$type ok=$ok")
                    if (ok) {
                        connection.inputStream.use { it.read(ByteArray(4096)) }
                    }
                    ok
                } finally {
                    connection.disconnect()
                }
            }.getOrDefault(false)
        }

    /** Best-effort account email for the signed-in session, for display in Settings. */
    suspend fun fetchAccountEmail(context: Context): String? = withContext(Dispatchers.IO) {
        runCatching {
            val connection = (URL("https://music.youtube.com/youtubei/v1/account/account_menu?key=$API_KEY&prettyPrint=false")
                .openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("Origin", "https://music.youtube.com")
                setRequestProperty("X-Goog-Api-Key", API_KEY)
                YtAuthStore.authHeaders(context).forEach { (name, value) -> setRequestProperty(name, value) }
            }
            try {
                val text = connection.inputStream.bufferedReader().use { it.readText() }
                Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}""").find(text)?.value
            } finally {
                connection.disconnect()
            }
        }.getOrNull()
    }

    private suspend fun postJson(
        url: String,
        body: String,
        extraHeaders: Map<String, String> = emptyMap(),
        apiKeyHeader: String = API_KEY,
        origin: String? = "https://music.youtube.com",
    ): String = withContext(Dispatchers.IO) {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            // Native clients (ANDROID_VR/ANDROID_MUSIC) must not send Origin;
            // doing so flips their player responses to LOGIN_REQUIRED.
            if (origin != null) setRequestProperty("Origin", origin)
            setRequestProperty(
                "User-Agent",
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/130 Safari/537.36",
            )
            setRequestProperty("X-Goog-Api-Key", apiKeyHeader)
            extraHeaders.forEach { (name, value) -> setRequestProperty(name, value) }
        }
        try {
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val text = (if (code in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            check(code in 200..299) { "HTTP $code" }
            text
        } finally {
            connection.disconnect()
        }
    }
}
