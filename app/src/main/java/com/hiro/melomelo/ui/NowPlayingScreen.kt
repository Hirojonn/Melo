package com.hiro.melomelo.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hiro.melomelo.audioPipeline
import com.hiro.melomelo.AddonClient
import com.hiro.melomelo.AudioFidelity
import com.hiro.melomelo.LyricsData
import com.hiro.melomelo.LyricsRepository
import com.hiro.melomelo.PlaybackTrack
import com.hiro.melomelo.Track
import kotlinx.coroutines.delay

private enum class PlayerSheet { Queue, Source }

private sealed interface LyricsUi {
    data object Loading : LyricsUi
    data object Missing : LyricsUi
    data class Ready(val data: LyricsData) : LyricsUi
}

/** Full-screen player. Colours come from the artwork; sheets use the app palette. */
@Composable
internal fun NowPlayingScreen(
    player: PlayerUiState,
    actions: PlayerActions,
    palette: ArtworkPalette,
    isLiked: Boolean,
    onToggleLike: () -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    val reduceMotion = LocalReduceMotion.current
    val track = player.track
    var sheet by remember { mutableStateOf<PlayerSheet?>(null) }
    var showLyrics by rememberSaveable { mutableStateOf(false) }
    var canvasOptions by remember(track?.id) { mutableStateOf(false) }
    val lyrics = rememberLyrics(track, enabled = showLyrics)

    // The controls glide up a small distance in the draw phase; the poster and
    // background appear at once.
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val enterProgress by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(if (reduceMotion) 0 else 220, easing = MotionStandardEasing),
        label = "player enter",
    )

    val colorSpec = tween<Color>(if (reduceMotion) 0 else MotionDurations.Base, easing = MotionEnterEasing)
    val backdrop by animateColorAsState(palette.backdrop, colorSpec, label = "backdrop")
    val backdropDeep by animateColorAsState(palette.backdropDeep, colorSpec, label = "backdropDeep")
    val accent by animateColorAsState(palette.accent, colorSpec, label = "accent")
    val foreground = palette.onBackdrop
    // Opaque blend: translucent icons show dots where strokes overlap.
    val muted = foreground.mixedWith(palette.backdropDeep, 0.28f)
    val backdropBrush = remember(backdrop, backdropDeep) {
        Brush.verticalGradient(listOf(backdrop, backdropDeep))
    }
    val scrimBrush = remember(backdrop, backdropDeep) {
        Brush.verticalGradient(
            0f to backdropDeep.copy(alpha = 0.55f),
            0.2f to backdrop.copy(alpha = 0.08f),
            0.38f to backdrop.copy(alpha = 0.34f),
            0.5f to backdropDeep.copy(alpha = 0.84f),
            0.62f to backdropDeep.copy(alpha = 0.97f),
            1f to backdropDeep,
        )
    }
    val sideScrimBrush = remember(backdrop, backdropDeep) {
        Brush.horizontalGradient(
            0f to backdrop.copy(alpha = 0.3f),
            0.22f to backdropDeep.copy(alpha = 0.5f),
            // Fade the artwork out before the controls column starts.
            0.44f to backdropDeep,
        )
    }

    var swipeX by remember { mutableFloatStateOf(0f) }
    val gestures = Modifier.playerGestures(
        onSwipe = { swipeX = it },
        onClose = onClose,
        onNext = actions.next,
        onPrevious = actions.previous,
    )
    val lyricsArea: @Composable (Modifier) -> Unit = { modifier ->
        LyricsArea(
            // Files on the device without lyrics keep the artwork clear.
            lyrics = lyrics.takeIf {
                showLyrics && track != null && !(it == LyricsUi.Missing && track.localTrack.isLocalFile)
            },
            positionState = player.positionState,
            foreground = foreground,
            accent = accent,
            muted = muted,
            onSeek = actions.seek,
            modifier = modifier.then(gestures),
        )
    }
    val controls: @Composable () -> Unit = {
        TitleRow(track, foreground, muted, accent, isLiked, onToggleLike)
        SourceChip(track, foreground, accent, Modifier.padding(top = MeloSpacing.md)) { sheet = PlayerSheet.Source }
        Spacer(Modifier.height(MeloSpacing.sm))
        // Only this section reads the position, so ticks recompose the
        // progress bar and time labels, not the whole screen.
        val durationMs = track?.durationMs?.coerceAtLeast(0L) ?: 0L
        PlaybackProgressSection(
            positionState = player.positionState,
            durationMs = durationMs,
            progressColor = accent,
            trackColor = foreground.copy(alpha = 0.22f),
            mutedColor = muted,
            onSeekFraction = { fraction -> actions.seek((durationMs * fraction).toLong()) },
        )
        player.error?.let {
            Text(it, Modifier.padding(top = MeloSpacing.sm), color = foreground, style = MeloType.Body)
        }
        TransportRow(player, actions, palette, foreground, muted, accent)
        Row(Modifier.fillMaxWidth().padding(top = MeloSpacing.sm)) {
            val slot = Modifier.weight(1f)
            PlayerToolButton(IconType.Lyrics, "Lyrics", if (showLyrics) accent else muted, slot, selected = showLyrics) {
                showLyrics = !showLyrics
            }
            PlayerToolButton(IconType.Settings, "Source", muted, slot) { sheet = PlayerSheet.Source }
            PlayerToolButton(IconType.Queue, "Queue", muted, slot) { sheet = PlayerSheet.Queue }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(backdropBrush)) {
        // Room the controls need; larger text needs more of it.
        val neededHeight = 470.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.4f)
        val sideBySide = maxWidth > maxHeight && maxHeight < neededHeight
        val scrollAll = !sideBySide && maxHeight < neededHeight
        // Crop to the artwork pane in landscape, keeping the cover's centre visible.
        val poster = if (sideBySide) Modifier.fillMaxWidth(0.5f) else Modifier
        val layer = poster.fillMaxSize().graphicsLayer { translationX = swipeX }
        Poster(track, layer)
        if (track != null) {
            TrackCanvas(track.id, accent, player.isPlaying && sheet == null && !showLyrics,
                canvasOptions, { canvasOptions = false }, layer, noArtwork = track.artwork == null,
                youtubeId = track.localTrack.sourceVideoId, musicPlaying = player.isPlaying,
                pauseMusic = actions.playPause)
        }
        Box(Modifier.fillMaxSize().background(if (sideBySide) sideScrimBrush else scrimBrush))

        val enter = Modifier.graphicsLayer { translationY = (1f - enterProgress) * 24.dp.toPx() }
        if (sideBySide) {
            Row(
                modifier = enter.fillMaxSize().displayCutoutPadding()
                    .padding(horizontal = MeloSpacing.xl, vertical = MeloSpacing.md),
                horizontalArrangement = Arrangement.spacedBy(MeloSpacing.xl),
            ) {
                Column(Modifier.weight(0.8f)) {
                    PlayerTopBar(track, foreground, onClose) { canvasOptions = true }
                    lyricsArea(Modifier.fillMaxWidth().weight(1f))
                }
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.Center,
                ) { controls() }
            }
        } else {
            Column(
                modifier = enter
                    .align(Alignment.TopCenter)
                    .widthIn(max = 640.dp)
                    .fillMaxHeight()
                    .then(if (scrollAll) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                    .displayCutoutPadding()
                    .padding(horizontal = MeloSpacing.xl, vertical = MeloSpacing.md),
            ) {
                PlayerTopBar(track, foreground, onClose) { canvasOptions = true }
                // The artwork area takes whatever height the controls leave.
                lyricsArea(Modifier.fillMaxWidth().then(if (scrollAll) Modifier.height(120.dp) else Modifier.weight(1f)))
                controls()
            }
        }
    }

    when (sheet) {
        PlayerSheet.Queue -> QueueSheet(player, actions) { sheet = null }
        PlayerSheet.Source -> SourceSheet(track, actions.switchSource) { sheet = null }
        null -> Unit
    }
}

