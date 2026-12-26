package com.hiro.melomelo.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.net.URI

internal fun youtubeCanvasId(input: String): String? {
    val raw = input.trim()
    val valid = Regex("[a-zA-Z0-9_-]{11}")
    if (valid.matches(raw)) return raw
    val url = runCatching { URI(raw) }.getOrNull() ?: return null
    if (url.scheme != "https" || url.userInfo != null) return null
    val path = url.path?.trim('/') ?: return null
    val candidate = when (url.host?.lowercase()) {
        "youtu.be" -> path
        "youtube.com", "www.youtube.com", "music.youtube.com", "m.youtube.com" -> when {
            path == "watch" -> url.rawQuery?.split('&')?.firstOrNull { it.startsWith("v=") }?.drop(2)
            path.startsWith("shorts/") || path.startsWith("embed/") -> path.substringAfter('/')
            else -> null
        }
        else -> null
    }
    return candidate?.takeIf(valid::matches)
}

@Composable
internal fun YouTubeCanvasPicker(id: String, original: String?, play: (String) -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE) }
    val key = "canvas_youtube_$id"
    val source = original?.let(::youtubeCanvasId)
    var link by remember(id) { mutableStateOf(prefs.getString(key, "").orEmpty()) }
    val video = if (link.isBlank()) source else youtubeCanvasId(link)
    TitleAndSubtitle("YouTube video", "Opens a looping player here and pauses Melo. Tap play in YouTube to start.")
    OutlinedTextField(link, { link = it }, singleLine = true,
        label = { Text(if (source == null) "YouTube link" else "Different YouTube link (optional)") },
        isError = link.isNotBlank() && video == null,
        modifier = Modifier.fillMaxWidth().padding(top = MeloSpacing.sm))
    MeloGhostButton(if (link.isBlank() && source != null) "Watch this track on YouTube" else "Watch YouTube video", {
        if (video != null) {
            prefs.edit().putString(key, if (link.isBlank()) null else "https://youtu.be/$video").apply()
            play(video)
        }
    }, Modifier.fillMaxWidth().padding(vertical = MeloSpacing.sm), enabled = video != null)
    MeloDivider()
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun YouTubeCanvasPlayer(video: String, dismiss: () -> Unit) {
    val context = LocalContext.current
    val link = "https://www.youtube.com/watch?v=$video"
    fun openExternal(uri: Uri) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
    }
    MeloSheet("YouTube", dismiss, "Close the video and tap play to resume your music.") {
        AndroidView(
            modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp).aspectRatio(16f / 9f),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                            if (!request.isForMainFrame) return false
                            if (request.hasGesture() && request.url.scheme == "https") openExternal(request.url)
                            return true
                        }
                    }
                    loadUrl("https://www.youtube.com/embed/$video?playsinline=1&loop=1&playlist=$video",
                        mapOf("Referer" to "https://${ctx.packageName}/"))
                }
            },
            onRelease = { it.stopLoading(); it.destroy() },
        )
        MeloGhostButton("Open in YouTube", { dismiss(); openExternal(Uri.parse(link)) },
            Modifier.fillMaxWidth().padding(top = MeloSpacing.sm))
    }
}
