package com.hiro.melomelo.ui

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import coil.imageLoader
import coil.request.ImageRequest
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

internal val DefaultPlayerBackdrop = Color(0xFF102E2B)
internal val DefaultPlayerAccent = Color(0xFF65D7B5)
internal val DefaultPlayerForeground = Color(0xFFE0F5EC)

internal data class ArtworkPalette(
    val backdrop: Color,
    val backdropDeep: Color,
    val accent: Color,
    val onBackdrop: Color,
    val onAccent: Color,
)

internal val DefaultArtworkPalette = ArtworkPalette(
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

internal fun Color.luminance(): Float = 0.299f * red + 0.587f * green + 0.114f * blue

internal fun paletteFromColors(dominant: Color): ArtworkPalette {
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

internal fun extractArtworkPalette(bitmap: Bitmap): ArtworkPalette {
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
internal val paletteDispatcher = Executors.newSingleThreadExecutor { runnable ->
    Thread(runnable, "palette-picker").apply { priority = Thread.NORM_PRIORITY - 2 }
}.asCoroutineDispatcher()

@Composable
internal fun rememberArtworkPalette(artwork: Any?): ArtworkPalette {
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
