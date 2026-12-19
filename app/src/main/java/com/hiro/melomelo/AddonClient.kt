package com.hiro.melomelo

import android.content.Context
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

/**
 * BitChord/ReChord HTTP addon protocol client.
 *
 * An addon is an ordinary HTTP server answering `/manifest.json`,
 * `/search?q=` and `/stream/{id}` with JSON; audio is handed to ExoPlayer as a
 * direct URL. Nothing is executed client-side (no JS modules), downloads are
 * not supported, and encrypted/DRM streams are refused.
 */
internal data class AddonConfig(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val baseUrl: String,
    val enabled: Boolean = true,
    val quality: String = "lossless",
    val qualityKey: String = "quality",
    val settings: Map<String, String> = emptyMap(),
) {
    /** Query params for search/stream: declared settings defaults with our quality pick applied. */
    fun queryParams(): Map<String, String> =
        settings.toMutableMap().apply { put(qualityKey, quality) }
}

internal data class AddonManifest(
    val name: String,
    val qualityOptions: List<Pair<String, String>>,
    val defaultQuality: String,
    val qualityKey: String,
    val settingsDefaults: Map<String, String>,
)

internal data class AddonTrack(
    val sourceId: String,
    val sourceName: String,
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val artworkUrl: String?,
    val format: String,
) {
    /** Local-track stand-in for playback: synthetic id keeps it out of MediaStore id space. */
    fun toTrack(streamUrl: String): Track = Track(
        id = 4_000_000_000L + (sourceId + ":" + id).hashCode().toLong().and(0x7FFFFFFFL),
        title = title.ifBlank { "Unknown title" },
        artist = artist.ifBlank { "Unknown artist" },
        album = album.ifBlank { "Unknown album" },
        durationMs = durationMs,
        uri = Uri.parse(streamUrl),
        artworkUri = artworkUrl?.takeIf { it.isNotBlank() }?.let(Uri::parse),
    )
}

internal data class AddonStream(
    val url: String,
    val format: String,
    val manifest: String?,
    val quality: String = "",
)

internal object AddonClient {
    private const val PREFS_NAME = "melo_addons"
    private const val KEY_SOURCES = "sources"
    private const val KEY_BUILTINS_SEEDED = "builtins_seeded_v4"
    private const val TIMEOUT_MS = 15_000

    @Volatile private var appContextRef: Context? = null

    private fun appContext(): Context =
        appContextRef ?: throw IllegalStateException("AddonClient used before loadConfigs")

    /**
     * Sources implemented natively in the app (no addon server involved):
     * Monochrome (Tidal catalogue FLAC) and Qobuz Hi-Fi (Qobuz catalogue
     * via the public arcod.xyz API, FLAC 16-bit up to Hi-Res 24-bit).
     * Monochrome playback needs a Turnstile-minted session (see
     * [MonochromeSession]); when an upstream refuses, callers fall back
     * to the YouTube stream rather than failing playback.
     */
    val BUILT_IN_CONFIGS: List<AddonConfig> = listOf(
        // Qobuz Hi-Fi first: it needs no session or token, so it answers
        // fastest and most reliably. Monochrome follows as the second source.
        AddonConfig(
            id = "builtin:qobuz",
            name = "Qobuz Hi-Fi",
            baseUrl = "https://arcod.xyz",
        ),
        AddonConfig(
            id = "builtin:monochrome",
            name = "Monochrome",
            baseUrl = "https://conductor.monochrome.st",
        ),
    )

    /** Built-in ids from previous seed rounds, purged on migration to v3. */
    private val LEGACY_BUILTIN_IDS = setOf(
        "builtin:pencari",
        "builtin:archive",
        "builtin:wikimedia",
        "builtin:audius",
        "builtin:qobuzdl",
    )

    fun normalizeBase(raw: String): String {
        var url = raw.trim()
        if (url.endsWith("/manifest.json", ignoreCase = true)) {
            url = url.dropLast("/manifest.json".length)
        }
        return url.trimEnd('/')
    }

