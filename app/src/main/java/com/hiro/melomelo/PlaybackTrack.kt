package com.hiro.melomelo

data class PlaybackTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val localTrack: Track,
) {
    val artwork: Any?
        get() = localTrack.artworkUri
}

fun Track.toPlaybackTrack(): PlaybackTrack = PlaybackTrack(
    id = "local:$id",
    title = title,
    artist = artist,
    album = album,
    durationMs = durationMs,
    localTrack = this,
)

