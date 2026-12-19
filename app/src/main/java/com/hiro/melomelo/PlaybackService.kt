package com.hiro.melomelo

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.Player
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.audio.AudioOffloadSupport
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.core.app.NotificationCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Custom session command: swap the current track's source via standby-player crossfade. */
internal const val MELO_SWAP_ACTION = "com.hiro.melomelo.SWAP_SOURCE"
internal const val MELO_SWAP_URIS = "uris"
internal const val MELO_SWAP_IDS = "ids"
internal const val MELO_SWAP_TITLES = "titles"
internal const val MELO_SWAP_ARTISTS = "artists"
internal const val MELO_SWAP_ALBUMS = "albums"
internal const val MELO_SWAP_ARTWORKS = "artworks"
internal const val MELO_SWAP_INDEX = "index"
internal const val MELO_SWAP_POSITION = "position"

internal object AudioFidelity {
    const val PREFS_NAME = "melo_audio_fidelity"
    const val KEY_EQ_PRESET = "eq_preset"
    const val KEY_BASS_BOOST = "bass_boost"
    const val KEY_CROSSFADE_MS = "crossfade_ms"
    const val KEY_AUTOPLAY = "autoplay_enabled"
    const val KEY_ENHANCE_STATE = "enhance_state"
    const val ENHANCE_ORIGINAL = "original"
    const val ENHANCE_ENHANCING = "enhancing"
    const val ENHANCE_ENHANCED = "enhanced"
    const val KEY_OUTPUT_MODE = "output_mode"
    const val KEY_OUTPUT_DEVICE_TYPE = "output_device_type"
    const val KEY_OUTPUT_DEVICE_NAME = "output_device_name"
    const val KEY_CURRENT_FORMAT = "current_format_label"
    const val KEY_DECODER_NAME = "audio_decoder_name"
    const val KEY_INPUT_ENCODING = "audio_input_encoding"
    const val KEY_INPUT_RATE = "audio_input_rate"
    const val KEY_OUTPUT_ENCODING = "audio_output_encoding"
    const val KEY_OUTPUT_RATE = "audio_output_rate"
    const val KEY_OUTPUT_CHANNELS = "audio_output_channels"
    const val KEY_PLAYER_VOLUME = "player_volume"
    const val LOAD_MIN_BUFFER_MS = 15000
    const val LOAD_MAX_BUFFER_MS = 50000
    val PRESETS = listOf("Flat", "Bass", "Vocal", "Treble", "Dance")

    fun describeFormat(format: Format): String {
        val mime = format.sampleMimeType ?: format.containerMimeType ?: ""
        val codec = when {
            mime.contains("flac") -> "FLAC"
            mime.contains("mpeg") -> "MP3"
            mime.contains("aac") -> "AAC"
            mime.contains("opus") -> "Opus"
            mime.contains("vorbis") -> "Vorbis"
            mime.contains("wav") -> "WAV"
            mime.isBlank() -> null
            else -> mime.substringAfter('/').uppercase().take(12)
        }
        val bits = when (format.pcmEncoding) {
            C.ENCODING_PCM_16BIT -> "16-bit"
            C.ENCODING_PCM_24BIT -> "24-bit"
            C.ENCODING_PCM_32BIT -> "32-bit"
            C.ENCODING_PCM_FLOAT -> "32-bit float"
            C.ENCODING_PCM_8BIT -> "8-bit"
            else -> null
        }
        val rate = if (format.sampleRate > 0) {
            if (format.sampleRate % 1000 == 0) {
                "${format.sampleRate / 1000} kHz"
            } else {
                String.format("%.1f kHz", format.sampleRate / 1000f)
            }
        } else {
            null
        }
        val channels = when (format.channelCount) {
            1 -> "Mono"
            2 -> "2.0"
            6 -> "5.1"
            8 -> "7.1"
            else -> if (format.channelCount > 0) "${format.channelCount} ch" else null
        }
        return listOfNotNull(codec, bits, rate, channels).joinToString(" • ")
    }

    // Canonical 5-band gains in dB; resampled to the device's actual band count.
    private val presetPatterns = mapOf(
        "Flat" to listOf(0, 0, 0, 0, 0),
        "Bass" to listOf(9, 6, 3, 1, 0),
        "Vocal" to listOf(-2, 0, 4, 6, 3),
        "Treble" to listOf(0, 0, 2, 5, 9),
        "Dance" to listOf(6, 3, -1, 3, 6),
    )

    fun presetGainsDb(preset: String, bands: Int): List<Int> {
        val pattern = presetPatterns[preset] ?: presetPatterns.getValue("Flat")
        if (bands <= 1) return listOf(pattern.first())
        return (0 until bands).map { band ->
            val patternIndex = (band.toFloat() / (bands - 1) * (pattern.lastIndex)).roundToInt()
            pattern[patternIndex.coerceIn(0, pattern.lastIndex)]
        }
    }
}

class PlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null
    private val swapScope = kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main,
    )
    private var standbyPlayer: ExoPlayer? = null
    private var createPlayer: (() -> ExoPlayer)? = null
    private var swapping = false
    private var crossfadeJob: kotlinx.coroutines.Job? = null
    private var crossfadeDoneKey: String? = null
    private var crossfadeFailedKey: String? = null

    private val sessionCallback = object : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            // Advertise the swap command or Media3 silently drops it
            // client-side (default commands don't include custom ones).
            val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                .buildUpon()
                .add(androidx.media3.session.SessionCommand(MELO_SWAP_ACTION, android.os.Bundle()))
                .build()
            return MediaSession.ConnectionResult.accept(
                sessionCommands,
                MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS,
            )
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: androidx.media3.session.SessionCommand,
            args: android.os.Bundle,
        ): com.google.common.util.concurrent.ListenableFuture<androidx.media3.session.SessionResult> {
            if (customCommand.customAction == MELO_SWAP_ACTION) {
                val data = if (args.containsKey(MELO_SWAP_URIS)) args else customCommand.customExtras
                // Complete only when the swap actually finishes (or aborts),
                // so the client commits its queue entry on real success.
                val result = com.google.common.util.concurrent.SettableFuture.create<
                    androidx.media3.session.SessionResult>()
                swapScope.launch {
                    val succeeded = runCatching { performSmoothSwap(session, data) }
                        .getOrDefault(false)
                    result.set(
                        androidx.media3.session.SessionResult(
                            if (succeeded) {
                                androidx.media3.session.SessionResult.RESULT_SUCCESS
                            } else {
                                androidx.media3.session.SessionResult.RESULT_ERROR_INVALID_STATE
                            },
                        ),
                    )
                }
                return result
            }
            return super.onCustomCommand(session, controller, customCommand, args)
        }
    }
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var effectSessionId = 0

    private val preferences: SharedPreferences by lazy {
        getSharedPreferences(AudioFidelity.PREFS_NAME, Context.MODE_PRIVATE)
    }
    // Only react to audio settings. Analytics keys (format, decoder, rates)
    // are written into the same file while music plays; reacting to them
    // re-applied the output device and effects mid-track for no reason.
    private val preferenceListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key == AudioFidelity.KEY_EQ_PRESET || key == AudioFidelity.KEY_BASS_BOOST) {
            applyFidelity()
        }
        if (key == AudioFidelity.KEY_PLAYER_VOLUME) {
            (mediaSession?.player as? ExoPlayer)?.volume = userVolume()
        }
        if (
            key == null ||
            key == AudioFidelity.KEY_OUTPUT_DEVICE_TYPE ||
            key == AudioFidelity.KEY_OUTPUT_DEVICE_NAME ||
            key == AudioFidelity.KEY_OUTPUT_MODE
        ) {
            applyOutputDevice()
        }
    }
    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            // DAC plug/unplug: re-route and re-apply effects. No player rebuild.
            applyOutputDevice()
            applyFidelity()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            applyOutputDevice()
            applyFidelity()
        }
    }
    private var swapTransitionPending = false
    private var outputIsUsb = false
    private var externalAudioConnected = false

    private val playerListener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            applyFidelity()
        }

        override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
            // Every track change resets the quality label to Original,
            // except the swap handoff itself (performSmoothSwap writes
            // Enhanced right after setPlayer).
            if (swapTransitionPending) {
                swapTransitionPending = false
            } else {
                writeEnhanceState(AudioFidelity.ENHANCE_ORIGINAL)
            }
        }
    }

    /** Single writer for the player's quality-label state + format text. */
    private fun writeEnhanceState(state: String, formatLabel: String? = null) {
        val editor = preferences.edit().putString(AudioFidelity.KEY_ENHANCE_STATE, state)
        if (!formatLabel.isNullOrBlank()) {
            editor.putString(AudioFidelity.KEY_CURRENT_FORMAT, formatLabel)
        } else if (state == AudioFidelity.ENHANCE_ORIGINAL) {
            // Track change back to the original source: never show the old
            // lossless format label on the next YouTube track.
            editor.remove(AudioFidelity.KEY_CURRENT_FORMAT)
        }
        editor.apply()
    }

    private fun formatLabelFor(player: ExoPlayer?, enhanced: Boolean = false): String? {
        val label = player?.audioFormat?.let { AudioFidelity.describeFormat(it) }
            ?.takeIf { it.isNotBlank() } ?: return null
        return if (enhanced && outputIsUsb) "$label • DAC" else label
    }
    private fun putPref(key: String, value: Any?) {
        val current = preferences.all[key]
        if (current == value) return
        val editor = preferences.edit()
        when (value) {
            null -> editor.remove(key)
            is String -> editor.putString(key, value)
            is Int -> editor.putInt(key, value)
            else -> return
        }
        editor.apply()
    }

    private val analyticsListener = object : AnalyticsListener {
        override fun onAudioInputFormatChanged(
            eventTime: AnalyticsListener.EventTime,
            format: Format,
            decoderReuseEvaluation: DecoderReuseEvaluation?,
        ) {
            val label = AudioFidelity.describeFormat(format)
            if (label.isNotEmpty()) putPref(AudioFidelity.KEY_CURRENT_FORMAT, label)
            putPref(AudioFidelity.KEY_INPUT_ENCODING, format.pcmEncoding)
            putPref(AudioFidelity.KEY_INPUT_RATE, format.sampleRate)
        }

        override fun onAudioDecoderInitialized(
            eventTime: AnalyticsListener.EventTime,
            decoderName: String,
            decoderInitializationElapsedMs: Long,
        ) {
            putPref(AudioFidelity.KEY_DECODER_NAME, decoderName)
        }

        override fun onAudioDecoderInitialized(
            eventTime: AnalyticsListener.EventTime,
            decoderName: String,
            decoderInitializationElapsedMs: Long,
            format: Long,
        ) {
            putPref(AudioFidelity.KEY_DECODER_NAME, decoderName)
        }

        override fun onAudioTrackInitialized(
            eventTime: AnalyticsListener.EventTime,
            audioTrackConfig: androidx.media3.exoplayer.audio.AudioSink.AudioTrackConfig,
        ) {
            putPref(AudioFidelity.KEY_OUTPUT_ENCODING, audioTrackConfig.encoding)
            putPref(AudioFidelity.KEY_OUTPUT_RATE, audioTrackConfig.sampleRate)
            putPref(AudioFidelity.KEY_OUTPUT_CHANNELS, Integer.bitCount(audioTrackConfig.channelConfig))
        }
    }

    override fun onCreate() {
        setMediaNotificationProvider(MeloMediaNotificationProvider(applicationContext))
        super.onCreate()
        preferences.registerOnSharedPreferenceChangeListener(preferenceListener)
        (getSystemService(Context.AUDIO_SERVICE) as? AudioManager)
            ?.registerAudioDeviceCallback(audioDeviceCallback, null)
        val renderersFactory = MeloRenderersFactory(this)
        // Tuned buffering for local hi-res files on mid-range SoCs: preload
        // well ahead (smooth next-track), but cap total bytes so 192kHz float
        // streams can't balloon memory.
        // Fresh LoadControl per player: two players sharing one instance
        // must share a playback thread (Media3 runtime-check otherwise).
        fun makeLoadControl() = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                AudioFidelity.LOAD_MIN_BUFFER_MS,
                AudioFidelity.LOAD_MAX_BUFFER_MS,
                1000,
                2500,
            )
            .setTargetBufferBytes(32 * 1024 * 1024)
            .setBackBuffer(60_000, true)
            .build()
        // googlevideo URL fetches must be dressed as the client that minted
        // them (BitChord's PlayerClient lesson): YouTube fallbacks are minted
        // as ANDROID_VR, so the shared HTTP stack speaks that UA. Local files
        // and addon CDNs are unaffected by the UA.
        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setUserAgent(YouTubeMusic.VR_USER_AGENT)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(15_000)
        // Route by scheme through DefaultDataSource: http(s) media (YouTube/
        // addon streams) via the dressed HTTP factory, everything else
        // (content://, file:// local songs) via the local loaders. Passing
        // the HTTP factory alone forced local files through it, failing
        // with "unknown protocol: content" ("Source error" in the UI).
        val routedDataSourceFactory = androidx.media3.datasource.DefaultDataSource.Factory(
            this,
            httpDataSourceFactory,
        )
        val mediaSourceFactory = DefaultMediaSourceFactory(
            routedDataSourceFactory,
            androidx.media3.extractor.DefaultExtractorsFactory(),
        )
        createPlayer = {
            ExoPlayer.Builder(this, renderersFactory)
                .setMediaSourceFactory(mediaSourceFactory)
                .setLoadControl(makeLoadControl())
                .setAudioAttributes(AudioAttributes.DEFAULT, true)
                .setHandleAudioBecomingNoisy(true)
                .setWakeMode(C.WAKE_MODE_LOCAL)
                .build()
                .also { created ->
                    created.addListener(playerListener)
                    created.addAnalyticsListener(analyticsListener)
                    created.volume = userVolume()
                }
        }
        val player = createPlayer!!.invoke()
        val sessionIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionPendingIntent = PendingIntent.getActivity(
            this,
            0,
            sessionIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionPendingIntent)
            .setCallback(sessionCallback)
            .build()
        applyFidelity()
        applyOutputDevice()
        crossfadeJob = swapScope.launch { crossfadePollLoop() }
    }

    /**
     * Apple Music / Spotify-style crossfade at natural track ends: watches
     * the remaining time of the playing item and, inside the fade window,
     * hands over to the standby player (preloaded with the next queue item)
     * through an equal-power volume ramp. Manual skips stay instant, repeat
     * one never fades, and unresolved (pending) next items fall back to
     * ExoPlayer's normal gapless advance instead of fading into silence.
     */
    private suspend fun crossfadePollLoop() {
        while (true) {
            kotlinx.coroutines.delay(400)
            if (swapping) continue
            val session = mediaSession ?: continue
            val active = session.player as? ExoPlayer ?: continue
            if (!active.isPlaying) continue
            if (active.repeatMode == Player.REPEAT_MODE_ONE) continue
            if (active.shuffleModeEnabled) continue
            val durationMs = active.duration
            if (durationMs <= 0 || durationMs == C.TIME_UNSET) continue
            val preferenceMs = preferences.getInt(
                AudioFidelity.KEY_CROSSFADE_MS,
                CrossfadeTiming.MEDIUM_MS.toInt(),
            ).toLong()
            val fadeMs = CrossfadeTiming.effectiveFadeMs(preferenceMs, durationMs)
            if (fadeMs <= CrossfadeTiming.OFF) continue
            val remainingMs = durationMs - active.currentPosition
            val key = "${active.currentMediaItemIndex}#${active.currentMediaItem?.mediaId.orEmpty()}"
            if (remainingMs > fadeMs + CrossfadeTiming.PRELOAD_LEAD_MS) {
                if (crossfadeFailedKey == key) crossfadeFailedKey = null
                continue
            }
            if (remainingMs <= 0) continue
            if (key == crossfadeDoneKey || key == crossfadeFailedKey) continue
            performTrackCrossfade(session, active, key)
        }
    }

    private fun nextIndexAfter(player: ExoPlayer): Int? {
        val count = player.mediaItemCount
        if (count <= 1) return null
        val index = player.currentMediaItemIndex
        return when {
            index + 1 < count -> index + 1
            player.repeatMode == Player.REPEAT_MODE_ALL -> 0
            else -> null
        }
    }

    private suspend fun performTrackCrossfade(
        session: MediaSession,
        active: ExoPlayer,
        key: String,
    ) {
        if (swapping) return
        swapping = true
        var standby: ExoPlayer? = null
        var handedOff = false
        try {
            val startIndex = active.currentMediaItemIndex
            val nextIndex = nextIndexAfter(active) ?: return
            val items = (0 until active.mediaItemCount).map { active.getMediaItemAt(it) }
            val nextScheme = items[nextIndex].localConfiguration?.uri?.scheme
            if (nextScheme !in setOf("content", "file", "http", "https")) return
            val preferenceMs = preferences.getInt(
                AudioFidelity.KEY_CROSSFADE_MS,
                CrossfadeTiming.MEDIUM_MS.toInt(),
            ).toLong()
            val fadeMs = CrossfadeTiming.effectiveFadeMs(preferenceMs, active.duration)
            if (fadeMs <= CrossfadeTiming.OFF) return

            val nextPlayer = standbyPlayer ?: createPlayer?.invoke()?.also { standbyPlayer = it }
                ?: return
            standby = nextPlayer
            nextPlayer.setAudioAttributes(AudioAttributes.DEFAULT, false)
            nextPlayer.repeatMode = active.repeatMode
            nextPlayer.shuffleModeEnabled = false
            val baseVolume = userVolume()
            nextPlayer.setMediaItems(items, nextIndex, 0L)
            nextPlayer.volume = 0f
            nextPlayer.prepare()
            // Not played yet: buffering time must not eat the incoming
            // track's intro while it sits muted. Playback starts with the ramp.

            val remainingAtStart = (active.duration - active.currentPosition).coerceAtLeast(0L)
            val readyDeadline = System.currentTimeMillis() +
                minOf(8_000L, (remainingAtStart - 500L).coerceAtLeast(0L))
            while (
                nextPlayer.playbackState != Player.STATE_READY &&
                System.currentTimeMillis() < readyDeadline
            ) {
                // The active player already advanced (gapless) or was swapped.
                if (session.player !== active || active.currentMediaItemIndex != startIndex) break
                kotlinx.coroutines.delay(50)
            }
            if (
                nextPlayer.playbackState != Player.STATE_READY ||
                session.player !== active ||
                active.currentMediaItemIndex != startIndex ||
                !active.isPlaying
            ) {
                crossfadeFailedKey = key
                nextPlayer.stop()
                nextPlayer.clearMediaItems()
                nextPlayer.volume = baseVolume
                return
            }

            val remainingNow = (active.duration - active.currentPosition).coerceAtLeast(0L)
            val rampMs = minOf(fadeMs, remainingNow)
            if (rampMs < 300L) {
                crossfadeFailedKey = key
                nextPlayer.stop()
                nextPlayer.clearMediaItems()
                nextPlayer.volume = baseVolume
                return
            }
            nextPlayer.play()
            val steps = (rampMs / 40L).toInt().coerceIn(8, 300)
            val stepDelayMs = (rampMs / steps).coerceAtLeast(10L)
            for (step in 1..steps) {
                if (session.player !== active || !active.isPlaying) {
                    // Paused or disrupted mid-fade: restore cleanly and let
                    // normal playback/gapless take over.
                    active.volume = baseVolume
                    nextPlayer.stop()
                    nextPlayer.clearMediaItems()
                    nextPlayer.volume = baseVolume
                    crossfadeFailedKey = key
                    return
                }
                val angle = (step.toFloat() / steps) * (Math.PI / 2).toFloat()
                active.volume = baseVolume * kotlin.math.cos(angle.toDouble()).toFloat()
                nextPlayer.volume = baseVolume * kotlin.math.sin(angle.toDouble()).toFloat()
                kotlinx.coroutines.delay(stepDelayMs)
            }
            active.volume = 0f
            nextPlayer.volume = baseVolume
            nextPlayer.setAudioAttributes(AudioAttributes.DEFAULT, true)
            session.setPlayer(nextPlayer)
            handedOff = true
            standby = null
            active.stop()
            active.clearMediaItems()
            active.volume = baseVolume
            standbyPlayer = active
            crossfadeDoneKey = key
            applyFidelity()
            applyOutputDevice()
            writeEnhanceState(
                AudioFidelity.ENHANCE_ORIGINAL,
                formatLabelFor(nextPlayer),
            )
            android.util.Log.d("Crossfade", "track crossfade complete at index $nextIndex")
        } catch (error: Exception) {
            android.util.Log.d("Crossfade", "track crossfade failed: ${error.message}")
            crossfadeFailedKey = key
            if (!handedOff && session.player === active) {
                runCatching { active.volume = userVolume() }
            }
            standby?.let { parked ->
                runCatching {
                    parked.stop()
                    parked.clearMediaItems()
                    parked.volume = userVolume()
                }
            }
        } finally {
            swapping = false
        }
    }

    /**
     * BitChord-style two-player handoff: the standby player preloads the
     * replacement source at the live position while the active player
     * keeps playing; then an equal-power crossfade and a session player
     * swap hand over without any audible stop. Bails out cleanly if the
     * user skipped during preparation (stale expected media id), so a
     * late swap can never pull playback back to the previous song.
     */
    private suspend fun performSmoothSwap(session: MediaSession, args: android.os.Bundle): Boolean {
        if (swapping) return false
        swapping = true
        var active: ExoPlayer? = null
        var standby: ExoPlayer? = null
        var done = false
        try {
            val old = session.player as? ExoPlayer ?: return false
            active = old
            val expectedId = args.getString("melo_swap_expected_id") ?: return false
            fun stale() = old.currentMediaItem?.mediaId != expectedId
            if (stale()) return false
            // Never switch before YouTube is actually playing, and never
            // switch while the user has paused (the fade would fight pause).
            if (!old.playWhenReady || !old.isPlaying) return false
            writeEnhanceState(AudioFidelity.ENHANCE_ENHANCING)

            val next = standbyPlayer ?: createPlayer?.invoke()?.also { standbyPlayer = it } ?: return false
            standby = next

            val uris = args.getStringArrayList(MELO_SWAP_URIS) ?: return false
            val ids = args.getStringArrayList(MELO_SWAP_IDS) ?: return false
            val swapIndex = args.getInt(MELO_SWAP_INDEX)
            val uri = uris.getOrNull(swapIndex) ?: return false
            val newId = ids.getOrNull(swapIndex) ?: return false
            val index = old.currentMediaItemIndex

            // Copy the live timeline so resolved URIs aren't overwritten
            val items = (0 until old.mediaItemCount).map { i ->
                val item = old.getMediaItemAt(i)
                if (i != index) item else item.buildUpon()
                    .setMediaId(newId)
                    .setUri(android.net.Uri.parse(uri))
                    .setMimeType(null)
                    .setCustomCacheKey(null)
                    .build()
            }

            next.setAudioAttributes(AudioAttributes.DEFAULT, false)
            // Paused audition: seek to the LIVE position and buffer to READY
            // there first. Seeking a playing standby rebuffers past the
            // buffered range and was the audible-stop bug.
            next.setMediaItems(items, index, old.currentPosition)
            next.volume = 0f
            next.playWhenReady = false
            next.prepare()

            val deadline = System.currentTimeMillis() + 8_000
            while (next.playbackState != Player.STATE_READY && System.currentTimeMillis() < deadline) {
                kotlinx.coroutines.delay(100)
                if (stale() || !old.playWhenReady) return false
            }
            if (next.playbackState != Player.STATE_READY) return false

            // BitChord/ReChord key: prove against the decoder's actual format,
            // not the addon/HTTP MIME or a guessed URL suffix. The silent
            // standby has prepared by here, so a lossy transcode advertised as
            // FLAC cannot be handed to the audible deck.
            val nextMime = next.audioFormat?.sampleMimeType
            val httpUpgrade = uri.startsWith("http://") || uri.startsWith("https://")
            if (httpUpgrade && nextMime != null) {
                val losslessMime = nextMime.contains("flac", ignoreCase = true) ||
                    nextMime.contains("alac", ignoreCase = true) ||
                    nextMime.contains("pcm", ignoreCase = true) ||
                    nextMime.contains("wav", ignoreCase = true)
                val oggOpus = nextMime.contains("opus", ignoreCase = true) ||
                    nextMime.contains("ogg", ignoreCase = true)
                if (oggOpus || (!losslessMime && nextMime.contains("audio/", ignoreCase = true))) {
                    android.util.Log.d("Upgrade", "standby decoded lossy/unknown mime=$nextMime, aborting")
                    return false
                }
            }

            // Re-seek (still paused) to the live position — old kept playing
            // during prepare, so the standby is behind by that much — and wait
            // until it is READY *at that position* before any audible cut.
            if (stale() || !old.playWhenReady) return false
            next.seekTo(old.currentPosition)
            val syncDeadline = System.currentTimeMillis() + 8_000
            while (next.playbackState != Player.STATE_READY && System.currentTimeMillis() < syncDeadline) {
                kotlinx.coroutines.delay(100)
                if (stale() || !old.playWhenReady) return false
            }
            if (next.playbackState != Player.STATE_READY) return false
            if (stale() || !old.playWhenReady) return false

            val baseVolume = userVolume()
            // Fade the current source out first while the new one stays
            // muted, so both songs are never heard at the same time.
            for (step in 1..10) {
                if (stale() || !old.playWhenReady) return false
                old.volume = baseVolume * (1f - step / 10f)
                kotlinx.coroutines.delay(20)
            }
            old.volume = 0f
            if (stale() || !old.playWhenReady) return false
            // Start the new source muted, hand over, then fade it in.
            next.volume = 0f
            next.playWhenReady = true
            kotlinx.coroutines.delay(60)
            if (stale() || !old.playWhenReady) return false
            for (step in 1..10) {
                if (stale() || !old.playWhenReady) return false
                next.volume = baseVolume * (step / 10f)
                kotlinx.coroutines.delay(20)
            }
            next.volume = baseVolume
            if (stale() || old.mediaItemCount != next.mediaItemCount) return false

            // Pick up anything prefetched while we were preparing
            for (i in 0 until old.mediaItemCount) {
                if (i != index) next.replaceMediaItem(i, old.getMediaItemAt(i))
            }
            next.repeatMode = old.repeatMode
            next.shuffleModeEnabled = old.shuffleModeEnabled
            next.playbackParameters = old.playbackParameters
            next.playWhenReady = old.playWhenReady
            next.volume = baseVolume
            next.setAudioAttributes(AudioAttributes.DEFAULT, true)
            swapTransitionPending = true
            session.setPlayer(next)
            done = true
            old.stop()
            old.clearMediaItems()
            standbyPlayer = old
            applyFidelity()
            applyOutputDevice()
            // Wait briefly for the decoder to expose its output format so the
            // status badge shows full details instead of just the source name.
            val formatDeadline = System.currentTimeMillis() + 2000
            while (next.audioFormat == null && System.currentTimeMillis() < formatDeadline) {
                kotlinx.coroutines.delay(50)
            }
            writeEnhanceState(
                AudioFidelity.ENHANCE_ENHANCED,
                formatLabelFor(next, enhanced = true),
            )
            // Handoff is complete. Clear the pending flag shortly after so it
            // cannot swallow the next real track change and keep the old
            // FLAC/DAC label on the following YouTube track.
            swapScope.launch {
                kotlinx.coroutines.delay(300)
                swapTransitionPending = false
            }
            return true
        } catch (error: Exception) {
            android.util.Log.d("Upgrade", "standby swap failed: ${error.message}")
        } finally {
            if (!done) {
                active?.volume = userVolume()
                standby?.stop()
                standby?.clearMediaItems()
                standby?.volume = userVolume()
                // Never leave the label stuck on Enhancing after an abort.
                writeEnhanceState(
                    AudioFidelity.ENHANCE_ORIGINAL,
                    formatLabelFor(active),
                )
            }
            swapping = false
        }
        return false
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    /**
     * Removing Melo from Recents stops playback and the service entirely
     * (Spotify-like task behaviour; also declared via stopWithTask).
     * Backgrounding with Back/Home does NOT trigger this — playback and
     * the media pill continue.
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        mediaSession?.player?.stop()
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        crossfadeJob?.cancel()
        swapScope.cancel()
        standbyPlayer?.release()
        standbyPlayer = null
        preferences.unregisterOnSharedPreferenceChangeListener(preferenceListener)
        (getSystemService(Context.AUDIO_SERVICE) as? AudioManager)
            ?.unregisterAudioDeviceCallback(audioDeviceCallback)
        releaseEffects()
        mediaSession?.player?.removeListener(playerListener)
        (mediaSession?.player as? ExoPlayer)?.removeAnalyticsListener(analyticsListener)
        mediaSession?.let { session ->
            session.player.release()
            session.release()
        }
        mediaSession = null
        super.onDestroy()
    }

    private fun userVolume(): Float =
        preferences.getFloat(AudioFidelity.KEY_PLAYER_VOLUME, 1f).coerceIn(0f, 1f)

    private fun applyOutputDevice() {
        val exoPlayer = mediaSession?.player as? ExoPlayer ?: return
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        fun isUsb(device: AudioDeviceInfo) =
            device.type == AudioDeviceInfo.TYPE_USB_DEVICE || device.type == AudioDeviceInfo.TYPE_USB_HEADSET
        val savedType = preferences.getInt(AudioFidelity.KEY_OUTPUT_DEVICE_TYPE, -1)
        val savedName = preferences.getString(AudioFidelity.KEY_OUTPUT_DEVICE_NAME, null)
        val picked = if (savedType < 0) {
            null
        } else {
            outputs.firstOrNull {
                it.type == savedType && (savedName.isNullOrEmpty() || it.productName?.toString() == savedName)
            } ?: outputs.firstOrNull { it.type == savedType }
        }
        val usbDevice = outputs.firstOrNull(::isUsb)
        val mode = preferences.getString(AudioFidelity.KEY_OUTPUT_MODE, "standard") ?: "standard"
        // Auto mode follows the hardware: a connected USB DAC is picked
        // automatically (also right after it is plugged in), otherwise the
        // system routes to wired/Bluetooth/speaker. A manual pick is only
        // forced in "exact" mode.
        val device: AudioDeviceInfo? = when (mode) {
            "usb" -> usbDevice ?: picked
            "exact" -> picked ?: usbDevice
            else -> usbDevice
        }
        outputIsUsb = device?.let(::isUsb) == true
        externalAudioConnected = hasExternalAudioOutput()
        exoPlayer.setPreferredAudioDevice(device)
        // Publish the auto-detected output so the UI shows the real device.
        // Skipped in "exact" mode so a manual pick is never overwritten.
        if (mode != "exact") {
            val detectedType = device?.type ?: -1
            val detectedName = device?.productName?.toString()
            if (preferences.getInt(AudioFidelity.KEY_OUTPUT_DEVICE_TYPE, -1) != detectedType ||
                preferences.getString(AudioFidelity.KEY_OUTPUT_DEVICE_NAME, null) != detectedName
            ) {
                val editor = preferences.edit()
                    .putInt(AudioFidelity.KEY_OUTPUT_DEVICE_TYPE, detectedType)
                if (detectedName != null) editor.putString(AudioFidelity.KEY_OUTPUT_DEVICE_NAME, detectedName)
                else editor.remove(AudioFidelity.KEY_OUTPUT_DEVICE_NAME)
                editor.apply()
            }
        }
    }

    /**
     * True when sound can go to something other than the phone speaker:
     * USB DAC, wired earphones, Bluetooth, HDMI, hearing aid or line out.
     */
    private fun hasExternalAudioOutput(): Boolean {
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        return audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any {
            when (it.type) {
                AudioDeviceInfo.TYPE_USB_DEVICE,
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_USB_ACCESSORY,
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                AudioDeviceInfo.TYPE_BLE_HEADSET,
                AudioDeviceInfo.TYPE_BLE_SPEAKER,
                AudioDeviceInfo.TYPE_BLE_BROADCAST,
                AudioDeviceInfo.TYPE_HDMI,
                AudioDeviceInfo.TYPE_HDMI_ARC,
                AudioDeviceInfo.TYPE_HDMI_EARC,
                AudioDeviceInfo.TYPE_LINE_ANALOG,
                AudioDeviceInfo.TYPE_LINE_DIGITAL,
                AudioDeviceInfo.TYPE_AUX_LINE,
                AudioDeviceInfo.TYPE_HEARING_AID -> true
                else -> false
            }
        }
    }

    private fun applyFidelity() {
        val exoPlayer = mediaSession?.player as? ExoPlayer ?: return
        val sessionId = exoPlayer.audioSessionId.takeIf { it > 0 } ?: return
        try {
            if (effectSessionId != sessionId) {
                releaseEffects()
                effectSessionId = sessionId
            }
            // Android's audio effect framework resamples the stream through
            // float and can garble sound on external outputs (fast, distorted
            // sound on USB DAC and earphones). Effects stay on the phone
            // speaker only.
            if (externalAudioConnected) {
                releaseEffects()
                effectSessionId = sessionId
                return
            }
            val preset = preferences.getString(AudioFidelity.KEY_EQ_PRESET, "Flat") ?: "Flat"
            val strength = preferences.getInt(AudioFidelity.KEY_BASS_BOOST, 0).coerceIn(0, 100)
            // Flat EQ + no bass boost: don't even create the effect objects.
            // Instantiating Samsung audiofx inserts an effect chain that
            // audibly garbles float/linear streams on some HALs.
            if (preset == "Flat" && strength == 0) {
                releaseEffects()
                effectSessionId = sessionId
                return
            }
            if (preset == "Flat") {
                releaseEqualizer()
            } else {
                val eq = equalizer ?: Equalizer(0, sessionId).also { equalizer = it }
                val gainsDb = AudioFidelity.presetGainsDb(preset, eq.numberOfBands.toInt())
                val minDb = eq.bandLevelRange[0].toInt()
                val maxDb = eq.bandLevelRange[1].toInt()
                gainsDb.forEachIndexed { band, db ->
                    eq.setBandLevel(band.toShort(), (db * 100).coerceIn(minDb, maxDb).toShort())
                }
                eq.enabled = gainsDb.any { it != 0 }
                if (!eq.enabled) releaseEqualizer()
            }

            if (strength > 0) {
                val bass = bassBoost ?: BassBoost(0, sessionId).also { bassBoost = it }
                bass.setStrength((strength * 10).toShort())
                bass.enabled = true
            } else {
                releaseBassBoost()
            }
        } catch (_: Exception) {
            // Audio effects can be unavailable for some sessions/devices; playback continues.
        }
    }

    private fun releaseEqualizer() {
        equalizer?.release()
        equalizer = null
    }

    private fun releaseBassBoost() {
        bassBoost?.release()
        bassBoost = null
    }

    private fun releaseEffects() {
        releaseEqualizer()
        releaseBassBoost()
        effectSessionId = 0
    }

    /**
     * Sink with audio offload when the device/DSP supports it (PCM16/float at
     * contents rates): the A55 cluster / audio DSP does the work instead of
     * the A76 cores, and the sink falls back to a normal AudioTrack otherwise.
     */
    private inner class MeloRenderersFactory(context: Context) :
        DefaultRenderersFactory(context) {
        override fun buildAudioSink(
            context: Context,
            enableFloatOutput: Boolean,
            enableAudioTrackPlaybackParams: Boolean,
        ): AudioSink {
            // Standard 16-bit integer mixer path only: float output distorted
            // the music on this phone (speaker, jack and USB DAC).
            return DefaultAudioSink.Builder(context)
                .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                // Offload disabled: Samsung's offload DSP path garbles
                // FLAC PCM/float streams (distorted audio) even though it
                // reports support. Normal AudioTrack rendering is clean.
                .setAudioOffloadSupportProvider { _, _ ->
                    AudioOffloadSupport.Builder()
                        .setIsFormatSupported(false)
                        .setIsGaplessSupported(false)
                        .setIsSpeedChangeSupported(false)
                        .build()
                }
                .build()
        }
    }
}