@Composable
private fun PlayerTopBar(track: PlaybackTrack?, foreground: Color, onClose: () -> Unit, onCanvas: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        ActionIcon(
            IconType.ChevronDown, "Close player", onClose,
            Modifier.offset(x = -EDGE_ICON_INSET), iconColor = foreground,
        )
        Text(
            track?.album?.takeIf { it.isNotBlank() } ?: "Now playing",
            modifier = Modifier.weight(1f).padding(horizontal = MeloSpacing.sm),
            color = foreground,
            style = MeloType.Caption,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (track != null) {
            Text("Canvas", color = foreground, style = MeloType.Caption,
                modifier = Modifier.clip(RoundedCornerShape(MeloRadius.pill))
                    .background(Ink.copy(alpha = 0.48f))
                    .clickable(role = Role.Button, onClick = onCanvas)
                    .padding(horizontal = 12.dp, vertical = 10.dp))
        }
    }
}

/** Space around a 22dp icon in its 48dp target; offsetting by it lines the icon up with the margin. */
private val EDGE_ICON_INSET = 13.dp

/** Swipe down closes; swipe sideways changes track. [onSwipe] reports the live sideways offset in px. */
@Composable
private fun Modifier.playerGestures(
    onSwipe: (Float) -> Unit,
    onClose: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
): Modifier {
    val swipe by rememberUpdatedState(onSwipe)
    val close by rememberUpdatedState(onClose)
    val next by rememberUpdatedState(onNext)
    val previous by rememberUpdatedState(onPrevious)
    return this
        .pointerInput(Unit) {
            val threshold = 48.dp.toPx()
            var drag = 0f
            detectVerticalDragGestures(
                onDragStart = { drag = 0f },
                onDragEnd = { if (drag > threshold) close() },
            ) { change, amount ->
                change.consume()
                drag += amount
            }
        }
        .pointerInput(Unit) {
            val threshold = 44.dp.toPx()
            val limit = 64.dp.toPx()
            var drag = 0f
            detectHorizontalDragGestures(
                onDragStart = { drag = 0f },
                onDragEnd = {
                    if (drag < -threshold) next() else if (drag > threshold) previous()
                    swipe(0f)
                },
                onDragCancel = { swipe(0f) },
            ) { change, amount ->
                change.consume()
                drag = (drag + amount).coerceIn(-limit, limit)
                swipe(drag)
            }
        }
}

