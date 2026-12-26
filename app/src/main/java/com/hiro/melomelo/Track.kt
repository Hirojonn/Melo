package com.hiro.melomelo

import android.net.Uri

data class Track(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val uri: Uri,
    val artworkUri: Uri? = null,
    /** YouTube video this (possibly lossless-substituted) track came from, for fallback re-resolution. */
    val sourceVideoId: String? = null,
    /** Unresolved queue entry: YouTube video to resolve on demand (uri is a placeholder). */
    val pendingVideoId: String? = null,
    /** Unresolved queue entry: addon config id + track id to resolve on demand. */
    val pendingAddonSourceId: String? = null,
    val pendingAddonTrackId: String? = null,
    /** Absolute file path for local tracks (sidecar .lrc + embedded lyrics lookup). */
    val filePath: String? = null,
    /** Retained origin for online tracks (survives stream resolution) for history/replay. */
    val addonSourceId: String? = null,
    val addonTrackId: String? = null,
) {
    val isPending: Boolean
        get() = pendingVideoId != null || pendingAddonTrackId != null

    val isYouTubeStream: Boolean
        get() = !isPending && (uri.scheme == "http" || uri.scheme == "https") &&
            (uri.host?.endsWith(".googlevideo.com", ignoreCase = true) == true ||
                uri.host.equals("googlevideo.com", ignoreCase = true) ||
                (sourceVideoId != null && (addonSourceId == null || addonSourceId == "yt")))
}
