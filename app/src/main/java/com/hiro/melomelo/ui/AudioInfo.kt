package com.hiro.melomelo.ui

import android.media.AudioDeviceInfo
import android.media.AudioManager
import com.hiro.melomelo.effectiveMode

internal val outputDeviceTypes = setOf(
    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
    AudioDeviceInfo.TYPE_BUILTIN_EARPIECE,
    AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
    AudioDeviceInfo.TYPE_WIRED_HEADSET,
    AudioDeviceInfo.TYPE_USB_ACCESSORY,
    AudioDeviceInfo.TYPE_USB_DEVICE,
    AudioDeviceInfo.TYPE_USB_HEADSET,
    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
    AudioDeviceInfo.TYPE_BLE_HEADSET,
    AudioDeviceInfo.TYPE_BLE_SPEAKER,
    AudioDeviceInfo.TYPE_HDMI,
    AudioDeviceInfo.TYPE_LINE_ANALOG,
    AudioDeviceInfo.TYPE_DOCK,
)

internal fun AudioManager.outputDevices(): List<AudioDeviceInfo> =
    getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        .filter { it.type in outputDeviceTypes }
        .distinctBy { "${it.type}:${it.productName}" }

internal fun audioDeviceLabel(device: AudioDeviceInfo): String {
    val product = device.productName?.toString()?.takeIf { it.isNotBlank() }
    return when (device.type) {
        AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_ACCESSORY ->
            product?.let { "USB · $it" } ?: "USB DAC"
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Built-in speaker"
        AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "Earpiece"
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> product ?: "Wired headphones"
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> product ?: "Bluetooth audio"
        AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER -> product ?: "Bluetooth LE audio"
        AudioDeviceInfo.TYPE_HDMI -> "HDMI"
        AudioDeviceInfo.TYPE_LINE_ANALOG -> "Line out"
        else -> product ?: "Audio device"
    }
}

// Media3 C.Encoding values (Format.pcmEncoding, AudioTrackConfig.encoding).
internal fun encodingLabel(encoding: Int): String = when (encoding) {
    androidx.media3.common.C.ENCODING_PCM_8BIT -> "8-bit"
    androidx.media3.common.C.ENCODING_PCM_16BIT -> "16-bit"
    androidx.media3.common.C.ENCODING_PCM_24BIT -> "24-bit"
    androidx.media3.common.C.ENCODING_PCM_32BIT -> "32-bit"
    androidx.media3.common.C.ENCODING_PCM_FLOAT -> "Float32"
    else -> "—"
}

internal fun sampleRateLabel(rate: Int): String = if (rate <= 0) {
    "—"
} else if (rate % 1000 == 0) {
    "${rate / 1000} kHz"
} else {
    String.format("%.1f kHz", rate / 1000f)
}

internal fun channelLabel(channels: Int): String = when (channels) {
    1 -> "Mono"
    2 -> "Stereo"
    6 -> "5.1"
    8 -> "7.1"
    else -> if (channels > 0) "$channels ch" else "—"
}

internal data class OutputModeOption(val value: String, val label: String, val description: String)

internal val outputModeOptions = listOf(
    OutputModeOption("auto", "Auto", "Prefer USB when connected and return to Standard when unplugged"),
    OutputModeOption("standard", "Standard", "Android picks the output and may resample"),
    OutputModeOption("exact", "Exact", "Prefer the selected device while connected"),
    OutputModeOption("usb", "USB DAC", "Prefer USB and use Android’s default while disconnected"),
)

internal fun outputModeLabel(mode: String, usb: Boolean): String {
    val effective = effectiveMode(mode, usb)
    val label = outputModeOptions.firstOrNull { it.value == effective }?.label ?: "Standard"
    return when {
        mode == "auto" -> "Auto · $label"
        mode == "usb" && !usb -> "USB DAC · disconnected"
        else -> label
    }
}