@Composable
private fun Poster(track: PlaybackTrack?, modifier: Modifier) {
    val reduceMotion = LocalReduceMotion.current
    val context = LocalContext.current
    AnimatedContent(
        targetState = track?.artwork,
        modifier = modifier.fillMaxSize(),
        transitionSpec = {
            // Fade only: scaling a full-screen image is too heavy.
            fadeIn(tween(if (reduceMotion) 0 else 220, easing = MotionStandardEasing)) togetherWith
                fadeOut(tween(if (reduceMotion) 0 else 160, easing = MotionStandardEasing))
        },
        label = "fullscreen poster",
    ) { artwork ->
        if (artwork != null) {
            AsyncImage(
                // Embedded covers can be 3000px+; decoding those at full size
                // spikes frame time on every track change.
                model = ImageRequest.Builder(context).data(artwork).size(1080, 1080).build(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

@Composable
private fun rememberLyrics(track: PlaybackTrack?, enabled: Boolean): LyricsUi {
    val context = LocalContext.current
    var lyrics by remember(track?.id) { mutableStateOf<LyricsUi>(LyricsUi.Loading) }
    LaunchedEffect(enabled, track?.id) {
        if (!enabled || track == null || lyrics != LyricsUi.Loading) return@LaunchedEffect
        // Let the player settle first, so its first frame and the lyrics' first
        // frame don't stack. This also skips the request during rapid skipping.
        delay(250)
        lyrics = LyricsRepository.load(context, track.localTrack)?.let { LyricsUi.Ready(it) } ?: LyricsUi.Missing
    }
    return lyrics
}

/** Lyrics sit directly on the artwork. Null [lyrics] leaves the artwork clear. */
@Composable
private fun LyricsArea(
    lyrics: LyricsUi?,
    positionState: State<Long>,
    foreground: Color,
    accent: Color,
    muted: Color,
    onSeek: (Long) -> Unit,
    modifier: Modifier,
) {
    val shadow = remember { TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.55f), Offset(0f, 2f), 7f)) }
    Box(modifier.padding(bottom = MeloSpacing.md), contentAlignment = Alignment.BottomStart) {
        when (lyrics) {
            null, LyricsUi.Loading -> Unit
            LyricsUi.Missing -> Text("No lyrics for this song", color = muted, style = MeloType.Body.merge(shadow))
            is LyricsUi.Ready -> when {
                lyrics.data.instrumental -> Text("Instrumental", color = foreground, style = MeloType.RowTitle.merge(shadow))
                lyrics.data.synced -> SyncedLyricsList(
                    lines = lyrics.data.lines,
                    positionState = positionState,
                    foreground = foreground,
                    accent = accent,
                    muted = muted,
                    onSeek = onSeek,
                )
                else -> Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                        .padding(vertical = MeloSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(MeloSpacing.sm),
                ) {
                    lyrics.data.lines.forEach { Text(it.text, color = foreground, style = MeloType.Section.merge(shadow)) }
                    Text("Lyrics from LRCLIB", color = muted, style = MeloType.Caption)
                }
            }
        }
    }
}

@Composable
private fun TitleRow(
    track: PlaybackTrack?,
    foreground: Color,
    muted: Color,
    accent: Color,
    isLiked: Boolean,
    onToggleLike: () -> Unit,
) {
    val reduceMotion = LocalReduceMotion.current
    val haptics = LocalHapticFeedback.current
    val likeScale = remember { Animatable(1f) }
    var likeTapped by remember { mutableStateOf(false) }
    LaunchedEffect(isLiked) {
        if (isLiked && likeTapped && !reduceMotion) {
            likeScale.snapTo(1.3f)
            likeScale.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 300f))
        }
        likeTapped = false
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        AnimatedContent(
            targetState = track,
            contentKey = { it?.id },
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
                    current?.title ?: "Nothing playing",
                    color = foreground,
                    style = MeloType.Display,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    current?.artist ?: "Pick a song to start listening",
                    modifier = Modifier.padding(top = MeloSpacing.xs),
                    color = muted,
                    style = MeloType.RowTitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        ActionIcon(
            type = IconType.Heart,
            label = if (isLiked) "Unlike song" else "Like song",
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                likeTapped = true
                onToggleLike()
            },
            modifier = Modifier.offset(x = EDGE_ICON_INSET).graphicsLayer {
                scaleX = likeScale.value
                scaleY = likeScale.value
            },
            iconColor = accent,
            filled = isLiked,
            enabled = track != null,
        )
    }
}

