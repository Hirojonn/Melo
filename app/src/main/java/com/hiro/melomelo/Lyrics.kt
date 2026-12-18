package com.hiro.melomelo

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

internal data class LyricLine(
    val timeMs: Long,
    val text: String,
)

internal data class LyricsData(
    val lines: List<LyricLine>,
    val synced: Boolean,
    val instrumental: Boolean = false,
)

/**
 * Synced-lyrics lookup following BitChord/ReChord's approach, simplified:
 * sidecar `.lrc` / embedded tag lyrics for local files, then LRCLIB
 * (`/api/get`, falling back to `/api/search`), cached on disk per track.
 * LRCLIB responses are live-verified: `/api/get` tolerates ±2 s duration,
 * records carry `syncedLyrics`/`plainLyrics`/`instrumental`.
 */
internal object LyricsRepository {
    private const val UA = "Melo/1.0 (Android; com.hiro.melomelo)"
    private const val TIMEOUT_MS = 6_000
    private const val MAX_LRC_BYTES = 2 * 1024 * 1024

    private val negativeCache: MutableSet<String> =
        java.util.concurrent.ConcurrentHashMap.newKeySet()

    suspend fun load(context: Context, track: Track): LyricsData? = withContext(Dispatchers.IO) {
        localLyrics(track)?.let { return@withContext it }
        // Local (offline) files: sidecar .lrc only — no network lookups.
        val isLocalFile = track.uri.scheme == "content" || track.uri.scheme == "file"
        if (isLocalFile) return@withContext null

        val key = cacheKey(track)
        readCache(context, key)?.let { return@withContext it }
        if (key in negativeCache) return@withContext null

        val fromLrcLib = fetchLrcLib(track)
        if (fromLrcLib != null) {
            writeCache(context, key, fromLrcLib)
            return@withContext fromLrcLib
        }
        negativeCache += key
        null
    }

    /** Sidecar `.lrc` next to the audio file (same name, `.lrc` extension). */
    private fun localLyrics(track: Track): LyricsData? {
        val path = track.filePath ?: return null
        val audioFile = File(path)
        val sidecar = File(audioFile.parent, audioFile.nameWithoutExtension + ".lrc")
        if (sidecar.isFile && sidecar.length() in 1..MAX_LRC_BYTES) {
            val text = runCatching { sidecar.readText(Charsets.UTF_8) }.getOrNull()
            if (text != null) {
                parseLrc(text).takeIf { it.isNotEmpty() }?.let { return LyricsData(it, synced = true) }
                val plain = parsePlain(text)
                if (plain.isNotEmpty()) return LyricsData(plain.map { LyricLine(0L, it) }, synced = false)
            }
        }
        return null
    }

    private suspend fun fetchLrcLib(track: Track): LyricsData? {
        val title = cleanTitle(track.title)
        val artist = cleanArtist(track.artist)
        if (title.isBlank()) return null
        val durationSec = (track.durationMs / 1000).toInt().takeIf { it in 1..3600 }
        val getParams = buildString {
            append("track_name=").append(enc(title))
            append("&artist_name=").append(enc(artist))
            if (track.album.isNotBlank() && track.album != "Unknown album") {
                append("&album_name=").append(enc(track.album))
            }
            if (durationSec != null) append("&duration=").append(durationSec)
        }
        httpGetJson("https://lrclib.net/api/get?$getParams")?.let { record ->
            recordToLyrics(record)?.let { return it }
        }
        // Fallback: search, keep the closest-duration synced hit.
        val searchParams = "track_name=${enc(title)}&artist_name=${enc(artist)}"
        val results = httpGetArray("https://lrclib.net/api/search?$searchParams") ?: return null
        var best: JSONObject? = null
        var bestDiff = Int.MAX_VALUE
        for (i in 0 until results.length()) {
            val record = results.optJSONObject(i) ?: continue
            if (record.optBoolean("instrumental", false)) continue
            if (record.optString("syncedLyrics").isBlank()) continue
            val diff = kotlin.math.abs(record.optDouble("duration", 0.0).toInt() - (durationSec ?: 0))
            if (diff < bestDiff) {
                bestDiff = diff
                best = record
            }
        }
        if (best != null && (durationSec == null || bestDiff <= 20)) {
            return recordToLyrics(best)
        }
        return null
    }

