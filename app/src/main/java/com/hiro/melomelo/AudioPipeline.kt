package com.hiro.melomelo

import android.media.AudioDeviceInfo
import android.media.AudioRouting
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import kotlinx.coroutines.flow.MutableStateFlow
import java.lang.ref.WeakReference

internal fun Int.isUsbAudio() = this == AudioDeviceInfo.TYPE_USB_DEVICE ||
    this == AudioDeviceInfo.TYPE_USB_HEADSET || this == AudioDeviceInfo.TYPE_USB_ACCESSORY

/** A null preference hands routing back to Android, even with a DAC attached. */
internal fun <T> preferredOutput(mode: String, usb: T?, picked: T?): T? = when (mode) {
    "usb", "auto" -> usb
    "exact" -> picked
    else -> null
}

internal fun effectiveMode(mode: String, usbConnected: Boolean) =
    if (mode == "auto") (if (usbConnected) "usb" else "standard") else mode

internal data class PipelineStatus(
    val title: String? = null,
    val playing: Boolean = false,
    val format: String? = null,
    val inputRate: Int = 0,
    val decoder: String? = null,
    val outputRate: Int = 0,
    val encoding: Int = 0,
    val channels: Int = 0,
    val device: AudioDeviceInfo? = null,
    val effects: Boolean = false,
)

// The service runs in the app process. Never restore measurements from a previous session.
internal val audioPipeline = MutableStateFlow(PipelineStatus())

/** Each player owns a probe. The service publishes only the session player's measurements. */
internal class AudioProbe(private val changed: () -> Unit) : AnalyticsListener {
    private val main = Handler(Looper.getMainLooper())
    private var track = WeakReference<AudioTrack>(null)
    private var decoder: String? = null
    private var output: AudioSink.AudioTrackConfig? = null
    private val routing = AudioRouting.OnRoutingChangedListener { changed() }
    private var closed = false

    fun observe(newTrack: AudioTrack) {
        main.post {
            if (closed || newTrack.state != AudioTrack.STATE_INITIALIZED) return@post
            detach()
            track = WeakReference(newTrack)
            newTrack.addOnRoutingChangedListener(routing, main)
            changed()
        }
    }

    private fun detach() {
        track.get()?.removeOnRoutingChangedListener(routing)
        track.clear()
    }

    fun close() {
        closed = true
        detach()
    }

    override fun onAudioDecoderInitialized(
        eventTime: AnalyticsListener.EventTime, decoderName: String, initializedTimestampMs: Long,
        initializationDurationMs: Long,
    ) {
        decoder = decoderName
        changed()
    }

    override fun onAudioDecoderReleased(eventTime: AnalyticsListener.EventTime, decoderName: String) {
        decoder = null
        changed()
    }

    override fun onAudioTrackInitialized(eventTime: AnalyticsListener.EventTime, audioTrackConfig: AudioSink.AudioTrackConfig) {
        output = audioTrackConfig
        changed()
    }

    override fun onEvents(player: androidx.media3.common.Player, events: AnalyticsListener.Events) {
        if (events.contains(AnalyticsListener.EVENT_AUDIO_INPUT_FORMAT_CHANGED)) changed()
    }

    fun snapshot(player: ExoPlayer, effects: Boolean): PipelineStatus {
        val item = player.currentMediaItem ?: return PipelineStatus()
        val input = player.audioFormat
        val sink = track.get()?.takeIf { it.state == AudioTrack.STATE_INITIALIZED && input != null }
        val config = output.takeIf { sink != null }
        return PipelineStatus(
            title = item.mediaMetadata.title?.toString().orEmpty(),
            playing = player.isPlaying,
            format = input?.let(AudioFidelity::describeFormat),
            inputRate = input?.sampleRate ?: 0,
            decoder = decoder.takeIf { input != null },
            outputRate = config?.sampleRate ?: 0,
            encoding = config?.encoding ?: 0,
            channels = config?.channelConfig?.let(Integer::bitCount) ?: 0,
            device = if (player.isPlaying) runCatching { sink?.routedDevice }.getOrNull() else null,
            effects = effects,
        )
    }
}
