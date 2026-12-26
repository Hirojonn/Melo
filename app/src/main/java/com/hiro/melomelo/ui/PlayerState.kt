package com.hiro.melomelo.ui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import com.hiro.melomelo.AddonTrack
import com.hiro.melomelo.PlaybackTrack
import com.hiro.melomelo.Track
import com.hiro.melomelo.YtTrack

/** What the UI shows about playback. */
@Immutable
internal data class PlayerUiState(
    val track: PlaybackTrack?,
    val isPlaying: Boolean,
    /** Read [State.value] only in the progress widgets: it ticks up to 2.5x per second. */
    val positionState: State<Long>,
    val queue: List<PlaybackTrack>,
    val error: String?,
    val shuffleEnabled: Boolean,
    val repeatEnabled: Boolean,
)

/** Everything the UI can ask the player to do. Create once and remember it. */
@Stable
internal class PlayerActions(
    val playTrack: (Track) -> Unit,
    val playTrackQueue: (Track, List<Track>) -> Unit,
    val playYouTubeQueue: (List<YtTrack>, Int) -> Unit,
    val playOnlineQueue: (List<AddonTrack>, Int, String?) -> Unit,
    val playQueueTrack: (PlaybackTrack) -> Unit,
    val moveQueueItem: (Int, Int) -> Unit,
    val removeQueueItem: (Int) -> Unit,
    val playPause: () -> Unit,
    val previous: () -> Unit,
    val next: () -> Unit,
    val seek: (Long) -> Unit,
    val toggleShuffle: () -> Unit,
    val toggleRepeat: () -> Unit,
    val switchSource: (String) -> Unit,
    val stop: () -> Unit,
)

/** The device's own music, and whether we may read it. */
@Immutable
internal data class LibraryUiState(
    val tracks: List<Track>,
    val loading: Boolean,
    val error: String?,
    val permissionGranted: Boolean,
)
