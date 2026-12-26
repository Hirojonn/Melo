package com.hiro.melomelo.ui

import android.media.AudioDeviceInfo
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import com.hiro.melomelo.AddonClient
import com.hiro.melomelo.AddonConfig
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hiro.melomelo.audioPipeline
import com.hiro.melomelo.isUsbAudio
import com.hiro.melomelo.PipelineStatus
import com.hiro.melomelo.AudioFidelity
import com.hiro.melomelo.PlaybackTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Switch the current song's source, and see what is being decoded and sent to the output. */
@Composable
internal fun SourceSheet(track: PlaybackTrack?, onSwitchSource: (String) -> Unit, onDismiss: () -> Unit) {
    val palette = LocalMeloPalette.current
    val context = LocalContext.current
    val info by audioPipeline.collectAsStateWithLifecycle()
    val mode by rememberFidelityPref(AudioFidelity.KEY_OUTPUT_MODE)
    val devices by rememberOutputDevices()

    var sources by remember { mutableStateOf<List<AddonConfig>>(emptyList()) }
    var reload by remember { mutableIntStateOf(0) }
    var adding by remember { mutableStateOf(false) }
    LaunchedEffect(reload) {
        sources = withContext(Dispatchers.IO) { AddonClient.loadConfigs(context) }
    }

    val localTrack = track?.localTrack
    val isYouTube = localTrack?.isYouTubeStream == true
    val sourceName = when {
        localTrack == null -> UNKNOWN
        localTrack.isLocalFile -> "File on this device"
        isYouTube -> "YouTube Music"
        else -> sources.firstOrNull { it.id == localTrack.sourceId }?.name ?: localTrack.onlineSourceName() ?: UNKNOWN
    }

    MeloSheet("Source and audio", onDismiss, subtitle = track?.title) {
        Column(
            modifier = Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(MeloSpacing.sm),
        ) {
            if (localTrack?.isStreaming == true) {
                fun switchTo(id: String) {
                    onSwitchSource(id)
                    onDismiss()
                }
                OptionRow("YouTube Music", null, isYouTube) { switchTo("yt") }
                sources.filter { it.enabled }.forEach { config ->
                    OptionRow(config.name, config.quality, !isYouTube && localTrack.sourceId == config.id) { switchTo(config.id) }
                }
                Text(
                    "Melo looks for a lossless copy by itself. Pick a source to switch this song by hand.",
                    modifier = Modifier.padding(bottom = MeloSpacing.sm),
                    color = palette.muted,
                    style = MeloType.Body,
                )
            }

            PipelineCard(info, outputModeLabel(mode ?: "auto", devices.any { it.type.isUsbAudio() }), sourceName)

            if (adding) {
                MeloCard {
                    AddSourceForm(onAdded = {
                        adding = false
                        reload++
                    })
                }
            } else {
                MeloGhostButton("Add online source", { adding = true }, Modifier.fillMaxWidth())
            }
        }
    }
}

private const val UNKNOWN = "—"

@Composable
internal fun PipelineCard(info: PipelineStatus, mode: String, sourceName: String?) {
    val palette = LocalMeloPalette.current
    val route = info.device
    val rateCheck = when {
        info.inputRate <= 0 || info.outputRate <= 0 -> "Waiting for audio"
        info.inputRate == info.outputRate -> "Rates match at AudioTrack"
        else -> "Rate changed before output"
    }
    InfoCard("Audio pipeline") {
        InfoRow("Track", info.title?.ifBlank { null } ?: "Nothing playing")
        InfoRow("Source", sourceName ?: UNKNOWN)
        InfoRow("Input", info.format ?: UNKNOWN)
        InfoRow("Decoder", info.decoder ?: UNKNOWN)
        InfoRow("Melo effects", if (info.effects) "On" else "Off")
        InfoRow("AudioTrack", listOf(sampleRateLabel(info.outputRate), encodingLabel(info.encoding),
            channelLabel(info.channels)).filter { it != UNKNOWN }.joinToString(" · ").ifBlank { UNKNOWN })
        InfoRow("Mode", mode)
        InfoRow("Active output", route?.let(::audioDeviceLabel) ?: if (info.playing) "Unreported" else "Idle")
        if (route?.type?.isUsbAudio() == true) {
            InfoRow("DAC capabilities", usbCapability(route))
        }
        MeloDivider(Modifier.padding(vertical = MeloSpacing.md))
        Text(rateCheck, color = palette.accentText, style = MeloType.Button)
        Text("Android can still mix or resample audio after this point. Hardware bit depth can’t be verified.",
            color = palette.muted, style = MeloType.Body)
    }
}

/** Highest format Android reports for the connected DAC. */
private fun usbCapability(device: AudioDeviceInfo): String {
    val maxRate = device.sampleRates.maxOrNull() ?: 0
    val maxBits = device.encodings.maxOfOrNull { encoding ->
        when (encoding) {
            android.media.AudioFormat.ENCODING_PCM_32BIT, android.media.AudioFormat.ENCODING_PCM_FLOAT -> 32
            android.media.AudioFormat.ENCODING_PCM_24BIT_PACKED -> 24
            android.media.AudioFormat.ENCODING_PCM_16BIT -> 16
            else -> 0
        }
    } ?: 0
    return listOfNotNull(
        "$maxBits-bit".takeIf { maxBits > 0 },
        sampleRateLabel(maxRate).takeIf { maxRate > 0 },
    ).joinToString(" ").ifBlank { UNKNOWN }
}

@Composable
private fun InfoCard(title: String, content: @Composable () -> Unit) {
    MeloCard {
        Text(title, color = LocalMeloPalette.current.foreground, style = MeloType.RowTitle)
        content()
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val palette = LocalMeloPalette.current
    Row(Modifier.fillMaxWidth().padding(top = MeloSpacing.sm)) {
        Text(label, color = palette.muted, style = MeloType.Body)
        Text(
            value,
            modifier = Modifier.weight(1f).padding(start = MeloSpacing.lg),
            color = palette.foreground,
            style = MeloType.Body,
            textAlign = TextAlign.End,
        )
    }
}
