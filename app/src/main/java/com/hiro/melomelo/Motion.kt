package com.hiro.melomelo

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
 * Centralized motion tokens (Compose equivalent of the XML Motion.java spec):
 * durations, enter/exit easings (same curves as PathInterpolator(0.2,0,0,1)
 * and PathInterpolator(0.3,0,1,1)), and the spring used for gestures.
 * Reduced-motion is respected via [LocalReduceMotion] (system animator
 * duration scale == 0): callers fall back to instant/short fades.
 */
internal object MotionDurations {
    const val Fast = 100
    const val Base = 220
    const val Slow = 320
}

internal val MotionEnterEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
internal val MotionExitEasing = CubicBezierEasing(0.3f, 0f, 1f, 1f)

/** Spring for gestures/sheets/like-pop: stiffness 300, damping ratio 0.8. */
internal fun <T> motionSpring() =
    spring<T>(dampingRatio = 0.8f, stiffness = 300f)

internal fun <T> motionEnterTween(durationMs: Int = MotionDurations.Base) =
    tween<T>(durationMs, easing = MotionEnterEasing)

internal fun <T> motionExitTween(durationMs: Int = MotionDurations.Base) =
    tween<T>(durationMs, easing = MotionExitEasing)

/**
 * Press feedback: scale to 0.96 in 90ms while pressed, springs back on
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
        } else {
            tween(MotionDurations.Fast - 10)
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