    private fun recordToLyrics(record: JSONObject): LyricsData? {
        if (record.optBoolean("instrumental", false)) {
            return LyricsData(emptyList(), synced = false, instrumental = true)
        }
        val synced = record.optString("syncedLyrics")
        if (synced.isNotBlank()) {
            val lines = parseLrc(synced)
            if (lines.isNotEmpty()) return LyricsData(lines, synced = true)
        }
        val plain = parsePlain(record.optString("plainLyrics"))
        if (plain.isNotEmpty()) {
            return LyricsData(plain.map { LyricLine(0L, it) }, synced = false)
        }
        return null
    }

    // -- cache ------------------------------------------------------------

    private fun cacheKey(track: Track): String {
        val raw = listOf(
            track.title.lowercase(),
            track.artist.lowercase(),
            (track.durationMs / 1000).toString(),
        ).joinToString("|")
        val digest = MessageDigest.getInstance("SHA-1").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun cacheFile(context: Context, key: String): File =
        File(File(context.filesDir, "lyrics").apply { mkdirs() }, "$key.txt")

    private fun readCache(context: Context, key: String): LyricsData? {
        val file = cacheFile(context, key)
        if (!file.isFile) return null
        val text = runCatching { file.readText(Charsets.UTF_8) }.getOrNull() ?: return null
        return when {
            text.startsWith("INSTRUMENTAL") -> LyricsData(emptyList(), synced = false, instrumental = true)
            text.startsWith("SYNCED\n") -> parseLrc(text.removePrefix("SYNCED\n"))
                .takeIf { it.isNotEmpty() }?.let { LyricsData(it, synced = true) }
            text.startsWith("PLAIN\n") -> parsePlain(text.removePrefix("PLAIN\n"))
                .map { LyricLine(0L, it) }.takeIf { it.isNotEmpty() }
                ?.let { LyricsData(it, synced = false) }
            else -> null
        }
    }

    private fun writeCache(context: Context, key: String, data: LyricsData) {
        val body = when {
            data.instrumental -> "INSTRUMENTAL"
            data.synced -> "SYNCED\n" + data.lines.joinToString("\n") { line ->
                val totalSec = line.timeMs / 1000
                "[%02d:%02d.%02d]%s".format(totalSec / 60, totalSec % 60, (line.timeMs % 1000) / 10, line.text)
            }
            else -> "PLAIN\n" + data.lines.joinToString("\n") { it.text }
        }
        runCatching { cacheFile(context, key).writeText(body, Charsets.UTF_8) }
    }

    // -- HTTP -------------------------------------------------------------

    private fun httpGet(urlString: String): Pair<Int, String>? = runCatching {
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", UA)
        }
        try {
            val code = connection.responseCode
            val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            code to body
        } finally {
            connection.disconnect()
        }
    }.getOrNull()

    private fun httpGetJson(url: String): JSONObject? {
        val (code, body) = httpGet(url) ?: return null
        if (code !in 200..299) return null
        return runCatching { JSONObject(body) }.getOrNull()
    }

    private fun httpGetArray(url: String): JSONArray? {
        val (code, body) = httpGet(url) ?: return null
        if (code !in 200..299) return null
        return runCatching { JSONArray(body) }.getOrNull()
    }

