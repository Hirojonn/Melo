package com.hiro.melomelo.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hiro.melomelo.PlaybackTrack
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private data class Tab(val destination: Destination, val icon: IconType, val label: String)

private val tabs = listOf(
    Tab(Destination.Home, IconType.Home, "Home"),
    Tab(Destination.Search, IconType.Search, "Search"),
    Tab(Destination.Library, IconType.Library, "Library"),
    Tab(Destination.Settings, IconType.Settings, "Settings"),
)

/** One floating block: the mini player docks on top of the tabs while a track is loaded. */
@Composable
internal fun BottomBar(
    destination: Destination,
    onNavigate: (Destination) -> Unit,
    track: PlaybackTrack?,
    isPlaying: Boolean,
    positionState: State<Long>,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onDismissPlayer: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val navSurface = LocalMeloPalette.current.navSurface
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = MeloSpacing.md, vertical = MeloSpacing.sm)
            .clip(RoundedCornerShape(26.dp))
            .background(navSurface),
    ) {
        AnimatedVisibility(
            visible = track != null,
            enter = fadeIn(tween(180, easing = MotionStandardEasing)) +
                expandVertically(motionEnterTween(220), expandFrom = Alignment.Bottom),
            exit = fadeOut(tween(120, easing = MotionStandardEasing)) +
                shrinkVertically(motionExitTween(160), shrinkTowards = Alignment.Bottom),
        ) {
            if (track != null) {
                MiniPlayer(track, isPlaying, positionState, onOpenNowPlaying, onPlayPause, onNext, onDismissPlayer)
            }
        }
        Row(Modifier.fillMaxWidth().height(64.dp).selectableGroup()) {
            tabs.forEach { tab ->
                val selected = tab.destination == destination
                // Opaque blend: translucent icons show dots where strokes overlap.
                val color = if (selected) Lime else Paper.mixedWith(navSurface, 0.28f)
                Column(
                    modifier = Modifier.weight(1f).fillMaxSize()
                        .selectable(selected = selected, role = Role.Tab) { onNavigate(tab.destination) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                ) {
                    MeloIcon(tab.icon, Modifier.size(23.dp), color)
                    Text(tab.label, color = color, style = MeloType.Caption, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun MiniPlayer(
    track: PlaybackTrack,
    isPlaying: Boolean,
    positionState: State<Long>,
    onOpen: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val reduceMotion = LocalReduceMotion.current
    val scope = rememberCoroutineScope()
    val currentOnOpen by rememberUpdatedState(onOpen)
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    var dragOffset by remember(track.id) { mutableFloatStateOf(0f) }
    var settleJob by remember(track.id) { mutableStateOf<Job?>(null) }
    fun settleBack() {
        settleJob = scope.launch {
            Animatable(dragOffset).animateTo(0f, if (reduceMotion) tween(0) else motionSpring()) {
                dragOffset = value
            }
        }
    }
    Column(
        modifier = Modifier.fillMaxWidth()
            .graphicsLayer {
                translationY = dragOffset
                alpha = 1f - (dragOffset.coerceAtLeast(0f) / 160.dp.toPx()).coerceIn(0f, 0.75f)
            }
            .clickable(role = Role.Button, onClickLabel = "Open player", onClick = onOpen)
            .pointerInput(track.id) {
                val threshold = 40.dp.toPx()
                val limit = 100.dp.toPx()
                detectVerticalDragGestures(
                    onDragStart = { settleJob?.cancel() },
                    onDragEnd = {
                        when {
                            dragOffset < -threshold -> currentOnOpen()
                            dragOffset > threshold -> currentOnDismiss()
                        }
                        settleBack()
                    },
                    onDragCancel = { settleBack() },
                ) { change, dragAmount ->
                    change.consume()
                    dragOffset = (dragOffset + dragAmount).coerceIn(-limit, limit)
                }
            }
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction("Stop and close mini player") {
                        currentOnDismiss()
                        true
                    },
                )
            },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = MeloSpacing.md, end = MeloSpacing.sm, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SpinningDisc(track, isPlaying)
            Column(modifier = Modifier.weight(1f).padding(horizontal = MeloSpacing.md)) {
                Text(
                    track.title,
                    color = Paper,
                    style = MeloType.RowTitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    track.artist,
                    color = Paper.copy(alpha = 0.72f),
                    style = MeloType.Caption,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            ActionIcon(
                type = if (isPlaying) IconType.Pause else IconType.Play,
                label = if (isPlaying) "Pause" else "Play",
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onPlayPause()
                },
                fill = Lime,
                iconColor = Ink,
                size = 48.dp,
            )
            ActionIcon(IconType.Next, "Next track", onNext, iconColor = Paper)
        }
        MiniPlayerProgress(positionState, track.durationMs)
    }
}

/** The track's artwork as a record. It turns while music plays and holds its angle when paused. */
@Composable
private fun SpinningDisc(track: PlaybackTrack, isPlaying: Boolean) {
    val reduceMotion = LocalReduceMotion.current
    // Read only inside graphicsLayer, so the spin never recomposes anything.
    // Updates are capped near 30 fps to save battery.
    var angle by remember(track.id) { mutableFloatStateOf(0f) }
    LaunchedEffect(isPlaying, reduceMotion, track.id) {
        if (!isPlaying || reduceMotion) return@LaunchedEffect
        var last = 0L
        while (true) {
            val now = withFrameMillis { it }
            if (last == 0L) {
                last = now
            } else if (now - last >= 32L) {
                angle = (angle + (now - last) / 1000f * 30f) % 360f
                last = now
            }
        }
    }
    Box(contentAlignment = Alignment.Center) {
        GeometricCover(
            index = track.id.hashCode().and(Int.MAX_VALUE),
            modifier = Modifier.size(46.dp).graphicsLayer { rotationZ = angle },
            shape = CircleShape,
            artwork = track.artwork,
        )
        Box(
            Modifier.size(12.dp).clip(CircleShape).background(LocalMeloPalette.current.navSurface),
        )
    }
}

/** Sole reader of the position tick here, and only in the draw phase. */
@Composable
private fun MiniPlayerProgress(positionState: State<Long>, durationMs: Long) {
    Box(
        Modifier.fillMaxWidth().height(2.dp).drawBehind {
            drawRect(Paper.copy(alpha = 0.14f))
            if (durationMs > 0) {
                val progress = (positionState.value.toFloat() / durationMs).coerceIn(0f, 1f)
                drawRect(Lime, size = Size(size.width * progress, size.height))
            }
        },
    )
}
