package com.hiro.melomelo.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.TextureView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import kotlin.math.cos
import kotlin.math.sin

private const val CANVAS = "canvas_enabled"

@Composable
internal fun canvasEnabled(): MutableState<Boolean> {
    val context = LocalContext.current
    return remember { mutableStateOf(context.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE)
        .getBoolean(CANVAS, true)) }
}

@Composable
internal fun CanvasSetting(enabled: MutableState<Boolean> = canvasEnabled()) {
    val context = LocalContext.current
    SwitchRow("Canvas", if (LocalReduceMotion.current) "Motion is disabled by your system settings"
        else "Animate the artwork or loop a video in Now Playing",
        enabled.value, {
            enabled.value = it
            context.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE).edit().putBoolean(CANVAS, it).apply()
        }, Modifier.padding(top = MeloSpacing.md))
}

/** An eight-second seamless line field. Only the draw phase reads the clock. */
@Composable
internal fun MotionCanvas(color: Color, seed: Int, animate: Boolean, modifier: Modifier, orbital: Boolean = false) {
    // Keep the last drawn phase while paused. Restarting from zero would make a visible jump.
    val phase = remember(seed) { floatArrayOf(0f) }
    val start = remember(seed, animate) { phase[0] }
    val clock = if (animate && !LocalReduceMotion.current) {
        rememberInfiniteTransition(label = "canvas").animateFloat(
            start, start + 6.2831855f, infiniteRepeatable(tween(8000, easing = LinearEasing), RepeatMode.Restart),
            label = "orbit",
        )
    } else null
    val path = remember { Path() }
    Canvas(modifier) {
        if (clock != null) phase[0] = clock.value % 6.2831855f
        val t = phase[0] + (seed % 100) * 0.0628f
        val w = size.width
        val h = size.height
        if (w <= 0 || h <= 0) return@Canvas
        val glow = Offset(w * (0.5f + cos(t) * 0.39f), h * (0.36f + sin(t) * 0.15f))
        drawRect(Brush.radialGradient(listOf(color.copy(alpha = 0.26f), Color.Transparent), glow, w * 0.86f))
        if (orbital) {
            // Project a stack of tilted rings into the space above the controls.
            val center = Offset(w / 2f, h * 0.31f)
            val r = minOf(w * 0.34f, h * 0.17f)
            val violet = Color(0xFFA497FF)
            drawCircle(Brush.radialGradient(listOf(violet.copy(alpha = 0.32f), Color.Transparent),
                center, r * 1.6f), r * 1.6f, center)
            repeat(44) { index ->
                val fraction = index / 43f
                val a = fraction * 3.14159f
                val rx = r * (0.91f + 0.11f * sin(t + a * 2))
                val ry = r * (0.24f + 0.30f * (1 + cos(a * 2 - t)))
                val pivot = center + Offset(r * 0.21f * cos(a * 2 + t), r * 0.24f * sin(a * 2 + t))
                rotate(180 * fraction + 24 * cos(t), pivot) {
                    drawOval(color.mixedWith(violet, fraction).copy(alpha = 0.72f),
                        pivot - Offset(rx, ry), Size(rx * 2, ry * 2), style = Stroke(1.25.dp.toPx()))
                }
            }
            return@Canvas
        }
        repeat(20) { i ->
            val f = i / 19f
            val y = h * (0.27f + f * 0.36f)
            val swing = sin(t + f * 2f)
            path.reset()
            path.moveTo(-w * 0.1f, y + h * 0.14f * cos(t))
            path.cubicTo(w * 0.32f, y + h * 0.44f * swing,
                w * 0.65f, y - h * 0.56f * swing,
                w * 1.1f, y - h * (0.23f + 0.14f * sin(t)))
            drawPath(path, color.copy(alpha = 0.08f + 0.16f * f), style = Stroke(1.dp.toPx()))
        }
    }
}