    fun loadConfigs(context: Context): List<AddonConfig> {
        appContextRef = context.applicationContext
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_SOURCES, null)
        val stored = if (raw == null) {
            emptyList()
        } else {
            runCatching {
                val array = JSONArray(raw)
                (0 until array.length()).map { index ->
                    val obj = array.getJSONObject(index)
                    val settingsObj = obj.optJSONObject("settings")
                    val settings = mutableMapOf<String, String>()
                    settingsObj?.keys()?.forEach { key ->
                        settings[key] = settingsObj.opt(key)?.toString().orEmpty()
                    }
                    AddonConfig(
                        id = obj.optString("id", UUID.randomUUID().toString()),
                        name = obj.optString("name"),
                        baseUrl = obj.optString("baseUrl"),
                        enabled = obj.optBoolean("enabled", true),
                        quality = obj.optString("quality", "lossless"),
                        qualityKey = obj.optString("qualityKey", "quality"),
                        settings = settings,
                    )
                }
            }.getOrDefault(emptyList())
        }
        if (prefs.getBoolean(KEY_BUILTINS_SEEDED, false)) return stored
        // One-time seed (v4): Qobuz Hi-Fi + Monochrome FLAC first; legacy
        // built-ins are purged, user-added addons keep their place.
        val builtinIds = BUILT_IN_CONFIGS.map { it.id }.toSet()
        val merged = BUILT_IN_CONFIGS +
            stored.filterNot { it.id in builtinIds || it.id in LEGACY_BUILTIN_IDS }
        saveConfigs(context, merged)
        prefs.edit().putBoolean(KEY_BUILTINS_SEEDED, true).apply()
        return merged
    }

    /**
     * Adds one online source from a user-entered URL and persists it.
     *
     * Built-in sources (Qobuz Hi-Fi, Monochrome FLAC) are native code, so
     * their URLs are recognised and re-added with their fixed identity even
     * though their servers do not serve a BitChord manifest. Other sources
     * use their manifest when reachable and still get added with a default
     * name/quality when the manifest is missing, so any online source can be
     * added.
     */
    suspend fun addSource(
        context: Context,
        rawUrl: String,
        nameOverride: String? = null,
    ): Result<AddonConfig> = runCatching {
        val url = normalizeBase(rawUrl)
        require(url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)) {
            "Enter a valid http(s) source URL."
        }
        val existing = loadConfigs(context)
        val builtin = BUILT_IN_CONFIGS.firstOrNull {
            normalizeBase(it.baseUrl).equals(url, ignoreCase = true)
        }
        if (builtin != null) {
            if (existing.any { it.id == builtin.id || normalizeBase(it.baseUrl).equals(url, ignoreCase = true) }) {
                error("That online source is already added.")
            }
            val config = builtin.copy(
                name = nameOverride?.takeIf { it.isNotBlank() } ?: builtin.name,
                enabled = true,
            )
            saveConfigs(context, existing + config)
            return@runCatching config
        }
        if (existing.any { normalizeBase(it.baseUrl).equals(url, ignoreCase = true) }) {
            error("That online source is already added.")
        }
        val manifest = fetchManifest(url).getOrNull()
        val config = AddonConfig(
            name = nameOverride?.takeIf { it.isNotBlank() } ?: manifest?.name ?: defaultSourceName(url),
            baseUrl = url,
            quality = manifest?.defaultQuality ?: "lossless",
            qualityKey = manifest?.qualityKey ?: "quality",
            settings = manifest?.settingsDefaults ?: emptyMap(),
        )
        saveConfigs(context, existing + config)
        config
    }

    /** Friendly fallback name from a source URL's host (e.g. "Muzo"). */
    fun defaultSourceName(baseUrl: String): String {
        val host = runCatching { URL(baseUrl).host }.getOrNull()
            ?.removePrefix("www.")
            ?: baseUrl
        val label = host.substringBefore('.').replace('-', ' ').trim()
        return label.replaceFirstChar { it.uppercase() }.ifBlank { "Online source" }
    }

    fun saveConfigs(context: Context, configs: List<AddonConfig>) {
        val array = JSONArray()
        configs.forEach { config ->
            val settingsObj = JSONObject()
            config.settings.forEach { (key, value) -> settingsObj.put(key, value) }
            array.put(
                JSONObject()
                    .put("id", config.id)
                    .put("name", config.name)
                    .put("baseUrl", config.baseUrl)
                    .put("enabled", config.enabled)
                    .put("quality", config.quality)
                    .put("qualityKey", config.qualityKey)
                    .put("settings", settingsObj),
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_SOURCES, array.toString()).apply()
    }

    data class ImportCandidate(val name: String?, val baseUrl: String, val quality: String?)

    /**
     * Parses an import file: a JSON array/object of addons, or `.env`/text lines
     * (`NAME_URL=https://…`, `https://…` per line; `#` comments allowed).
     */
    fun parseImport(text: String): List<ImportCandidate> {
        val trimmed = text.trim()
        val fromUrl = { raw: String, name: String? ->
            val url = normalizeBase(raw)
            if (url.startsWith("http")) ImportCandidate(name, url, null) else null
        }
        return when {
            trimmed.startsWith("[") -> runCatching {
                val array = JSONArray(trimmed)
                (0 until array.length()).mapNotNull { index ->
                    val obj = array.optJSONObject(index)
                    val url = obj?.optString("baseUrl")?.ifBlank { obj.optString("url") }.orEmpty()
                    if (url.isBlank()) {
                        null
                    } else {
                        ImportCandidate(
                            name = obj?.optString("name")?.takeIf { it.isNotBlank() },
                            baseUrl = normalizeBase(url),
                            quality = obj?.optString("quality")?.takeIf { it.isNotBlank() },
                        )
                    }
                }
            }.getOrDefault(emptyList())
            trimmed.startsWith("{") -> runCatching {
                val obj = JSONObject(trimmed)
                val nested = obj.optJSONArray("addons") ?: obj.optJSONArray("sources")
                if (nested != null) {
                    (0 until nested.length()).mapNotNull { index ->
                        val entry = nested.optJSONObject(index)
                        val url = entry?.optString("baseUrl")?.ifBlank { entry.optString("url") }.orEmpty()
                        if (url.isBlank()) null else ImportCandidate(
                            entry?.optString("name")?.takeIf { it.isNotBlank() },
                            normalizeBase(url),
                            entry?.optString("quality")?.takeIf { it.isNotBlank() },
                        )
                    }
                } else {
                    val singleUrl = obj.optString("baseUrl").ifBlank { obj.optString("url") }
                    if (singleUrl.isNotBlank()) {
                        listOf(
                            ImportCandidate(
                                obj.optString("name").takeIf { it.isNotBlank() },
                                normalizeBase(singleUrl),
                                obj.optString("quality").takeIf { it.isNotBlank() },
                            ),
                        )
                    } else {
                        // { "Name": "https://…", … } map form.
                        val keys = obj.keys()
                        buildList {
                            while (keys.hasNext()) {
                                val key = keys.next()
                                val value = obj.optString(key)
                                if (value.startsWith("http")) add(ImportCandidate(key, normalizeBase(value), null))
                            }
                        }
                    }
                }
            }.getOrDefault(emptyList())
            else -> trimmed.lineSequence().mapNotNull { rawLine ->
                val line = rawLine.trim()
                if (line.isEmpty() || line.startsWith("#")) {
                    null
                } else if (line.startsWith("http")) {
                    fromUrl(line, null)
                } else if (line.contains('=')) {
                    val key = line.substringBefore('=').trim()
                    val value = line.substringAfter('=').trim().trim('"').trim('\'')
                    val derivedName = key
                        .removeSuffix("_URL")
                        .removeSuffix("_BASE_URL")
                        .replace('_', ' ')
                        .lowercase()
                        .replaceFirstChar { it.titlecase() }
                    fromUrl(value, derivedName.takeIf { it.isNotBlank() })
                } else {
                    null
                }
            }.toList()
        }
    }

    suspend fun fetchManifest(baseUrl: String): Result<AddonManifest> = runCatching {
        val json = JSONObject(httpGet("${normalizeBase(baseUrl)}/manifest.json"))
        json.optString("error").takeIf { it.isNotBlank() }?.let { throw IllegalStateException(it) }
        val name = json.optString("name").ifBlank { json.optString("id", "Addon") }
        var options = emptyList<Pair<String, String>>()
        var defaultQuality = "lossless"
        var qualityKey = "quality"
        val settingsDefaults = mutableMapOf<String, String>()
        val settings = json.optJSONArray("settings")
        if (settings != null) {
            for (i in 0 until settings.length()) {
                val setting = settings.optJSONObject(i) ?: continue
                val key = setting.optString("key").takeIf { it.isNotBlank() } ?: continue
                val declaredDefault = setting.opt("default")?.toString()?.takeIf { it.isNotBlank() }
                if (declaredDefault != null) settingsDefaults[key] = declaredDefault
                if (key.contains("quality", ignoreCase = true)) {
                    qualityKey = key
                    if (declaredDefault != null) defaultQuality = declaredDefault
                    val opts = setting.optJSONArray("options")
                    if (opts != null) {
                        options = (0 until opts.length()).mapNotNull { j ->
                            val option = opts.optJSONObject(j) ?: return@mapNotNull null
                            val value = option.opt("value")?.toString()?.takeIf { it.isNotBlank() }
                                ?: return@mapNotNull null
                            value to option.optString("label", value)
                        }
                    }
                }
            }
        }
        if (options.isEmpty()) options = listOf("lossless" to "Lossless")
        if (options.none { it.first == defaultQuality }) defaultQuality = options.first().first
        AddonManifest(
            name = name,
            qualityOptions = options,
            defaultQuality = defaultQuality,
            qualityKey = qualityKey,
            settingsDefaults = settingsDefaults,
        )
    }

    suspend fun search(config: AddonConfig, query: String): Result<List<AddonTrack>> = runCatching {
        when (config.id) {
            "builtin:monochrome" -> return@runCatching searchMonochrome(config, query)
            "builtin:qobuz" -> return@runCatching searchQobuz(config, query)
        }
        val encoded = URLEncoder.encode(query, "UTF-8")
        val queryString = buildQuery(config.queryParams())
        val json = JSONObject(httpGet("${config.baseUrl}/search?q=$encoded&$queryString"))
        val tracks = json.optJSONArray("tracks") ?: JSONArray()
        (0 until tracks.length()).mapNotNull { index ->
            val obj = tracks.optJSONObject(index) ?: return@mapNotNull null
            val id = obj.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            AddonTrack(
                sourceId = config.id,
                sourceName = config.name,
                id = id,
                title = obj.optString("title"),
                artist = obj.optString("artist"),
                album = obj.optString("album"),
                durationMs = (obj.optDouble("duration", 0.0) * 1000).toLong(),
                artworkUrl = obj.optString("artworkURL").ifBlank { obj.optString("albumArtworkURL") }
                    .takeIf { it.isNotBlank() },
                format = obj.optString("format").ifBlank { obj.optString("audioQuality") },
            )
        }
    }

    // Resolved stream URLs are reused for a few minutes so repeat plays
    // (queue revisits, upgrade retries) skip the resolve round-trip.
    private val streamCache = java.util.concurrent.ConcurrentHashMap<String, Pair<AddonStream, Long>>()

    suspend fun resolveStream(config: AddonConfig, trackId: String): Result<AddonStream> = runCatching {
        when (config.id) {
            "builtin:monochrome" -> return@runCatching resolveMonochrome(config, trackId)
            "builtin:qobuz" -> return@runCatching resolveQobuz(config, trackId)
        }
        val cacheKey = config.id + "|" + trackId
        streamCache[cacheKey]?.let { (cached, expiresAt) ->
            if (expiresAt > System.currentTimeMillis()) return@runCatching cached
        }
        val encodedId = URLEncoder.encode(trackId, "UTF-8")
        val queryString = buildQuery(config.queryParams())
        val json = JSONObject(httpGet("${config.baseUrl}/stream/$encodedId?$queryString"))
        val encrypted = json.opt("encrypted")
        val encryptedFlag = when (encrypted) {
            is Boolean -> encrypted
            is String -> encrypted.isNotBlank() &&
                !encrypted.equals("false", ignoreCase = true) &&
                !encrypted.equals("none", ignoreCase = true)
            null -> false
            else -> true
        }
        require(!encryptedFlag) { "Encrypted streams are not supported" }
        val url = json.optString("url").takeIf { it.startsWith("http") }
            ?: throw IllegalStateException(json.optString("error", "No playable stream"))
        AddonStream(
            url = url,
            format = json.optString("format"),
            manifest = json.optString("manifest").takeIf { it.isNotBlank() },
            quality = json.optString("quality"),
        ).also { stream ->
            streamCache[cacheKey] = stream to (System.currentTimeMillis() + 10 * 60_000L)
        }
    }

    // ------------------------------------------------------------------
    // Built-in native providers: Monochrome (Tidal catalogue FLAC via the
    // Conductor API) and Qobuz Hi-Fi (Qobuz catalogue via the public
    // arcod.xyz API). Both return the same AddonTrack / AddonStream shapes
    // as a remote BitChord addon, so online taps, YouTube matching and the
    // background upgrade path all work unchanged. Upstream failures surface
    // as Result failures and callers fall back to the YouTube stream.
    // ------------------------------------------------------------------

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    private suspend fun searchMonochrome(config: AddonConfig, query: String): List<AddonTrack> {
        // Catalogue search sits on the apiv2 host and needs no session.
        val json = JSONObject(
            httpGet("https://apiv2.monochrome.st/default/search/tracks?q=${enc(query)}&limit=20")
        )
        val tracks = json.optJSONArray("tracks") ?: return emptyList()
        return (0 until tracks.length()).mapNotNull { index ->
            val obj = tracks.optJSONObject(index) ?: return@mapNotNull null
            if (obj.optBoolean("playable", true).not()) return@mapNotNull null
            val id = obj.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val artistNames = obj.optJSONArray("artistNames")
            val artist = if (artistNames != null) {
                (0 until artistNames.length()).mapNotNull {
                    artistNames.optString(it).takeIf { name -> name.isNotBlank() }
                }.joinToString(", ")
            } else {
                obj.optString("artist")
            }
            val durationRaw = obj.optLong("duration", 0L)
            AddonTrack(
                sourceId = config.id,
                sourceName = config.name,
                id = id,
                title = obj.optString("title"),
                artist = artist,
                album = "",
                // Monochrome can expose duration as seconds or milliseconds;
                // normalize seconds to ms so YouTubeMusic.bestMatch's strict
                // 4-second window compares equivalent units.
                durationMs = if (durationRaw > 0 && durationRaw < 1000) durationRaw * 1000 else durationRaw,
                artworkUrl = obj.optString("artwork").takeIf { it.startsWith("http") },
                format = "flac",
            )
        }
    }

    private suspend fun resolveMonochrome(config: AddonConfig, trackId: String): AddonStream {
        val session = MonochromeSession.session(appContext())
        // Conductor occasionally stalls a cold connection past the default
        // timeout; one retry with a longer budget avoids needless fallbacks.
        var lastError: Exception? = null
        var playJson: JSONObject? = null
        repeat(2) { attempt ->
            if (playJson != null) return@repeat
            try {
                playJson = JSONObject(
                    httpGet("${config.baseUrl}/v2/play/${enc(trackId)}?q=lossless&s=${enc(session)}", 12_000)
                )
            } catch (error: Exception) {
                lastError = error
                Log.d("MonoResolve", "play attempt ${attempt + 1} failed for $trackId: ${error.message}")
            }
        }
        val json = playJson ?: throw lastError ?: IllegalStateException("Monochrome play failed")
        val url = json.optString("url").takeIf { it.startsWith("http") }
            ?: throw IllegalStateException(json.optString("error", "No playable stream"))
        Log.d("MonoResolve", "play ok format=${json.optString("format")} quality=${json.optString("quality")}")
        return AddonStream(
            url = url,
            format = json.optString("format").ifBlank { json.optString("codec", "flac") },
            manifest = json.optString("manifest").takeIf { it.isNotBlank() },
            quality = json.optString("quality"),
        )
    }

    /**
     * Qobuz Hi-Fi via arcod.xyz (public JSON API):
     * /api/search?q=... returns Qobuz tracks under data.tracks.items,
     * /api/player/stream/{id} returns a direct FLAC (16-bit up to Hi-Res 24-bit)
     * URL. The old qobuz-dll.foreyou.workers.dev worker returns 401 for every
     * request and is replaced.
     */
    private suspend fun searchQobuz(config: AddonConfig, query: String): List<AddonTrack> {
        val json = JSONObject(httpGet("${config.baseUrl}/api/search?q=${enc(query)}"))
        json.optString("error").takeIf { it.isNotBlank() }?.let { throw IllegalStateException(it) }
        val items = json.optJSONObject("data")?.optJSONObject("tracks")?.optJSONArray("items")
            ?: JSONArray()
        return (0 until items.length()).mapNotNull { index ->
            val obj = items.optJSONObject(index) ?: return@mapNotNull null
            if (!obj.optBoolean("streamable", true)) return@mapNotNull null
            val rawId = obj.opt("id") ?: return@mapNotNull null
            val id = rawId.toString().takeIf { it.isNotBlank() && it != "0" } ?: return@mapNotNull null
            val performer = obj.optJSONObject("performer")?.optString("name").orEmpty()
                .ifBlank { obj.optString("artist") }
            val album = obj.optJSONObject("album")
            val image = album?.optJSONObject("image")
            val artwork = image?.optString("large").orEmpty()
                .ifBlank { image?.optString("small").orEmpty() }
                .ifBlank { image?.optString("thumbnail").orEmpty() }
            val rawDuration = obj.optLong("duration", 0L)
            // Qobuz duration arrives in seconds (237); normalize odd ms values too.
            val durationMs = when {
                rawDuration <= 0L -> 0L
                rawDuration < 2_000L -> rawDuration * 1000L
                else -> rawDuration
            }
            AddonTrack(
                sourceId = config.id,
                sourceName = config.name,
                id = id,
                title = obj.optString("title"),
                artist = performer,
                album = album?.optString("title").orEmpty(),
                durationMs = durationMs,
                artworkUrl = artwork.takeIf { it.startsWith("http") },
                format = "flac",
            )
        }
    }

    private suspend fun resolveQobuz(config: AddonConfig, trackId: String): AddonStream {
        val json = JSONObject(httpGet("${config.baseUrl}/api/player/stream/${enc(trackId)}"))
        val url = json.optString("url").takeIf { it.startsWith("http") }
            ?: throw IllegalStateException(json.optString("error", "No playable stream"))
        val mime = json.optString("mimeType")
        val format = when {
            mime.contains("flac", ignoreCase = true) -> "flac"
            mime.isNotBlank() && mime.contains("/") -> mime.substringAfter('/')
            else -> "flac"
        }
        return AddonStream(
            url = url,
            format = format,
            manifest = "none",
            quality = "lossless",
        )
    }

    private fun buildQuery(params: Map<String, String>): String =
        params.entries.joinToString("&") { (key, value) ->
            "${URLEncoder.encode(key, "UTF-8")}=${URLEncoder.encode(value, "UTF-8")}"
        }

    private suspend fun httpGet(url: String, timeoutMs: Int = TIMEOUT_MS): String = withContext(Dispatchers.IO) {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "Melo/1.0 (Android addon client)")
        }
        try {
            val code = connection.responseCode
            val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val serverError = runCatching { JSONObject(body).optString("error") }
                    .getOrNull()?.takeIf { it.isNotBlank() }
                throw IllegalStateException(serverError ?: "HTTP $code")
            }
            body
        } finally {
            connection.disconnect()
        }
    }
}
