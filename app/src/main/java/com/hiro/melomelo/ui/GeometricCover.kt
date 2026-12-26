package com.hiro.melomelo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import coil.compose.AsyncImage
import coil.request.ImageRequest

@Composable
internal fun GeometricCover(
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
