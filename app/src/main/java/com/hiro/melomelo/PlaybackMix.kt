package com.hiro.melomelo

/** Smoothstep with zero slope at both endpoints. */
internal fun sourceMix(progress: Float): Float {
    val t = progress.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}
