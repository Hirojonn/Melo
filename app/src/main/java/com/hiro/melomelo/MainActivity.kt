package com.hiro.melomelo

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.hiro.melomelo.ui.LibraryUiState
import com.hiro.melomelo.ui.MeloApp
import com.hiro.melomelo.ui.PlayerActions
import com.hiro.melomelo.ui.PlayerUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        YouTubeAccount.restore(this)
        // Cap Coil caches: unmodified defaults let per-track poster preloads
        // accumulate ~100MB+ of graphics memory over a long skip session.
        coil.Coil.setImageLoader(
            coil.ImageLoader.Builder(this)
                .memoryCache {
                    coil.memory.MemoryCache.Builder(this)
                        .maxSizeBytes(64 * 1024 * 1024)
                        .build()
                }
                .diskCache {
                    coil.disk.DiskCache.Builder()
                        .directory(cacheDir.resolve("coil"))
                        .maxSizeBytes(150L * 1024 * 1024)
                        .build()
                }
                .build(),
        )
        // StrictMode removed: it logged every disk/network call on the main
        // thread and added overhead that made the debug build feel laggy.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = true
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightNavigationBars = true
        setContent { MeloScreen() }
    }
}

@Composable
private fun MeloScreen() {
    val context = LocalContext.current
    val repository = remember { MusicRepository(context.contentResolver) }
    val player = remember { LocalAudioPlayer(context) }
    val scope = rememberCoroutineScope()
    var tracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var libraryError by remember { mutableStateOf<String?>(null) }
    var permissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, audioPermission()) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        permissionGranted = granted
        libraryError = if (granted) null else "Audio access was denied. Allow it to browse local music."
    }
    // Media notification (status-bar pill / QS player) needs POST_NOTIFICATIONS
    // on Android 13+; request it once alongside first launch.
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun loadTracks() {
        scope.launch {
            loading = true
            libraryError = null
            try {
                val loadedTracks = withContext(Dispatchers.IO) { repository.getTracks() }
                tracks = loadedTracks
                player.updateCatalog(loadedTracks)
            } catch (error: CancellationException) {
                throw error
            } catch (error: SecurityException) {
                permissionGranted = false
                libraryError = "Audio access is required to browse music on this device."
            } catch (error: RuntimeException) {
                libraryError = error.message ?: "Could not read music from this device."
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(permissionGranted) {
        if (permissionGranted) loadTracks()
    }
    LaunchedEffect(player.currentTrack, player.isPlaying) {
        player.refreshPosition()
        while (player.isPlaying) {
            val isLocal = player.currentTrack?.uri?.scheme == "content" ||
                player.currentTrack?.uri?.scheme == "file"
            // Local/offline audio: 1 Hz is enough for the seek bar and cuts
            // continuous State writes by 60% versus the old 400ms ticker.
            delay(if (isLocal) 1000 else 400)
            player.refreshPosition()
        }
    }
    DisposableEffect(player) {
        onDispose { player.release() }
    }

    val actions = remember(player) {
        PlayerActions(
            playTrack = {
                player.play(
                    it,
                    RelatedQueue.related(
                        it,
                        tracks,
                        engagement = player.engagementSnapshot(),
                        taste = MusicTaste.snapshot(context),
                    ),
                )
            },
            playTrackQueue = { track, queue -> player.play(track, queue) },
            playYouTubeQueue = player::playYouTubeQueue,
            playOnlineQueue = player::playOnlineQueue,
            playQueueTrack = { player.playFromQueue(it.localTrack) },
            moveQueueItem = player::moveQueueItem,
            removeQueueItem = player::removeQueueItem,
            playPause = player::togglePlayback,
            previous = player::skipToPrevious,
            next = player::skipToNext,
            seek = player::seekTo,
            toggleShuffle = player::toggleShuffle,
            toggleRepeat = player::toggleRepeat,
            switchSource = player::switchPlaybackSource,
            stop = player::stopPlayback,
        )
    }
    // Remembered: converting the whole queue on every recomposition was a
    // major source of jank.
    val currentPlaybackTrack = remember(player.currentTrack) { player.currentTrack?.toPlaybackTrack() }
    val playbackQueue = remember(player.queue) { player.queue.map(Track::toPlaybackTrack) }

    MeloApp(
        library = LibraryUiState(
            tracks = tracks,
            loading = loading,
            error = libraryError,
            permissionGranted = permissionGranted,
        ),
        player = PlayerUiState(
            track = currentPlaybackTrack,
            isPlaying = player.isPlaying,
            positionState = player.positionMsState,
            queue = playbackQueue,
            error = player.errorMessage,
            shuffleEnabled = player.shuffleEnabled,
            repeatEnabled = player.repeatEnabled,
        ),
        actions = actions,
        onRequestPermission = { permissionLauncher.launch(audioPermission()) },
    )
}

private fun audioPermission(): String =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