/**
 * Media notification with a proper small icon and ongoing flag, matching
 * Spotify's presentation so Samsung shows the status-bar media pill
 * (Media3 1.5.1's default provider builder can't set a small icon, and
 * its notifications lack ONGOING_EVENT, which suppresses the pill).
 */
private class MeloMediaNotificationProvider(private val appContext: Context) :
    MediaNotification.Provider {

    init {
        val manager = appContext.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "Now playing",
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
    }

    override fun createNotification(
        session: MediaSession,
        buttons: com.google.common.collect.ImmutableList<CommandButton>,
        actionFactory: MediaNotification.ActionFactory,
        callback: MediaNotification.Provider.Callback,
    ): MediaNotification {
        val player = session.player
        val metadata = player.mediaMetadata
        val title = metadata.title?.toString().orEmpty()
        val text = metadata.artist?.toString().orEmpty()
            .ifBlank { metadata.displayTitle?.toString().orEmpty() }

        val commands = player.availableCommands
        val actions = mutableListOf<NotificationCompat.Action>()
        if (commands.contains(Player.COMMAND_SEEK_TO_PREVIOUS)) {
            actions += actionFactory.createMediaAction(
                session,
                IconCompat.createWithResource(appContext, android.R.drawable.ic_media_previous),
                "Previous",
                Player.COMMAND_SEEK_TO_PREVIOUS,
            )
        }
        if (commands.contains(Player.COMMAND_PLAY_PAUSE)) {
            val playing = player.isPlaying
            actions += actionFactory.createMediaAction(
                session,
                IconCompat.createWithResource(
                    appContext,
                    if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                ),
                if (playing) "Pause" else "Play",
                Player.COMMAND_PLAY_PAUSE,
            )
        }
        if (commands.contains(Player.COMMAND_SEEK_TO_NEXT)) {
            actions += actionFactory.createMediaAction(
                session,
                IconCompat.createWithResource(appContext, android.R.drawable.ic_media_next),
                "Next",
                Player.COMMAND_SEEK_TO_NEXT,
            )
        }

        val builder = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_melo)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setShowWhen(false)
            .setContentIntent(sessionActivityIntent())
        actions.forEach { builder.addAction(it) }
        builder.setStyle(
            androidx.media.app.NotificationCompat.MediaStyle()
                .setMediaSession(session.sessionCompatToken)
                .setShowActionsInCompactView(*actions.indices.take(3).toIntArray()),
        )
        return MediaNotification(NOTIFICATION_ID, builder.build())
    }

    override fun handleCustomCommand(
        session: MediaSession,
        action: String,
        args: android.os.Bundle,
    ): Boolean = false

    private fun sessionActivityIntent(): PendingIntent {
        val intent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            appContext,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private companion object {
        const val CHANNEL_ID = "now_playing"
        const val NOTIFICATION_ID = 1001
    }
}