/** Where the sound comes from and its format, or that a better copy is being looked for. */
@Composable
private fun SourceChip(
    track: PlaybackTrack?,
    foreground: Color,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val reduceMotion = LocalReduceMotion.current
    val pipeline by audioPipeline.collectAsStateWithLifecycle()
    val format = pipeline.format
    val enhanceState by rememberFidelityPref(AudioFidelity.KEY_ENHANCE_STATE)
    val source = rememberSourceName(track?.localTrack)
    val enhancing = enhanceState == AudioFidelity.ENHANCE_ENHANCING
    val label = when {
        enhancing -> "Checking sources…"
        source == null -> null
        else -> listOfNotNull(source, format?.takeIf { it.isNotBlank() }).joinToString(" • ")
    }
    // Fixed height, so the chip coming and going never moves the controls.
    Box(modifier.fillMaxWidth().height(34.dp), contentAlignment = Alignment.CenterStart) {
        AnimatedContent(
            targetState = label,
            transitionSpec = {
                val enter = fadeIn(motionEnterTween(if (reduceMotion) 0 else 180))
                val exit = fadeOut(motionExitTween(if (reduceMotion) 0 else 140))
                (enter togetherWith exit).using(SizeTransform(clip = false))
            },
            label = "source chip",
        ) { text ->
            if (text != null) {
                Row(
                    modifier = Modifier.height(34.dp)
                        .clip(RoundedCornerShape(MeloRadius.pill))
                        .background(foreground.copy(alpha = 0.13f))
                        .clickable(role = Role.Button, onClickLabel = "Open source and audio details", onClick = onClick)
                        .padding(horizontal = MeloSpacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MeloIcon(IconType.Disc, Modifier.size(16.dp), accent)
                    Text(
                        text,
                        modifier = Modifier.padding(start = 6.dp)
                            .then(if (enhancing && !reduceMotion) Modifier.shimmer() else Modifier),
                        color = foreground,
                        style = MeloType.Caption,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun Modifier.shimmer(): Modifier {
    val value = rememberInfiniteTransition(label = "enhance shimmer").animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "shimmer alpha",
    )
    return graphicsLayer { alpha = value.value }
}

/** Live value of a string the playback service publishes in the fidelity preferences. */
@Composable
internal fun rememberFidelityPref(key: String): State<String?> {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(AudioFidelity.PREFS_NAME, Context.MODE_PRIVATE) }
    val value = remember(key) { mutableStateOf(prefs.getString(key, null)) }
    DisposableEffect(prefs, key) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, changed ->
            if (changed == key) value.value = prefs.getString(key, null)
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return value
}

internal val Track.isLocalFile: Boolean get() = uri.scheme == "content" || uri.scheme == "file"
internal val Track.isStreaming: Boolean get() = uri.scheme == "http" || uri.scheme == "https"
internal val Track.sourceId: String? get() = addonSourceId ?: pendingAddonSourceId

/** Name of the online source, or null for files on the device. */
internal fun Track.onlineSourceName(): String? = when {
    isLocalFile -> null
    isYouTubeStream -> "YouTube Music"
    sourceId == "builtin:monochrome" -> "Monochrome"
    sourceId == "builtin:qobuz" || sourceId == "builtin:qobuzdl" -> "Qobuz Hi-Fi"
    sourceId != null || isStreaming -> "Online source"
    else -> null
}

@Composable
private fun TransportRow(
    player: PlayerUiState,
    actions: PlayerActions,
    palette: ArtworkPalette,
    foreground: Color,
    muted: Color,
    accent: Color,
) {
    val haptics = LocalHapticFeedback.current
    val hasTrack = player.track != null
    fun toggleColor(on: Boolean) = if (on) accent else muted
    fun toggleFill(on: Boolean) = if (on) foreground.copy(alpha = 0.13f) else Color.Transparent
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = MeloSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        ActionIcon(
            IconType.Shuffle,
            "Smart Shuffle",
            actions.toggleShuffle,
            Modifier.semantics { stateDescription = if (player.shuffleEnabled) "On" else "Off" },
            fill = toggleFill(player.shuffleEnabled),
            iconColor = toggleColor(player.shuffleEnabled),
        )
        ActionIcon(
            IconType.Previous, "Previous track", actions.previous,
            iconColor = foreground, size = 56.dp, enabled = hasTrack,
        )
        ActionIcon(
            type = if (player.isPlaying) IconType.Pause else IconType.Play,
            label = if (player.isPlaying) "Pause" else "Play",
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                actions.playPause()
            },
            fill = accent,
            iconColor = palette.onAccent,
            size = 72.dp,
            enabled = hasTrack,
        )
        ActionIcon(
            IconType.Next, "Next track", actions.next,
            iconColor = foreground, size = 56.dp, enabled = hasTrack,
        )
        ActionIcon(
            IconType.Repeat,
            "Repeat",
            actions.toggleRepeat,
            Modifier.semantics { stateDescription = if (player.repeatEnabled) "On" else "Off" },
            fill = toggleFill(player.repeatEnabled),
            iconColor = toggleColor(player.repeatEnabled),
        )
    }
}

@Composable
private fun PlayerToolButton(
    icon: IconType,
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    selected: Boolean? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier.heightIn(min = 48.dp)
            .clip(RoundedCornerShape(MeloRadius.pill))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { if (selected != null) stateDescription = if (selected) "On" else "Off" }
            .padding(horizontal = MeloSpacing.xs),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MeloIcon(icon, Modifier.size(20.dp), color)
        Text(label, Modifier.padding(start = 6.dp), color = color, style = MeloType.Caption, maxLines = 1)
    }
}

@Composable
internal fun rememberSourceName(item: Track?): String? {
    val context = LocalContext.current
    return remember(item) {
        when {
            item == null -> null
            item.isLocalFile -> "On device"
            item.isYouTubeStream -> "YouTube Music"
            else -> AddonClient.loadConfigs(context).firstOrNull { it.id == item.sourceId }?.name
                ?: item.onlineSourceName()
        }
    }
}