@Composable
internal fun TrackCanvas(
    id: String, accent: Color, playing: Boolean, showOptions: Boolean, dismiss: () -> Unit, modifier: Modifier,
    noArtwork: Boolean, youtubeId: String?, musicPlaying: Boolean, pauseMusic: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE) }
    val enabled = canvasEnabled()
    val key = "canvas_clip_$id"
    var clip by remember(key) { mutableStateOf(prefs.getString(key, null)) }
    var issue by remember(key) { mutableStateOf<String?>(null) }
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    fun setClip(next: String?) {
        val previous = clip
        prefs.edit().putString(key, next).apply()
        if (previous != null && previous !in prefs.all.values) {
            runCatching { context.contentResolver.releasePersistableUriPermission(
                Uri.parse(previous), Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        }
        clip = next
        issue = null
    }
    var pickingFor by rememberSaveable { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && pickingFor == id) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }.onSuccess {
                setClip(uri.toString())
                dismiss()
            }.onFailure { issue = "Choose a local video that allows ongoing access." }
        }
    }
    var watching by remember(id) { mutableStateOf<String?>(null) }
    val foreground = lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    LaunchedEffect(foreground, musicPlaying) {
        if (!foreground || musicPlaying) watching = null
    }
    if (watching != null && foreground && !musicPlaying) {
        YouTubeCanvasPlayer(watching!!) { watching = null }
        return
    }
    if (enabled.value && !LocalReduceMotion.current && lifecycle.isAtLeast(Lifecycle.State.RESUMED)) {
        val video = clip
        if (video == null || issue != null) {
            MotionCanvas(accent, id.hashCode(), playing, modifier, orbital = noArtwork)
        } else {
            key(video) {
                SilentClip(video, playing, modifier) { issue = "Video unavailable. Choose another clip." }
            }
        }
    }
    if (showOptions) MeloSheet("Canvas", dismiss) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            YouTubeCanvasPicker(id, youtubeId) { video ->
                if (musicPlaying) pauseMusic()
                dismiss()
                watching = video
            }
            CanvasSetting(enabled)
        if (enabled.value) {
            Text("Pick a short video from this device for this song. It will loop without sound.",
                color = LocalMeloPalette.current.muted, style = MeloType.Body)
            issue?.let { Text(it, color = LocalMeloPalette.current.error, style = MeloType.Body) }
            MeloPrimaryButton(if (clip == null) "Choose video" else "Replace video",
                { pickingFor = id; picker.launch(arrayOf("video/*")) }, Modifier.fillMaxWidth().padding(top = MeloSpacing.lg))
            if (clip != null) MeloGhostButton("Use animated artwork", { setClip(null); dismiss() },
                Modifier.fillMaxWidth().padding(top = MeloSpacing.sm))
        }
        }
    }
}

@Composable
private fun SilentClip(uri: String, playing: Boolean, modifier: Modifier, onError: () -> Unit) {
    val context = LocalContext.current
    val view = remember { TextureView(context) }
    val player = remember { ExoPlayer.Builder(context).build() }
    DisposableEffect(player) {
        player.volume = 0f
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true).build()
        player.repeatMode = Player.REPEAT_MODE_ONE
        player.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) = onError()
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                view.post {
                    if (view.width > 0 && view.height > 0 && videoSize.width > 0 && videoSize.height > 0) {
                        val scale = videoSize.width * videoSize.pixelWidthHeightRatio * view.height /
                            (videoSize.height.toFloat() * view.width)
                        view.setTransform(android.graphics.Matrix().apply {
                            setScale(maxOf(1f, scale), maxOf(1f, 1f / scale), view.width / 2f, view.height / 2f)
                        })
                    }
                }
            }
        })
        player.setVideoTextureView(view)
        player.setMediaItem(MediaItem.fromUri(uri))
        player.prepare()
        onDispose { player.clearVideoTextureView(view); player.release() }
    }
    AndroidView(factory = { view }, modifier = modifier, update = { player.playWhenReady = playing })
}
