package com.hiro.melomelo.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Centralized motion tokens based on Material 3 easing and duration guidance:
 * small elements 100-200ms, medium transitions 250-350ms, large transitions
 * 400-500ms. Enter uses emphasized decelerate (fast start, soft landing);
 * exit uses emphasized accelerate (soft start, fast leave).
 * Reduced-motion is respected via [LocalReduceMotion] (system animator
 * duration scale == 0): callers fall back to instant/short fades.
 */
internal object MotionDurations {
    const val Fast = 100
    const val Base = 200
    const val Slow = 280
    const val Enter = 240
    const val Exit = 160
    const val Large = 320
}

/** Emphasized decelerate: cubic-bezier(0.05, 0.7, 0.1, 1.0). */
internal val MotionEnterEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

/** Emphasized accelerate: cubic-bezier(0.3, 0.0, 0.8, 0.15). */
internal val MotionExitEasing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

/** Standard / emphasized begin-and-end curve: cubic-bezier(0.2, 0, 0, 1). */
internal val MotionStandardEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** Spring for gestures, sheets and like-pop: stiffness 380, damping 0.8. */
internal fun <T> motionSpring() =
    spring<T>(dampingRatio = 0.8f, stiffness = 380f)

/** Snappy spring for press release: quick settle with a small bounce. */
internal fun <T> motionPressSpring() =
    spring<T>(dampingRatio = 0.6f, stiffness = 600f)

internal fun <T> motionEnterTween(durationMs: Int = MotionDurations.Enter) =
    tween<T>(durationMs, easing = MotionEnterEasing)

internal fun <T> motionExitTween(durationMs: Int = MotionDurations.Exit) =
    tween<T>(durationMs, easing = MotionExitEasing)

internal fun <T> motionStandardTween(durationMs: Int = MotionDurations.Base) =
    tween<T>(durationMs, easing = MotionStandardEasing)

/**
 * Press feedback: scale to 0.96 in 90ms while pressed, then spring back on
 * release. Render-layer only (graphicsLayer transform — no layout, no
 * recomposition of content). Pair with a clickable sharing [source]:
 *
 * val source = remember { MutableInteractionSource() }
 * Modifier.pressScale(source).clickable(interactionSource = source, indication = null) { ... }
 */
@Composable
internal fun Modifier.pressScale(interactionSource: MutableInteractionSource): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val reduceMotion = LocalReduceMotion.current
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduceMotion) 0.96f else 1f,
        animationSpec = if (reduceMotion) {
            tween(0)
        } else if (pressed) {
            tween(80, easing = MotionEnterEasing)
        } else {
            motionPressSpring()
        },
        label = "press scale",
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
internal fun rememberPressInteractionSource(): MutableInteractionSource =
    remember { MutableInteractionSource() }
