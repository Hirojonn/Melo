package com.hiro.melomelo.ui

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.hiro.melomelo.AudioFidelity
import com.hiro.melomelo.isUsbAudio
import kotlin.math.roundToInt

/** Connected outputs, kept current as devices come and go. */
@Composable
internal fun rememberOutputDevices(): State<List<AudioDeviceInfo>> {
    val context = LocalContext.current
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val devices = remember { mutableStateOf(audioManager.outputDevices()) }
    DisposableEffect(audioManager) {
        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
                devices.value = audioManager.outputDevices()
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
                devices.value = audioManager.outputDevices()
            }
        }
        audioManager.registerAudioDeviceCallback(callback, null)
        onDispose { audioManager.unregisterAudioDeviceCallback(callback) }
    }
    return devices
}

private enum class OutputSheet { Device, Mode }

/** Equalizer, bass boost and output routing. */
@Composable
internal fun AudioOutputSettings() {
    val palette = LocalMeloPalette.current
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(AudioFidelity.PREFS_NAME, Context.MODE_PRIVATE) }
    var eqPreset by remember { mutableStateOf(prefs.getString(AudioFidelity.KEY_EQ_PRESET, "Flat") ?: "Flat") }
    var bassBoost by remember { mutableFloatStateOf(prefs.getInt(AudioFidelity.KEY_BASS_BOOST, 0).toFloat()) }
    val devices by rememberOutputDevices()
    var deviceType by remember { mutableIntStateOf(prefs.getInt(AudioFidelity.KEY_OUTPUT_DEVICE_TYPE, -1)) }
    var deviceName by remember { mutableStateOf(prefs.getString(AudioFidelity.KEY_OUTPUT_DEVICE_NAME, null)) }
    var outputMode by remember {
        mutableStateOf(prefs.getString(AudioFidelity.KEY_OUTPUT_MODE, null) ?: "auto")
    }
    var sheet by remember { mutableStateOf<OutputSheet?>(null) }

    fun selectDevice(device: AudioDeviceInfo?) {
        deviceType = device?.type ?: -1
        deviceName = device?.productName?.toString()
        // A specific device is forced ("exact"); System default returns to
        // Android's own routing ("standard").
        outputMode = if (device == null) "standard" else "exact"
        prefs.edit()
            .putInt(AudioFidelity.KEY_OUTPUT_DEVICE_TYPE, deviceType)
            .putString(AudioFidelity.KEY_OUTPUT_MODE, outputMode)
            .putString(AudioFidelity.KEY_OUTPUT_DEVICE_NAME, deviceName) // null removes it
            .apply()
        sheet = null
    }

    val usb = devices.firstOrNull { it.type.isUsbAudio() }
    val modeLabel = outputModeLabel(outputMode, usb != null)
    val deviceLabel = when (outputMode) {
        "exact" -> devices.firstOrNull {
            it.type == deviceType && (deviceName == null || it.productName?.toString() == deviceName)
        }?.let(::audioDeviceLabel) ?: "Selected device disconnected"
        "usb", "auto" -> usb?.let(::audioDeviceLabel) ?: "System default"
        else -> "System default"
    }

    MeloCard {
        TitleAndSubtitle("Equalizer", "Phone speaker only, so headphones and DACs stay untouched")
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = MeloSpacing.xs).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(MeloSpacing.sm),
        ) {
            AudioFidelity.PRESETS.forEach { preset ->
                MeloChip(preset, eqPreset == preset) {
                    eqPreset = preset
                    prefs.edit().putString(AudioFidelity.KEY_EQ_PRESET, preset).apply()
                }
            }
        }
        Row(Modifier.padding(top = MeloSpacing.md), verticalAlignment = Alignment.CenterVertically) {
            TitleAndSubtitle("Bass boost", null, Modifier.weight(1f))
            Text("${bassBoost.roundToInt()}%", color = palette.muted, style = MeloType.Button)
        }
        Slider(
            value = bassBoost,
            onValueChange = {
                bassBoost = it
                prefs.edit().putInt(AudioFidelity.KEY_BASS_BOOST, it.roundToInt()).apply()
            },
            modifier = Modifier.semantics { contentDescription = "Bass boost" },
            valueRange = 0f..100f,
            colors = SliderDefaults.colors(
                thumbColor = palette.foreground,
                activeTrackColor = palette.foreground,
                inactiveTrackColor = palette.surfaceVariant,
            ),
        )
        MeloDivider(Modifier.padding(top = MeloSpacing.sm))
        NavigationRow("Output device", deviceLabel) { sheet = OutputSheet.Device }
        MeloDivider()
        NavigationRow("Output mode", modeLabel) { sheet = OutputSheet.Mode }
    }

    when (sheet) {
        OutputSheet.Device -> MeloSheet(
            "Output device",
            onDismiss = { sheet = null },
            subtitle = "Picking a device switches to Exact mode.",
        ) {
            SheetList {
                OptionRow("System default", "Let Android choose", outputMode == "standard") { selectDevice(null) }
                devices.forEach { device ->
                    OptionRow(
                        title = audioDeviceLabel(device),
                        subtitle = when (device.type) {
                            AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET -> "USB audio"
                            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                            AudioDeviceInfo.TYPE_BLE_HEADSET,
                            AudioDeviceInfo.TYPE_BLE_SPEAKER,
                            -> "Bluetooth"
                            else -> null
                        },
                        selected = outputMode == "exact" && device.type == deviceType && device.productName?.toString() == deviceName,
                        onClick = { selectDevice(device) },
                    )
                }
            }
        }
        OutputSheet.Mode -> MeloSheet(
            "Output mode",
            onDismiss = { sheet = null },
            subtitle = "Changes apply right away.",
        ) {
            SheetList {
                outputModeOptions.forEach { option ->
                    OptionRow(option.label, option.description, outputMode == option.value) {
                        if (option.value == "exact" && deviceType < 0) {
                            sheet = OutputSheet.Device
                            return@OptionRow
                        }
                        outputMode = option.value
                        prefs.edit().putString(AudioFidelity.KEY_OUTPUT_MODE, option.value).apply()
                        sheet = null
                    }
                }
            }
        }
        null -> Unit
    }
}

@Composable
private fun SheetList(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(MeloSpacing.sm),
    ) { content() }
}
