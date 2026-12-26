package com.hiro.melomelo.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.hiro.melomelo.Track
import com.hiro.melomelo.audioPipeline
import com.hiro.melomelo.isUsbAudio
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import coil.imageLoader
import com.hiro.melomelo.AudioFidelity
import com.hiro.melomelo.BuildConfig
import com.hiro.melomelo.CrossfadeTiming
import com.hiro.melomelo.GoogleSignInActivity
import com.hiro.melomelo.YouTubeAccount
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun SettingsScreen(
    permissionGranted: Boolean,
    onRequestPermission: () -> Unit,
    themeMode: String,
    onThemeModeChange: (String) -> Unit,
    track: Track? = null,
) {
    Column(
        modifier = Modifier.fillMaxSize().background(LocalMeloPalette.current.background)
            .verticalScroll(rememberScrollState())
            .padding(
                start = MeloSpacing.screen,
                end = MeloSpacing.screen,
                top = MeloSpacing.sm,
                bottom = MeloSpacing.bottomBar,
            ),
    ) {
        ScreenTitle("Settings")
        PipelineSummary(track)

        SettingsSection("Appearance") {
            MeloCard {
                MeloSegmented(
                    options = listOf("system" to "System", "light" to "Light", "dark" to "Dark"),
                    selected = themeMode,
                    onSelect = onThemeModeChange,
                )
                CanvasSetting()
            }
        }
        SettingsSection("Playback") { PlaybackSettings() }
        SettingsSection("Sound and output") { AudioOutputSettings() }
        SettingsSection("Online sources") {
            YouTubeAccountCard(Modifier.padding(bottom = MeloSpacing.sm))
            OnlineSourcesCard()
        }
        SettingsSection("Storage") {
            MeloCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TitleAndSubtitle(
                        "Music on this device",
                        if (permissionGranted) "Melo can read your audio files" else "Allow access to list your music",
                        Modifier.weight(1f).padding(end = MeloSpacing.md),
                    )
                    if (!permissionGranted) MeloPrimaryButton("Allow", onRequestPermission)
                }
                MeloDivider(Modifier.padding(vertical = MeloSpacing.md))
                ArtworkCacheRow()
            }
        }
        Text(
            "Melo ${BuildConfig.VERSION_NAME}",
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = MeloSpacing.xl),
            color = LocalMeloPalette.current.muted,
            style = MeloType.Caption,
        )
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    SectionHeader(title, Modifier.padding(top = MeloSpacing.lg, bottom = MeloSpacing.xs))
    content()
}

@Composable
private fun PlaybackSettings() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(AudioFidelity.PREFS_NAME, Context.MODE_PRIVATE) }
    var crossfadeMs by remember {
        mutableIntStateOf(prefs.getInt(AudioFidelity.KEY_CROSSFADE_MS, CrossfadeTiming.MEDIUM_MS.toInt()))
    }
    var autoplay by remember { mutableStateOf(prefs.getBoolean(AudioFidelity.KEY_AUTOPLAY, true)) }
    MeloCard {
        TitleAndSubtitle(
            "Crossfade",
            "Blend the end of a song into the next. Short songs fade less. Skipping and repeating one song never fade.",
        )
        MeloSegmented(
            options = listOf(
                CrossfadeTiming.OFF.toInt() to "Off",
                CrossfadeTiming.SHORT_MS.toInt() to "3 s",
                CrossfadeTiming.MEDIUM_MS.toInt() to "6 s",
                CrossfadeTiming.LONG_MS.toInt() to "12 s",
            ),
            selected = crossfadeMs,
            onSelect = {
                crossfadeMs = it
                prefs.edit().putInt(AudioFidelity.KEY_CROSSFADE_MS, it).apply()
            },
            modifier = Modifier.padding(top = MeloSpacing.md),
        )
        MeloDivider(Modifier.padding(vertical = MeloSpacing.md))
        SwitchRow(
            title = "Autoplay similar songs",
            subtitle = "Keep playing related songs when the queue ends",
            checked = autoplay,
            onCheckedChange = {
                autoplay = it
                prefs.edit().putBoolean(AudioFidelity.KEY_AUTOPLAY, it).apply()
            },
        )
    }
}

@Composable
private fun YouTubeAccountCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val account by YouTubeAccount.profile.collectAsStateWithLifecycle()
    MeloCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TitleAndSubtitle(
                "YouTube Music",
                account?.name ?: "Connect to see music you’ve liked",
                Modifier.weight(1f).padding(end = MeloSpacing.md),
            )
            if (account != null) {
                MeloGhostButton("Sign out", { YouTubeAccount.connect(context, null) })
            } else {
                MeloPrimaryButton("Sign in", {
                    context.startActivity(Intent(context, GoogleSignInActivity::class.java))
                })
            }
        }
    }
}

@Composable
private fun ArtworkCacheRow() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var bytes by remember { mutableStateOf<Long?>(null) }
    suspend fun measure() {
        bytes = withContext(Dispatchers.IO) {
            runCatching { context.imageLoader.diskCache?.size }.getOrNull() ?: 0L
        }
    }
    LaunchedEffect(Unit) { measure() }
    Row(verticalAlignment = Alignment.CenterVertically) {
        TitleAndSubtitle(
            "Artwork cache",
            bytes?.let { "%.1f MB".format(it / 1048576.0) } ?: "Calculating…",
            Modifier.weight(1f).padding(end = MeloSpacing.md),
        )
        MeloGhostButton("Clear", {
            scope.launch {
                withContext(Dispatchers.IO) {
                    runCatching {
                        context.imageLoader.diskCache?.clear()
                        context.imageLoader.memoryCache?.clear()
                    }
                }
                measure()
            }
        })
    }
}

@Composable
private fun PipelineSummary(track: Track?) {
    val status by audioPipeline.collectAsStateWithLifecycle()
    var show by remember { mutableStateOf(false) }
    val mode by rememberFidelityPref(AudioFidelity.KEY_OUTPUT_MODE)
    val devices by rememberOutputDevices()
    val label = outputModeLabel(mode ?: "auto", devices.any { it.type.isUsbAudio() })
    Box(Modifier.padding(top = MeloSpacing.md).fillMaxWidth().clip(RoundedCornerShape(MeloRadius.lg))
        .background(Ink).clickable { show = true }) {
        MotionCanvas(Lime, 32, false, Modifier.matchParentSize())
        Box(Modifier.matchParentSize().background(androidx.compose.ui.graphics.Brush.horizontalGradient(
            listOf(Ink.copy(alpha = 0.84f), Ink.copy(alpha = 0.1f)))))
        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 16.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Audio pipeline", style = MeloType.Section, color = Paper)
                Text(status.device?.let(::audioDeviceLabel) ?: label, style = MeloType.Button, color = Lime)
                Text(status.format ?: "Play a track to check the signal", style = MeloType.Caption, color = Paper)
            }
            MeloIcon(IconType.ChevronRight, Modifier.size(32.dp), Paper)
        }
    }
    if (show) MeloSheet("Audio pipeline status", { show = false }) {
        Column(Modifier.verticalScroll(rememberScrollState())) { PipelineCard(status, label, rememberSourceName(track)) }
    }
}