    private fun enc(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    // -- query cleaning (BitChord-style, conservative) --------------------

    private fun cleanTitle(title: String): String {
        var text = title.replace(Regex("""\s*\|\s*.*$"""), "")
        text = text.replace(Regex("""\s*\((feat\.|ft\.|featuring|with)\b[^)]*\)""", RegexOption.IGNORE_CASE), " ")
        text = text.replace(
            Regex(
                """\s*\[(official|lyrics?|music|hd|hq|4k|full|audio|video|visualizer)[^\]]*\]""",
                RegexOption.IGNORE_CASE,
            ),
            " ",
        )
        text = text.replace(Regex("""\s*\((official|lyrics? video|music video|visualizer)[^)]*\)""", RegexOption.IGNORE_CASE), " ")
        return text.replace(Regex("""\s+"""), " ").trim().trim(',', '-', '–', '—')
    }

    private fun cleanArtist(artist: String): String =
        artist.replace(Regex("""\s*-\s*Topic\s*$""", RegexOption.IGNORE_CASE), "").trim()
}

/**
 * Parses LRC text: leading `[mm:ss.xx]` stamps (consecutive stamps repeat
 * the line), word-stamp tags stripped, HTML entities decoded, metadata
 * lines dropped, empty lines kept only across gaps >= 4 s (or trailing),
 * and a synthetic intro gap when the first line starts late.
 */
internal fun parseLrc(text: String): List<LyricLine> {
    val stamp = Regex("""\[(\d{1,2}):(\d{2})[.:](\d{2,3})]""")
    val wordStamp = Regex("""<(\d{1,3}):(\d{2})[.:](\d{2,3})>""")
    fun timeMs(min: String, sec: String, frac: String): Long {
        val fraction = when (frac.length) {
            2 -> frac.toLong() * 10
            3 -> frac.toLong()
            else -> 0L
        }
        return min.toLong() * 60_000 + sec.toLong() * 1000 + fraction
    }

    val parsed = mutableListOf<LyricLine>()
    text.lineSequence().forEach { rawLine ->
        var pos = 0
        val stamps = mutableListOf<Long>()
        while (true) {
            val match = stamp.find(rawLine, pos) ?: break
            if (rawLine.substring(pos, match.range.first).isNotBlank()) break
            stamps += timeMs(match.groupValues[1], match.groupValues[2], match.groupValues[3])
            pos = match.range.last + 1
        }
        if (stamps.isEmpty()) return@forEach
        var body = rawLine.substring(pos)
        body = wordStamp.replace(body, "")
        body = body.replace(Regex("""^\s*(v1|v2):\s*"""), "")
        body = decodeEntities(body).trim()
        stamps.forEach { parsed += LyricLine(it, body) }
    }

    val sorted = parsed.sortedBy { it.timeMs }
    val kept = sorted.filterIndexed { index, line ->
        line.text.isNotEmpty() || index == sorted.lastIndex ||
            (sorted.getOrNull(index + 1)?.timeMs ?: 0L) - line.timeMs >= 4_000L
    }
    if (kept.isNotEmpty() && kept.first().timeMs >= 4_000L) {
        return listOf(LyricLine(0L, "")) + kept
    }
    return kept
}

/** Plain (unsynced) lyrics: non-blank lines minus `[tag:…]` metadata lines. */
internal fun parsePlain(text: String): List<String> =
    text.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("[") }
        .toList()

private fun decodeEntities(text: String): String {
    var result = text
    result = result.replace(Regex("""&#x([0-9a-fA-F]+);""")) { m ->
        m.groupValues[1].toIntOrNull(16)?.let { String(Character.toChars(it)) } ?: m.value
    }
    result = result.replace(Regex("""&#(\d+);""")) { m ->
        m.groupValues[1].toIntOrNull()?.let { String(Character.toChars(it)) } ?: m.value
    }
    // &amp; last so "&amp;lt;" stays literal text instead of collapsing to "<".
    return result
        .replace("&apos;", "'")
        .replace("&quot;", "\"")
        .replace("&nbsp;", " ")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&amp;", "&")
}
