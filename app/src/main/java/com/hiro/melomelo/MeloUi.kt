package com.hiro.melomelo

import android.net.Uri

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.core.tween
import androidx.compose.material3.Slider
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

import android.content.Intent
import android.content.SharedPreferences
import android.webkit.CookieManager
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.provider.Settings
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val DefaultPlayerBackdrop = Color(0xFF102E2B)
private val DefaultPlayerAccent = Color(0xFF65D7B5)
private val DefaultPlayerForeground = Color(0xFFE0F5EC)

private data class ArtworkPalette(
    val backdrop: Color,
    val backdropDeep: Color,
    val accent: Color,
    val onBackdrop: Color,
    val onAccent: Color,
)

private val DefaultArtworkPalette = ArtworkPalette(
    backdrop = DefaultPlayerBackdrop,
    backdropDeep = Color(0xFF071815),
    accent = DefaultPlayerAccent,
    onBackdrop = DefaultPlayerForeground,
    onAccent = DefaultPlayerBackdrop,
)

internal fun Color.mixedWith(other: Color, fraction: Float): Color {
    val f = fraction.coerceIn(0f, 1f)
    return Color(
        red = red + (other.red - red) * f,
        green = green + (other.green - green) * f,
        blue = blue + (other.blue - blue) * f,
        alpha = alpha + (other.alpha - alpha) * f,
    )
}

private fun Color.luminance(): Float = 0.299f * red + 0.587f * green + 0.114f * blue

private fun paletteFromColors(dominant: Color): ArtworkPalette {
    val backdrop = dominant.mixedWith(Color.Black, 0.62f)
    val maxChannel = maxOf(dominant.red, dominant.green, dominant.blue)
    val saturation = if (maxChannel == 0f) 0f else (maxChannel - minOf(dominant.red, dominant.green, dominant.blue)) / maxChannel
    // Near-monochrome posters produce a dull grey accent; fall back to the brand lime.
    if (saturation < 0.18f) {
        return ArtworkPalette(
            backdrop = backdrop,
            backdropDeep = backdrop.mixedWith(Color.Black, 0.45f),
            accent = Lime,
            onBackdrop = if (backdrop.luminance() < 0.55f) Color(0xFFF7F7F2) else Ink,
            onAccent = Ink,
        )
    }
    val accentRaw = dominant.mixedWith(Color.White, 0.38f)
    // Keep the accent vivid enough against the darkened backdrop.
    val accent = if (accentRaw.luminance() < 0.42f) {
        accentRaw.mixedWith(Color.White, 0.35f)
    } else {
        accentRaw
    }
    return ArtworkPalette(
        backdrop = backdrop,
        backdropDeep = backdrop.mixedWith(Color.Black, 0.45f),
        accent = accent,
        onBackdrop = if (backdrop.luminance() < 0.55f) Color(0xFFF7F7F2) else Ink,
        onAccent = if (accent.luminance() > 0.55f) Ink else Color(0xFFF7F7F2),
    )
}

private fun extractArtworkPalette(bitmap: Bitmap): ArtworkPalette {
    var vividR = 0.0; var vividG = 0.0; var vividB = 0.0; var vividWeight = 0.0
    var sumR = 0.0; var sumG = 0.0; var sumB = 0.0; var count = 0.0
    val stepX = maxOf(1, bitmap.width / 24)
    val stepY = maxOf(1, bitmap.height / 24)
    var y = 0
    while (y < bitmap.height) {
        var x = 0
        while (x < bitmap.width) {
            val pixel = bitmap.getPixel(x, y)
            val r = android.graphics.Color.red(pixel) / 255f
            val g = android.graphics.Color.green(pixel) / 255f
            val b = android.graphics.Color.blue(pixel) / 255f
            val maxC = maxOf(r, g, b); val minC = minOf(r, g, b)
            val saturation = if (maxC == 0f) 0f else (maxC - minC) / maxC
            val lum = 0.299f * r + 0.587f * g + 0.114f * b
            sumR += r.toDouble(); sumG += g.toDouble(); sumB += b.toDouble(); count += 1.0
            // Weight colourful, mid-tone pixels: they read as the poster's colour.
            val weight = saturation * (1f - kotlin.math.abs(lum - 0.5f) * 1.2f).coerceAtLeast(0.15f)
            if (weight > 0.02f) {
                vividR += r * weight; vividG += g * weight; vividB += b * weight
                vividWeight += weight.toDouble()
            }
            x += stepX
        }
        y += stepY
    }
    val dominant = if (vividWeight > 1.0 && count > 0) {
        Color(
            red = (vividR / vividWeight).toFloat().coerceIn(0f, 1f),
            green = (vividG / vividWeight).toFloat().coerceIn(0f, 1f),
            blue = (vividB / vividWeight).toFloat().coerceIn(0f, 1f),
        )
    } else if (count > 0) {
        Color(
            red = (sumR / count).toFloat().coerceIn(0f, 1f),
            green = (sumG / count).toFloat().coerceIn(0f, 1f),
            blue = (sumB / count).toFloat().coerceIn(0f, 1f),
        )
    } else {
        return DefaultArtworkPalette
    }
    return paletteFromColors(dominant)
}

// Colour sampling is pure background work: run it on a single low-priority
// thread so the A76 cores stay free for audio/UI on mid-range chips.
private val paletteDispatcher = Executors.newSingleThreadExecutor { runnable ->
    Thread(runnable, "palette-picker").apply { priority = Thread.NORM_PRIORITY - 2 }
}.asCoroutineDispatcher()

@Composable
private fun rememberArtworkPalette(artwork: Any?): ArtworkPalette {
    val context = LocalContext.current
    var palette by remember(artwork) { mutableStateOf(DefaultArtworkPalette) }
    LaunchedEffect(artwork) {
        if (artwork == null) {
            palette = DefaultArtworkPalette
            return@LaunchedEffect
        }
        palette = withContext(paletteDispatcher) {
            try {
                val bitmap = context.imageLoader.execute(
                    ImageRequest.Builder(context)
                        .data(artwork)
                        .size(64, 64)
                        .allowHardware(false)
                        .build(),
                ).drawable?.let { (it as? BitmapDrawable)?.bitmap }
                bitmap?.let(::extractArtworkPalette) ?: DefaultArtworkPalette
            } catch (_: Exception) {
                DefaultArtworkPalette
            }
        }
    }
    return palette
}
private enum class Destination {
    Home,
    Search,
    Library,
    Settings,
    NowPlaying,
}

private enum class LibraryTab(val label: String) {
    Songs("Offline"),
    Online("Online"),
    Artists("Artists"),
    Albums("Albums"),
    Playlists("Playlists"),
}

private data class LibraryDetail(
    val title: String,
    val subtitle: String,
    val tracks: List<Track>,
    val artworkUri: Uri?,
)

@Composable
internal fun MeloApp(
    tracks: List<Track>,
    loading: Boolean,
    libraryError: String?,
    permissionGranted: Boolean,
    currentTrack: PlaybackTrack?,
    isPlaying: Boolean,
    positionState: State<Long>,
    playbackQueue: List<PlaybackTrack>,
    playerError: String?,
    shuffleEnabled: Boolean,
    repeatEnabled: Boolean,
    onStopPlayback: () -> Unit,
    onPlayTrackQueue: (Track, List<Track>) -> Unit,
    onPlayYouTubeQueue: (List<YtTrack>, Int) -> Unit,
    onPlayOnlineQueue: (List<AddonTrack>, Int, String?) -> Unit,
    onPlayTrack: (Track) -> Unit,
    onPlayQueueTrack: (PlaybackTrack) -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onSwitchSource: (String) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit,
    onRequestPermission: () -> Unit,
) {
    val context = LocalContext.current
    val reduceMotion = remember {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }
    var destination by remember { mutableStateOf(Destination.Home) }
    // Remembers the tab the user was on before opening the player.
    var lastSection by remember { mutableStateOf(Destination.Home) }
    LaunchedEffect(destination) {
        if (destination != Destination.NowPlaying) lastSection = destination
    }
    var query by remember { mutableStateOf("") }
    var libraryTab by remember { mutableStateOf(LibraryTab.Songs) }
    val uiPrefs = remember {
        context.getSharedPreferences("melo_ui", android.content.Context.MODE_PRIVATE)
    }
    var likedTrackIds by remember {
        mutableStateOf(
            uiPrefs.getString("liked_tracks", null)
                ?.split(",")?.filter { it.isNotBlank() }?.toSet()
                ?: emptySet(),
        )
    }
    var themeMode by remember {
        mutableStateOf(
            uiPrefs.getString("theme_mode", null)
                ?: if (uiPrefs.getBoolean("night_mode", false)) "dark" else "system",
        )
    }
    val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
    val nightMode = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> systemDark
    }
    val palette = if (nightMode) DarkPalette else LightPalette
    var dismissedTrackId by remember { mutableStateOf<String?>(null) }
    val likedTracks = remember(tracks, likedTrackIds) {
        tracks.filter { "local:${it.id}" in likedTrackIds }
    }
    val artworkPalette = rememberArtworkPalette(currentTrack?.artwork)
    val view = LocalView.current
    // LaunchedEffect (not SideEffect): run exactly once per destination change.
    // Re-calling hide()/show() on every recomposition restarted Samsung's
    // inset animation, leaving the player non-fullscreen (and Home fullscreen).
    LaunchedEffect(destination, nightMode) {
        val window = (context as? android.app.Activity)?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, view)
        if (destination == Destination.NowPlaying) {
            // Fullscreen player: hide system bars (swipe from edge reveals them temporarily).
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
        } else {
            controller.show(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
            controller.isAppearanceLightStatusBars = !nightMode
            controller.isAppearanceLightNavigationBars = !nightMode
        }
    }

    // Spotify-style back behaviour: back returns to Home; back on Home
    // backgrounds the app (task kept, playback + media pill continue)
    // instead of finishing the activity. The player has its own handler.
    BackHandler(enabled = destination != Destination.NowPlaying) {
        if (destination == Destination.Home) {
            (context as? android.app.Activity)?.moveTaskToBack(true)
        } else {
            destination = Destination.Home
        }
    }

    CompositionLocalProvider(
        LocalTextStyle provides MeloBodyTextStyle,
        LocalReduceMotion provides reduceMotion,
        LocalMeloPalette provides palette,
    ) {
        // Inset padding only on shell screens: the fullscreen player draws
        // edge-to-edge, and applying padding there made the whole tree
        // relayout on every frame of the system-bar hide/show animation.
        val shellSurfaceBrush = remember(palette.background) {
            Brush.verticalGradient(
                listOf(
                    palette.background,
                    palette.background.mixedWith(Lime, 0.04f),
                ),
            )
        }
        val shellBackground = Modifier.fillMaxSize()
            .background(
                if (destination == Destination.NowPlaying) {
                    Brush.verticalGradient(listOf(artworkPalette.backdropDeep, artworkPalette.backdropDeep))
                } else {
                    shellSurfaceBrush
                },
            )
        Box(
            modifier = if (destination == Destination.NowPlaying) {
                shellBackground
            } else {
                shellBackground
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
            },
        ) {
          BoxWithConstraints(Modifier.fillMaxSize()) {
            // Responsive shell: cap and centre content on wide screens; the
            // fullscreen player stays edge-to-edge.
            val contentMaxWidth = if (destination == Destination.NowPlaying) {
                maxWidth
            } else if (maxWidth >= 840.dp) {
                640.dp
            } else if (maxWidth >= 600.dp) {
                560.dp
            } else {
                maxWidth
            }
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxHeight()
                    .widthIn(max = contentMaxWidth)
                    .fillMaxWidth(),
            ) {
            AnimatedContent(
                targetState = destination,
                transitionSpec = {
                    if (reduceMotion ||
                        targetState == Destination.NowPlaying ||
                        initialState == Destination.NowPlaying
                    ) {
                        // Player open/close switches instantly here. The player
                        // runs its own small slide-up on the controls only,
                        // which avoids full-screen transition glitches.
                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    } else {
                        // Light fade only for tabs.
                        fadeIn(tween(MotionDurations.Enter, easing = MotionStandardEasing)) togetherWith
                            fadeOut(tween(MotionDurations.Exit, easing = MotionStandardEasing))
                    }
                },
                label = "main screen",
            ) { screen ->
                when (screen) {
                    Destination.Home -> HomeScreen(
                        nightMode = nightMode,
                        onToggleNightMode = {
                            themeMode = if (nightMode) "light" else "dark"
                            uiPrefs.edit()
                                .putString("theme_mode", themeMode)
                                .putBoolean("night_mode", themeMode == "dark")
                                .apply()
                        },
                        tracks = tracks,
                        currentTrack = currentTrack,
                        isPlaying = isPlaying,
                        playerError = playerError,
                        onOpenNowPlaying = { destination = Destination.NowPlaying },
                        onQuickPlay = {
                            when {
                                currentTrack != null -> onPlayPause()
                                tracks.isNotEmpty() -> onPlayTrack(tracks.first())
                                else -> destination = Destination.Library
                            }
                        },
                        onPlayTrack = onPlayTrack,
                        onPlayTrackQueue = onPlayTrackQueue,
                        onPlayYouTubeQueue = onPlayYouTubeQueue,
                        onPlayOnlineQueue = onPlayOnlineQueue,
                        onOpenSearch = { destination = Destination.Search },
                        onQuickAccess = { tab ->
                            libraryTab = tab
                            destination = Destination.Library
                        },
                    )
                    Destination.Search -> SearchScreen(
                        tracks = tracks,
                        currentTrack = currentTrack,
                        isPlaying = isPlaying,
                        query = query,
                        onQueryChange = { query = it },
                        onClose = {
                            query = ""
                            destination = Destination.Home
                        },
                        onPlayTrack = onPlayTrack,
                        onPlayTrackQueue = onPlayTrackQueue,
                        onPlayYouTubeQueue = onPlayYouTubeQueue,
                        onPlayOnlineQueue = onPlayOnlineQueue,
                        playerError = playerError,
                    )
                    Destination.Library -> LibraryScreen(
                        tracks = tracks,
                        libraryError = libraryError,
                        permissionGranted = permissionGranted,
                        loading = loading,
                        selectedTab = libraryTab,
                        onSelectedTabChange = { libraryTab = it },
                        likedTracks = likedTracks,
                        onRequestPermission = onRequestPermission,
                        onPlayTrack = onPlayTrack,
                        onPlayTrackQueue = onPlayTrackQueue,
                        onPlayOnlineQueue = onPlayOnlineQueue,
                    )
                    Destination.Settings -> SettingsScreen(
                        permissionGranted = permissionGranted,
                        onRequestPermission = onRequestPermission,
                        themeMode = themeMode,
                        onThemeModeChange = { mode ->
                            themeMode = mode
                            uiPrefs.edit()
                                .putString("theme_mode", mode)
                                .putBoolean("night_mode", mode == "dark")
                                .apply()
                        },
                    )
                    Destination.NowPlaying -> NowPlayingScreen(
                        track = currentTrack,
                        palette = artworkPalette,
                        queue = playbackQueue,
                        playerError = playerError,
                        isPlaying = isPlaying,
                        positionState = positionState,
                        shuffleEnabled = shuffleEnabled,
                        repeatEnabled = repeatEnabled,
                        isLiked = currentTrack?.id?.let { it in likedTrackIds } == true,
                        onToggleLike = {
                            currentTrack?.id?.let { id ->
                                val updated = if (id in likedTrackIds) likedTrackIds - id else likedTrackIds + id
                                likedTrackIds = updated
                                uiPrefs.edit().putString("liked_tracks", updated.joinToString(",")).apply()
                            }
                        },
                        onClose = { destination = lastSection },
                        onPlayPause = onPlayPause,
                        onPrevious = onPrevious,
                        onNext = onNext,
                        onSeek = onSeek,
                        onToggleShuffle = onToggleShuffle,
                        onToggleRepeat = onToggleRepeat,
                        onPlayQueueTrack = onPlayQueueTrack,
                        onSwitchSource = onSwitchSource,
                        onMoveQueueItem = onMoveQueueItem,
                        onRemoveQueueItem = onRemoveQueueItem,
                    )
                }
            }

            if (destination != Destination.NowPlaying) {
                FloatingNavigation(
                    modifier = Modifier.align(Alignment.BottomCenter),
                    homeActive = destination == Destination.Home,
                    searchActive = destination == Destination.Search,
                    libraryActive = destination == Destination.Library,
                    settingsActive = destination == Destination.Settings,
                    currentTrack = currentTrack,
                    miniPlayerVisible = currentTrack != null && dismissedTrackId != currentTrack.id,
                    isPlaying = isPlaying,
                    positionState = positionState,
                    onPlayPause = onPlayPause,
                    onNext = onNext,
                    onDismissMiniPlayer = {
                        dismissedTrackId = currentTrack?.id
                        onStopPlayback()
                    },
                    onHome = {
                        destination = Destination.Home
                        query = ""
                    },
                    onSearch = {
                        destination = Destination.Search
                    },
                    onLibrary = {
                        destination = Destination.Library
                    },
                    onSettings = {
                        destination = Destination.Settings
                    },
                    onOpenNowPlaying = { destination = Destination.NowPlaying },
                )
            }
            }
          }
        }
    }
}

@Composable
private fun NightModeButton(dark: Boolean, onClick: () -> Unit) {
    val palette = LocalMeloPalette.current
    Box(
        modifier = Modifier
            .padding(top = 6.dp)
            .size(48.dp)
            .clip(CircleShape)
            .background(if (dark) Lime else palette.surface)
            .border(1.dp, if (dark) Lime else palette.rule, CircleShape)
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = if (dark) "Switch to light mode" else "Switch to night mode"
                role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) {
        MeloIcon(if (dark) IconType.Sun else IconType.Moon, Modifier.size(22.dp), Ink)
    }
}

/** Survives Home disposal (player open/close) so returning doesn't refetch. */
private object FreshPicksCache {
    @Volatile var tracks: List<YtTrack> = emptyList()
    @Volatile var fetchedAtMs = 0L
}

