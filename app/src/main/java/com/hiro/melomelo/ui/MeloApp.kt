package com.hiro.melomelo.ui

import android.app.Activity
import android.content.Context
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

internal enum class Destination { Home, Search, Library, Settings, NowPlaying }

/** App shell: theme, system bars, tab switching and the persistent bottom bar. */
@Composable
internal fun MeloApp(
    library: LibraryUiState,
    player: PlayerUiState,
    actions: PlayerActions,
    onRequestPermission: () -> Unit,
) {
    val context = LocalContext.current
    val reduceMotion = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val uiPrefs = remember { context.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE) }

    var destination by rememberSaveable { mutableStateOf(Destination.Home) }
    // The tab to return to when the player closes.
    var lastSection by rememberSaveable { mutableStateOf(Destination.Home) }
    LaunchedEffect(destination) {
        if (destination != Destination.NowPlaying) lastSection = destination
    }
    var query by rememberSaveable { mutableStateOf("") }
    var libraryTab by rememberSaveable { mutableStateOf(LibraryTab.Songs) }
    var dismissedTrackId by remember { mutableStateOf<String?>(null) }

    var likedTrackIds by remember {
        mutableStateOf(
            uiPrefs.getString("liked_tracks", null)
                ?.split(",")?.filter { it.isNotBlank() }?.toSet()
                ?: emptySet(),
        )
    }
    val likedTracks = remember(library.tracks, likedTrackIds) {
        library.tracks.filter { "local:${it.id}" in likedTrackIds }
    }

    var themeMode by remember {
        mutableStateOf(
            uiPrefs.getString("theme_mode", null)
                ?: if (uiPrefs.getBoolean("night_mode", false)) "dark" else "system",
        )
    }
    val nightMode = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    fun changeTheme(mode: String) {
        themeMode = mode
        uiPrefs.edit()
            .putString("theme_mode", mode)
            .putBoolean("night_mode", mode == "dark")
            .apply()
    }

    val currentTrack = player.track
    val artworkPalette = rememberArtworkPalette(currentTrack?.artwork)
    val playerOpen = destination == Destination.NowPlaying
    SystemBars(playerOpen = playerOpen, nightMode = nightMode)

    // Back returns to Home; back on Home backgrounds the app so playback and
    // the media notification continue. The player has its own handler.
    BackHandler(enabled = !playerOpen) {
        if (destination == Destination.Home) {
            (context as? Activity)?.moveTaskToBack(true)
        } else {
            destination = Destination.Home
        }
    }

    MeloTheme(dark = nightMode, reduceMotion = reduceMotion) {
        val palette = LocalMeloPalette.current
        // Inset padding only on shell screens: the player draws edge-to-edge,
        // and padding there relayouts the whole tree on every frame of the
        // system-bar hide/show animation.
        val shell = Modifier.fillMaxSize()
            .background(if (playerOpen) artworkPalette.backdropDeep else palette.background)
        // Keeps scroll positions and open details when a tab leaves composition.
        val screenStates = rememberSaveableStateHolder()
        BoxWithConstraints(
            if (playerOpen) shell else shell.statusBarsPadding().navigationBarsPadding().imePadding(),
        ) {
            // Cap and centre content on wide screens; the player stays edge-to-edge.
            val contentMaxWidth = when {
                playerOpen -> maxWidth
                maxWidth >= 840.dp -> 640.dp
                maxWidth >= 600.dp -> 560.dp
                else -> maxWidth
            }
            Box(
                Modifier.align(Alignment.TopCenter).fillMaxHeight()
                    .widthIn(max = contentMaxWidth).fillMaxWidth(),
            ) {
                AnimatedContent(
                    targetState = destination,
                    transitionSpec = {
                        if (reduceMotion ||
                            targetState == Destination.NowPlaying ||
                            initialState == Destination.NowPlaying
                        ) {
                            // The player runs its own small slide-up on the controls
                            // only, which avoids animating two full-screen trees.
                            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        } else {
                            fadeIn(tween(MotionDurations.Enter, easing = MotionStandardEasing)) togetherWith
                                fadeOut(tween(MotionDurations.Exit, easing = MotionStandardEasing))
                        }
                    },
                    label = "main screen",
                ) { screen ->
                    screenStates.SaveableStateProvider(screen.name) {
                        when (screen) {
                            Destination.Home -> HomeScreen(
                                library = library,
                                player = player,
                                actions = actions,
                                likedCount = likedTracks.size,
                                onToggleNightMode = { changeTheme(if (nightMode) "light" else "dark") },
                                onOpenNowPlaying = { destination = Destination.NowPlaying },
                                onOpenSearch = { destination = Destination.Search },
                                onOpenLibrary = { tab ->
                                    libraryTab = tab
                                    destination = Destination.Library
                                },
                            )
                            Destination.Search -> SearchScreen(
                                player = player,
                                actions = actions,
                                query = query,
                                onQueryChange = { query = it },
                            )
                            Destination.Library -> LibraryScreen(
                                library = library,
                                player = player,
                                actions = actions,
                                selectedTab = libraryTab,
                                onSelectedTabChange = { libraryTab = it },
                                likedTracks = likedTracks,
                                onRequestPermission = onRequestPermission,
                            )
                            Destination.Settings -> SettingsScreen(
                                permissionGranted = library.permissionGranted,
                                onRequestPermission = onRequestPermission,
                                themeMode = themeMode,
                                onThemeModeChange = ::changeTheme,
                                track = currentTrack?.localTrack,
                            )
                            Destination.NowPlaying -> NowPlayingScreen(
                                player = player,
                                actions = actions,
                                palette = artworkPalette,
                                isLiked = currentTrack?.id?.let { it in likedTrackIds } == true,
                                onToggleLike = {
                                    currentTrack?.id?.let { id ->
                                        val updated = if (id in likedTrackIds) likedTrackIds - id else likedTrackIds + id
                                        likedTrackIds = updated
                                        uiPrefs.edit().putString("liked_tracks", updated.joinToString(",")).apply()
                                    }
                                },
                                onClose = { destination = lastSection },
                            )
                        }
                    }
                }

                // While typing, the bar would ride up on the keyboard and cover results.
                val ime = WindowInsets.ime
                val density = LocalDensity.current
                val keyboardOpen by remember(density) { derivedStateOf { ime.getBottom(density) > 0 } }
                if (!playerOpen && !keyboardOpen) {
                    BottomBar(
                        modifier = Modifier.align(Alignment.BottomCenter),
                        destination = destination,
                        onNavigate = {
                            if (it == Destination.Home) query = ""
                            destination = it
                        },
                        track = currentTrack?.takeIf { it.id != dismissedTrackId },
                        isPlaying = player.isPlaying,
                        positionState = player.positionState,
                        onPlayPause = actions.playPause,
                        onNext = actions.next,
                        onDismissPlayer = {
                            dismissedTrackId = currentTrack?.id
                            actions.stop()
                        },
                        onOpenNowPlaying = { destination = Destination.NowPlaying },
                    )
                }
            }
        }
    }
}

internal const val UI_PREFS = "melo_ui"

@Composable
private fun SystemBars(playerOpen: Boolean, nightMode: Boolean) {
    val context = LocalContext.current
    val view = LocalView.current
    // LaunchedEffect, not SideEffect: re-calling hide()/show() on every
    // recomposition restarts Samsung's inset animation and leaves the player
    // non-fullscreen.
    LaunchedEffect(playerOpen, nightMode) {
        val window = (context as? Activity)?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, view)
        val bars = WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars()
        if (playerOpen) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(bars)
        } else {
            controller.show(bars)
            controller.isAppearanceLightStatusBars = !nightMode
            controller.isAppearanceLightNavigationBars = !nightMode
        }
    }
}
