package com.hiro.melomelo

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

internal data class OnlineHistoryEntry(
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val artworkUrl: String?,
    val videoId: String?,
    val addonSourceId: String?,
    val addonTrackId: String?,
    val sourceName: String,
    val format: String,
) {
    fun toAddonTrack(): AddonTrack = AddonTrack(
        sourceId = addonSourceId ?: "yt",
        sourceName = sourceName,
        id = addonTrackId ?: videoId ?: "$title|$artist",
        title = title,
        artist = artist,
        album = album,
        durationMs = durationMs,
        artworkUrl = artworkUrl,
        format = format,
    )
}

/**
 * Recently played online songs, kept separate from the local library.
 * Recorded whenever an online/YouTube track starts playing; replayed
 * from Library → Online (streams re-resolve on tap).
 */
internal object OnlineHistory {
    private const val PREFS = "melo_online_history"
    private const val KEY = "entries"
    private const val MAX_ENTRIES = 120

    @Synchronized
    fun load(context: Context): List<OnlineHistoryEntry> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val obj = array.optJSONObject(index) ?: return@mapNotNull null
                val title = obj.optString("title").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                OnlineHistoryEntry(
                    title = title,
                    artist = obj.optString("artist"),
                    album = obj.optString("album"),
                    durationMs = obj.optLong("durationMs", 0L),
                    artworkUrl = obj.optString("artwork").takeIf { it.isNotBlank() },
                    videoId = obj.optString("videoId").takeIf { it.isNotBlank() },
                    addonSourceId = obj.optString("addonSourceId").takeIf { it.isNotBlank() },
                    addonTrackId = obj.optString("addonTrackId").takeIf { it.isNotBlank() },
                    sourceName = obj.optString("sourceName", "Online"),
                    format = obj.optString("format"),
                )
            }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun record(context: Context, track: Track) {
        val isHttp = track.uri.scheme == "http" || track.uri.scheme == "https"
        val isRemote = isHttp || track.sourceVideoId != null ||
            track.addonTrackId != null || track.pendingAddonTrackId != null
        if (!isRemote || track.title.isBlank()) return
        val isYouTubeStream = track.isYouTubeStream
        val entry = OnlineHistoryEntry(
            title = track.title,
            artist = track.artist,
            album = track.album,
            durationMs = track.durationMs,
            artworkUrl = track.artworkUri?.toString(),
            videoId = track.sourceVideoId ?: track.pendingVideoId,
            addonSourceId = track.addonSourceId ?: track.pendingAddonSourceId,
            addonTrackId = track.addonTrackId ?: track.pendingAddonTrackId,
            sourceName = when {
                isYouTubeStream -> "YouTube Music"
                track.addonSourceId == "builtin:monochrome" ||
                    track.pendingAddonSourceId == "builtin:monochrome" -> "Monochrome"
                track.addonSourceId == "builtin:qobuz" ||
                    track.pendingAddonSourceId == "builtin:qobuz" ||
                    track.addonSourceId == "builtin:qobuzdl" ||
                    track.pendingAddonSourceId == "builtin:qobuzdl" -> "Qobuz Hi-Fi"
                isHttp -> AddonClient.loadConfigs(context).firstOrNull { it.id == track.addonSourceId }?.name ?: "Online"
                else -> "YouTube Music"
            },
            // The selected source alone doesn't prove the recording's format.
            format = "",
        )
        val key = entryKey(entry)
        val entries = load(context).filterNot { entryKey(it) == key }
        val updated = (listOf(entry) + entries).take(MAX_ENTRIES)
        val array = JSONArray()
        updated.forEach { item ->
            array.put(
                JSONObject()
                    .put("title", item.title)
                    .put("artist", item.artist)
                    .put("album", item.album)
                    .put("durationMs", item.durationMs)
                    .put("artwork", item.artworkUrl ?: "")
                    .put("videoId", item.videoId ?: "")
                    .put("addonSourceId", item.addonSourceId ?: "")
                    .put("addonTrackId", item.addonTrackId ?: "")
                    .put("sourceName", item.sourceName)
                    .put("format", item.format),
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, array.toString()).apply()
    }

    private fun entryKey(entry: OnlineHistoryEntry): String =
        // One entry per song (title+artist): replaying it from another
        // source updates the same row instead of duplicating it.
        entry.title.lowercase().trim() + "|" + entry.artist.lowercase().trim()
}