@Composable
private fun HomeScreen(
    nightMode: Boolean,
    onToggleNightMode: () -> Unit,
    tracks: List<Track>,
    currentTrack: PlaybackTrack?,
    isPlaying: Boolean,
    playerError: String?,
    onOpenNowPlaying: () -> Unit,
    onQuickPlay: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    onPlayTrackQueue: (Track, List<Track>) -> Unit,
    onPlayYouTubeQueue: (List<YtTrack>, Int) -> Unit,
    onPlayOnlineQueue: (List<AddonTrack>, Int, String?) -> Unit,
    onOpenSearch: () -> Unit,
    onQuickAccess: (LibraryTab) -> Unit,
) {
    val palette = LocalMeloPalette.current
    val Ink = palette.foreground
    val Muted = palette.muted
    val Rule = palette.rule
    val picks = tracks.take(3)
    val moreTracks = tracks.drop(3).take(5)
    // Fresh picks come from YouTube Music (rotating seed queries by day);
    // they fall back to local picks when the fetch yields nothing.
    val homeContext = LocalContext.current
    var freshYt by remember { mutableStateOf(emptyList<YtTrack>()) }
    var recentPlayed by remember { mutableStateOf<List<OnlineHistoryEntry>>(emptyList()) }
    var freshLoading by remember { mutableStateOf(true) }
    var freshResolvingId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        val cachedAge = android.os.SystemClock.elapsedRealtime() - FreshPicksCache.fetchedAtMs
        if (FreshPicksCache.tracks.isNotEmpty() && cachedAge in 0..30 * 60_000L) {
            freshYt = FreshPicksCache.tracks
            freshLoading = false
            recentPlayed = withContext(Dispatchers.IO) {
                OnlineHistory.load(homeContext).distinctBy {
                    it.title.lowercase().trim() + "|" + it.artist.lowercase().trim()
                }
            }
            return@LaunchedEffect
        }
        // Personalized seeds: artists from the user's own online history
        // first, then a stable pop fallback list. Generic "viral/trending"
        // queries are NOT used — YouTube Music fills those with regional
        // (e.g. Indian) viral content the user never asked for.
        val history = withContext(Dispatchers.IO) { OnlineHistory.load(homeContext) }
        recentPlayed = history.distinctBy {
            it.title.lowercase().trim() + "|" + it.artist.lowercase().trim()
        }
        val historyArtists = history
            .groupingBy { it.artist }
            .eachCount()
            .filter { (artist, count) ->
                count >= 2 && artist.isNotBlank() && !YouTubeMusic.containsIndicScript(artist)
            }
            .keys
            .toList()
        val opmArtists = listOf(
            "Cup of Joe", "SB19", "Bini", "Ben&Ben", "Zack Tabudlo",
            "Adie", "Arthur Nery", "Lola Amour", "IV of Spades", "Moira Dela Torre",
        )
        val popArtists = listOf(
            "Bruno Mars", "The Weeknd", "Adele", "Billie Eilish",
            "Ed Sheeran", "Taylor Swift", "Coldplay", "Alan Walker",
        )
        // Filipino (OPM) artists are prioritized right after the user's own
        // repeatedly-played artists, ahead of international pop.
        val seedArtists = (historyArtists + opmArtists + popArtists).distinct().take(8)
        // 4 parallel searches are enough for 8 picks and keep launch fast.
        val queries = seedArtists.take(4).map { "$it greatest hits" }
        val fetched = coroutineScope {
            queries.map { query ->
                async { YouTubeMusic.search(query, homeContext).getOrDefault(emptyList()) }
            }.awaitAll().flatten()
        }
        val songs = fetched
            .filter { it.isSong }
            .filter {
                !YouTubeMusic.containsIndicScript(it.title) &&
                    !YouTubeMusic.containsIndicScript(it.artist)
            }
            .ifEmpty { fetched.filter { it.isSong } }
        // Cap 2 tracks per artist and drop same-title variants so the
        // picks feel like a varied set, not one artist's discography.
        val distinctSongs = songs.distinctBy { it.videoId }
        val artistCounts = mutableMapOf<String, Int>()
        val seenCores = mutableSetOf<String>()
        val capped = mutableListOf<YtTrack>()
        val overflow = mutableListOf<YtTrack>()
        for (track in distinctSongs) {
            val artistKey = track.artist.lowercase().trim()
            val core = YouTubeMusic.normalize(track.title)
                .replace(Regex("""\s*[\(\[][^()\[\]]*[\)\]]"""), " ")
                .replace(Regex("""\s+"""), " ")
                .trim()
            val count = artistCounts[artistKey] ?: 0
            if (count < 2 && core !in seenCores) {
                capped += track
                artistCounts[artistKey] = count + 1
                seenCores += core
            } else {
                overflow += track
            }
        }
        freshYt = (capped + overflow).take(8)
        FreshPicksCache.tracks = freshYt
        FreshPicksCache.fetchedAtMs = android.os.SystemClock.elapsedRealtime()
        freshLoading = false
    }

    // Warm stream URLs for the top picks and recent songs before the user
    // taps, so the first play starts without a network wait.
    LaunchedEffect(freshYt, recentPlayed) {
        val ids = (recentPlayed.take(2).mapNotNull { it.videoId } +
            freshYt.take(3).map { it.videoId }).distinct()
        ids.forEach { id ->
            launch { YouTubeMusic.prefetchStream(id, homeContext) }
        }
    }

    val greeting = remember {
        when (java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Morning"
            in 12..17 -> "Afternoon"
            else -> "Evening"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 208.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "LISTEN NOW",
                    color = Muted,
                    fontSize = 11.sp,
                    letterSpacing = 1.4.sp,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    "$greeting\nsession",
                    modifier = Modifier.padding(top = 8.dp),
                    color = Ink,
                    fontFamily = BricolageGrotesque,
                    fontSize = 40.sp,
                    lineHeight = 41.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
            NightModeButton(dark = nightMode, onClick = onToggleNightMode)
        }

        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                .clip(RoundedCornerShape(MeloRadius.lg))
                .background(
                    Brush.verticalGradient(
                        listOf(palette.surface, palette.surface.mixedWith(palette.background, 0.30f)),
                    ),
                )
                .border(1.dp, Rule.copy(alpha = 0.9f), RoundedCornerShape(MeloRadius.lg))
                .clickable(onClick = onOpenSearch)
                .padding(horizontal = MeloSpacing.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MeloIcon(IconType.Search, Modifier.size(20.dp), Ink)
            Text(
                "Search songs, artists…",
                modifier = Modifier.padding(start = MeloSpacing.md),
                color = Muted,
                fontSize = 15.sp,
                fontFamily = DmSans,
            )
        }

        Spacer(Modifier.height(20.dp))
        HeroCard(
            title = currentTrack?.title ?: tracks.firstOrNull()?.title ?: "No songs yet",
            artist = currentTrack?.artist ?: tracks.firstOrNull()?.artist ?: "Add music from Library or Search",
            artwork = currentTrack?.artwork ?: tracks.firstOrNull()?.artworkUri,
            index = (currentTrack?.id ?: tracks.firstOrNull()?.id?.toString())
                ?.hashCode()?.and(Int.MAX_VALUE) ?: 0,
            isPlaying = isPlaying,
            onOpen = onOpenNowPlaying,
            onPlay = onQuickPlay,
        )
        playerError?.let {
            Text(it, modifier = Modifier.padding(top = 8.dp), color = Color(0xFF9B2E1E), fontSize = 12.sp)
        }

        if (recentPlayed.isNotEmpty()) {
            SectionTitle("Recently played", Modifier.padding(top = 24.dp, bottom = 10.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(MeloSpacing.md),
                modifier = Modifier.fillMaxWidth(),
            ) {
                itemsIndexed(
                    recentPlayed,
                    key = { index, entry -> "recent-$index-${entry.title}-${entry.artist}" },
                ) { entryIndex, entry ->
                    Column(
                        modifier = Modifier.width(132.dp)
                            .clickable {
                                onPlayOnlineQueue(
                                    recentPlayed.map { it.toAddonTrack() },
                                    entryIndex,
                                    recentPlayed[entryIndex].videoId,
                                )
                            },
                    ) {
                        GeometricCover(
                            index = (entry.title + entry.artist).hashCode().and(Int.MAX_VALUE),
                            modifier = Modifier.size(132.dp),
                            shape = RoundedCornerShape(MeloRadius.lg),
                            artwork = entry.artworkUrl,
                        )
                        Text(
                            entry.title,
                            modifier = Modifier.padding(top = MeloSpacing.sm),
                            color = Ink,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = DmSans,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            entry.artist,
                            color = Muted,
                            fontSize = 11.sp,
                            fontFamily = DmSans,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        SectionTitle("Quick access", Modifier.padding(top = 24.dp, bottom = 10.dp))
        val artistCount = remember(tracks) { tracks.distinctBy { it.artist }.size }
        val albumCount = remember(tracks) { tracks.distinctBy { it.album }.size }
        val quickTiles = listOf(
            Triple(LibraryTab.Songs, "Offline songs", "${tracks.size} songs"),
            Triple(LibraryTab.Online, "Online", "${recentPlayed.size} played"),
            Triple(LibraryTab.Artists, "Artists", "$artistCount artists"),
            Triple(LibraryTab.Albums, "Albums", "$albumCount albums"),
        )
        Column(verticalArrangement = Arrangement.spacedBy(MeloSpacing.sm)) {
            quickTiles.chunked(2).forEach { rowTiles ->
                Row(horizontalArrangement = Arrangement.spacedBy(MeloSpacing.sm)) {
                    rowTiles.forEach { (tab, label, subtitle) ->
                        Row(
                            modifier = Modifier.weight(1f).heightIn(min = 56.dp)
                                .clip(RoundedCornerShape(MeloRadius.lg))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            palette.surface,
                                            palette.surface.mixedWith(palette.background, 0.30f),
                                        ),
                                    ),
                                )
                                .border(1.dp, Rule.copy(alpha = 0.9f), RoundedCornerShape(MeloRadius.lg))
                                .clickable { onQuickAccess(tab) }
                                .padding(horizontal = MeloSpacing.md, vertical = MeloSpacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    label,
                                    color = Ink,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = DmSans,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    subtitle,
                                    color = Muted,
                                    fontSize = 11.sp,
                                    fontFamily = DmSans,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    if (rowTiles.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        SectionTitle("Fresh picks", Modifier.padding(top = 22.dp, bottom = 4.dp))
        if (freshLoading && freshYt.isEmpty()) {
            SkeletonRows(count = 3, modifier = Modifier.padding(vertical = 14.dp))
        } else if (freshYt.isNotEmpty()) {
            freshYt.forEachIndexed { index, yt ->
                val resolving = freshResolvingId == yt.videoId &&
                    currentTrack?.localTrack?.sourceVideoId != yt.videoId
                FreshPickRow(
                    index = index,
                    title = yt.title,
                    artist = if (resolving) "Resolving…" else yt.artist,
                    durationMs = yt.durationMs,
                    artwork = yt.artworkUrl,
                    isCurrent = currentTrack?.localTrack?.sourceVideoId == yt.videoId,
                    isPlaying = isPlaying,
                    onClick = {
                        freshResolvingId = yt.videoId
                        onPlayYouTubeQueue(freshYt, index)
                    },
                )
                if (index < freshYt.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(Rule))
            }
        } else if (picks.isEmpty()) {
            Text(
                "No local songs found on this device.",
                color = Muted,
                fontSize = 13.sp,
                modifier = Modifier.padding(vertical = 14.dp),
            )
        } else {
            repeat(picks.size) { index ->
                val track = picks.getOrNull(index)
                FreshPickRow(
                    index = index,
                    title = track?.title.orEmpty(),
                    artist = track?.artist.orEmpty(),
                    durationMs = track?.durationMs ?: 0L,
                    artwork = track?.artworkUri,
                    isCurrent = track != null && currentTrack?.id == "local:${track.id}",
                    isPlaying = isPlaying,
                    onClick = track?.let { { onPlayTrackQueue(it, picks) } },
                )
                if (index < 2) Box(Modifier.fillMaxWidth().height(1.dp).background(Rule))
            }
        }

        if (moreTracks.isNotEmpty()) {
            SectionTitle("Keep exploring", Modifier.padding(top = 26.dp, bottom = 4.dp))
            moreTracks.forEachIndexed { offset, track ->
                val index = picks.size + offset
                FreshPickRow(
                    index = index,
                    title = track.title,
                    artist = track.artist,
                    durationMs = track.durationMs,
                    artwork = track.artworkUri,
                    isCurrent = currentTrack?.id == "local:${track.id}",
                    isPlaying = isPlaying,
                    onClick = { onPlayTrackQueue(track, moreTracks) },
                )
                if (offset < moreTracks.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(Rule))
            }
        }
    }
}

@Composable
private fun SearchScreen(
    tracks: List<Track>,
    currentTrack: PlaybackTrack?,
    isPlaying: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    onPlayTrackQueue: (Track, List<Track>) -> Unit,
    onPlayYouTubeQueue: (List<YtTrack>, Int) -> Unit,
    onPlayOnlineQueue: (List<AddonTrack>, Int, String?) -> Unit,
    playerError: String? = null,
) {
    val palette = LocalMeloPalette.current
    val Ink = palette.foreground
    val Muted = palette.muted
    val Rule = palette.rule
    val searchContext = LocalContext.current
    var addonConfigs by remember { mutableStateOf<List<AddonConfig>>(emptyList()) }
    LaunchedEffect(Unit) {
        addonConfigs = withContext(Dispatchers.IO) { AddonClient.loadConfigs(searchContext) }
    }
    var onlineTracks by remember { mutableStateOf(emptyList<AddonTrack>()) }
    var onlineLoading by remember { mutableStateOf(false) }
    var remoteError by remember { mutableStateOf<String?>(null) }
    var resolvingKey by remember { mutableStateOf<String?>(null) }
    var ytTracks by remember { mutableStateOf(emptyList<YtTrack>()) }
    var ytLoading by remember { mutableStateOf(false) }
    val searchScope = rememberCoroutineScope()
    val searchPrefs = remember {
        searchContext.getSharedPreferences("melo_ui", android.content.Context.MODE_PRIVATE)
    }
    var recentSearches by remember {
        mutableStateOf(
            searchPrefs.getString("search_history", null)
                ?.split("\n")?.filter { it.isNotBlank() } ?: emptyList(),
        )
    }
    fun recordSearch(term: String) {
        val trimmed = term.trim()
        if (trimmed.length < 2) return
        val updated = (listOf(trimmed) + recentSearches.filterNot { it.equals(trimmed, ignoreCase = true) }).take(8)
        recentSearches = updated
        searchPrefs.edit().putString("search_history", updated.joinToString("\n")).apply()
    }
    val keyboardController = LocalSoftwareKeyboardController.current

    // Online-only search: local music has its own search in Library.
    // Each source gets its own timeout so one slow source cannot block
    // the other results.
    LaunchedEffect(query, addonConfigs) {
        val term = query.trim()
        if (term.isEmpty()) {
            onlineTracks = emptyList()
            onlineLoading = false
            remoteError = null
            return@LaunchedEffect
        }
        val enabled = addonConfigs.filter { it.enabled }
        if (enabled.isEmpty()) {
            onlineTracks = emptyList()
            onlineLoading = false
            remoteError = "No online sources are enabled."
            return@LaunchedEffect
        }
        onlineLoading = true
        remoteError = null
        delay(350)
        val results = coroutineScope {
            enabled.map { config ->
                async {
                    withTimeoutOrNull(8_000) {
                        AddonClient.search(config, term).getOrDefault(emptyList())
                    } ?: emptyList()
                }
            }.awaitAll().flatten()
        }
        onlineTracks = results.take(24)
        onlineLoading = false
    }

    LaunchedEffect(query) {
        val term = query.trim()
        if (term.isEmpty()) {
            ytTracks = emptyList()
            ytLoading = false
            return@LaunchedEffect
        }
        ytLoading = true
        delay(350)
        ytTracks = withTimeoutOrNull(8_000) {
            YouTubeMusic.search(term, searchContext).getOrDefault(emptyList())
        } ?: emptyList()
        ytLoading = false
    }

    // Prefetch the top results so the first tap plays at once.
    LaunchedEffect(ytTracks) {
        ytTracks.take(2).forEach { track ->
            launch { YouTubeMusic.prefetchStream(track.videoId, searchContext) }
        }
    }

    // Remember what the user searched for once results settle, so the search
    // window shows a real history even without pressing Enter.
    LaunchedEffect(query, ytLoading, onlineLoading) {
        val term = query.trim()
        if (term.length >= 2 && !ytLoading && !onlineLoading) {
            recordSearch(term)
        }
    }

    // Tapping any result plays that section's list as the queue (Spotify-style);
    // resolution of the tapped song happens in the player.
    fun playYouTubeTrack(index: Int) {
        val yt = ytTracks.take(12).getOrNull(index) ?: return
        recordSearch(query)
        resolvingKey = "yt:${yt.videoId}"
        remoteError = null
        onPlayYouTubeQueue(ytTracks.take(12), index)
    }

    Column(
        modifier = Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 208.dp),
    ) {
        Text(
            "DISCOVER",
            color = Muted,
            fontSize = 11.sp,
            letterSpacing = 1.4.sp,
            fontWeight = FontWeight.Medium,
        )
        Text(
            "Search",
            modifier = Modifier.padding(top = 4.dp),
            color = Ink,
            fontFamily = BricolageGrotesque,
            fontSize = 40.sp,
            lineHeight = 42.sp,
            fontWeight = FontWeight.ExtraBold,
        )
        SearchField(
            value = query,
            onValueChange = onQueryChange,
            onClose = onClose,
            onSubmit = {
                recordSearch(query)
                keyboardController?.hide()
            },
        )
        when {
            query.isBlank() -> {
                if (recentSearches.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SectionTitle("Recent searches", Modifier.weight(1f))
                        Text(
                            "Clear",
                            modifier = Modifier.heightIn(min = 48.dp)
                                .clickable {
                                    recentSearches = emptyList()
                                    searchPrefs.edit().remove("search_history").apply()
                                }
                                .padding(horizontal = 8.dp, vertical = 12.dp),
                            color = Muted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = DmSans,
                        )
                    }
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        recentSearches.forEach { term ->
                            Row(
                                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                palette.surface,
                                                palette.surface.mixedWith(palette.background, 0.35f),
                                            ),
                                        ),
                                    )
                                    .border(1.dp, Rule.copy(alpha = 0.9f), RoundedCornerShape(16.dp))
                                    .clickable { onQueryChange(term) }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier.size(34.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(Lime.copy(alpha = 0.18f))
                                        .border(1.dp, LimeDeep.copy(alpha = 0.5f), RoundedCornerShape(11.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    MeloIcon(IconType.Search, Modifier.size(16.dp), Ink)
                                }
                                Text(
                                    term,
                                    modifier = Modifier.weight(1f).padding(start = 12.dp),
                                    color = Ink,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = DmSans,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text("›", color = Muted, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 26.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    palette.surface,
                                    palette.surface.mixedWith(palette.background, 0.45f),
                                ),
                            ),
                        )
                        .border(1.dp, Rule.copy(alpha = 0.9f), RoundedCornerShape(22.dp))
                        .padding(18.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.size(40.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(Brush.verticalGradient(listOf(Lime, LimeDeep))),
                            contentAlignment = Alignment.Center,
                        ) {
                            MeloIcon(IconType.Search, Modifier.size(20.dp), Color(0xFF111111))
                        }
                        Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(
                                "Search online music",
                                color = Ink,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = DmSans,
                            )
                            Text(
                                "Songs, artists and albums from YouTube Music and your online sources.",
                                modifier = Modifier.padding(top = 2.dp),
                                color = Muted,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                fontFamily = DmSans,
                            )
                        }
                    }
                    Text(
                        "Local songs are in Library → Offline.",
                        modifier = Modifier.padding(top = 12.dp),
                        color = Muted,
                        fontSize = 11.sp,
                        fontFamily = DmSans,
                    )
                }
            }
            ytLoading && onlineLoading && ytTracks.isEmpty() && onlineTracks.isEmpty() -> {
                SectionTitle("Searching…", Modifier.padding(top = 24.dp, bottom = 4.dp))
                SkeletonRows(count = 4, modifier = Modifier.padding(vertical = 10.dp))
            }
            else -> Unit
        }

        if (query.isNotBlank() && (ytLoading || ytTracks.isNotEmpty())) {
            SectionTitle("YouTube Music", Modifier.padding(top = 26.dp, bottom = 4.dp))
            if (ytLoading) {
                SkeletonRows(count = 3, modifier = Modifier.padding(vertical = 14.dp))
            } else {
                ytTracks.take(12).forEachIndexed { index, track ->
                    val resolving = resolvingKey == "yt:${track.videoId}" &&
                        currentTrack?.localTrack?.sourceVideoId != track.videoId
                    FreshPickRow(
                        index = index,
                        title = track.title,
                        artist = if (resolving) "Resolving…" else track.artist,
                        durationMs = track.durationMs,
                        artwork = track.artworkUrl,
                        isCurrent = currentTrack?.localTrack?.sourceVideoId == track.videoId,
                        isPlaying = isPlaying,
                        onClick = { playYouTubeTrack(index) },
                    )
                    if (index < minOf(ytTracks.size, 12) - 1) {
                        Box(Modifier.fillMaxWidth().height(1.dp).background(Rule))
                    }
                }
                Text(
                    "Tapping a result plays it through your online sources at lossless quality when a match is found.",
                    color = Muted,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
        }

        if (query.isNotBlank() && (onlineLoading || onlineTracks.isNotEmpty() || remoteError != null || playerError != null)) {
            SectionTitle("Online", Modifier.padding(top = 26.dp, bottom = 4.dp))
            playerError?.let { error ->
                Text(
                    error,
                    color = Color(0xFF9B2E1E),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            when {
                onlineLoading -> Text(
                    "Searching online sources…",
                    color = Muted,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 14.dp),
                )
                remoteError != null -> Text(
                    remoteError.orEmpty(),
                    color = Color(0xFF9B2E1E),
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 14.dp),
                )
                else -> onlineTracks.forEachIndexed { index, track ->
                    val placeholderId = track.toTrack("melo-addon://pending").id
                    val resolving = resolvingKey == "${track.sourceId}:${track.id}" &&
                        currentTrack?.localTrack?.id != placeholderId
                    FreshPickRow(
                        index = index,
                        title = track.title,
                        artist = buildString {
                            append(track.artist)
                            append(" · ")
                            append(track.sourceName)
                            if (track.format.isNotBlank()) {
                                append(" · ")
                                append(track.format.uppercase())
                            }
                        },
                        durationMs = track.durationMs,
                        artwork = track.artworkUrl,
                        isCurrent = currentTrack?.localTrack?.id == placeholderId,
                        isPlaying = isPlaying,
                        onClick = {
                            recordSearch(query)
                            resolvingKey = "${track.sourceId}:${track.id}"
                            remoteError = null
                            val hintCandidates = ytTracks.map { yt ->
                                AddonTrack(
                                    sourceId = "yt",
                                    sourceName = "YouTube Music",
                                    id = yt.videoId,
                                    title = yt.title,
                                    artist = yt.artist,
                                    album = "",
                                    durationMs = yt.durationMs,
                                    artworkUrl = yt.artworkUrl,
                                    format = "",
                                )
                            }
                            val hintVideoId = YouTubeMusic.bestMatch(
                                YtTrack(
                                    videoId = "",
                                    title = track.title,
                                    artist = track.artist,
                                    durationMs = track.durationMs,
                                    artworkUrl = "",
                                    isSong = true,
                                ),
                                hintCandidates,
                            )?.id
                            onPlayOnlineQueue(onlineTracks, index, hintVideoId)
                        },
                    )
                    if (index < onlineTracks.lastIndex) {
                        Box(Modifier.fillMaxWidth().height(1.dp).background(Rule))
                    }
                }
            }
            if (resolvingKey != null) {
                Text(
                    "Resolving stream…",
                    color = Muted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

private val outputDeviceTypes = setOf(
    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
    AudioDeviceInfo.TYPE_BUILTIN_EARPIECE,
    AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
    AudioDeviceInfo.TYPE_WIRED_HEADSET,
    AudioDeviceInfo.TYPE_USB_DEVICE,
    AudioDeviceInfo.TYPE_USB_HEADSET,
    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
    AudioDeviceInfo.TYPE_BLE_HEADSET,
    AudioDeviceInfo.TYPE_BLE_SPEAKER,
    AudioDeviceInfo.TYPE_HDMI,
    AudioDeviceInfo.TYPE_LINE_ANALOG,
    AudioDeviceInfo.TYPE_DOCK,
)

private fun AudioManager.outputDevices(): List<AudioDeviceInfo> =
    getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        .filter { it.type in outputDeviceTypes }
        .distinctBy { "${it.type}:${it.productName}" }

private fun audioDeviceLabel(device: AudioDeviceInfo): String {
    val product = device.productName?.toString()?.takeIf { it.isNotBlank() }
    return when (device.type) {
        AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET -> product ?: "USB DAC"
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Built-in speaker"
        AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "Earpiece"
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> product ?: "Wired headphones"
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> product ?: "Bluetooth audio"
        AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER -> product ?: "Bluetooth LE audio"
        AudioDeviceInfo.TYPE_HDMI -> "HDMI"
        AudioDeviceInfo.TYPE_LINE_ANALOG -> "Line out"
        else -> product ?: "Audio device"
    }
}

private data class AudioInfoSnapshot(
    val decoderName: String?,
    val inputEncoding: Int,
    val inputRate: Int,
    val outputEncoding: Int,
    val outputRate: Int,
    val outputChannels: Int,
)

private fun readAudioInfo(prefs: SharedPreferences): AudioInfoSnapshot = AudioInfoSnapshot(
    decoderName = prefs.getString(AudioFidelity.KEY_DECODER_NAME, null),
    inputEncoding = prefs.getInt(AudioFidelity.KEY_INPUT_ENCODING, 0),
    inputRate = prefs.getInt(AudioFidelity.KEY_INPUT_RATE, 0),
    outputEncoding = prefs.getInt(AudioFidelity.KEY_OUTPUT_ENCODING, 0),
    outputRate = prefs.getInt(AudioFidelity.KEY_OUTPUT_RATE, 0),
    outputChannels = prefs.getInt(AudioFidelity.KEY_OUTPUT_CHANNELS, 0),
)

// Media3 C.Encoding values (Format.pcmEncoding, AudioTrackConfig.encoding).
private fun encodingLabel(encoding: Int): String = when (encoding) {
    androidx.media3.common.C.ENCODING_PCM_8BIT -> "8-bit"
    androidx.media3.common.C.ENCODING_PCM_16BIT -> "16-bit"
    androidx.media3.common.C.ENCODING_PCM_24BIT -> "24-bit"
    androidx.media3.common.C.ENCODING_PCM_32BIT -> "32-bit"
    androidx.media3.common.C.ENCODING_PCM_FLOAT -> "Float32"
    else -> "—"
}

private fun sampleRateLabel(rate: Int): String = if (rate <= 0) {
    "—"
} else if (rate % 1000 == 0) {
    "${rate / 1000} kHz"
} else {
    String.format("%.1f kHz", rate / 1000f)
}

private fun channelLabel(channels: Int): String = when (channels) {
    1 -> "Mono"
    2 -> "Stereo"
    6 -> "5.1"
    8 -> "7.1"
    else -> if (channels > 0) "$channels ch" else "—"
}

@Composable
private fun AudioInfoHeader(title: String) {
    Text(
        title,
        modifier = Modifier.padding(top = 18.dp),
        color = LocalMeloPalette.current.muted,
        fontSize = 10.sp,
        letterSpacing = 1.2.sp,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
private fun AudioInfoRow(label: String, value: String) {
    val palette = LocalMeloPalette.current
    Row(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Text("$label: ", color = palette.muted, fontSize = 12.sp)
        Text(
            value,
            modifier = Modifier.weight(1f),
            color = palette.foreground,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

private data class OutputModeOption(val value: String, val label: String, val description: String)

private val outputModeOptions = listOf(
    OutputModeOption("standard", "Standard", "Android mixer — normal output, may resample"),
    OutputModeOption("exact", "Exact", "Prefer the picked output device via the Android mixer"),
    OutputModeOption("usb", "USB DAC", "Force the connected USB DAC as preferred output via the mixer"),
)

@Composable
private fun OutputDeviceRow(
    label: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalMeloPalette.current
    val press = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier.fillMaxWidth()
            .pressScale(press)
            .clip(shape)
            .background(
                if (selected) {
                    Brush.verticalGradient(listOf(Color(0xFF1B1B18), Color(0xFF0C0C0B)))
                } else {
                    Brush.verticalGradient(
                        listOf(palette.surface, palette.surface.mixedWith(palette.background, 0.32f)),
                    )
                },
            )
            .border(1.dp, if (selected) LimeDeep else palette.rule, shape)
            .clickable(interactionSource = press, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                label,
                color = if (selected) Paper else palette.foreground,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = DmSans,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    modifier = Modifier.padding(top = 2.dp),
                    color = if (selected) Paper.copy(alpha = 0.72f) else palette.muted,
                    fontSize = 11.sp,
                    fontFamily = DmSans,
                )
            }
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Brush.verticalGradient(listOf(Lime, LimeDeep)))
                    .padding(horizontal = 9.dp, vertical = 4.dp),
            ) {
                Text(
                    "SELECTED",
                    color = Ink,
                    fontSize = 9.sp,
                    letterSpacing = 0.8.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun FidelityOptionRow(
    title: String,
    subtitle: String,
    trailing: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val palette = LocalMeloPalette.current
    val press = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier.fillMaxWidth().padding(top = 8.dp)
            .pressScale(press)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(palette.background, palette.surface.mixedWith(palette.background, 0.55f)),
                ),
            )
            .border(1.dp, palette.rule.copy(alpha = 0.9f), shape)
            .clickable(interactionSource = press, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(8.dp).clip(CircleShape)
                .background(Brush.verticalGradient(listOf(Lime, LimeDeep))),
        )
        Column(modifier = Modifier.weight(1f).padding(start = 12.dp, end = 10.dp)) {
            Text(
                title,
                color = palette.foreground,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = DmSans,
            )
            Text(
                subtitle,
                modifier = Modifier.padding(top = 3.dp),
                color = palette.muted,
                fontSize = 12.sp,
                fontFamily = DmSans,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            trailing,
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(Lime.copy(alpha = 0.18f))
                .border(1.dp, LimeDeep.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            color = palette.foreground,
            fontSize = 9.sp,
            letterSpacing = 0.9.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsScreen(
    permissionGranted: Boolean,
    onRequestPermission: () -> Unit,
    themeMode: String,
    onThemeModeChange: (String) -> Unit,
) {
    val palette = LocalMeloPalette.current
    val Ink = palette.foreground
    val Muted = palette.muted
    val Rule = palette.rule
    val context = LocalContext.current
    var addonConfigs by remember { mutableStateOf<List<AddonConfig>>(emptyList()) }
    LaunchedEffect(Unit) {
        addonConfigs = withContext(Dispatchers.IO) { AddonClient.loadConfigs(context) }
    }
    var showAddAddon by remember { mutableStateOf(false) }
    var addonUrlInput by remember { mutableStateOf("") }
    var addonChecking by remember { mutableStateOf(false) }
    var addonError by remember { mutableStateOf<String?>(null) }
    val settingsScope = rememberCoroutineScope()
    var ytSignedIn by remember { mutableStateOf(YtAuthStore.isSignedIn(context)) }
    var ytEmail by remember { mutableStateOf(YtAuthStore.email(context)) }
    val signInLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            ytSignedIn = YtAuthStore.isSignedIn(context)
            settingsScope.launch {
                YouTubeMusic.fetchAccountEmail(context)?.let { email ->
                    YtAuthStore.saveEmail(context, email)
                    ytEmail = email
                }
            }
        }
    }

    fun persistAddons(next: List<AddonConfig>) {
        addonConfigs = next
        AddonClient.saveConfigs(context, next)
    }

    fun addAddonFromUrl(url: String, nameOverride: String? = null) {
        if (addonChecking || url.isBlank()) return
        addonChecking = true
        addonError = null
        settingsScope.launch {
            AddonClient.addSource(context, url, nameOverride)
                .onSuccess {
                    addonConfigs = AddonClient.loadConfigs(context)
                    showAddAddon = false
                    addonUrlInput = ""
                }
                .onFailure { error ->
                    addonError = error.message ?: "Couldn't add that online source."
                }
            addonChecking = false
        }
    }

    var importSummary by remember { mutableStateOf<String?>(null) }
    var addonImporting by remember { mutableStateOf(false) }

    fun importAddonsFromText(text: String) {
        if (addonImporting) return
        addonImporting = true
        importSummary = null
        settingsScope.launch {
            val candidates = AddonClient.parseImport(text)
            var added = 0
            var failed = 0
            val existing = addonConfigs.toMutableList()
            for (candidate in candidates) {
                if (existing.any { AddonClient.normalizeBase(it.baseUrl) == candidate.baseUrl }) {
                    failed++
                    continue
                }
                val manifest = AddonClient.fetchManifest(candidate.baseUrl).getOrNull()
                // Any online source is accepted: use its manifest when
                // reachable, otherwise add it with a default name/quality.
                existing += AddonConfig(
                    name = candidate.name ?: manifest?.name
                        ?: AddonClient.defaultSourceName(candidate.baseUrl),
                    baseUrl = candidate.baseUrl,
                    quality = candidate.quality ?: manifest?.defaultQuality ?: "lossless",
                    qualityKey = manifest?.qualityKey ?: "quality",
                    settings = manifest?.settingsDefaults ?: emptyMap(),
                )
                added++
            }
            persistAddons(existing)
            importSummary = when {
                candidates.isEmpty() -> "No addons found in that file."
                added == 0 -> "Couldn't add any addons from that file."
                failed > 0 -> "Added $added addon(s), $failed failed."
                else -> "Added $added addon(s)."
            }
            addonImporting = false
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            settingsScope.launch {
                val text = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText()
                    }.getOrNull()
                }
                if (text != null) {
                    importAddonsFromText(text)
                } else {
                    importSummary = "Couldn't read that file."
                }
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 208.dp),
    ) {
        Text(
            "Settings",
            color = Ink,
            fontFamily = BricolageGrotesque,
            fontSize = 32.sp,
            fontWeight = FontWeight.ExtraBold,
        )
        Text(
            "Make Melo feel like yours.",
            modifier = Modifier.padding(top = 4.dp),
            color = Muted,
            fontSize = 14.sp,
        )
        SectionTitle("MUSIC LIBRARY", Modifier.padding(top = 28.dp, bottom = 12.dp))
        Row(
            modifier = Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.surface)
                .border(1.dp, Rule, RoundedCornerShape(16.dp))
                .padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Local audio access", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    if (permissionGranted) "Your device music is available."
                    else "Allow access to browse music on this device.",
                    modifier = Modifier.padding(top = 3.dp),
                    color = Muted,
                    fontSize = 12.sp,
                )
            }
            if (permissionGranted) {
                Text(
                    "ALLOWED",
                    modifier = Modifier.padding(horizontal = 8.dp),
                    color = Color(0xFF28785F),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
            } else {
                Text(
                    "ALLOW",
                    modifier = Modifier.clip(RoundedCornerShape(18.dp))
                        .background(Lime)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .clickable(onClick = onRequestPermission),
                    color = Color(0xFF111111),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        SectionTitle("THEME", Modifier.padding(top = 28.dp, bottom = 12.dp))
        MeloCardBox {
            listOf(
                "system" to ("System" to "Follows Android dark mode"),
                "light" to ("Light" to "Always light"),
                "dark" to ("Dark" to "Always dark"),
            ).forEach { (value, labelAndDesc) ->
                val (label, description) = labelAndDesc
                val selected = themeMode == value
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(MeloRadius.md))
                        .clickable { onThemeModeChange(value) }
                        .padding(vertical = MeloSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(label, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, fontFamily = DmSans)
                        Text(description, modifier = Modifier.padding(top = 2.dp), color = Muted, fontSize = 12.sp, fontFamily = DmSans)
                    }
                    if (selected) Text("✓", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        SectionTitle("PLAYBACK", Modifier.padding(top = 28.dp, bottom = 12.dp))
        var crossfadeMs by remember {
            mutableStateOf(
                context.getSharedPreferences(AudioFidelity.PREFS_NAME, android.content.Context.MODE_PRIVATE)
                    .getInt(AudioFidelity.KEY_CROSSFADE_MS, CrossfadeTiming.MEDIUM_MS.toInt()),
            )
        }
        var autoplayEnabled by remember {
            mutableStateOf(
                context.getSharedPreferences(AudioFidelity.PREFS_NAME, android.content.Context.MODE_PRIVATE)
                    .getBoolean(AudioFidelity.KEY_AUTOPLAY, true),
            )
        }
        MeloCardBox {
            Text(
                "Crossfade between songs",
                color = Ink,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = DmSans,
                modifier = Modifier.padding(bottom = 2.dp),
            )
            Text(
                "Fade the ending of one song into the start of the next, like Apple Music. Short songs fade less; skipping and repeat-one never fade.",
                modifier = Modifier.padding(bottom = 8.dp),
                color = Muted,
                fontSize = 12.sp,
                fontFamily = DmSans,
            )
            listOf(
                CrossfadeTiming.OFF.toInt() to ("Off" to "Hard cuts, no fade (gapless)"),
                CrossfadeTiming.SHORT_MS.toInt() to ("3 seconds" to "A gentle blend"),
                CrossfadeTiming.MEDIUM_MS.toInt() to ("6 seconds" to "The classic fade"),
                CrossfadeTiming.LONG_MS.toInt() to ("12 seconds" to "A long, seamless mix"),
            ).forEach { (value, labelAndDesc) ->
                val (label, description) = labelAndDesc
                val selected = crossfadeMs == value
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(MeloRadius.md))
                        .clickable {
                            crossfadeMs = value
                            context.getSharedPreferences(
                                AudioFidelity.PREFS_NAME,
                                android.content.Context.MODE_PRIVATE,
                            ).edit().putInt(AudioFidelity.KEY_CROSSFADE_MS, value).apply()
                        }
                        .padding(vertical = MeloSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(label, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, fontFamily = DmSans)
                        Text(description, modifier = Modifier.padding(top = 2.dp), color = Muted, fontSize = 12.sp, fontFamily = DmSans)
                    }
                    if (selected) Text("✓", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
            }
            Box(
                Modifier.fillMaxWidth().height(1.dp)
                    .background(Rule).padding(vertical = 4.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Autoplay similar songs",
                        color = Ink,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = DmSans,
                    )
                    Text(
                        "When the queue ends, keep playing related songs endlessly — like Spotify Autoplay. Repeat-all still loops the written queue.",
                        modifier = Modifier.padding(top = 2.dp, end = 12.dp),
                        color = Muted,
                        fontSize = 12.sp,
                        fontFamily = DmSans,
                    )
                }
                Switch(
                    checked = autoplayEnabled,
                    onCheckedChange = { enabled ->
                        autoplayEnabled = enabled
                        context.getSharedPreferences(
                            AudioFidelity.PREFS_NAME,
                            android.content.Context.MODE_PRIVATE,
                        ).edit().putBoolean(AudioFidelity.KEY_AUTOPLAY, enabled).apply()
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Ink,
                        checkedTrackColor = Lime,
                        uncheckedThumbColor = Ink,
                        uncheckedTrackColor = Rule,
                    ),
                )
            }
        }

        SectionTitle("YOUTUBE MUSIC", Modifier.padding(top = 28.dp, bottom = 12.dp))
        Row(
            modifier = Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.surface)
                .border(1.dp, Rule, RoundedCornerShape(16.dp))
                .padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    if (ytSignedIn) "Signed in" else "Not signed in",
                    color = Ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    ytEmail ?: "Sign in to unlock direct YouTube playback fallback",
                    modifier = Modifier.padding(top = 3.dp),
                    color = Muted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (ytSignedIn) {
                Text(
                    "SIGN OUT",
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .border(1.dp, Rule, RoundedCornerShape(18.dp))
                        .clickable {
                            YtAuthStore.clear(context)
                            CookieManager.getInstance().removeAllCookies(null)
                            ytSignedIn = false
                            ytEmail = null
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    color = Ink,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            } else {
                Text(
                    "SIGN IN",
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(Lime)
                        .clickable {
                            signInLauncher.launch(Intent(context, GoogleSignInActivity::class.java))
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    color = Color(0xFF111111),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        SectionTitle("ONLINE SOURCES", Modifier.padding(top = 28.dp, bottom = 12.dp))
        Column(
            modifier = Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.surface)
                .border(1.dp, Rule, RoundedCornerShape(16.dp))
                .padding(16.dp),
        ) {
            if (addonConfigs.isEmpty()) {
                Text(
                    "No online sources yet. Add a BitChord addon to stream FLAC/lossless in Search.",
                    color = Muted,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )
            } else {
                addonConfigs.forEachIndexed { index, config ->
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                config.name,
                                color = Ink,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                config.baseUrl,
                                color = Muted,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Switch(
                            checked = config.enabled,
                            onCheckedChange = { enabled ->
                                persistAddons(
                                    addonConfigs.map {
                                        if (it.id == config.id) it.copy(enabled = enabled) else it
                                    },
                                )
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Ink,
                                checkedTrackColor = Lime,
                                uncheckedThumbColor = Ink,
                                uncheckedTrackColor = Rule,
                            ),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "REMOVE",
                            modifier = Modifier.clickable {
                                persistAddons(addonConfigs.filterNot { it.id == config.id })
                            },
                            color = Ink,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    if (index < addonConfigs.lastIndex) {
                        Box(
                            Modifier.fillMaxWidth().height(1.dp)
                                .background(Rule).padding(vertical = 4.dp),
                        )
                    }
                }
            }

            when {
                addonChecking -> Text(
                    "Checking addon…",
                    modifier = Modifier.padding(top = 10.dp),
                    color = Muted,
                    fontSize = 11.sp,
                )
                addonError != null -> Text(
                    addonError.orEmpty(),
                    modifier = Modifier.padding(top = 10.dp),
                    color = Color(0xFF9B2E1E),
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                )
                addonImporting -> Text(
                    "Importing addons…",
                    modifier = Modifier.padding(top = 10.dp),
                    color = Muted,
                    fontSize = 11.sp,
                )
                importSummary != null -> Text(
                    importSummary.orEmpty(),
                    modifier = Modifier.padding(top = 10.dp),
                    color = Muted,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "ADD SOURCE",
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(Lime)
                        .clickable {
                            addonError = null
                            showAddAddon = true
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    color = Color(0xFF111111),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    if (addonImporting) "IMPORTING…" else "IMPORT .ENV/.JSON",
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .border(1.dp, Rule, RoundedCornerShape(18.dp))
                        .clickable(enabled = !addonImporting) {
                            importLauncher.launch(arrayOf("*/*"))
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    color = Ink,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        if (showAddAddon) {
            Dialog(onDismissRequest = { showAddAddon = false }) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = palette.surface.copy(alpha = 1f),
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            "Add online source",
                            color = Ink,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = BricolageGrotesque,
                        )
                        Text(
                            "Paste a source URL (its root or manifest.json). Qobuz Hi-Fi and Monochrome FLAC can be added with their own URLs. For Muzo Data, paste the URL from bitchord-addon.kouzu.in — it contains your API key.",
                            modifier = Modifier.padding(top = 6.dp),
                            color = Muted,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                        )
                        androidx.compose.material3.OutlinedTextField(
                            value = addonUrlInput,
                            onValueChange = {
                                addonUrlInput = it
                                addonError = null
                            },
                            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                            singleLine = true,
                            label = { Text("Source URL") },
                            isError = addonError != null,
                        )
                        if (addonError != null) {
                            Text(
                                addonError.orEmpty(),
                                modifier = Modifier.padding(top = 8.dp),
                                color = Color(0xFF9B2E1E),
                                fontSize = 12.sp,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "CANCEL",
                                modifier = Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { showAddAddon = false }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                color = Ink,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (addonChecking) "CHECKING…" else "ADD",
                                modifier = Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Lime)
                                    .clickable(enabled = !addonChecking) {
                                        addAddonFromUrl(addonUrlInput)
                                    }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                color = Color(0xFF111111),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }

        SectionTitle("AUDIO FIDELITY", Modifier.padding(top = 28.dp, bottom = 12.dp))
        AudioFidelityControlsSection()

        SectionTitle("CACHE", Modifier.padding(top = 28.dp, bottom = 12.dp))
        MeloCardBox {
            var cacheBytes by remember { mutableStateOf<Long?>(null) }
            LaunchedEffect(Unit) {
                cacheBytes = withContext(Dispatchers.IO) {
                    runCatching { context.imageLoader.diskCache?.size }.getOrNull()
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Artwork cache", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, fontFamily = DmSans)
                    Text(
                        cacheBytes?.let { String.format("%.1f MB on disk", it / 1048576.0) } ?: "Calculating…",
                        modifier = Modifier.padding(top = 3.dp),
                        color = Muted,
                        fontSize = 12.sp,
                        fontFamily = DmSans,
                    )
                }
            }
            MeloGhostButton(
                text = "Clear cache",
                onClick = {
                    settingsScope.launch {
                        withContext(Dispatchers.IO) {
                            runCatching {
                                context.imageLoader.diskCache?.clear()
                                context.imageLoader.memoryCache?.clear()
                            }
                        }
                        cacheBytes = withContext(Dispatchers.IO) {
                            runCatching { context.imageLoader.diskCache?.size }.getOrNull()
                        }
                    }
                },
                modifier = Modifier.padding(top = MeloSpacing.md),
            )
        }

        SectionTitle("ABOUT", Modifier.padding(top = 28.dp, bottom = 12.dp))
        Row(
            modifier = Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.surface)
                .border(1.dp, Rule, RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("Melo", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text("Version 1.0", modifier = Modifier.padding(top = 3.dp), color = Muted, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    onClose: () -> Unit,
    onSubmit: () -> Unit,
) {
    val palette = LocalMeloPalette.current
    val Ink = palette.foreground
    val Muted = palette.muted
    val Rule = palette.rule
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(18.dp)
    val borderColor by animateColorAsState(
        targetValue = if (focused) Ink else Rule,
        animationSpec = motionStandardTween(200),
        label = "search border",
    )
    val fieldBrush = remember(palette.surface, palette.background) {
        Brush.verticalGradient(
            listOf(palette.surface, palette.surface.mixedWith(palette.background, 0.30f)),
        )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp)
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(fieldBrush)
            .border(if (focused) 1.5.dp else 1.dp, borderColor, shape)
            .padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MeloIcon(IconType.Search, Modifier.size(20.dp), Ink)
        Box(
            modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty()) {
                Text("Search music", color = Muted, fontSize = 15.sp)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(
                    color = Ink,
                    fontSize = 15.sp,
                    fontFamily = DmSans,
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
            )
        }
        ActionIcon(
            type = IconType.Close,
            label = "Clear search",
            // X only clears the typed text; it must not leave Search.
            onClick = { onValueChange("") },
            iconColor = Ink,
            size = 48.dp,
        )
    }
}

@Composable
private fun HeroCard(
    title: String,
    artist: String,
    artwork: Any?,
    index: Int,
    isPlaying: Boolean,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
) {
    val pressSource = remember { MutableInteractionSource() }
    val heroShape = RoundedCornerShape(28.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(196.dp)
            .shadow(18.dp, heroShape)
            .pressScale(pressSource)
            .clip(heroShape)
            .background(Ink)
            .border(1.dp, Color.White.copy(alpha = 0.10f), heroShape)
            .clickable(interactionSource = pressSource, indication = null, onClick = onOpen),
    ) {
        GeometricCover(
            index = index,
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(0.dp),
            artwork = artwork,
        )
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Ink.copy(alpha = 0.38f),
                        Ink.copy(alpha = 0.88f),
                    ),
                ),
            ),
        )
        Text(
            "CONTINUE LISTENING",
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(16.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Lime)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            color = Ink,
            fontSize = 9.sp,
            letterSpacing = 1.2.sp,
            fontWeight = FontWeight.Bold,
        )
        Column(
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 20.dp, end = 84.dp, bottom = 18.dp),
        ) {
            Text(
                title,
                color = Paper,
                fontSize = 23.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = BricolageGrotesque,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                artist,
                modifier = Modifier.padding(top = 3.dp),
                color = Paper.copy(alpha = 0.78f),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        ActionIcon(
            type = if (isPlaying) IconType.Pause else IconType.Play,
            label = if (isPlaying) "Pause current selection" else "Play current selection",
            onClick = onPlay,
            fill = Lime,
            iconColor = Ink,
            size = 52.dp,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp),
        )
    }
}

@Composable
private fun SectionTitle(title: String, modifier: Modifier = Modifier) {
    val Ink = LocalMeloPalette.current.foreground
    Text(
        title,
        modifier = modifier,
        color = Ink,
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
private fun FreshPickRow(
    index: Int,
    title: String,
    artist: String,
    durationMs: Long,
    artwork: Any?,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: (() -> Unit)?,
) {
    val palette = LocalMeloPalette.current
    val Ink = palette.foreground
    val Muted = palette.muted
    val pressSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 68.dp)
            .then(
                if (onClick != null) {
                    Modifier.pressScale(pressSource)
                        .clickable(interactionSource = pressSource, indication = null, onClick = onClick)
                } else {
                    Modifier
                },
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GeometricCover(
            index = index + 2,
            modifier = Modifier.size(52.dp),
            shape = RoundedCornerShape(14.dp),
            artwork = artwork,
        )
        Column(modifier = Modifier.weight(1f).padding(start = 14.dp, end = 10.dp)) {
            Text(
                title,
                color = Ink,
                fontSize = 15.sp,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                if (durationMs > 0) "$artist  ·  ${formatTime(durationMs)}" else artist,
                color = Muted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (isCurrent) {
            EqualizerBars(
                color = Color(0xFF1E9E73),
                isPlaying = isPlaying,
                modifier = Modifier.padding(end = 4.dp),
            )
        } else {
            Text(
                "%02d".format(index + 1),
                color = Muted.copy(alpha = 0.7f),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun EqualizerBars(
    color: Color,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = LocalReduceMotion.current
    val animated = isPlaying && !reduceMotion
    // Offline/local playback should not keep a frame loop alive for a small
    // equalizer icon. Use fixed, settled bars while playing; only paused/off
    // states change once. This removes continuous 20fps invalidation locally.
    val fractions = when {
        animated -> listOf(0.8f, 0.65f, 0.9f)
        isPlaying -> listOf(0.8f, 0.65f, 0.9f)
        else -> listOf(0.35f, 0.35f, 0.35f)
    }
    Canvas(modifier.size(width = 18.dp, height = 16.dp)) {
        val barWidth = size.width / 5f
        fractions.forEachIndexed { barIndex, fraction ->
            val barHeight = size.height * fraction.coerceIn(0.15f, 1f)
            drawRoundRect(
                color = color,
                topLeft = Offset(barIndex * barWidth * 1.66f, size.height - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

@Composable
private fun LibraryScreen(
    tracks: List<Track>,
    libraryError: String?,
    permissionGranted: Boolean,
    loading: Boolean,
    selectedTab: LibraryTab,
    onSelectedTabChange: (LibraryTab) -> Unit,
    likedTracks: List<Track>,
    onRequestPermission: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    onPlayTrackQueue: (Track, List<Track>) -> Unit,
    onPlayOnlineQueue: (List<AddonTrack>, Int, String?) -> Unit,
) {
    val palette = LocalMeloPalette.current
    val Ink = palette.foreground
    val Muted = palette.muted
    val libraryContext = LocalContext.current
    var onlineHistory by remember { mutableStateOf<List<OnlineHistoryEntry>>(emptyList()) }
    LaunchedEffect(Unit) {
        onlineHistory = withContext(Dispatchers.IO) { OnlineHistory.load(libraryContext) }
    }
    var detail by remember { mutableStateOf<LibraryDetail?>(null) }
    var sortMode by remember { mutableStateOf("title") }
    var filterQuery by remember { mutableStateOf("") }
    val displayedSongs = remember(tracks, sortMode, filterQuery) {
        val filtered = if (filterQuery.isBlank()) {
            tracks
        } else {
            tracks.filter {
                it.title.contains(filterQuery, ignoreCase = true) ||
                    it.artist.contains(filterQuery, ignoreCase = true) ||
                    it.album.contains(filterQuery, ignoreCase = true)
            }
        }
        when (sortMode) {
            "artist" -> filtered.sortedWith(
                compareBy({ it.artist.lowercase() }, { it.title.lowercase() }),
            )
            "duration" -> filtered.sortedBy { it.durationMs }
            else -> filtered.sortedBy { it.title.lowercase() }
        }
    }
    val displayedOnline = remember(onlineHistory, sortMode, filterQuery) {
        val filtered = if (filterQuery.isBlank()) {
            onlineHistory
        } else {
            onlineHistory.filter {
                it.title.contains(filterQuery, ignoreCase = true) ||
                    it.artist.contains(filterQuery, ignoreCase = true)
            }
        }
        when (sortMode) {
            "artist" -> filtered.sortedWith(
                compareBy({ it.artist.lowercase() }, { it.title.lowercase() }),
            )
            "duration" -> filtered.sortedBy { it.durationMs }
            else -> filtered.sortedBy { it.title.lowercase() }
        }
    }
    val artists = remember(tracks) { tracks.distinctBy { it.artist } }
    val albums = remember(tracks) { tracks.distinctBy { it.album } }
    val tiles = remember(selectedTab, artists, albums, onPlayTrack) {
        when (selectedTab) {
            LibraryTab.Songs -> emptyList()
            LibraryTab.Online -> emptyList()
            LibraryTab.Playlists -> emptyList()
            LibraryTab.Artists -> artists.mapIndexed { index, track ->
                LibraryTile(
                    title = track.artist,
                    subtitle = "Artist",
                    artIndex = index + 1,
                    artwork = track.artworkUri,
                    onClick = {
                        val artistTracks = tracks.filter { it.artist == track.artist }
                        detail = LibraryDetail(
                            title = track.artist,
                            subtitle = "Artist · ${artistTracks.size} songs",
                            tracks = artistTracks,
                            artworkUri = track.artworkUri,
                        )
                    },
                )
            }
            LibraryTab.Albums -> albums.mapIndexed { index, track ->
                LibraryTile(
                    title = track.album,
                    subtitle = track.artist,
                    artIndex = index + 2,
                    artwork = track.artworkUri,
                    onClick = {
                        val albumTracks = tracks.filter { it.album == track.album }
                        detail = LibraryDetail(
                            title = track.album,
                            subtitle = "${track.artist} · ${albumTracks.size} songs",
                            tracks = albumTracks,
                            artworkUri = track.artworkUri,
                        )
                    },
                )
            }
        }
    }
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val libraryColumns = when {
        screenWidthDp >= 840 -> 4
        screenWidthDp >= 600 -> 3
        else -> 2
    }
    val tileRows = remember(tiles, libraryColumns) { tiles.chunked(libraryColumns) }

    val currentDetail = detail
    BackHandler(enabled = currentDetail != null) { detail = null }
    if (currentDetail != null) {
        LibraryDetailView(
            detail = currentDetail,
            onBack = { detail = null },
            onPlayTrackQueue = onPlayTrackQueue,
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 208.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "library-header") {
            Text(
                "Library",
                color = Ink,
                fontSize = 42.sp,
                lineHeight = 46.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = BricolageGrotesque,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        item(key = "library-tabs") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                LibraryTab.entries.forEach { tab ->
                    Column(
                        modifier = Modifier.heightIn(min = 48.dp)
                            .selectable(
                                selected = selectedTab == tab,
                                role = Role.Tab,
                                onClick = { onSelectedTabChange(tab) },
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            tab.label,
                            modifier = Modifier.padding(horizontal = 2.dp, vertical = 7.dp),
                            color = if (selectedTab == tab) Ink else Muted,
                            fontSize = 14.sp,
                            fontWeight = if (selectedTab == tab) FontWeight.SemiBold else FontWeight.Normal,
                        )
                        Box(
                            modifier = Modifier
                                .width(if (selectedTab == tab) 58.dp else 1.dp)
                                .height(3.dp)
                                .background(if (selectedTab == tab) Ink else Color.Transparent),
                        )
                    }
                }
            }
        }
        if (selectedTab == LibraryTab.Songs || selectedTab == LibraryTab.Online) {
            item(key = "library-sort-filter") {
                Column {
                    Row(horizontalArrangement = Arrangement.spacedBy(MeloSpacing.sm)) {
                        MeloChip("Title", sortMode == "title") { sortMode = "title" }
                        MeloChip("Artist", sortMode == "artist") { sortMode = "artist" }
                        MeloChip("Duration", sortMode == "duration") { sortMode = "duration" }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = MeloSpacing.md)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(MeloRadius.lg))
                            .background(palette.surface)
                            .border(1.dp, palette.rule, RoundedCornerShape(MeloRadius.lg))
                            .padding(horizontal = MeloSpacing.lg),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MeloIcon(IconType.Search, Modifier.size(18.dp), Muted)
                        androidx.compose.foundation.text.BasicTextField(
                            value = filterQuery,
                            onValueChange = { filterQuery = it },
                            singleLine = true,
                            textStyle = androidx.compose.ui.text.TextStyle(
                                color = Ink,
                                fontSize = 14.sp,
                                fontFamily = DmSans,
                            ),
                            modifier = Modifier.padding(start = MeloSpacing.md),
                            decorationBox = { inner ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (filterQuery.isEmpty()) {
                                        Text(
                                            "Filter songs…",
                                            color = Muted,
                                            fontSize = 14.sp,
                                            fontFamily = DmSans,
                                        )
                                    }
                                    inner()
                                }
                            },
                        )
                    }
                }
            }
        }
        libraryError?.let { error ->
            item(key = "library-error") {
                Text(error, color = Color(0xFF9B2E1E), fontSize = 12.sp)
            }
        }
        if (!permissionGranted) {
            item(key = "audio-permission") {
                Column {
                    Text(
                        "Allow audio access to browse music on this device.",
                        color = Muted,
                        fontSize = 13.sp,
                    )
                    Text(
                        "CHOOSE MUSIC ACCESS",
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable(onClick = onRequestPermission)
                            .padding(vertical = 10.dp),
                        color = Ink,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        } else if (loading) {
            item(key = "loading-local-music") {
                Text("Loading music on this device…", color = Muted, fontSize = 13.sp)
            }
        }

        when {
            selectedTab == LibraryTab.Songs && displayedSongs.isNotEmpty() -> {
                itemsIndexed(
                    items = displayedSongs,
                    key = { _, track -> "song-${track.id}" },
                ) { index, track ->
                    FreshPickRow(
                        index = index,
                        title = track.title,
                        artist = track.artist,
                        durationMs = track.durationMs,
                        artwork = track.artworkUri,
                        isCurrent = false,
                        isPlaying = false,
                        onClick = { onPlayTrack(track) },
                    )
                }
            }
            selectedTab == LibraryTab.Online && displayedOnline.isNotEmpty() -> {
                itemsIndexed(
                    items = displayedOnline,
                    key = { index, entry -> "online-$index-${entry.title}-${entry.artist}" },
                ) { index, entry ->
                    FreshPickRow(
                        index = index,
                        title = entry.title,
                        artist = buildString {
                            append(entry.artist)
                            append(" · ")
                            append(entry.sourceName)
                            if (entry.format.isNotBlank()) {
                                append(" · ")
                                append(entry.format.uppercase())
                            }
                        },
                        durationMs = entry.durationMs,
                        artwork = entry.artworkUrl,
                        isCurrent = false,
                        isPlaying = false,
                        onClick = {
                            onPlayOnlineQueue(
                                displayedOnline.map { it.toAddonTrack() },
                                index,
                                displayedOnline[index].videoId,
                            )
                        },
                    )
                }
            }
            selectedTab == LibraryTab.Playlists && likedTracks.isNotEmpty() -> {
                item(key = "liked-songs-card") {
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp)
                            .clip(RoundedCornerShape(MeloRadius.lg))
                            .background(palette.surface)
                            .border(1.dp, palette.rule, RoundedCornerShape(MeloRadius.lg))
                            .clickable {
                                detail = LibraryDetail(
                                    title = "Liked Songs",
                                    subtitle = "${likedTracks.size} songs",
                                    tracks = likedTracks,
                                    artworkUri = likedTracks.firstOrNull()?.artworkUri,
                                )
                            }
                            .padding(horizontal = MeloSpacing.lg, vertical = MeloSpacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MeloIcon(IconType.Heart, Modifier.size(26.dp), Ink, filled = true)
                        Column(modifier = Modifier.weight(1f).padding(start = MeloSpacing.md)) {
                            Text(
                                "Liked Songs",
                                color = Ink,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = DmSans,
                            )
                            Text(
                                "${likedTracks.size} songs",
                                color = Muted,
                                fontSize = 12.sp,
                                fontFamily = DmSans,
                            )
                        }
                        Text("›", color = Muted, fontSize = 22.sp)
                    }
                }
            }
            tiles.isNotEmpty() -> {
                itemsIndexed(
                    items = tileRows,
                    key = { index, row -> "library-$index-${row.firstOrNull()?.title.orEmpty()}" },
                ) { _, row ->
                    LibraryTileRow(row, columns = libraryColumns)
                }
            }
            else -> {
                item(key = "library-empty-state") {
                    Text(
                        when (selectedTab) {
                            LibraryTab.Songs -> "Songs from your local music will appear here."
                            LibraryTab.Online -> "Songs you play from online sources will appear here."
                            LibraryTab.Artists -> "Artists from your local music will appear here."
                            LibraryTab.Albums -> "Albums from your local music will appear here."
                            LibraryTab.Playlists -> "Liked songs will appear here. Tap the heart in the player to save a song."
                        },
                        color = Muted,
                        fontSize = 13.sp,
                    )
                }
            }
        }
    }
}

private data class LibraryTile(
    val title: String,
    val subtitle: String,
    val artIndex: Int,
    val artwork: Any? = null,
    val onClick: () -> Unit,
)

@Composable
private fun LibraryDetailView(
    detail: LibraryDetail,
    onBack: () -> Unit,
    onPlayTrackQueue: (Track, List<Track>) -> Unit,
) {
    val palette = LocalMeloPalette.current
    val Ink = palette.foreground
    val Muted = palette.muted
    Column(
        modifier = Modifier.fillMaxSize()
            .padding(start = 24.dp, end = 24.dp, top = 20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .clickable(onClick = onBack),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("←", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(
                "Back",
                modifier = Modifier.padding(start = MeloSpacing.sm),
                color = Ink,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = DmSans,
            )
        }
        Column(
            modifier = Modifier.fillMaxWidth().padding(top = MeloSpacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            GeometricCover(
                index = detail.title.hashCode().and(Int.MAX_VALUE),
                modifier = Modifier.size(180.dp),
                shape = RoundedCornerShape(MeloRadius.xl),
                artwork = detail.artworkUri,
            )
            Text(
                detail.title,
                modifier = Modifier.padding(top = MeloSpacing.lg),
                color = Ink,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = DmSans,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                detail.subtitle,
                modifier = Modifier.padding(top = MeloSpacing.xs),
                color = Muted,
                fontSize = 13.sp,
                fontFamily = DmSans,
                textAlign = TextAlign.Center,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = MeloSpacing.xl),
            horizontalArrangement = Arrangement.spacedBy(MeloSpacing.md),
        ) {
            MeloPrimaryButton(
                text = "Play",
                onClick = {
                    detail.tracks.firstOrNull()?.let { onPlayTrackQueue(it, detail.tracks) }
                },
                modifier = Modifier.weight(1f),
                enabled = detail.tracks.isNotEmpty(),
            )
            MeloGhostButton(
                text = "Shuffle",
                onClick = {
                    val shuffled = detail.tracks.shuffled()
                    shuffled.firstOrNull()?.let { onPlayTrackQueue(it, shuffled) }
                },
                modifier = Modifier.weight(1f),
                enabled = detail.tracks.isNotEmpty(),
            )
        }
        LazyColumn(
            modifier = Modifier.weight(1f).padding(top = MeloSpacing.lg),
            contentPadding = PaddingValues(bottom = 208.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            itemsIndexed(
                items = detail.tracks,
                key = { _, track -> "detail-${track.id}" },
            ) { index, track ->
                FreshPickRow(
                    index = index,
                    title = track.title,
                    artist = track.artist,
                    durationMs = track.durationMs,
                    artwork = track.artworkUri,
                    isCurrent = false,
                    isPlaying = false,
                    onClick = { onPlayTrackQueue(track, detail.tracks) },
                )
            }
        }
    }
}

@Composable
private fun LibraryTileRow(tiles: List<LibraryTile>, columns: Int) {
    val palette = LocalMeloPalette.current
    val Ink = palette.foreground
    val Muted = palette.muted
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        tiles.forEach { tile ->
            Column(
                modifier = Modifier.weight(1f).clickable(onClick = tile.onClick),
            ) {
                GeometricCover(
                    index = tile.artIndex,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                    shape = RoundedCornerShape(24.dp),
                    artwork = tile.artwork,
                )
                Text(
                    tile.title,
                    modifier = Modifier.padding(top = 8.dp),
                    color = Ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    tile.subtitle,
                    color = Muted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        repeat((columns - tiles.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NowPlayingScreen(
    track: PlaybackTrack?,
    palette: ArtworkPalette,
    queue: List<PlaybackTrack>,
    playerError: String?,
    isPlaying: Boolean,
    positionState: State<Long>,
    shuffleEnabled: Boolean,
    repeatEnabled: Boolean,
    isLiked: Boolean,
    onToggleLike: () -> Unit,
    onClose: () -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onPlayQueueTrack: (PlaybackTrack) -> Unit,
    onSwitchSource: (String) -> Unit = {},
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit,
    active: Boolean = true,
) {
    // Queue dialog follows the app palette; the player itself stays artwork-tinted.
    val uiPalette = LocalMeloPalette.current
    val Ink = uiPalette.foreground
    val Muted = uiPalette.muted
    val reduceMotion = LocalReduceMotion.current
    // Light open transition: the controls glide up a small distance in the
    // draw phase. The poster and background appear at once, and closing is
    // instant back to the section the user came from.
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val enterProgress by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (reduceMotion) 0 else 220,
            easing = MotionStandardEasing,
        ),
        label = "player enter",
    )
    val enterOffsetPx = with(androidx.compose.ui.platform.LocalDensity.current) { 24.dp.toPx() }
    var posterSwipeX by remember { mutableFloatStateOf(0f) }
    fun requestClose() {
        onClose()
    }
    var showQueue by remember { mutableStateOf(false) }
    var playerActionMessage by remember { mutableStateOf<String?>(null) }
    BackHandler(enabled = active, onBack = { requestClose() })
    val durationMs = track?.durationMs?.coerceAtLeast(0L) ?: 0L
    // Live format readout (codec • bit depth • sample rate) written by the
    // playback service's analytics listener.
    val playerContext = LocalContext.current
    val hapticFeedback = LocalHapticFeedback.current
    val likeScale = remember { Animatable(1f) }
    LaunchedEffect(isLiked) {
        if (isLiked && !reduceMotion) {
            likeScale.snapTo(1.3f)
            likeScale.animateTo(
                1f,
                animationSpec = spring(dampingRatio = 0.8f, stiffness = 300f),
            )
        }
    }
    val fidelityPrefs = remember {
        playerContext.getSharedPreferences(AudioFidelity.PREFS_NAME, android.content.Context.MODE_PRIVATE)
    }
    var currentFormat by remember {
        mutableStateOf(fidelityPrefs.getString(AudioFidelity.KEY_CURRENT_FORMAT, null))
    }
    var enhanceState by remember {
        mutableStateOf(
            fidelityPrefs.getString(
                AudioFidelity.KEY_ENHANCE_STATE,
                AudioFidelity.ENHANCE_ORIGINAL,
            ) ?: AudioFidelity.ENHANCE_ORIGINAL,
        )
    }
    DisposableEffect(fidelityPrefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == AudioFidelity.KEY_CURRENT_FORMAT) {
                currentFormat = fidelityPrefs.getString(AudioFidelity.KEY_CURRENT_FORMAT, null)
            }
            if (key == AudioFidelity.KEY_ENHANCE_STATE) {
                enhanceState = fidelityPrefs.getString(
                    AudioFidelity.KEY_ENHANCE_STATE,
                    AudioFidelity.ENHANCE_ORIGINAL,
                ) ?: AudioFidelity.ENHANCE_ORIGINAL
            }
        }
        fidelityPrefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { fidelityPrefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    var showLyrics by remember { mutableStateOf(true) }
    var lyricsData by remember { mutableStateOf<LyricsData?>(null) }
    var lyricsLoading by remember { mutableStateOf(false) }
    var lyricsRequestedFor by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(showLyrics, track?.id) {
        val current = track ?: return@LaunchedEffect
        if (!showLyrics || lyricsRequestedFor == current.id) return@LaunchedEffect
        lyricsRequestedFor = current.id
        // Let the player screen settle before the lyrics list composes, so the
        // two first-frame costs don't stack into one long frame.
        delay(250)
        if (track?.id != current.id) return@LaunchedEffect
        lyricsLoading = true
        lyricsData = LyricsRepository.load(playerContext, current.localTrack)
        lyricsLoading = false
    }
    var showPlayerMenu by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    // The whole screen adapts to the current track's poster: colours are
    // sampled from the artwork and cross-faded when the track changes.
    val colorSpec = tween<Color>(if (reduceMotion) 0 else MotionDurations.Base, easing = MotionEnterEasing)
    val backdrop by animateColorAsState(palette.backdrop, colorSpec, label = "backdrop")
    val backdropDeep by animateColorAsState(palette.backdropDeep, colorSpec, label = "backdropDeep")
    val accent by animateColorAsState(palette.accent, colorSpec, label = "accent")
    val PlayerForeground = palette.onBackdrop
    val PlayerMuted = palette.onBackdrop.copy(alpha = 0.72f)
    val PlayerAccent = accent
    // Cache brushes so steady-state recompositions don't recreate shaders every frame.
    val backdropBrush = remember(backdrop, backdropDeep) {
        Brush.verticalGradient(listOf(backdrop, backdropDeep))
    }
    val scrimBrush = remember(backdrop, backdropDeep) {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0f to backdropDeep.copy(alpha = 0.55f),
                0.2f to backdrop.copy(alpha = 0.08f),
                0.38f to backdrop.copy(alpha = 0.34f),
                0.5f to backdropDeep.copy(alpha = 0.84f),
                0.62f to backdropDeep.copy(alpha = 0.97f),
                1f to backdropDeep,
            ),
        )
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Fullscreen poster: artwork fills the screen, fading into the
        // adaptive palette where the title and controls sit. On track change it
        // cross-fades with a gentle scale (enter 0.94->1, exit 1->0.97).
        Box(modifier = Modifier.fillMaxSize().background(backdropBrush))
        val isLocalNowPlaying = track?.localTrack?.uri?.scheme == "content" ||
            track?.localTrack?.uri?.scheme == "file"
        AnimatedContent(
            targetState = track,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                translationX = posterSwipeX
            },
            transitionSpec = {
                if (reduceMotion) {
                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                } else {
                    // Fade only: scaling a full-screen image is too heavy.
                    fadeIn(tween(220, easing = MotionStandardEasing)) togetherWith
                        fadeOut(tween(160, easing = MotionStandardEasing))
                }
            },
            label = "fullscreen poster",
        ) { current ->
            val poster = current?.artwork
            if (poster != null) {
                val posterContext = LocalContext.current
                AsyncImage(
                    // Cap decode size: embedded covers can be 3000px+, and
                    // decoding them at full res spikes frame time on track change.
                    model = ImageRequest.Builder(posterContext)
                        .data(poster)
                        .size(1080, 1080)
                        .build(),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
        }
        Box(modifier = Modifier.fillMaxSize().background(scrimBrush))
        val posterSpace = maxHeight * 0.50f
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 640.dp)
                .fillMaxHeight()
                .graphicsLayer {
                    translationY = (1f - enterProgress) * enterOffsetPx
                }
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ActionIcon(
                    type = IconType.ChevronDown,
                    label = "Close player",
                    onClick = { requestClose() },
                    iconColor = PlayerForeground,
                    size = 48.dp,
                )
                Text(
                    "NOW PLAYING",
                    modifier = Modifier.weight(1f),
                    color = PlayerForeground,
                    fontSize = 11.sp,
                    letterSpacing = 1.4.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                ActionIcon(
                    type = IconType.MoreVertical,
                    label = "Player options",
                    onClick = { showPlayerMenu = true },
                    iconColor = PlayerForeground,
                    size = 48.dp,
                )
            }
            val lyricsTrackIsLocal = track?.localTrack?.uri?.scheme == "content" ||
                track?.localTrack?.uri?.scheme == "file"
            val showLyricsArea = showLyrics && track != null &&
                !(lyricsTrackIsLocal && !lyricsLoading && lyricsData == null)
            if (showLyricsArea) {
                // Lyrics live in the poster area above the title, directly
                // over the artwork (no backing box). Local files without a
                // sidecar .lrc keep the plain artwork instead.
                Box(
                    modifier = Modifier.fillMaxWidth().height(posterSpace),
                ) {
                    val data = lyricsData
                    when {
                        lyricsLoading -> Text(
                            "Loading lyrics…",
                            color = PlayerForeground,
                            fontSize = 14.sp,
                            modifier = Modifier.align(Alignment.Center),
                            style = TextStyle(
                                shadow = Shadow(Color.Black.copy(alpha = 0.55f), Offset(0f, 2f), 7f),
                            ),
                        )
                        data?.instrumental == true -> Text(
                            "Instrumental",
                            color = PlayerForeground,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.align(Alignment.Center),
                            style = TextStyle(
                                shadow = Shadow(Color.Black.copy(alpha = 0.55f), Offset(0f, 2f), 7f),
                            ),
                        )
                        data == null -> Column(
                            modifier = Modifier.align(Alignment.Center).padding(horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                "No lyrics found for this track.",
                                color = PlayerForeground,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                style = TextStyle(
                                    shadow = Shadow(Color.Black.copy(alpha = 0.55f), Offset(0f, 2f), 7f),
                                ),
                            )
                            Text(
                                "Lyrics via LRCLIB",
                                color = PlayerMuted,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                        data.synced -> SyncedLyricsList(
                            lines = data.lines,
                            positionState = positionState,
                            foreground = PlayerForeground,
                            accent = PlayerAccent,
                            muted = PlayerMuted,
                            onSeek = onSeek,
                        )
                        else -> Column(
                            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                                .padding(vertical = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            data.lines.forEach { line ->
                                Text(
                                    line.text,
                                    color = PlayerForeground,
                                    fontFamily = FontFamily.SansSerif,
                                    fontSize = 17.sp,
                                    lineHeight = 22.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = (-0.25).sp,
                                    modifier = Modifier.graphicsLayer { alpha = 0.95f },
                                )
                            }
                            Text(
                                "Lyrics via LRCLIB",
                                color = PlayerMuted,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(top = 10.dp),
                            )
                        }
                    }
                }
            } else {
                Spacer(Modifier.height(posterSpace))
            }
            if (showLyricsArea) Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Title block slides/fades on track change, in sync with the poster.
                AnimatedContent(
                    targetState = track,
                    modifier = Modifier.weight(1f),
                    transitionSpec = {
                        if (reduceMotion) {
                            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        } else {
                            (fadeIn(motionEnterTween(MotionDurations.Base)) +
                                slideInVertically(motionEnterTween(MotionDurations.Base)) { it / 4 }) togetherWith
                                (fadeOut(motionExitTween(MotionDurations.Exit)) +
                                    slideOutVertically(motionExitTween(MotionDurations.Exit)) { -it / 4 })
                        }
                    },
                    label = "track title",
                ) { current ->
                Column {
                    Text(
                        current?.title ?: "No track playing",
                        color = PlayerForeground,
                        fontSize = 28.sp,
                        lineHeight = 35.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = DmSans,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        current?.artist ?: "Open a song to start listening",
                        modifier = Modifier.padding(top = 8.dp),
                        color = PlayerMuted,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val album = current?.album?.takeIf { it.isNotBlank() }
                    if (album != null) {
                        Text(
                            album.uppercase(),
                            modifier = Modifier.padding(top = 5.dp),
                            color = PlayerAccent,
                            fontSize = 10.sp,
                            letterSpacing = 1.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                }
                ActionIcon(
                    type = IconType.Heart,
                    modifier = Modifier.graphicsLayer {
                        scaleX = likeScale.value
                        scaleY = likeScale.value
                    },
                    label = if (isLiked) "Unlike track" else "Like track",
                    onClick = {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggleLike()
                    },
                    iconColor = PlayerAccent,
                    size = 48.dp,
                    filled = isLiked,
                    enabled = track != null,
                )
            }
            val currentLocalTrack = track?.localTrack
            val currentUri = currentLocalTrack?.uri
            val isLocalFileNow = currentUri?.scheme == "content" || currentUri?.scheme == "file"
            val isYouTubeSource = currentUri?.host?.contains("googlevideo.com") == true
            val addonSourceId = currentLocalTrack?.addonSourceId ?: currentLocalTrack?.pendingAddonSourceId
            val onlineSourceName = when {
                currentUri == null || isLocalFileNow -> null
                isYouTubeSource -> "YouTube Music"
                addonSourceId == "builtin:monochrome" -> "Monochrome"
                addonSourceId == "builtin:qobuz" || addonSourceId == "builtin:qobuzdl" -> "Qobuz Hi-Fi"
                addonSourceId != null -> "Online source"
                currentUri.scheme == "http" || currentUri.scheme == "https" -> "Online source"
                else -> null
            }
            val formatLabel = currentFormat?.takeIf { it.isNotBlank() }
            val enhancing = enhanceState == AudioFidelity.ENHANCE_ENHANCING
            // The matrix: after enhancing lands on Qobuz or Monochrome, show
            // the online source and its format (e.g. "Qobuz Hi-Fi • FLAC •
            // 24-bit • 48 kHz • 2.0").
            val sourceChipText = when {
                onlineSourceName == null -> null
                formatLabel != null -> "$onlineSourceName • $formatLabel"
                else -> onlineSourceName
            }
            // Reserved height: the chip appearing during "Enhancing Music"
            // must never push the transport buttons up or down.
            val chipKey = when {
                enhancing && active -> "enhancing"
                sourceChipText != null -> sourceChipText
                else -> null
            }
            Box(
                modifier = Modifier.fillMaxWidth().padding(top = 18.dp).height(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(
                    targetState = chipKey,
                    transitionSpec = {
                        if (reduceMotion) {
                            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        } else {
                            (fadeIn(motionEnterTween(180)) +
                                scaleIn(initialScale = 0.96f, animationSpec = motionEnterTween(180))) togetherWith
                                (fadeOut(motionExitTween(140)) +
                                    scaleOut(targetScale = 0.96f, animationSpec = motionExitTween(140)))
                        }.using(SizeTransform(clip = false))
                    },
                    label = "source chip",
                ) { chip ->
                if (chip == "enhancing") {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        PlayerForeground.copy(alpha = 0.20f),
                                        PlayerForeground.copy(alpha = 0.08f),
                                    ),
                                ),
                            )
                            .border(1.dp, PlayerForeground.copy(alpha = 0.20f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        MeloIcon(IconType.Disc, Modifier.size(14.dp), PlayerAccent)
                        // Lightweight alpha shimmer; this transition only
                        // exists while the player screen is composed.
                        val shimmer = rememberInfiniteTransition(label = "enhance shimmer")
                            .animateFloat(
                                initialValue = 0.55f,
                                targetValue = 1f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(900),
                                    repeatMode = RepeatMode.Reverse,
                                ),
                                label = "shimmer alpha",
                            )
                        Text(
                            "Enhancing Music",
                            modifier = Modifier.graphicsLayer { alpha = shimmer.value },
                            color = PlayerForeground.copy(alpha = 0.88f),
                            fontSize = 10.sp,
                            letterSpacing = 0.8.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                } else if (chip != null) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        PlayerForeground.copy(alpha = 0.20f),
                                        PlayerForeground.copy(alpha = 0.08f),
                                    ),
                                ),
                            )
                            .border(1.dp, PlayerForeground.copy(alpha = 0.20f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        MeloIcon(IconType.Disc, Modifier.size(14.dp), PlayerAccent)
                        Text(
                            chip,
                            modifier = Modifier.widthIn(max = 300.dp),
                            color = PlayerForeground.copy(alpha = 0.88f),
                            fontSize = 10.sp,
                            letterSpacing = 0.8.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                }
            }
            Spacer(Modifier.height(26.dp))
            // Only this section reads the position state, so the 400ms ticks
            // recompose just the progress bar + time labels, not the whole screen.
            PlaybackProgressSection(
                positionState = positionState,
                durationMs = durationMs,
                progressColor = PlayerAccent,
                trackColor = PlayerForeground.copy(alpha = 0.22f),
                mutedColor = PlayerMuted,
                onSeekFraction = { fraction -> onSeek((durationMs * fraction).toLong()) },
            )
            playerError?.let {
                Text(it, modifier = Modifier.padding(top = 8.dp), color = PlayerForeground, fontSize = 12.sp)
            }

            playerActionMessage?.let {
                Text(it, modifier = Modifier.padding(top = 8.dp), color = PlayerForeground, fontSize = 12.sp)
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 20.dp, start = 4.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                ActionIcon(
                    IconType.Shuffle,
                    "Smart Shuffle",
                    onToggleShuffle,
                    iconColor = if (shuffleEnabled) PlayerAccent else PlayerForeground.copy(alpha = 0.76f),
                    fill = if (shuffleEnabled) PlayerForeground.copy(alpha = 0.12f) else Color.Transparent,
                )
                ActionIcon(
                    IconType.Previous,
                    "Previous track",
                    onPrevious,
                    iconColor = PlayerForeground,
                    enabled = track != null,
                )
                ActionIcon(
                    type = if (isPlaying) IconType.Pause else IconType.Play,
                    label = if (isPlaying) "Pause" else "Play",
                    onClick = {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                        onPlayPause()
                    },
                    modifier = Modifier.shadow(
                        elevation = 18.dp,
                        shape = CircleShape,
                        ambientColor = PlayerAccent,
                        spotColor = PlayerAccent,
                    ),
                    fill = PlayerAccent,
                    iconColor = palette.onAccent,
                    size = 72.dp,
                    enabled = track != null,
                )
                ActionIcon(
                    IconType.Next,
                    "Next track",
                    onNext,
                    iconColor = PlayerForeground,
                    enabled = track != null,
                )
                ActionIcon(
                    IconType.Repeat,
                    "Toggle repeat",
                    onToggleRepeat,
                    iconColor = if (repeatEnabled) PlayerAccent else PlayerForeground,
                    fill = if (repeatEnabled) PlayerForeground.copy(alpha = 0.12f) else Color.Transparent,
                )
            }
            Spacer(Modifier.height(28.dp))
        }
        // Swipe down on the poster (below the top bar) minimizes the player;
        // swipe left/right on it skips to the next/previous track.
        var posterDrag by remember { mutableFloatStateOf(0f) }
        if (!showLyrics || lyricsData?.synced == true) Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = 72.dp)
                .fillMaxWidth()
                .height((posterSpace - 72.dp).coerceAtLeast(0.dp))
                .background(Color.Transparent)
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (posterDrag > 140f) requestClose()
                            posterDrag = 0f
                        },
                        onDragCancel = { posterDrag = 0f },
                    ) { change, dragAmount ->
                        if (dragAmount > 0f) {
                            change.consume()
                            posterDrag += dragAmount
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            when {
                                posterSwipeX < -120f -> onNext()
                                posterSwipeX > 120f -> onPrevious()
                            }
                            posterSwipeX = 0f
                        },
                        onDragCancel = { posterSwipeX = 0f },
                    ) { change, dragAmount ->
                        change.consume()
                        posterSwipeX = (posterSwipeX + dragAmount).coerceIn(-180f, 180f)
                    }
                },
        )
    }

    val menuScrimAlpha by animateFloatAsState(
        targetValue = if (showPlayerMenu) 1f else 0f,
        animationSpec = tween(if (reduceMotion) 0 else 180, easing = MotionStandardEasing),
        label = "menu scrim",
    )
    if (showPlayerMenu) {
        val menuUri = track?.localTrack?.uri
        val menuCanSwitch = track != null &&
            (menuUri?.scheme == "http" || menuUri?.scheme == "https")
        val menuIsYouTube = menuUri?.host?.contains("googlevideo.com") == true
        val sheetShape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier.fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable { showPlayerMenu = false },
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .clip(sheetShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                uiPalette.surface,
                                uiPalette.surface.mixedWith(uiPalette.background, 0.6f),
                            ),
                        ),
                    )
                    .border(1.dp, uiPalette.rule.copy(alpha = 0.9f), sheetShape)
                    .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
            ) {
                Box(
                    Modifier.align(Alignment.CenterHorizontally)
                        .width(42.dp).height(4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(uiPalette.rule),
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "NOW PLAYING",
                            color = Muted,
                            fontSize = 10.sp,
                            letterSpacing = 1.4.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "Player options",
                            modifier = Modifier.padding(top = 2.dp),
                            color = Ink,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = BricolageGrotesque,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Brush.verticalGradient(listOf(Lime, LimeDeep)))
                            .clickable { showPlayerMenu = false }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Text(
                            "DONE",
                            color = Color(0xFF111111),
                            fontSize = 11.sp,
                            letterSpacing = 0.8.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PlayerOptionTile(
                        icon = IconType.Lyrics,
                        title = "Lyrics",
                        subtitle = if (showLyrics) "Lyrics are shown on the player" else "Show synced lyrics on the player",
                        badge = if (showLyrics) "ON" else "OFF",
                        active = showLyrics,
                    ) {
                        showLyrics = !showLyrics
                        showPlayerMenu = false
                    }
                    PlayerOptionTile(
                        icon = IconType.Queue,
                        title = "Queue",
                        subtitle = when (queue.size) {
                            0 -> "No songs in line yet"
                            1 -> "1 song in line"
                            else -> "${queue.size} songs in line"
                        },
                        badge = "OPEN",
                        active = false,
                    ) {
                        showPlayerMenu = false
                        showQueue = true
                    }
                    PlayerOptionTile(
                        icon = IconType.Settings,
                        title = "Source & Audio",
                        subtitle = "Source, format, decoder and output device",
                        badge = when {
                            !menuCanSwitch -> "OFFLINE"
                            menuIsYouTube -> "YOUTUBE"
                            else -> "FLAC"
                        },
                        active = menuCanSwitch && !menuIsYouTube,
                    ) {
                        showPlayerMenu = false
                        showInfoDialog = true
                    }
                }
            }
        }
    }


    if (showQueue) {
        Dialog(onDismissRequest = { showQueue = false }) {
            val queueShape = RoundedCornerShape(28.dp)
            Surface(
                modifier = Modifier.fillMaxWidth().heightIn(max = 660.dp),
                shape = queueShape,
                color = uiPalette.surface,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    uiPalette.surface,
                                    uiPalette.surface.mixedWith(uiPalette.background, 0.55f),
                                ),
                            ),
                        )
                        .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 14.dp),
                ) {
                    Box(
                        Modifier.align(Alignment.CenterHorizontally)
                            .width(42.dp).height(4.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(uiPalette.rule),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "UP NEXT",
                                color = Muted,
                                fontSize = 10.sp,
                                letterSpacing = 1.4.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(top = 2.dp),
                            ) {
                                Text(
                                    "Queue",
                                    color = Ink,
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = BricolageGrotesque,
                                )
                                if (queue.isNotEmpty()) {
                                    Text(
                                        "${queue.size} ${if (queue.size == 1) "song" else "songs"}",
                                        modifier = Modifier.padding(start = 10.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(Lime.copy(alpha = 0.18f))
                                            .border(1.dp, LimeDeep.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                                            .padding(horizontal = 9.dp, vertical = 4.dp),
                                        color = Ink,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(Brush.verticalGradient(listOf(Lime, LimeDeep)))
                                .clickable { showQueue = false }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            Text(
                                "DONE",
                                color = Color(0xFF111111),
                                fontSize = 11.sp,
                                letterSpacing = 0.8.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    if (queue.isEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(top = 26.dp, bottom = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(18.dp))
                                    .background(uiPalette.background)
                                    .border(1.dp, uiPalette.rule, RoundedCornerShape(18.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                MeloIcon(IconType.Queue, Modifier.size(26.dp), Muted)
                            }
                            Text(
                                "Queue is empty",
                                modifier = Modifier.padding(top = 12.dp),
                                color = Ink,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                "Songs you play next will show up here.",
                                modifier = Modifier.padding(top = 4.dp),
                                color = Muted,
                                fontSize = 12.sp,
                            )
                        }
                    } else {
                        Box(
                            Modifier.fillMaxWidth().padding(top = 14.dp)
                                .height(1.dp).background(uiPalette.rule.copy(alpha = 0.8f)),
                        )
                        val queueListState = rememberLazyListState()
                        var draggingIndex by remember { mutableStateOf<Int?>(null) }
                        var dragOffsetY by remember { mutableFloatStateOf(0f) }
                        val queueDensity = LocalDensity.current
                        LazyColumn(
                            state = queueListState,
                            modifier = Modifier.fillMaxWidth().heightIn(max = 540.dp).padding(top = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            itemsIndexed(queue, key = { index, item -> "q-${item.id}-$index" }) { index, item ->
                                val isDragging = draggingIndex == index
                                SwipeToDismissBox(
                                    state = rememberSwipeToDismissBoxState(
                                        confirmValueChange = { value ->
                                            if (value == SwipeToDismissBoxValue.EndToStart) {
                                                onRemoveQueueItem(index)
                                                true
                                            } else {
                                                false
                                            }
                                        },
                                    ),
                                    backgroundContent = {
                                        Box(
                                            Modifier.fillMaxSize()
                                                .clip(RoundedCornerShape(18.dp))
                                                .background(
                                                    Brush.horizontalGradient(
                                                        listOf(Color(0xFF6E1F14), Color(0xFFB33725)),
                                                    ),
                                                )
                                                .padding(horizontal = 18.dp),
                                            contentAlignment = Alignment.CenterEnd,
                                        ) {
                                            Text(
                                                "REMOVE",
                                                color = Color.White,
                                                fontSize = 10.sp,
                                                letterSpacing = 0.9.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = DmSans,
                                            )
                                        }
                                    },
                                ) {
                                    val isCurrent = item.id == track?.id
                                    val rowShape = RoundedCornerShape(18.dp)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .then(
                                                if (isDragging) {
                                                    Modifier.offset { IntOffset(0, dragOffsetY.roundToInt()) }
                                                } else {
                                                    Modifier
                                                },
                                            )
                                            .heightIn(min = 62.dp)
                                            .clip(rowShape)
                                            .background(
                                                when {
                                                    isDragging -> Brush.verticalGradient(
                                                        listOf(Color(0xFF2A2A25), Color(0xFF161614)),
                                                    )
                                                    isCurrent -> Brush.verticalGradient(
                                                        listOf(
                                                            // Opaque so the swipe "REMOVE" backdrop never shows through.
                                                            uiPalette.background.mixedWith(Lime, 0.16f),
                                                            uiPalette.surface.mixedWith(uiPalette.background, 0.4f),
                                                        ),
                                                    )
                                                    else -> Brush.verticalGradient(
                                                        listOf(
                                                            uiPalette.background,
                                                            uiPalette.surface.mixedWith(uiPalette.background, 0.6f),
                                                        ),
                                                    )
                                                },
                                            )
                                            .border(
                                                1.dp,
                                                if (isCurrent) LimeDeep.copy(alpha = 0.6f) else uiPalette.rule.copy(alpha = 0.9f),
                                                rowShape,
                                            )
                                            .clickable {
                                                onPlayQueueTrack(item)
                                                showQueue = false
                                            }
                                            .pointerInput(index) {
                                                detectDragGesturesAfterLongPress(
                                                    onDragStart = {
                                                        draggingIndex = index
                                                        dragOffsetY = 0f
                                                    },
                                                    onDragEnd = {
                                                        val from = draggingIndex
                                                        if (from != null) {
                                                            val itemHeightPx = queueListState.layoutInfo.visibleItemsInfo
                                                                .firstOrNull { it.index == from }?.size?.toFloat()
                                                                ?: with(queueDensity) { 72.dp.toPx() }
                                                            val target = (from + (dragOffsetY / itemHeightPx).roundToInt())
                                                                .coerceIn(0, queue.lastIndex)
                                                            if (target != from) onMoveQueueItem(from, target)
                                                        }
                                                        draggingIndex = null
                                                        dragOffsetY = 0f
                                                    },
                                                    onDragCancel = {
                                                        draggingIndex = null
                                                        dragOffsetY = 0f
                                                    },
                                                    onDrag = { change, dragAmount ->
                                                        change.consume()
                                                        dragOffsetY += dragAmount.y
                                                    },
                                                )
                                            }
                                            .padding(horizontal = 8.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        GeometricCover(
                                            index = item.id.hashCode().and(Int.MAX_VALUE),
                                            modifier = Modifier.size(46.dp),
                                            shape = RoundedCornerShape(14.dp),
                                            artwork = item.artwork,
                                        )
                                        Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    item.title,
                                                    modifier = Modifier.weight(1f),
                                                    color = Ink,
                                                    fontSize = 14.sp,
                                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                                                    fontFamily = DmSans,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                if (isCurrent) {
                                                    Text(
                                                        "PLAYING",
                                                        modifier = Modifier.padding(start = 6.dp)
                                                            .clip(RoundedCornerShape(999.dp))
                                                            .background(Brush.verticalGradient(listOf(Lime, LimeDeep)))
                                                            .padding(horizontal = 7.dp, vertical = 2.dp),
                                                        color = Color(0xFF111111),
                                                        fontSize = 8.sp,
                                                        letterSpacing = 0.8.sp,
                                                        fontWeight = FontWeight.Bold,
                                                    )
                                                }
                                            }
                                            Text(
                                                item.artist,
                                                modifier = Modifier.padding(top = 2.dp),
                                                color = Muted,
                                                fontSize = 12.sp,
                                                fontFamily = DmSans,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        if (item.durationMs > 0) {
                                            Text(
                                                formatTime(item.durationMs),
                                                color = Muted,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                modifier = Modifier.padding(start = 8.dp),
                                            )
                                        }
                                        Box(
                                            modifier = Modifier.size(34.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text("≡", color = Muted, fontSize = 20.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showInfoDialog) {
        PlayerInfoDialog(track, onSwitchSource) { showInfoDialog = false }
    }
}

@Composable
private fun PlayerOptionTile(
    icon: IconType,
    title: String,
    subtitle: String,
    badge: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalMeloPalette.current
    val press = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = Modifier.fillMaxWidth()
            .pressScale(press)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(palette.background, palette.surface.mixedWith(palette.background, 0.5f)),
                ),
            )
            .border(
                1.dp,
                if (active) LimeDeep.copy(alpha = 0.6f) else palette.rule.copy(alpha = 0.9f),
                shape,
            )
            .clickable(interactionSource = press, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(42.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    if (active) {
                        Brush.verticalGradient(listOf(Lime, LimeDeep))
                    } else {
                        Brush.verticalGradient(
                            listOf(palette.surface, palette.surface.mixedWith(palette.background, 0.35f)),
                        )
                    },
                )
                .border(
                    1.dp,
                    if (active) LimeDeep else palette.rule,
                    RoundedCornerShape(14.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            MeloIcon(icon, Modifier.size(21.dp), if (active) Color(0xFF111111) else palette.foreground)
        }
        Column(modifier = Modifier.weight(1f).padding(start = 12.dp, end = 10.dp)) {
            Text(
                title,
                color = palette.foreground,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = DmSans,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    subtitle,
                    modifier = Modifier.padding(top = 2.dp),
                    color = palette.muted,
                    fontSize = 11.sp,
                    fontFamily = DmSans,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (badge.isNotBlank()) {
            Text(
                badge,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (active) Lime.copy(alpha = 0.2f) else palette.surface)
                    .border(
                        1.dp,
                        if (active) LimeDeep.copy(alpha = 0.6f) else palette.rule,
                        RoundedCornerShape(999.dp),
                    )
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                color = palette.foreground,
                fontSize = 10.sp,
                letterSpacing = 0.6.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Text(
            "›",
            color = palette.muted,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 6.dp),
        )
    }
}

@Composable
private fun PlayerInfoBox(title: String, content: @Composable () -> Unit) {
    val palette = LocalMeloPalette.current
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(palette.background)
            .border(1.dp, palette.rule, RoundedCornerShape(16.dp))
            .padding(16.dp),
    ) {
        AudioInfoHeader(title)
        content()
    }
}

/** FLAC/DAC audio settings, moved out of Settings into the player (⋮ menu). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AudioFidelityControlsSection() {
    val palette = LocalMeloPalette.current
    val Ink = palette.foreground
    val Muted = palette.muted
    val Rule = palette.rule
    val context = LocalContext.current
    val fidelityPrefs = remember {
        context.getSharedPreferences(AudioFidelity.PREFS_NAME, android.content.Context.MODE_PRIVATE)
    }
    var eqPreset by remember {
        mutableStateOf(fidelityPrefs.getString(AudioFidelity.KEY_EQ_PRESET, "Flat") ?: "Flat")
    }
    var bassBoost by remember {
        mutableFloatStateOf(fidelityPrefs.getInt(AudioFidelity.KEY_BASS_BOOST, 0).toFloat())
    }
    val audioManager = remember {
        context.getSystemService(android.content.Context.AUDIO_SERVICE) as AudioManager
    }
    var outputDevices by remember { mutableStateOf(audioManager.outputDevices()) }
    var selectedDeviceType by remember {
        mutableIntStateOf(fidelityPrefs.getInt(AudioFidelity.KEY_OUTPUT_DEVICE_TYPE, -1))
    }
    var selectedDeviceName by remember {
        mutableStateOf(fidelityPrefs.getString(AudioFidelity.KEY_OUTPUT_DEVICE_NAME, null))
    }
    var outputMode by remember {
        mutableStateOf(fidelityPrefs.getString(AudioFidelity.KEY_OUTPUT_MODE, "standard") ?: "standard")
    }
    var showDevicePicker by remember { mutableStateOf(false) }
    var showModePicker by remember { mutableStateOf(false) }
    var showMatrix by remember { mutableStateOf(false) }
    DisposableEffect(audioManager) {
        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
                outputDevices = audioManager.outputDevices()
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
                outputDevices = audioManager.outputDevices()
            }
        }
        audioManager.registerAudioDeviceCallback(callback, null)
        onDispose { audioManager.unregisterAudioDeviceCallback(callback) }
    }

    fun selectOutputDevice(device: AudioDeviceInfo?) {
        selectedDeviceType = device?.type ?: -1
        selectedDeviceName = device?.productName?.toString()
        // Picking a specific device forces it ("exact" mode); picking
        // System default returns to auto-detect ("standard" mode).
        outputMode = if (device == null) "standard" else "exact"
        val editor = fidelityPrefs.edit()
            .putInt(AudioFidelity.KEY_OUTPUT_DEVICE_TYPE, selectedDeviceType)
            .putString(AudioFidelity.KEY_OUTPUT_MODE, outputMode)
        if (selectedDeviceName != null) {
            editor.putString(AudioFidelity.KEY_OUTPUT_DEVICE_NAME, selectedDeviceName)
        } else {
            editor.remove(AudioFidelity.KEY_OUTPUT_DEVICE_NAME)
        }
        editor.apply()
        showDevicePicker = false
    }

    val selectedDeviceLabel = if (selectedDeviceType < 0) {
        "System default"
    } else {
        outputDevices.firstOrNull { device ->
            device.type == selectedDeviceType &&
                (selectedDeviceName == null || device.productName?.toString() == selectedDeviceName)
        }?.let(::audioDeviceLabel) ?: "Selected device (not connected)"
    }

    val selectedModeLabel = outputModeOptions.firstOrNull { it.value == outputMode }?.label ?: "Standard"

    MeloCardBox {
        Column {
                // Header strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.size(42.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Brush.verticalGradient(listOf(Lime, LimeDeep)))
                            .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        MeloIcon(IconType.Settings, Modifier.size(20.dp), Ink)
                    }
                    Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(
                            "Sound & output",
                            color = Ink,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = DmSans,
                        )
                        Text(
                            "Equalizer, bass boost and output routing",
                            modifier = Modifier.padding(top = 2.dp),
                            color = Muted,
                            fontSize = 11.sp,
                            fontFamily = DmSans,
                        )
                    }
                    Text(
                        selectedModeLabel.uppercase(),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.surface)
                            .border(1.dp, Rule, RoundedCornerShape(999.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        color = Ink,
                        fontSize = 9.sp,
                        letterSpacing = 1.1.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Box(
                    Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 16.dp)
                        .height(1.dp).background(Rule),
                )

                // Equalizer
                Column(
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Equalizer",
                            modifier = Modifier.weight(1f),
                            color = Ink,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = DmSans,
                        )
                        Text(
                            eqPreset,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (eqPreset == "Flat") palette.surface else Lime.copy(alpha = 0.20f))
                                .border(
                                    1.dp,
                                    if (eqPreset == "Flat") Rule else LimeDeep.copy(alpha = 0.7f),
                                    RoundedCornerShape(999.dp),
                                )
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            color = Ink,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AudioFidelity.PRESETS.forEach { preset ->
                            val selected = eqPreset == preset
                            val press = remember { MutableInteractionSource() }
                            val chipShape = RoundedCornerShape(18.dp)
                            Box(
                                modifier = Modifier
                                    .pressScale(press)
                                    .clip(chipShape)
                                    .background(
                                        if (selected) {
                                            Brush.verticalGradient(listOf(Lime, LimeDeep))
                                        } else {
                                            Brush.verticalGradient(
                                                listOf(
                                                    palette.surface,
                                                    palette.surface.mixedWith(palette.background, 0.32f),
                                                ),
                                            )
                                        },
                                    )
                                    .border(1.dp, if (selected) LimeDeep else Rule, chipShape)
                                    .clickable(interactionSource = press, indication = null) {
                                        eqPreset = preset
                                        fidelityPrefs.edit().putString(AudioFidelity.KEY_EQ_PRESET, preset).apply()
                                    }
                                    .padding(horizontal = 16.dp, vertical = 9.dp),
                            ) {
                                Text(
                                    preset,
                                    color = if (selected) Color(0xFF111111) else Ink,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                    fontFamily = DmSans,
                                )
                            }
                        }
                    }
                }

                // Bass boost
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Bass boost",
                            modifier = Modifier.weight(1f),
                            color = Ink,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = DmSans,
                        )
                        Text(
                            "${bassBoost.roundToInt()}%",
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(palette.surface)
                                .border(1.dp, Rule, RoundedCornerShape(999.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            color = Ink,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Slider(
                        value = bassBoost,
                        onValueChange = { value ->
                            bassBoost = value
                            fidelityPrefs.edit().putInt(AudioFidelity.KEY_BASS_BOOST, value.roundToInt()).apply()
                        },
                        modifier = Modifier.padding(top = 4.dp),
                        valueRange = 0f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = LimeDeep,
                            activeTrackColor = LimeDeep,
                            inactiveTrackColor = Rule,
                        ),
                        thumb = {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(Brush.verticalGradient(listOf(Lime, LimeDeep)))
                                    .border(2.dp, palette.background, CircleShape),
                            )
                        },
                    )
                }

                Box(
                    Modifier.fillMaxWidth().padding(top = 12.dp)
                        .height(1.dp).background(Rule),
                )

                // Output device
                FidelityOptionRow(
                    title = "Output device",
                    subtitle = selectedDeviceLabel,
                    trailing = "CHANGE",
                ) { showDevicePicker = true }

                // Output mode
                FidelityOptionRow(
                    title = "Output mode",
                    subtitle = selectedModeLabel,
                    trailing = "CHANGE",
                ) { showModePicker = true }

                // Routing matrix
                FidelityOptionRow(
                    title = "How routing is decided",
                    subtitle = "See what each mode does for your output",
                    trailing = "VIEW MATRIX",
                ) { showMatrix = true }

                Text(
                    "Equalizer and bass boost work on the phone speaker only. They turn off on USB DAC, earphones and Bluetooth to keep the sound clean. Output mode applies right away.",
                    modifier = Modifier.padding(top = 12.dp),
                    color = Muted,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                )
        }
    }

    if (showDevicePicker) {
        Dialog(onDismissRequest = { showDevicePicker = false }) {
            Surface(
                modifier = Modifier.fillMaxWidth().heightIn(max = 640.dp),
                shape = RoundedCornerShape(24.dp),
                color = palette.surface.copy(alpha = 1f),
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        "Output device",
                        color = Ink,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = DmSans,
                    )
                    Text(
                        "Force a USB DAC, headphones, or Bluetooth output. USB DACs also route automatically when connected.",
                        modifier = Modifier.padding(top = 6.dp),
                        color = Muted,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                    )
                    Column(
                        modifier = Modifier.fillMaxWidth()
                            .padding(top = 16.dp)
                            .heightIn(max = 420.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutputDeviceRow(
                            label = "System default",
                            subtitle = "Let Android choose",
                            selected = selectedDeviceType < 0,
                            onClick = { selectOutputDevice(null) },
                        )
                        outputDevices.forEach { device ->
                            OutputDeviceRow(
                                label = audioDeviceLabel(device),
                                subtitle = when (device.type) {
                                    AudioDeviceInfo.TYPE_USB_DEVICE,
                                    AudioDeviceInfo.TYPE_USB_HEADSET -> "USB audio (DAC)"
                                    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                                    AudioDeviceInfo.TYPE_BLE_HEADSET,
                                    AudioDeviceInfo.TYPE_BLE_SPEAKER -> "Bluetooth"
                                    else -> null
                                },
                                selected = device.type == selectedDeviceType &&
                                    device.productName?.toString() == selectedDeviceName,
                                onClick = { selectOutputDevice(device) },
                            )
                        }
                        if (outputDevices.isEmpty()) {
                            Text(
                                "No output devices detected.",
                                color = Muted,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(vertical = 12.dp),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        Box(
                            modifier = Modifier.size(56.dp).clickable { showDevicePicker = false },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("DONE", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (showModePicker) {
        Dialog(onDismissRequest = { showModePicker = false }) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = palette.surface.copy(alpha = 1f),
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        "Output mode",
                        color = Ink,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = DmSans,
                    )
                    Text(
                        "Modes choose how the sound is routed. All of them use the Android mixer to keep the correct speed and clean sound. Changes apply right away.",
                        modifier = Modifier.padding(top = 6.dp),
                        color = Muted,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                    )
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        outputModeOptions.forEach { option ->
                            OutputDeviceRow(
                                label = option.label,
                                subtitle = option.description,
                                selected = outputMode == option.value,
                                onClick = {
                                    outputMode = option.value
                                    fidelityPrefs.edit()
                                        .putString(AudioFidelity.KEY_OUTPUT_MODE, option.value)
                                        .apply()
                                    showModePicker = false
                                },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        Box(
                            modifier = Modifier.size(56.dp).clickable { showModePicker = false },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("DONE", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (showMatrix) {
        val usbConnected = outputDevices.any {
            it.type == AudioDeviceInfo.TYPE_USB_DEVICE || it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }
        val wiredConnected = outputDevices.any {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET
        }
        val activeCategory = when {
            usbConnected -> "USB DAC connected"
            wiredConnected -> "Wired headphones"
            else -> "Bluetooth, speaker, HDMI, other"
        }
        val activeModeLabel = outputModeOptions.firstOrNull { it.value == outputMode }?.label ?: "Standard"
        val matrixRows = listOf(
            Triple("USB DAC connected", "USB DAC", "Mixer to the DAC (correct DAC speed)"),
            Triple("USB DAC connected", "Exact", "Mixer to the picked device"),
            Triple("USB DAC connected", "Standard", "Android mixer (may resample)"),
            Triple("Wired headphones", "Any", "Android mixer"),
            Triple("Bluetooth, speaker, HDMI, other", "Any", "Android mixer"),
        )
        Dialog(onDismissRequest = { showMatrix = false }) {
            Surface(
                modifier = Modifier.fillMaxWidth().heightIn(max = 640.dp),
                shape = RoundedCornerShape(24.dp),
                color = palette.surface.copy(alpha = 1f),
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        "Output matrix",
                        color = Ink,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = DmSans,
                    )
                    Text(
                        "All modes use the Android mixer so sample rate converts correctly and USB DACs keep the correct speed. Exact and USB DAC only choose the output device.",
                        modifier = Modifier.padding(top = 6.dp),
                        color = Muted,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                    )
                    Column(
                        modifier = Modifier.fillMaxWidth()
                            .padding(top = 16.dp)
                            .heightIn(max = 420.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        matrixRows.forEach { (category, setting, result) ->
                            val highlighted = category == activeCategory &&
                                (setting == activeModeLabel || setting == "Any")
                            val rowShape = RoundedCornerShape(16.dp)
                            val currentLabel = Color(0xFFF6F6F2)
                            Column(
                                modifier = Modifier.fillMaxWidth()
                                    .clip(rowShape)
                                    .background(
                                        if (highlighted) {
                                            Brush.verticalGradient(listOf(Color(0xFF1B1B18), Color(0xFF0C0C0B)))
                                        } else {
                                            Brush.verticalGradient(
                                                listOf(
                                                    palette.background,
                                                    palette.surface.mixedWith(palette.background, 0.55f),
                                                ),
                                            )
                                        },
                                    )
                                    .border(1.dp, if (highlighted) LimeDeep else Rule, rowShape)
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        category,
                                        modifier = Modifier.weight(1f),
                                        color = if (highlighted) currentLabel else Ink,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    if (highlighted) {
                                        Text(
                                            "CURRENT",
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(Brush.verticalGradient(listOf(Lime, LimeDeep)))
                                                .padding(horizontal = 8.dp, vertical = 3.dp),
                                            color = Color(0xFF111111),
                                            fontSize = 8.sp,
                                            letterSpacing = 0.9.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                                Text(
                                    "Setting: $setting",
                                    modifier = Modifier.padding(top = 3.dp),
                                    color = if (highlighted) currentLabel.copy(alpha = 0.72f) else Muted,
                                    fontSize = 11.sp,
                                )
                                Text(
                                    result,
                                    modifier = Modifier.padding(top = 4.dp),
                                    color = if (highlighted) Lime else Ink,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                    Text(
                        "True Direct USB bypass and AAudio exclusive paths need a native USB driver, which this player doesn't include; every mode uses the Android mixer.",
                        modifier = Modifier.padding(top = 12.dp),
                        color = Muted,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        Box(
                            modifier = Modifier.size(56.dp).clickable { showMatrix = false },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("DONE", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceSegmentButton(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val palette = LocalMeloPalette.current
    Box(
        modifier = modifier.heightIn(min = 48.dp)
            .clip(RoundedCornerShape(MeloRadius.md))
            .background(if (selected) Lime else palette.surface)
            .border(
                1.dp,
                if (selected) Lime else palette.rule,
                RoundedCornerShape(MeloRadius.md),
            )
            .clickable(onClick = onClick)
            .padding(vertical = MeloSpacing.md),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = if (selected) Ink else palette.foreground,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = DmSans,
        )
    }
}

/** Live decoder/DSP/output-device information, moved out of Settings. */
@Composable
private fun PlayerInfoDialog(
    track: PlaybackTrack?,
    onSwitchSource: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalMeloPalette.current
    val Ink = palette.foreground
    val Muted = palette.muted
    val context = LocalContext.current
    val fidelityPrefs = remember {
        context.getSharedPreferences(AudioFidelity.PREFS_NAME, android.content.Context.MODE_PRIVATE)
    }
    var sourceConfigs by remember { mutableStateOf<List<AddonConfig>>(emptyList()) }
    LaunchedEffect(Unit) {
        sourceConfigs = withContext(Dispatchers.IO) { AddonClient.loadConfigs(context) }
    }
    val dialogScope = rememberCoroutineScope()
    var showAddSource by remember { mutableStateOf(false) }
    var newSourceUrl by remember { mutableStateOf("") }
    var addingSource by remember { mutableStateOf(false) }
    var addSourceError by remember { mutableStateOf<String?>(null) }
    var addSourceMessage by remember { mutableStateOf<String?>(null) }
        var audioInfo by remember { mutableStateOf(readAudioInfo(fidelityPrefs)) }
    var formatLabel by remember {
        mutableStateOf(fidelityPrefs.getString(AudioFidelity.KEY_CURRENT_FORMAT, null).orEmpty())
    }
    DisposableEffect(fidelityPrefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            audioInfo = readAudioInfo(fidelityPrefs)
            formatLabel = fidelityPrefs.getString(AudioFidelity.KEY_CURRENT_FORMAT, null).orEmpty()
        }
        fidelityPrefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { fidelityPrefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val audioManager = remember {
        context.getSystemService(android.content.Context.AUDIO_SERVICE) as AudioManager
    }
    var outputDevices by remember { mutableStateOf(audioManager.outputDevices()) }
    DisposableEffect(audioManager) {
        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
                outputDevices = audioManager.outputDevices()
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
                outputDevices = audioManager.outputDevices()
            }
        }
        audioManager.registerAudioDeviceCallback(callback, null)
        onDispose { audioManager.unregisterAudioDeviceCallback(callback) }
    }
    val selectedDeviceType = remember {
        fidelityPrefs.getInt(AudioFidelity.KEY_OUTPUT_DEVICE_TYPE, -1)
    }
    val selectedDeviceName = remember {
        fidelityPrefs.getString(AudioFidelity.KEY_OUTPUT_DEVICE_NAME, null)
    }

    val displayRate = audioInfo.outputRate.takeIf { it > 0 } ?: audioInfo.inputRate
    val displayDevice = outputDevices.firstOrNull { device ->
        device.type == selectedDeviceType &&
            (selectedDeviceName == null || device.productName?.toString() == selectedDeviceName)
    } ?: outputDevices.firstOrNull {
        it.type == AudioDeviceInfo.TYPE_USB_DEVICE || it.type == AudioDeviceInfo.TYPE_USB_HEADSET
    } ?: outputDevices.firstOrNull {
        it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET
    } ?: outputDevices.firstOrNull {
        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
            it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
            it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER
    } ?: outputDevices.firstOrNull { it.type == AudioDeviceInfo.TYPE_HDMI }
        ?: outputDevices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
    val isUsbDevice = displayDevice?.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
        displayDevice?.type == AudioDeviceInfo.TYPE_USB_HEADSET
    val bufferText = "${AudioFidelity.LOAD_MIN_BUFFER_MS}–${AudioFidelity.LOAD_MAX_BUFFER_MS} ms"
    val bitExactText = when {
        audioInfo.inputEncoding <= 0 || audioInfo.outputEncoding <= 0 -> "—"
        audioInfo.inputEncoding == audioInfo.outputEncoding ->
            "Yes (${encodingLabel(audioInfo.outputEncoding)} → ${encodingLabel(audioInfo.outputEncoding)})"
        else -> "No (${encodingLabel(audioInfo.inputEncoding)} → ${encodingLabel(audioInfo.outputEncoding)})"
    }

        Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.88f),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = palette.surface.copy(alpha = 1f),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(44.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.rule),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "SOURCE & AUDIO",
                                color = palette.muted,
                                fontSize = 10.sp,
                                letterSpacing = 1.4.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "Source & Audio",
                                modifier = Modifier.padding(top = 2.dp),
                                color = Ink,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = DmSans,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(Brush.verticalGradient(listOf(Lime, LimeDeep)))
                                .clickable(onClick = onDismiss)
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            Text(
                                "DONE",
                                color = Color(0xFF111111),
                                fontSize = 11.sp,
                                letterSpacing = 0.8.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                PlayerInfoBox("SOURCE") {
                    val localTrack = track?.localTrack
                    val uri = localTrack?.uri
                    val isLocalFile = uri?.scheme == "content" || uri?.scheme == "file"
                    val canSwitch = uri?.scheme == "http" || uri?.scheme == "https"
                    val isYouTube = uri?.host?.contains("googlevideo.com") == true
                    val currentAddonId = localTrack?.addonSourceId
                        ?: localTrack?.pendingAddonSourceId
                    if (canSwitch) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(bottom = MeloSpacing.md),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SourceSegmentButton(
                                text = "YouTube Music",
                                selected = isYouTube,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                onSwitchSource("yt")
                                onDismiss()
                            }
                            sourceConfigs.filter { it.enabled }.forEach { config ->
                                SourceSegmentButton(
                                    text = config.name,
                                    selected = !isYouTube && currentAddonId == config.id,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    onSwitchSource(config.id)
                                    onDismiss()
                                }
                            }
                            Text(
                                "Automatic enhancing stays on. Pick a source here to switch this song by hand.",
                                color = Muted,
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                            )
                        }
                    }
                    val sourceLabel = when {
                        isLocalFile -> "Local file (offline)"
                        isYouTube -> "YouTube Music"
                        currentAddonId != null ->
                            sourceConfigs.firstOrNull { it.id == currentAddonId }?.name
                                ?: when (currentAddonId) {
                                    "builtin:monochrome" -> "Monochrome"
                                    "builtin:qobuz", "builtin:qobuzdl" -> "Qobuz Hi-Fi"
                                    else -> "Online source"
                                }
                        uri?.scheme == "http" || uri?.scheme == "https" -> "Online source"
                        else -> "—"
                    }
                    AudioInfoRow("Source", sourceLabel)
                    AudioInfoRow("Format", formatLabel.ifBlank { "—" })
                    track?.title?.takeIf { it.isNotBlank() }?.let { AudioInfoRow("Track", it) }
                    run {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "ADD ONLINE SOURCE",
                                modifier = Modifier.weight(1f).clickable {
                                    showAddSource = !showAddSource
                                    addSourceError = null
                                    addSourceMessage = null
                                },
                                color = Ink,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                if (showAddSource) "CLOSE" else "OPEN",
                                modifier = Modifier.clickable { showAddSource = !showAddSource },
                                color = Muted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        if (showAddSource) {
                            androidx.compose.material3.OutlinedTextField(
                                value = newSourceUrl,
                                onValueChange = {
                                    newSourceUrl = it
                                    addSourceError = null
                                },
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                singleLine = true,
                                label = { Text("Online source URL") },
                                isError = addSourceError != null,
                            )
                            addSourceError?.let {
                                Text(
                                    it,
                                    modifier = Modifier.padding(top = 6.dp),
                                    color = Color(0xFF9B2E1E),
                                    fontSize = 11.sp,
                                )
                            }
                            Text(
                                if (addingSource) "ADDING…" else "ADD SOURCE",
                                modifier = Modifier
                                    .padding(top = 8.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Lime)
                                    .clickable(enabled = !addingSource && newSourceUrl.isNotBlank()) {
                                        val url = newSourceUrl
                                        addingSource = true
                                        addSourceError = null
                                        addSourceMessage = null
                                        dialogScope.launch {
                                            AddonClient.addSource(context, url)
                                                .onSuccess { config ->
                                                    sourceConfigs = withContext(Dispatchers.IO) {
                                                        AddonClient.loadConfigs(context)
                                                    }
                                                    addSourceMessage = "Added ${config.name}. It is ready above."
                                                    newSourceUrl = ""
                                                    showAddSource = false
                                                }
                                                .onFailure { error ->
                                                    addSourceError = error.message
                                                        ?: "Couldn't add that online source."
                                                }
                                            addingSource = false
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 9.dp),
                                color = Color(0xFF111111),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        addSourceMessage?.let {
                            Text(
                                it,
                                modifier = Modifier.padding(top = 6.dp),
                                color = Color(0xFF28785F),
                                fontSize = 11.sp,
                            )
                        }
                    }
                    // Add-source stays reachable for local playback too.
                }

                                PlayerInfoBox("DECODER") {
                    AudioInfoRow("Decoder Name", audioInfo.decoderName ?: "—")
                    AudioInfoRow(
                        "Format",
                        encodingLabel(if (audioInfo.inputEncoding > 0) audioInfo.inputEncoding else audioInfo.outputEncoding),
                    )
                }

                PlayerInfoBox("DSP") {
                    AudioInfoRow("PCM Format", encodingLabel(audioInfo.outputEncoding))
                    AudioInfoRow("Sample Rate", sampleRateLabel(displayRate))
                    AudioInfoRow("Gain", "Off")
                    AudioInfoRow("Buffers", bufferText)
                    AudioInfoRow("Output API", "AudioTrack")
                    AudioInfoRow("Bit-exact to AudioTrack", bitExactText)
                }

                PlayerInfoBox("OUTPUT DEVICE") {
                    AudioInfoRow("Device Name", displayDevice?.let(::audioDeviceLabel) ?: "System default")
                    AudioInfoRow(
                        "Route",
                        when (displayDevice?.type) {
                            AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET -> "USB"
                            AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired"
                            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                            AudioDeviceInfo.TYPE_BLE_HEADSET,
                            AudioDeviceInfo.TYPE_BLE_SPEAKER -> "Bluetooth"
                            AudioDeviceInfo.TYPE_HDMI -> "HDMI"
                            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Speaker"
                            else -> "System default"
                        },
                    )
                    AudioInfoRow(
                        "AudioTrack",
                        "${encodingLabel(audioInfo.outputEncoding)} / ${sampleRateLabel(displayRate)} / ${channelLabel(audioInfo.outputChannels)}",
                    )
                    if (isUsbDevice && displayDevice != null) {
                        AudioInfoRow("USB mode", "Standard Android USB")
                        val maxRate = displayDevice.sampleRates.maxOrNull() ?: 0
                        val maxBits = displayDevice.encodings.maxOfOrNull { encoding ->
                            when (encoding) {
                                5, 4 -> 32
                                3 -> 24
                                2 -> 16
                                else -> 0
                            }
                        } ?: 0
                        val capability = listOfNotNull(
                            "PCM".takeIf { maxBits > 0 },
                            "${maxBits}-bit".takeIf { maxBits > 0 },
                            sampleRateLabel(maxRate).takeIf { maxRate > 0 },
                        ).joinToString(" ")
                        AudioInfoRow("USB Device Capability", capability.ifBlank { "—" })
                        Text(
                            "Reported by Android for the connected USB device.",
                            modifier = Modifier.padding(top = 6.dp),
                            color = Muted,
                            fontSize = 10.sp,
                        )
                                        }
                }
            }
        }
    }
    }
}

@Composable
private fun SyncedLyricsList(
    lines: List<LyricLine>,
    positionState: State<Long>,
    foreground: Color,
    accent: Color,
    muted: Color,
    onSeek: (Long) -> Unit,
) {
    val position by positionState
    val activeIndex = lines.indexOfLast { it.timeMs <= position }
    val displayIndex = activeIndex.coerceAtLeast(0)
    Box(
        Modifier.fillMaxSize().padding(bottom = 8.dp),
        contentAlignment = Alignment.BottomStart,
    ) {
        val line = lines.getOrNull(displayIndex)
        if (line == null) {
            Text(
                "Lyrics via LRCLIB",
                color = muted.copy(alpha = 0.55f),
                fontSize = 11.sp,
            )
            return@Box
        }
        AnimatedContent(
            targetState = displayIndex,
            transitionSpec = {
                (fadeIn(motionEnterTween(MotionDurations.Base)) +
                    slideInVertically(motionEnterTween(MotionDurations.Base)) { it / 5 }) togetherWith
                    (fadeOut(motionExitTween(MotionDurations.Exit)) +
                        slideOutVertically(motionExitTween(MotionDurations.Exit)) { -it / 5 })
            },
            label = "lyric line",
        ) { index ->
            val currentLine = lines[index]
            if (currentLine.text.isBlank()) {
                // Intro/instrumental gap: keep the line height so the title
                // doesn't jump, but show nothing (no dots).
                Spacer(Modifier.height(22.dp))
            } else {
                Text(
                    text = currentLine.text,
                    modifier = Modifier.padding(end = 20.dp)
                        .clickable { onSeek(currentLine.timeMs) },
                    color = foreground.copy(alpha = if (activeIndex < 0) 0.45f else 1f),
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 17.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.4).sp,
                    textAlign = TextAlign.Start,
                )
            }
        }
    }
}

@Composable
private fun PlaybackProgressSection(
    positionState: State<Long>,
    durationMs: Long,
    progressColor: Color,
    trackColor: Color,
    mutedColor: Color,
    onSeekFraction: (Float) -> Unit,
) {
    // Sole reader of the position tick: recomposes only this section every 400ms.
    val positionMs = positionState.value
    val progress = if (durationMs > 0) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    PlaybackProgress(
        progress = progress,
        enabled = durationMs > 0L,
        progressColor = progressColor,
        trackColor = trackColor,
        onProgressChange = onSeekFraction,
    )
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(formatTime(positionMs), color = mutedColor, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        Text("-${formatTime(durationMs - positionMs)}", color = mutedColor, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun PlaybackProgress(
    progress: Float,
    enabled: Boolean,
    progressColor: Color,
    trackColor: Color,
    onProgressChange: (Float) -> Unit,
) {
    val currentOnProgressChange by rememberUpdatedState(onProgressChange)
    // While scrubbing, show the finger position locally and only seek (one
    // controller IPC per gesture) when the finger lifts, instead of seeking
    // on every move event.
    var scrubFraction by remember { mutableStateOf<Float?>(null) }
    val displayProgress = scrubFraction ?: progress
    val thumbScale by animateFloatAsState(
        targetValue = if (scrubFraction != null) 1.45f else 1f,
        animationSpec = tween(MotionDurations.Fast - 10),
        label = "seek thumb",
    )
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .pointerInput(enabled) {
                if (enabled) {
                    val inset = 8.dp.toPx()
                    val range = (size.width - inset * 2).coerceAtLeast(1f)
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        fun scrubAt(x: Float) {
                            scrubFraction = ((x - inset) / range).coerceIn(0f, 1f)
                        }
                        scrubAt(down.position.x)
                        val dragStart = awaitTouchSlopOrCancellation(down.id) { change, _ ->
                            change.consume()
                            scrubAt(change.position.x)
                        }
                        if (dragStart != null) {
                            drag(dragStart.id) { change ->
                                scrubAt(change.position.x)
                                change.consume()
                            }
                        }
                        scrubFraction?.let { currentOnProgressChange(it) }
                        scrubFraction = null
                    }
                }
            }
            .semantics {
                contentDescription = "Playback progress"
                progressBarRangeInfo = ProgressBarRangeInfo(displayProgress, 0f..1f)
                setProgress { value ->
                    if (enabled) {
                        onProgressChange(value.coerceIn(0f, 1f))
                        true
                    } else {
                        false
                    }
                }
            },
    ) {
        val inset = 8.dp.toPx()
        val y = size.height / 2
        val endX = size.width - inset
        val currentX = inset + (endX - inset) * displayProgress
        val strokeWidth = 8.dp.toPx()
        drawLine(
            color = trackColor,
            start = Offset(inset, y),
            end = Offset(endX, y),
            strokeWidth = strokeWidth * 0.75f,
            cap = StrokeCap.Round,
        )
        if (displayProgress > 0f) {
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(progressColor.copy(alpha = 0.82f), progressColor),
                    startX = inset,
                    endX = endX,
                ),
                start = Offset(inset, y),
                end = Offset(currentX, y),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
        }
        val thumbRadius = 9.dp.toPx() * thumbScale
        drawCircle(
            color = progressColor.copy(alpha = 0.22f),
            radius = thumbRadius * 1.9f,
            center = Offset(currentX, y),
        )
        drawCircle(color = progressColor, radius = thumbRadius, center = Offset(currentX, y))
        drawCircle(
            color = Color.White.copy(alpha = 0.85f),
            radius = thumbRadius * 0.32f,
            center = Offset(currentX, y),
        )
    }
}

@Composable
private fun FloatingNavigation(
    modifier: Modifier = Modifier,
    homeActive: Boolean,
    searchActive: Boolean,
    libraryActive: Boolean,
    settingsActive: Boolean,
    currentTrack: PlaybackTrack?,
    miniPlayerVisible: Boolean,
    isPlaying: Boolean,
    positionState: State<Long>,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onDismissMiniPlayer: () -> Unit,
    onHome: () -> Unit,
    onSearch: () -> Unit,
    onLibrary: () -> Unit,
    onSettings: () -> Unit,
    onOpenNowPlaying: () -> Unit,
) {
    val palette = LocalMeloPalette.current
    val navBrush = remember(palette.navSurface) {
        Brush.verticalGradient(
            listOf(
                palette.navSurface.mixedWith(Color.White, 0.07f),
                palette.navSurface,
            ),
        )
    }
    Column(
        modifier = modifier.padding(horizontal = 16.dp, vertical = 12.dp).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        AnimatedVisibility(
            visible = miniPlayerVisible,
            enter = fadeIn(tween(180, easing = MotionStandardEasing)) +
                expandVertically(motionEnterTween(220), expandFrom = Alignment.Bottom),
            exit = fadeOut(tween(120, easing = MotionStandardEasing)) +
                shrinkVertically(motionExitTween(160), shrinkTowards = Alignment.Bottom),
        ) {
            currentTrack?.let { track ->
                MiniPlayer(
                    track = track,
                    isPlaying = isPlaying,
                    positionState = positionState,
                    onClick = onOpenNowPlaying,
                    onPlayPause = onPlayPause,
                    onNext = onNext,
                    onDismiss = onDismissMiniPlayer,
                )
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(88.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth()
                    .height(68.dp)
                    .align(Alignment.BottomCenter)
                    .shadow(16.dp, CircleShape)
                    .clip(CircleShape)
                    .background(navBrush)
                    .border(1.dp, Color.White.copy(alpha = 0.08f), CircleShape)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                NavigationItem(IconType.Home, "Home", homeActive, onHome, size = 44.dp)
                NavigationItem(IconType.Search, "Search", searchActive, onSearch, size = 44.dp)
                Spacer(Modifier.size(56.dp))
                NavigationItem(IconType.Library, "Library", libraryActive, onLibrary, size = 44.dp)
                NavigationItem(IconType.Settings, "Settings", settingsActive, onSettings, size = 44.dp)
            }
            PlayerNavButton(
                track = if (miniPlayerVisible) currentTrack else null,
                isPlaying = isPlaying,
                onClick = onOpenNowPlaying,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }
    }
}

@Composable
private fun MiniPlayer(
    track: PlaybackTrack,
    isPlaying: Boolean,
    positionState: State<Long>,
    onClick: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalMeloPalette.current
    val hapticFeedback = LocalHapticFeedback.current
    val reduceMotion = LocalReduceMotion.current
    val scope = rememberCoroutineScope()
    var dragOffset by remember(track.id) { mutableFloatStateOf(0f) }
    var settleJob by remember(track.id) { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val settleSpec = if (reduceMotion) tween(0) else motionSpring<Float>()
    fun settleBack() {
        settleJob = scope.launch {
            val anim = Animatable(dragOffset)
            anim.animateTo(0f, settleSpec) { dragOffset = value }
        }
    }
    val cardShape = RoundedCornerShape(22.dp)
    val cardBrush = remember(palette.navSurface) {
        Brush.verticalGradient(
            listOf(
                palette.navSurface.mixedWith(Color.White, 0.07f),
                palette.navSurface,
            ),
        )
    }
    Column(
        modifier = Modifier.fillMaxWidth()
            .graphicsLayer {
                translationY = dragOffset
                alpha = 1f - (dragOffset.coerceAtLeast(0f) / 420f).coerceIn(0f, 0.75f)
            }
            .shadow(14.dp, cardShape)
            .clip(cardShape)
            .background(cardBrush)
            .border(1.dp, Color.White.copy(alpha = 0.08f), cardShape)
            .clickable(onClick = onClick)
            .pointerInput(track.id) {
                detectVerticalDragGestures(
                    onDragStart = { settleJob?.cancel() },
                    onDragEnd = {
                        when {
                            dragOffset < -110f -> onClick()
                            dragOffset > 110f -> onDismiss()
                        }
                        settleBack()
                    },
                    onDragCancel = { settleBack() },
                ) { change, dragAmount ->
                    change.consume()
                    dragOffset = (dragOffset + dragAmount).coerceIn(-280f, 280f)
                }
            }
            .semantics {
                contentDescription = "${if (isPlaying) "Playing" else "Paused"}: ${track.title} by ${track.artist}. Open player. Swipe up to open, swipe down to dismiss."
                role = Role.Button
            },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 12.dp, top = 12.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GeometricCover(
                index = track.id.hashCode().and(Int.MAX_VALUE),
                modifier = Modifier.size(48.dp),
                shape = RoundedCornerShape(12.dp),
                artwork = track.artwork,
            )
            Column(modifier = Modifier.weight(1f).padding(start = 14.dp, end = 12.dp)) {
                Text(
                    track.title,
                    color = Paper,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    track.artist,
                    color = Paper.copy(alpha = 0.68f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            ActionIcon(
                type = if (isPlaying) IconType.Pause else IconType.Play,
                label = if (isPlaying) "Pause" else "Play",
                onClick = {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                    onPlayPause()
                },
                fill = Lime,
                iconColor = Ink,
                size = 44.dp,
            )
            Spacer(Modifier.width(8.dp))
            ActionIcon(
                type = IconType.Next,
                label = "Next track",
                onClick = onNext,
                iconColor = Paper,
                size = 44.dp,
            )
        }
        MiniPlayerProgress(positionState = positionState, durationMs = track.durationMs)
    }
}

/** Sole reader of the position tick in the mini player: the 400ms updates
 * recompose only this thin progress bar, not the whole mini-player row. */
@Composable
private fun MiniPlayerProgress(positionState: State<Long>, durationMs: Long) {
    val positionMs = positionState.value
    val progress = if (durationMs > 0) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    Box(
        modifier = Modifier.fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 12.dp)
            .height(3.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(Paper.copy(alpha = 0.16f)),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(progress).height(3.dp)
                .background(Brush.horizontalGradient(listOf(Lime, LimeDeep))),
        )
    }
}

@Composable
private fun PlayerNavButton(
    track: PlaybackTrack?,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMeloPalette.current
    val reduceMotion = LocalReduceMotion.current
    // No continuous disc-frame loop while local/offline audio is playing:
    // a static disc is cheaper than a 20fps invalidation and the poster/queue
    // remain the visual focus. Paused/open states also need no redraw loop.
    // The disc spins while music plays (12s per turn) and stops when paused.
    // Frame-driven angle: the disc keeps its position when paused and resumes
    // smoothly, instead of snapping back to 0. 30 deg/s = one turn per 12s.
    // The angle is read inside graphicsLayer (draw phase), so the spin never
    // recomposes the button. Updates are capped near 30 fps to save battery.
    var angle by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isPlaying, reduceMotion, track?.id) {
        if (track?.id != null) angle = 0f
        if (!isPlaying || reduceMotion) return@LaunchedEffect
        var last = 0L
        while (true) {
            val now = withFrameMillis { it }
            if (last == 0L) {
                last = now
            } else if (now - last >= 32L) {
                val dt = (now - last) / 1000f
                angle = (angle + dt * 30f) % 360f
                last = now
            }
        }
    }
    val label = if (track == null) {
        "Open music player"
    } else {
        "${if (isPlaying) "Playing" else "Paused"}: ${track.title} by ${track.artist}. Open music player."
    }
    Box(
        modifier = modifier
            .size(56.dp)
            .shadow(14.dp, CircleShape, ambientColor = LimeDeep, spotColor = LimeDeep)
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(Lime, LimeDeep)))
            .border(2.dp, palette.background, CircleShape)
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = label
                role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) {
        val artwork = track?.artwork
        if (artwork != null) {
            val context = LocalContext.current
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(artwork)
                    // 56dp disc: cap the decode instead of full-res covers.
                    .size(192, 192)
                    .crossfade(!reduceMotion)
                    .build(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    rotationZ = angle
                },
                contentScale = ContentScale.Crop,
            )
            Box(
                modifier = Modifier.size(14.dp).clip(CircleShape).background(Ink)
                    .align(Alignment.Center),
            )
            Box(
                modifier = Modifier.size(6.dp).clip(CircleShape).background(Lime)
                    .align(Alignment.Center),
            )
        } else {
            MeloIcon(
                IconType.Disc,
                Modifier.size(28.dp),
                Ink,
            )
        }
    }
}

@Composable
private fun NavigationItem(
    type: IconType,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    size: androidx.compose.ui.unit.Dp = 48.dp,
) {
    ActionIcon(
        type = type,
        label = label,
        onClick = onClick,
        fill = if (active) Lime else Color.Transparent,
        iconColor = if (active) Ink else Paper,
        size = size,
    )
}

@Composable
private fun ActionIcon(
    type: IconType,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fill: Color = Color.Transparent,
    iconColor: Color = Ink,
    size: androidx.compose.ui.unit.Dp = 48.dp,
    borderColor: Color? = null,
    filled: Boolean = false,
    enabled: Boolean = true,
) {
    val pressSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(size)
            .pressScale(pressSource)
            .clip(CircleShape)
            .background(fill)
            .then(if (borderColor != null) Modifier.border(1.5.dp, borderColor, CircleShape) else Modifier)
            .clickable(interactionSource = pressSource, indication = null, enabled = enabled, onClick = onClick)
            .semantics {
                contentDescription = label
                role = Role.Button
                if (!enabled) disabled()
            },
        contentAlignment = Alignment.Center,
    ) {
        val iconModifier = Modifier.size(if (size > 56.dp) 28.dp else 22.dp)
        if (type == IconType.Play || type == IconType.Pause) {
            val reduceMotion = LocalReduceMotion.current
            AnimatedContent(
                targetState = type,
                transitionSpec = {
                    if (reduceMotion) {
                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    } else {
                        fadeIn(tween(160, easing = MotionStandardEasing)) togetherWith
                            fadeOut(tween(120, easing = MotionStandardEasing))
                    }
                },
                label = "play pause icon",
            ) { icon ->
                MeloIcon(icon, iconModifier, iconColor, filled)
            }
        } else {
            MeloIcon(type, iconModifier, iconColor, filled)
        }
    }
}

@Composable
private fun GeometricCover(
    index: Int,
    modifier: Modifier,
    shape: androidx.compose.ui.graphics.Shape,
    artwork: Any? = null,
) {
    BoxWithConstraints(modifier = modifier.clip(shape).background(LocalMeloPalette.current.surface)) {
        // Decode at display size, quantized to buckets: per-size cache keys
        // otherwise fragment Coil's memory cache (every row width = new entry).
        val measuredPx = (maxWidth.value * LocalDensity.current.density).toInt()
        val coverPx = when {
            measuredPx <= 160 -> 128
            measuredPx <= 320 -> 256
            measuredPx <= 480 -> 384
            measuredPx <= 640 -> 512
            else -> 640
        }
        if (artwork == null) {
        Canvas(Modifier.fillMaxSize()) {
            when (index.mod(4)) {
                0 -> {
                    drawRect(Ink)
                    drawCircle(Lime, radius = size.minDimension * 0.38f, center = Offset(size.width * 0.72f, size.height * 0.26f))
                }
                1 -> {
                    drawRect(Paper)
                    drawCircle(Coral, radius = size.minDimension * 0.49f, center = Offset(size.width * 0.28f, size.height * 0.78f))
                }
                2 -> {
                    drawRect(Ink)
                    val slash = Path().apply {
                        moveTo(size.width * 0.52f, 0f)
                        lineTo(size.width, 0f)
                        lineTo(size.width, size.height * 0.48f)
                        lineTo(size.width * 0.48f, size.height)
                        lineTo(0f, size.height)
                        close()
                    }
                    drawPath(slash, Coral)
                }
                else -> {
                    drawRect(Blue)
                    drawCircle(Color(0xFF758BFF), radius = size.minDimension * 0.22f, center = Offset(size.width * 0.32f, size.height * 0.3f))
                }
            }
        }
        }
        if (artwork != null) {
            // No crossfade on list thumbnails: dozens of simultaneous fade animations
            // during scrolling are a classic jank source. Cap decode size:
            // the largest GeometricCover use is ~180dp, so 640px stays crisp
            // without decoding multi-megapixel embedded covers for thumbnails.
            val coverContext = LocalContext.current
            AsyncImage(
                model = ImageRequest.Builder(coverContext)
                    .data(artwork)
                    .size(coverPx, coverPx)
                    .build(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

private enum class IconType {
    Home,
    Search,
    Library,
    Settings,
    Play,
    Pause,
    Close,
    Heart,
    Shuffle,
    Previous,
    Next,
    Repeat,
    Lyrics,
    Queue,
    ChevronDown,
    Disc,
    Moon,
    Sun,
    MoreVertical,
}

@Composable
private fun MeloIcon(
    type: IconType,
    modifier: Modifier,
    color: Color,
    filled: Boolean = false,
) {
    Canvas(modifier) {
        val unit = size.minDimension
        val strokeWidth = unit * 0.095f
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) {
            drawLine(
                color = color,
                start = Offset(unit * x1, unit * y1),
                end = Offset(unit * x2, unit * y2),
                strokeWidth = strokeWidth,
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
            )
        }
        fun triangle(points: List<Offset>) {
            val path = Path().apply {
                moveTo(points.first().x * unit, points.first().y * unit)
                points.drop(1).forEach { lineTo(it.x * unit, it.y * unit) }
                close()
            }
            drawPath(path, color)
        }

        when (type) {
            IconType.Home -> {
                line(0.16f, 0.48f, 0.5f, 0.18f)
                line(0.5f, 0.18f, 0.84f, 0.48f)
                line(0.25f, 0.42f, 0.25f, 0.83f)
                line(0.75f, 0.42f, 0.75f, 0.83f)
                line(0.25f, 0.83f, 0.75f, 0.83f)
                line(0.44f, 0.83f, 0.44f, 0.58f)
                line(0.56f, 0.83f, 0.56f, 0.58f)
            }
            IconType.Search -> {
                drawCircle(color, radius = unit * 0.28f, center = Offset(unit * 0.42f, unit * 0.42f), style = Stroke(strokeWidth))
                line(0.62f, 0.62f, 0.86f, 0.86f)
            }
            IconType.Library -> {
                // Stacked album sleeves.
                drawRoundRect(
                    color = color,
                    topLeft = Offset(unit * 0.32f, unit * 0.14f),
                    size = Size(unit * 0.54f, unit * 0.64f),
                    cornerRadius = CornerRadius(unit * 0.08f),
                    style = Stroke(strokeWidth),
                )
                drawRoundRect(
                    color = color,
                    topLeft = Offset(unit * 0.14f, unit * 0.26f),
                    size = Size(unit * 0.54f, unit * 0.64f),
                    cornerRadius = CornerRadius(unit * 0.08f),
                    style = Stroke(strokeWidth),
                )
                drawCircle(color, radius = unit * 0.08f, center = Offset(unit * 0.41f, unit * 0.58f))
            }
            IconType.Settings -> {
                // Sliders.
                val rows = listOf(0.3f to 0.62f, 0.5f to 0.38f, 0.7f to 0.56f)
                rows.forEach { (y, knobX) ->
                    line(0.16f, y, 0.86f, y)
                    drawCircle(color, radius = unit * 0.095f, center = Offset(unit * knobX, unit * y))
                }
            }
            IconType.Play -> triangle(listOf(Offset(0.35f, 0.2f), Offset(0.78f, 0.5f), Offset(0.35f, 0.8f)))
            IconType.Pause -> {
                drawRoundRect(color, Offset(unit * 0.25f, unit * 0.2f), Size(unit * 0.18f, unit * 0.6f), CornerRadius(unit * 0.04f))
                drawRoundRect(color, Offset(unit * 0.57f, unit * 0.2f), Size(unit * 0.18f, unit * 0.6f), CornerRadius(unit * 0.04f))
            }
            IconType.Close -> {
                line(0.27f, 0.27f, 0.73f, 0.73f)
                line(0.73f, 0.27f, 0.27f, 0.73f)
            }
            IconType.Heart -> {
                val heart = Path().apply {
                    moveTo(unit * 0.5f, unit * 0.82f)
                    cubicTo(unit * 0.43f, unit * 0.74f, unit * 0.16f, unit * 0.54f, unit * 0.16f, unit * 0.35f)
                    cubicTo(unit * 0.16f, unit * 0.08f, unit * 0.46f, unit * 0.08f, unit * 0.5f, unit * 0.32f)
                    cubicTo(unit * 0.54f, unit * 0.08f, unit * 0.84f, unit * 0.08f, unit * 0.84f, unit * 0.35f)
                    cubicTo(unit * 0.84f, unit * 0.54f, unit * 0.57f, unit * 0.74f, unit * 0.5f, unit * 0.82f)
                    close()
                }
                drawPath(heart, color, style = if (filled) androidx.compose.ui.graphics.drawscope.Fill else Stroke(strokeWidth))
            }
            IconType.Shuffle -> {
                line(0.18f, 0.29f, 0.34f, 0.29f)
                line(0.34f, 0.29f, 0.67f, 0.71f)
                line(0.18f, 0.71f, 0.34f, 0.71f)
                line(0.34f, 0.71f, 0.67f, 0.29f)
                line(0.67f, 0.29f, 0.82f, 0.29f)
                line(0.67f, 0.71f, 0.82f, 0.71f)
                triangle(listOf(Offset(0.75f, 0.18f), Offset(0.88f, 0.29f), Offset(0.75f, 0.4f)))
                triangle(listOf(Offset(0.75f, 0.6f), Offset(0.88f, 0.71f), Offset(0.75f, 0.82f)))
            }
            IconType.Previous -> {
                line(0.26f, 0.2f, 0.26f, 0.8f)
                triangle(listOf(Offset(0.73f, 0.2f), Offset(0.37f, 0.5f), Offset(0.73f, 0.8f)))
            }
            IconType.Next -> {
                line(0.74f, 0.2f, 0.74f, 0.8f)
                triangle(listOf(Offset(0.27f, 0.2f), Offset(0.63f, 0.5f), Offset(0.27f, 0.8f)))
            }
            IconType.Repeat -> {
                line(0.24f, 0.34f, 0.74f, 0.34f)
                line(0.74f, 0.34f, 0.65f, 0.24f)
                line(0.74f, 0.34f, 0.65f, 0.44f)
                line(0.76f, 0.66f, 0.26f, 0.66f)
                line(0.26f, 0.66f, 0.35f, 0.56f)
                line(0.26f, 0.66f, 0.35f, 0.76f)
                line(0.24f, 0.34f, 0.24f, 0.44f)
                line(0.76f, 0.56f, 0.76f, 0.66f)
            }
            IconType.Lyrics -> {
                line(0.22f, 0.28f, 0.78f, 0.28f)
                line(0.22f, 0.5f, 0.68f, 0.5f)
                line(0.22f, 0.72f, 0.58f, 0.72f)
            }
            IconType.Queue -> {
                listOf(0.3f, 0.5f, 0.7f).forEachIndexed { rowIndex, y ->
                    drawCircle(color, radius = unit * 0.055f, center = Offset(unit * 0.22f, unit * y))
                    line(0.36f, y, if (rowIndex == 2) 0.62f else 0.8f, y)
                }
            }
            IconType.ChevronDown -> {
                line(0.28f, 0.38f, 0.5f, 0.62f)
                line(0.5f, 0.62f, 0.72f, 0.38f)
            }
            IconType.Disc -> {
                drawCircle(color, radius = unit * 0.36f, center = Offset(unit * 0.5f, unit * 0.5f), style = Stroke(strokeWidth))
                drawCircle(color, radius = unit * 0.09f, center = Offset(unit * 0.5f, unit * 0.5f))
                drawArc(
                    color = color,
                    startAngle = -60f,
                    sweepAngle = 120f,
                    useCenter = false,
                    topLeft = Offset(unit * 0.28f, unit * 0.28f),
                    size = Size(unit * 0.44f, unit * 0.44f),
                    style = Stroke(strokeWidth),
                )
            }
            IconType.Moon -> {
                val outer = Path().apply {
                    addOval(Rect(Offset(unit * 0.16f, unit * 0.12f), Size(unit * 0.68f, unit * 0.76f)))
                }
                val inner = Path().apply {
                    addOval(Rect(Offset(unit * 0.40f, unit * 0.08f), Size(unit * 0.62f, unit * 0.72f)))
                }
                val crescent = Path().apply { op(outer, inner, PathOperation.Difference) }
                drawPath(crescent, color)
            }
            IconType.Sun -> {
                drawCircle(color, radius = unit * 0.17f, center = Offset(unit * 0.5f, unit * 0.5f))
                for (i in 0 until 8) {
                    val angle = i * PI / 4.0
                    val cosA = cos(angle).toFloat()
                    val sinA = sin(angle).toFloat()
                    line(0.5f + 0.27f * cosA, 0.5f + 0.27f * sinA, 0.5f + 0.39f * cosA, 0.5f + 0.39f * sinA)
                }
            }
            IconType.MoreVertical -> {
                listOf(0.24f, 0.5f, 0.76f).forEach { y ->
                    drawCircle(color, radius = unit * 0.085f, center = Offset(unit * 0.5f, unit * y))
                }
            }
        }
    }
}

private fun formatTime(timeMs: Long): String {
    val totalSeconds = timeMs.coerceAtLeast(0L) / 1000
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}
