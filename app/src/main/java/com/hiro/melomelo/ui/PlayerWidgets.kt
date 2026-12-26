package com.hiro.melomelo.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hiro.melomelo.LyricLine

@Composable
internal fun SyncedLyricsList(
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
                "Lyrics from LRCLIB",
                color = muted,
                style = MeloType.Caption,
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
                Spacer(Modifier.height(28.dp))
            } else {
                Text(
                    text = currentLine.text,
                    modifier = Modifier.padding(end = 20.dp)
                        .clickable { onSeek(currentLine.timeMs) },
                    color = foreground.copy(alpha = if (activeIndex < 0) 0.45f else 1f),
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 22.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.4).sp,
                    textAlign = TextAlign.Start,
                )
            }
        }
    }
}

private val THUMB_RADIUS = 7.dp

@Composable
internal fun PlaybackProgressSection(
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
    // Pull the labels into the slider's touch padding.
    Row(
        modifier = Modifier.fillMaxWidth().offset(y = (-8).dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(formatTime(positionMs), color = mutedColor, style = MeloType.Caption)
        Text("-${formatTime(durationMs - positionMs)}", color = mutedColor, style = MeloType.Caption)
    }
}

@Composable
internal fun PlaybackProgress(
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
                    val inset = THUMB_RADIUS.toPx()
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
        val inset = THUMB_RADIUS.toPx()
        val y = size.height / 2
        val endX = size.width - inset
        val currentX = inset + (endX - inset) * displayProgress
        val strokeWidth = 5.dp.toPx()
        drawLine(
            color = trackColor,
            start = Offset(inset, y),
            end = Offset(endX, y),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
        if (displayProgress > 0f) {
            drawLine(
                color = progressColor,
                start = Offset(inset, y),
                end = Offset(currentX, y),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
        }
        drawCircle(progressColor, radius = inset * thumbScale, center = Offset(currentX, y))
    }
}

internal fun formatTime(timeMs: Long): String {
    val totalSeconds = timeMs.coerceAtLeast(0L) / 1000
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}
