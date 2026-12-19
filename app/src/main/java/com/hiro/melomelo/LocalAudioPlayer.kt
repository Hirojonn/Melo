package com.hiro.melomelo

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import coil.imageLoader
import coil.request.ImageRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.Executor

class LocalAudioPlayer(context: Context) {
    private val appContext = context.applicationContext
    private val mainExecutor = Executor { command -> Handler(Looper.getMainLooper()).post(command) }
    private val controllerFuture = MediaController.Builder(
        appContext,
        SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java)),
    ).buildAsync()
    private var controller: MediaController? = null
    private var catalog: List<Track> = emptyList()
    private var catalogById: Map<Long, Track> = emptyMap()
    private var pendingPlay: Triple<Track, List<Track>, Long>? = null
    private var released = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val retriedYtFallbacks = mutableSetOf<String>()
    private val retriedRemoteIds = mutableSetOf<Long>()
    private val upgradeJobs = mutableMapOf<String, kotlinx.coroutines.Job>()
    private val upgradeSuppressed = mutableSetOf<String>()
    private val pendingErrorRetries = mutableSetOf<Long>()
    private val prefetchAttempts = mutableSetOf<Long>()
    private val playablePrefetchAttempts = mutableSetOf<Long>()
    private val pendingResolutions = mutableMapOf<Long, Deferred<Track?>>()
    private val recoveringTrackIds = mutableSetOf<Long>()
    // Cache for synthesized local tracks to avoid re-parsing metadata on every sync
    private val localTrackCache = mutableMapOf<Long, Track>()
    // Spotify-style engagement signals (plays/skips/recency) ranking queues.
    private var engagement: Map<String, Engagement> = emptyMap()
    private var enteredTrack: Track? = null
    private var enteredAtElapsedMs = 0L
    private var maxPositionThisTrackMs = 0L
    // Queue order snapshot taken when Smart Shuffle is switched on, so
    // switching it off restores the user's original order.
    private var preSmartShuffleQueue: List<Track>? = null
    // BitChord/ReChord-style shelf: once a lossless copy is proven, keep
    // it keyed to the YouTube recording so a stale-skip/rewind doesn't
    // repeat a 10-second catalogue search before re-offering it.
    private val shelvedUpgrades = mutableMapOf<String, Pair<Track, Int>>()
    // Autoplay (endless queue): tracks already heard in this queue session,
    // an in-flight extension guard, and the last seed that yielded nothing.
    private val sessionSeenKeys = linkedSetOf<String>()
    private var extendingQueue = false
    private var extendFailedForId: Long? = null
    private var skipJob: kotlinx.coroutines.Job? = null

    var currentTrack by mutableStateOf<Track?>(null)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var volume by mutableStateOf(1f)
        private set
    private val positionStateInternal = mutableStateOf(0L)
    var positionMs: Long by positionStateInternal
        private set

    /** Stable state handle so UI can subscribe to ticks in narrow subtrees only. */
    val positionMsState: State<Long> = positionStateInternal
    var shuffleEnabled by mutableStateOf(false)
        private set
    var repeatEnabled by mutableStateOf(false)
        private set
    var queue by mutableStateOf<List<Track>>(emptyList())
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(playing: Boolean) {
            isPlaying = playing
            if (playing) {
                currentTrack?.let { maybeUpgradeInBackground(it) }
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val leaving = enteredTrack
            val arriving = mediaItem?.let(::findTrack)
            // Our own YouTube -> FLAC handoff arrives for the same recording.
            val swapHandoff = leaving != null && arriving != null &&
                leaving.sourceVideoId != null &&
                arriving.sourceVideoId == leaving.sourceVideoId &&
                leaving.uri.host?.contains("googlevideo.com") == true &&
                arriving.uri.host?.contains("googlevideo.com") != true
            // Matrix: a real track change (Next/Previous/auto-advance) drops
            // the previous song's scan job. A swap handoff keeps its job alive
            // so the queue/shelf commit completes.
            if (!swapHandoff) {
                leaving?.sourceVideoId?.let { previousVideoId ->
                    synchronized(upgradeJobs) {
                        upgradeJobs.remove(previousVideoId)?.cancel()
                    }
                }
            }
            if (leaving != null && arriving?.id != leaving.id) {
                recordEngagementFor(leaving, reason)
            }
            enteredTrack = arriving
            enteredAtElapsedMs = android.os.SystemClock.elapsedRealtime()
            maxPositionThisTrackMs = 0L
            arriving?.let { track ->
                sessionSeenKeys += SmartQueue.keyFor(track)
                if (sessionSeenKeys.size > 500) {
                    sessionSeenKeys.remove(sessionSeenKeys.first())
                }
                // Taste profile: whatever the listener plays feeds the genre
                // and artist signals that shape later queues and Autoplay.
                MusicTaste.record(appContext, track.title, track.artist)
            }
            currentTrack = arriving
            positionMs = 0L
            // Matrix step 1: every new track starts on YouTube Music. The old
            // FLAC/DAC label and state must never leak onto the next song.
            if (swapHandoff) {
                setEnhanceState(AudioFidelity.ENHANCE_ENHANCED)
            } else {
                setEnhanceState(AudioFidelity.ENHANCE_ORIGINAL, clearFormat = true)
            }
            errorMessage = null
            syncQueue()
            preloadNextArtwork()
            preloadCurrentPoster()
            prefetchNextPending()
            prefetchNextPlayable()
            // Prefetched/skipped-to YouTube items never pass through play(),
            // so kick the FLAC scan here too (self-guarded: once per video,
            // YouTube streams only, local files skipped).
            if (!swapHandoff) currentTrack?.let { maybeUpgradeInBackground(it) }
            val entered = currentTrack
            if (entered?.isPending == true) {
                // Entered an unresolved queue entry (skip/auto-advance):
                // resolve it now (sharing any in-flight prefetch) and swap
                // it in place instead of waiting for the load error.
                scope.launch {
                    val resolved = resolvePendingShared(entered) ?: run {
                        // The next item has a stale/pending stream or is no
                        // longer playable. Continue recovery instead of leaving
                        // the session in ExoPlayer ERROR state.
                        recoverFailedTrackBeforePlay(entered)
                    }
                    val safeResolved = resolved ?: run {
                        if (!released) skipAfterFailure(entered)
                        return@launch
                    }
                    if (released) return@launch
                    val activeController = controller ?: return@launch
                    if (currentTrack?.id != entered.id) return@launch
                    queue = replaceInQueue(queue, entered.id, safeResolved)
                    catalogById = catalogById + (safeResolved.id to safeResolved)
                    catalog = catalogById.values.toList()
                    val idx = activeController.currentMediaItemIndex
                    if (idx in 0 until activeController.mediaItemCount) {
                        activeController.replaceMediaItem(idx, mediaItemFor(safeResolved))
                        activeController.seekTo(idx, 0L)
                        activeController.prepare()
                    }
                    currentTrack = safeResolved
                    maybeUpgradeInBackground(safeResolved)
                }
            }
            maybeExtendQueue()
        }

        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
            syncQueue()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            // Shuffle is app-level Smart Shuffle (see toggleShuffle), not
            // ExoPlayer's shuffle; the player shuffle stays off so queue
            // order in `queue` is always the true playback order.
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            repeatEnabled = repeatMode != Player.REPEAT_MODE_OFF
            maybeExtendQueue()
        }

        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
            isPlaying = false
            val failedTrack = currentTrack
            val isLocal = failedTrack != null &&
                (failedTrack.uri.scheme == "content" || failedTrack.uri.scheme == "file")
            if (isLocal && failedTrack != null) {
                // Local (offline) files have no "source" to fall back to:
                // log the real cause (visible in logcat tag LocalPlay) and
                // show a sane message instead of the cryptic "Source error".
                // Auto-skip ONLY within a purely local queue — never let
                // local-file handling skip/disturb an online queue.
                android.util.Log.e(
                    "LocalPlay",
                    "local playback failed id=${failedTrack.id} uri=${failedTrack.uri} " +
                        "code=${error.errorCode} msg=${error.message}",
                    error.cause,
                )
                val queueIsAllLocal = queue.isNotEmpty() && queue.all {
                    it.uri.scheme == "content" || it.uri.scheme == "file"
                }
                if (queueIsAllLocal) {
                    errorMessage = "This local file couldn't be played. Skipping…"
                    scope.launch {
                        delay(500)
                        if (!released) skipToNext()
                    }
                } else {
                    errorMessage = "This local file couldn't be played."
                }
                return
            }
            // Never expose ExoPlayer's cryptic/hostile raw text (403 Source
            // error) as the UI status. Online tracks enter automatic recovery;
            // successful replacement/skip clears or replaces this state below.
            // BitChord-style fallback: if this was an addon-matched track and
            // its stream was refused, re-resolve the YouTube original and play that.
            val videoId = failedTrack?.sourceVideoId
            if (failedTrack == null) return
            synchronized(recoveringTrackIds) {
                if (!recoveringTrackIds.add(failedTrack.id)) return
            }
            setEnhanceState(AudioFidelity.ENHANCE_ENHANCING)
            if (failedTrack.isPending && pendingErrorRetries.add(failedTrack.id)) {
                // Queue auto-advanced into an entry whose stream was never
                // resolved (prefetch lost the race): resolve it now, keeping
                // the rest of the queue intact.
                scope.launch {
                    try {
                        val resolved = resolvePendingShared(failedTrack)
                        if (resolved != null && !released) {
                            replaceFailedItemInPlace(failedTrack, resolved)
                        } else if (!released) {
                            skipAfterFailure(failedTrack)
                        }
                    } finally {
                        synchronized(recoveringTrackIds) {
                            recoveringTrackIds.remove(failedTrack.id)
                        }
                    }
                }
            } else if (
                failedTrack.uri.scheme == "http" ||
                failedTrack.uri.scheme == "https" ||
                videoId != null
            ) {
                // Stream refused (googlevideo 403 on stale/mismatched URL is
                // the common case): re-resolve fresh, fall back to a lossless
                // addon copy, and only then skip — never show Source error.
                scope.launch {
                    try {
                        val recovered = recoverFailedStream(failedTrack)
                        if (recovered != null && !released) {
                            replaceFailedItemInPlace(failedTrack, recovered)
                        } else if (!released) {
                            skipAfterFailure(failedTrack)
                        }
                    } finally {
                        synchronized(recoveringTrackIds) {
                            recoveringTrackIds.remove(failedTrack.id)
                        }
                        if (failedTrack.uri.host?.contains("googlevideo.com") != true) {
                            setEnhanceState(AudioFidelity.ENHANCE_ORIGINAL, clearFormat = true)
                        }
                    }
                }
            } else {
                synchronized(recoveringTrackIds) {
                    recoveringTrackIds.remove(failedTrack.id)
                }
                setEnhanceState(AudioFidelity.ENHANCE_ORIGINAL, clearFormat = true)
                scope.launch { if (!released) skipAfterFailure(failedTrack) }
            }
        }
    }

    init {
        volume = appContext.getSharedPreferences(AudioFidelity.PREFS_NAME, android.content.Context.MODE_PRIVATE)
            .getFloat(AudioFidelity.KEY_PLAYER_VOLUME, 1f).coerceIn(0f, 1f)
        scope.launch(Dispatchers.IO) {
            engagement = EngagementStore.load(appContext)
        }
        // Pre-warm the Monochrome session in the background so the 1s FLAC
        // scan budget is realistic from the very first song.
        scope.launch { runCatching { MonochromeSession.session(appContext) } }
        controllerFuture.addListener(
            {
                if (released) return@addListener
                try {
                    val connectedController = controllerFuture.get()
                    controller = connectedController
                    connectedController.addListener(listener)
                    connectedController.volume = volume
                    repeatEnabled = connectedController.repeatMode != Player.REPEAT_MODE_OFF
                    syncQueue()
                    pendingPlay?.let { (track, tracks, startPositionMs) ->
                        pendingPlay = null
                        setQueueAndPlay(connectedController, track, tracks, startPositionMs)
                    }
                } catch (error: Exception) {
                    errorMessage = error.cause?.message
                        ?: error.message
                        ?: "Could not connect to the playback service."
                }
            },
            mainExecutor,
        )
    }

    fun updateCatalog(tracks: List<Track>) {
        catalog = tracks
        catalogById = tracks.associateBy { it.id }
        localTrackCache.clear()
        syncQueue()
    }

    /** Current engagement signals, for queue builders in the UI layer. */
    fun engagementSnapshot(): Map<String, Engagement> = engagement

    fun play(track: Track, tracks: List<Track>, startPositionMs: Long = 0L) {
        // A fresh queue starts in written order; Smart Shuffle is re-armed
        // from the shuffle button for the new context.
        preSmartShuffleQueue = null
        shuffleEnabled = false
        setEnhanceState(AudioFidelity.ENHANCE_ORIGINAL, clearFormat = true)
        // Queues never mix local (offline) and online tracks: keep only
        // entries of the same kind as the tapped track.
        val trackIsLocal = track.uri.scheme == "content" || track.uri.scheme == "file"
        // Spotify-style queue: one entry per recording (no duplicate rows
        // from mixed sources), same kind as the tapped track.
        val sameKind = tracks
            .filter { item ->
                val itemIsLocal = item.uri.scheme == "content" || item.uri.scheme == "file"
                itemIsLocal == trackIsLocal
            }
            .distinctBy { SmartQueue.keyFor(it) }
        val playQueue = if (sameKind.any { it.id == track.id }) sameKind else sameKind + track
        currentTrack = track
        queue = playQueue
        positionMs = startPositionMs
        errorMessage = null
        scope.launch(Dispatchers.IO) { OnlineHistory.record(appContext, track) }
        if (track.isPending) {
            // Spotify-style queue entry that was never resolved (search
            // results hand us the whole list up front): resolve just this
            // entry now, then start the queue at it. Later entries resolve
            // lazily via prefetch / the error path.
            scope.launch {
                val resolved = resolvePendingShared(track)
                if (released) return@launch
                if (resolved != null) {
                    play(resolved, replaceInQueue(playQueue, track.id, resolved), startPositionMs)
                } else {
                    errorMessage = "Couldn't load this track."
                }
            }
            return
        }
        val connectedController = controller
        if (connectedController == null) {
            pendingPlay = Triple(track, playQueue, startPositionMs)
            return
        }
        setQueueAndPlay(connectedController, track, playQueue, startPositionMs)
        maybeUpgradeInBackground(track)
    }

    /**
     * Plays a YouTube Music search result list as a queue (Spotify-style):
     * the tapped song resolves now (lossless addon match first, then the
     * direct YouTube stream); the rest of the list rides along as pending
     * entries that resolve when reached.
     */
    internal fun playYouTubeQueue(tracks: List<YtTrack>, startIndex: Int) {
        if (tracks.isEmpty() || startIndex !in tracks.indices) return
        val placeholders = tracks.map(::ytPlaceholder).distinctBy { SmartQueue.keyFor(it) }
        val startPlaceholder = placeholders.firstOrNull { it.pendingVideoId == tracks[startIndex].videoId }
            ?: placeholders.getOrNull(startIndex) ?: return
        queue = placeholders
        currentTrack = startPlaceholder
        positionMs = 0L
        errorMessage = null
        scope.launch {
            val ytTrack = tracks[startIndex]
            val placeholder = startPlaceholder

            // Matrix rule: YouTube is the startup source. Resolve and play it
            // before any addon/related work; no 1.8s tail wait or addon race
            // may sit on the first-audio path.
            setEnhanceState(AudioFidelity.ENHANCE_ORIGINAL, clearFormat = true)
            val ytResolved = YouTubeMusic.resolveStream(ytTrack.videoId, appContext)
                .getOrNull()?.let { stream ->
                    placeholder.copy(uri = Uri.parse(stream.url), pendingVideoId = null)
                }

            val resolved = ytResolved ?: withTimeoutOrNull(8_000) {
                resolveYouTubeViaAddons(ytTrack, placeholder)
            }
            if (released) return@launch
            if (resolved != null) {
                val startQueue = replaceInQueue(placeholders, placeholder.id, resolved)
                play(resolved, startQueue)

                // Related-tail discovery is deliberately after play(): it must
                // never block first sound. Append it to the live timeline once
                // it is ready, with no queue reset/reseek.
                scope.launch {
                    val related = withTimeoutOrNull(8_000) {
                        buildRelatedQueue(
                            seedTitle = ytTrack.title,
                            seedArtist = ytTrack.artist,
                            seedDurationMs = ytTrack.durationMs,
                            seedVideoId = ytTrack.videoId,
                            fallbackYtTracks = tracks,
                        )
                    }
                    val active = controller ?: return@launch
                    if (released || related.isNullOrEmpty()) return@launch
                    val seenIds = queue.mapTo(mutableSetOf()) { it.id }
                    val toAdd = related.filter {
                        it.id !in seenIds && SmartQueue.keyFor(it) !in
                            queue.map { queued -> SmartQueue.keyFor(queued) }
                    }
                    if (toAdd.isEmpty()) return@launch
                    val before = queue
                    queue = before + toAdd
                    val mediaItems = toAdd.map(::mediaItemFor)
                    active.addMediaItems(mediaItems)
                }
            } else {
                errorMessage = "No lossless match in your online sources, and YouTube playback is unavailable for this track."
            }
        }
    }

    /** Plays an online-source search list as a queue, resolving entries on demand. */
    internal fun playOnlineQueue(tracks: List<AddonTrack>, startIndex: Int, hintVideoId: String? = null) {
        if (tracks.isEmpty() || startIndex !in tracks.indices) return
        val placeholders = tracks.map { addonTrack ->
            addonTrack.toTrack(ADDON_PLACEHOLDER_URI).copy(
                pendingAddonSourceId = addonTrack.sourceId,
                pendingAddonTrackId = addonTrack.id,
                addonSourceId = addonTrack.sourceId,
                addonTrackId = addonTrack.id,
                sourceVideoId = null,
            )
        }
        val tapped = tracks[startIndex]
        val placeholder = placeholders[startIndex]
        val deduped = placeholders.distinctBy { SmartQueue.keyFor(it) }
        val startPlaceholder = deduped.firstOrNull { it.id == placeholder.id } ?: placeholder
        queue = deduped
        currentTrack = startPlaceholder
        positionMs = 0L
        errorMessage = null
        scope.launch {
            setEnhanceState(AudioFidelity.ENHANCE_ORIGINAL, clearFormat = true)
            val config = AddonClient.loadConfigs(appContext)
                .firstOrNull { it.id == tapped.sourceId && it.enabled }
            // Race the YouTube stream against the addon stream and play
            // whichever answers first. Waiting for YouTube first made
            // recently-played taps slow or silent when YouTube stalled.
            val resolved = coroutineScope {
                val ytDeferred = async {
                    withTimeoutOrNull(8_000) {
                        if (hintVideoId != null) {
                            YouTubeMusic.resolveStream(hintVideoId, appContext).getOrNull()?.let { resolved ->
                                startPlaceholder.copy(
                                    uri = Uri.parse(resolved.url),
                                    pendingAddonSourceId = null,
                                    pendingAddonTrackId = null,
                                    sourceVideoId = hintVideoId,
                                )
                            }
                        } else {
                            resolveYouTubeByMetadata(tapped.title, tapped.artist)?.let { (url, videoId) ->
                                startPlaceholder.copy(
                                    uri = Uri.parse(url),
                                    pendingAddonSourceId = null,
                                    pendingAddonTrackId = null,
                                    sourceVideoId = videoId,
                                )
                            }
                        }
                    }
                }
                val addonDeferred = async {
                    if (config == null) return@async null
                    val stream = withTimeoutOrNull(10_000) {
                        AddonClient.resolveStream(config, tapped.id).getOrNull()
                    } ?: return@async null
                    // Only accept an addon URL that actually serves audio;
                    // an expired source must fall through to YouTube instead
                    // of failing after the tap and skipping songs.
                    if (!YouTubeMusic.probeUrlLoose(stream.url)) return@async null
                    tapped.toTrack(stream.url).copy(
                        id = startPlaceholder.id,
                        addonSourceId = tapped.sourceId,
                        addonTrackId = tapped.id,
                    )
                }
                var first: Track? = null
                val remaining = mutableListOf<Deferred<Track?>>(ytDeferred, addonDeferred)
                while (first == null && remaining.isNotEmpty()) {
                    val done = select<Deferred<Track?>> {
                        remaining.forEach { deferred -> deferred.onAwait { deferred } }
                    }
                    remaining.remove(done)
                    first = done.await()
                }
                remaining.forEach { it.cancel() }
                first
            }

            if (released) return@launch
            if (resolved != null) {
                val startQueue = replaceInQueue(deduped, startPlaceholder.id, resolved)
                play(resolved, startQueue)

                scope.launch {
                    val related = withTimeoutOrNull(8_000) {
                        buildRelatedQueue(
                            seedTitle = tapped.title,
                            seedArtist = tapped.artist,
                            seedDurationMs = tapped.durationMs,
                            seedVideoId = hintVideoId,
                            seedExcludeAddonKey = "${tapped.sourceId}|${tapped.id}",
                            fallbackAddonTracks = tracks,
                        )
                    }
                    val active = controller ?: return@launch
                    if (released || related.isNullOrEmpty()) return@launch
                    val seenKeys = queue.map { SmartQueue.keyFor(it) }.toSet()
                    val seenIds = queue.mapTo(mutableSetOf()) { it.id }
                    val toAdd = related.filter {
                        it.id !in seenIds && SmartQueue.keyFor(it) !in seenKeys
                    }
                    if (toAdd.isEmpty()) return@launch
                    queue = queue + toAdd
                    active.addMediaItems(toAdd.map(::mediaItemFor))
                }
            } else {
                errorMessage = "Couldn't play from ${tapped.sourceName}."
            }
        }
    }

    private fun ytPlaceholder(yt: YtTrack): Track = Track(
        id = 5_000_000_000L + ("yt:" + yt.videoId).hashCode().toLong().and(0x7FFFFFFFL),
        title = yt.title,
        artist = yt.artist,
        album = "",
        durationMs = yt.durationMs,
        uri = Uri.parse("melo-yt://${yt.videoId}"),
        artworkUri = yt.artworkUrl.takeIf { it.isNotBlank() }?.let(Uri::parse),
        sourceVideoId = yt.videoId,
        pendingVideoId = yt.videoId,
    )

    /** Lossless-addon-only resolution for a YouTube track (raced against the direct stream). */
    private suspend fun resolveYouTubeViaAddons(yt: YtTrack, placeholder: Track): Track? {
        val queryText = "${yt.title} ${yt.artist}".trim()
        val found = findLosslessCopy(
            yt = yt,
            queryText = queryText,
            requireLossless = false,
            searchTimeoutMs = 2_000L,
            resolveTimeoutMs = 5_500L,
        ) ?: return null
        return found.match.toTrack(found.stream.url).copy(
            id = placeholder.id,
            sourceVideoId = yt.videoId,
            addonSourceId = found.match.sourceId,
            addonTrackId = found.match.id,
        )
    }

    private data class RelatedCandidate(
        val placeholder: Track,
        val title: String,
        val artist: String,
        val durationMs: Long,
        val poolIndex: Int,
    )

    /**
     * Builds the related-songs tail for a tapped seed song (radio-style):
     * YouTube radio first, then "{artist} greatest hits" search songs, then
     * the tapped list as filler. Cover/instrumental variants of the seed
     * (and of each other) are deduped, Indic-script filler is dropped,
     * and artists are interleaved with per-artist caps.
     */
    private suspend fun buildRelatedQueue(
        seedTitle: String,
        seedArtist: String,
        seedDurationMs: Long,
        seedVideoId: String?,
        seedExcludeAddonKey: String? = null,
        fallbackYtTracks: List<YtTrack> = emptyList(),
        fallbackAddonTracks: List<AddonTrack> = emptyList(),
    ): List<Track> {
        val pool = mutableListOf<RelatedCandidate>()
        var poolIndex = 0
        fun addYt(yt: YtTrack) {
            if (yt.videoId == seedVideoId || yt.videoId.isBlank()) return
            pool += RelatedCandidate(ytPlaceholder(yt), yt.title, yt.artist, yt.durationMs, poolIndex++)
        }
        // Learned genre taste: a Pop-heavy listening history seeds Pop even
        // when the seed song itself belongs to another style.
        val taste = MusicTaste.snapshot(appContext)
        val preferredGenre = taste.dominantGenre
        if (seedVideoId != null) {
            YouTubeMusic.radio(seedVideoId, appContext).forEach(::addYt)
        }
        if (pool.size < 12 && seedArtist.isNotBlank()) {
            YouTubeMusic.search("$seedArtist greatest hits", appContext)
                .getOrDefault(emptyList())
                .filter { it.isSong }
                .forEach(::addYt)
        }
        if (pool.size < 12 && preferredGenre != null) {
            val genreQuery = if (preferredGenre == "OPM") "OPM greatest hits" else "$preferredGenre songs"
            YouTubeMusic.search(genreQuery, appContext)
                .getOrDefault(emptyList())
                .filter { it.isSong }
                .forEach(::addYt)
        }
        fallbackYtTracks.forEach(::addYt)
        fallbackAddonTracks.forEach { addon ->
            if ("${addon.sourceId}|${addon.id}" == seedExcludeAddonKey) return@forEach
            pool += RelatedCandidate(
                placeholder = addon.toTrack(ADDON_PLACEHOLDER_URI).copy(
                    pendingAddonSourceId = addon.sourceId,
                    pendingAddonTrackId = addon.id,
                    addonSourceId = addon.sourceId,
                    addonTrackId = addon.id,
                ),
                title = addon.title,
                artist = addon.artist,
                durationMs = addon.durationMs,
                poolIndex = poolIndex++,
            )
        }
        if (pool.isEmpty()) return emptyList()

        val seedTitleTokens = YouTubeMusic.normalize(seedTitle).split(" ").filter { it.isNotBlank() }.toSet()
        val seedArtistTokens = YouTubeMusic.normalize(seedArtist).split(" ").filter { it.isNotBlank() }.toSet()
        val seedNorm = YouTubeMusic.normalize(seedTitle)
        fun coreOf(title: String): String =
            YouTubeMusic.normalize(title)
                .replace(Regex("""\s*[\(\[][^()\[\]]*[\)\]]"""), " ")
                .replace(Regex("""\s+"""), " ")
                .trim()
        val seedCore = coreOf(seedTitle)
        val junkWords = listOf("instrumental", "karaoke", "backing track", "8d audio", "slowed", "sped up")

        fun artistTokensOf(artist: String): Set<String> =
            YouTubeMusic.normalize(artist).split(" ").filter { it.isNotBlank() }.toSet()

        val scored = pool
            .filter {
                !YouTubeMusic.containsIndicScript(it.title) &&
                    !YouTubeMusic.containsIndicScript(it.artist)
            }
            .map { candidate ->
                var score = 0
                val artistTokens = artistTokensOf(candidate.artist)
                if (artistTokens.intersect(seedArtistTokens).isNotEmpty()) score += 30
                val titleTokens = YouTubeMusic.normalize(candidate.title).split(" ").filter { it.isNotBlank() }.toSet()
                score += titleTokens.intersect(seedTitleTokens).size * 6
                if (seedDurationMs > 0 && candidate.durationMs > 0) {
                    val diff = kotlin.math.abs(candidate.durationMs - seedDurationMs)
                    if (diff <= 15_000) score += 5 else if (diff <= 45_000) score += 2
                }
                if (junkWords.none { seedNorm.contains(it) } &&
                    junkWords.any { titleTokens.contains(it) }
                ) {
                    score -= 25
                }
                score += SmartQueue.engagementAdjustment(
                    SmartQueue.engagementFor(candidate.placeholder, engagement),
                    System.currentTimeMillis(),
                )
                // Genre taste: Pop-heavy plays keep the queue Pop.
                score += taste.candidateBoost(candidate.title, candidate.artist)
                score += maxOf(0, 30 - candidate.poolIndex)
                candidate to score
            }
            .sortedByDescending { it.second }

        // Variant dedupe in ranked order (also drops covers of the seed).
        val kept = mutableListOf<RelatedCandidate>()
        for ((candidate, _) in scored) {
            val core = coreOf(candidate.title)
            if (core == seedCore) continue
            val artistTokens = artistTokensOf(candidate.artist)
            val isVariant = kept.any { other ->
                coreOf(other.title) == core &&
                    (artistTokensOf(other.artist).intersect(artistTokens).isNotEmpty() ||
                        (other.durationMs > 0 && candidate.durationMs > 0 &&
                            kotlin.math.abs(other.durationMs - candidate.durationMs) <= 5_000))
            }
            if (!isVariant) kept += candidate
        }

        // Greedy interleave: best remaining whose artist is rested (not
        // among the last couple of picks), at most 4 tracks per artist.
        val result = mutableListOf<Track>()
        val remaining = kept.toMutableList()
        val artistCounts = mutableMapOf<String, Int>()
        val recentArtistKeys = mutableListOf(YouTubeMusic.normalize(seedArtist))
        while (result.size < 29 && remaining.isNotEmpty()) {
            var index = remaining.indexOfFirst { candidate ->
                val key = YouTubeMusic.normalize(candidate.artist)
                key !in recentArtistKeys && (artistCounts[key] ?: 0) < 4
            }
            if (index < 0) {
                index = remaining.indexOfFirst {
                    YouTubeMusic.normalize(it.artist) != recentArtistKeys.lastOrNull()
                }.let { if (it < 0) 0 else it }
            }
            val next = remaining.removeAt(index)
            result += next.placeholder
            val key = YouTubeMusic.normalize(next.artist)
            artistCounts[key] = (artistCounts[key] ?: 0) + 1
            recentArtistKeys += key
            while (recentArtistKeys.size > 3) recentArtistKeys.removeAt(0)
        }
        return result
    }

    /**
     * Shared in-flight resolution: prefetch, skip-tap and error paths all
     * await the same Deferred per queue entry instead of resolving twice
     * (the old behaviour caused the 3–4 s next-track gap).
     */
    /**
     * Pre-play recovery used by auto-advance/Next transitions. It resolves a
     * replacement URL before ExoPlayer is asked to open the item, and returns
     * null only after YT and addon recovery both fail.
     */
    private suspend fun recoverFailedTrackBeforePlay(track: Track): Track? {
        if (track.pendingVideoId == null && track.pendingAddonTrackId == null) {
            return recoverFailedStream(track)
        }
        return resolvePendingShared(track) ?: recoverFailedStream(track)
    }

    private suspend fun resolvePendingShared(track: Track): Track? {
        val deferred = synchronized(pendingResolutions) {
            pendingResolutions.getOrPut(track.id) {
                scope.async { resolvePendingTrack(track) }
            }
        }
        try {
            return deferred.await()
        } finally {
            synchronized(pendingResolutions) {
                if (pendingResolutions[track.id] === deferred) {
                    pendingResolutions.remove(track.id)
                }
            }
        }
    }

    private suspend fun resolvePendingTrack(track: Track): Track? {
        track.pendingVideoId?.let { videoId ->
            return YouTubeMusic.resolveStream(videoId, appContext).getOrNull()?.let { resolved ->
                track.copy(uri = Uri.parse(resolved.url), pendingVideoId = null)
            }
        }
        val sourceId = track.pendingAddonSourceId
        val addonTrackId = track.pendingAddonTrackId
        if (sourceId != null && addonTrackId != null) {
            val config = AddonClient.loadConfigs(appContext)
                .firstOrNull { it.id == sourceId && it.enabled }
            val stream = config?.let {
                AddonClient.resolveStream(it, addonTrackId).getOrNull()
            }
            if (stream != null && YouTubeMusic.probeUrlLoose(stream.url)) {
                return track.copy(
                    uri = Uri.parse(stream.url),
                    pendingAddonSourceId = null,
                    pendingAddonTrackId = null,
                )
            }
            // Addon refused or dead: same recording via YouTube Music.
            return resolveYouTubeByMetadata(track.title, track.artist)?.let { (url, videoId) ->
                track.copy(
                    uri = Uri.parse(url),
                    pendingAddonSourceId = null,
                    pendingAddonTrackId = null,
                    sourceVideoId = videoId,
                )
            }
        }
        return null
    }

    /** Finds the same recording on YouTube Music and resolves its stream. Returns (url, videoId). */
    private suspend fun resolveYouTubeByMetadata(title: String, artist: String): Pair<String, String>? {
        val candidates = YouTubeMusic.search("$title $artist".trim(), appContext)
            .getOrDefault(emptyList())
        val best = candidates.firstOrNull { it.isSong } ?: candidates.firstOrNull() ?: return null
        val url = YouTubeMusic.resolveStream(best.videoId, appContext).getOrNull()?.url ?: return null
        return url to best.videoId
    }

    /** "Enhancing Music" label state, shared via prefs with the service. */
    private fun setEnhanceState(state: String, clearFormat: Boolean = false) {
        val editor = appContext.getSharedPreferences(
            AudioFidelity.PREFS_NAME,
            android.content.Context.MODE_PRIVATE,
        ).edit().putString(AudioFidelity.KEY_ENHANCE_STATE, state)
        if (clearFormat) editor.remove(AudioFidelity.KEY_CURRENT_FORMAT)
        editor.apply()
    }



    /**
     * Layered recovery for a refused stream (googlevideo 403 etc.): fresh
     * YouTube URL for the same video, then a lossless addon copy, then a
     * re-resolve of the original addon source. Returns null if all fail.
     */
    private suspend fun recoverFailedStream(failedTrack: Track): Track? {
        android.util.Log.d(
            "LocalPlay",
            "recovering id=${failedTrack.id} uri=${failedTrack.uri}",
        )
        val videoId = failedTrack.sourceVideoId ?: failedTrack.pendingVideoId
            ?: run {
                val query = "${failedTrack.title} ${failedTrack.artist}".trim()
                val candidates = YouTubeMusic.search(query, appContext)
                    .getOrDefault(emptyList())
                (candidates.firstOrNull { it.isSong } ?: candidates.firstOrNull())?.videoId
            }
        if (videoId != null) {
            // At most one fresh-YouTube retry per video; every attempt then
            // falls through to the lossless addon search rather than treating
            // a 403 as the end of the source chain.
            if (retriedYtFallbacks.add(videoId)) {
                YouTubeMusic.resolveStream(videoId, appContext).getOrNull()?.let { resolved ->
                    return failedTrack.copy(
                        uri = Uri.parse(resolved.url),
                        sourceVideoId = videoId,
                        pendingVideoId = null,
                        pendingAddonSourceId = null,
                        pendingAddonTrackId = null,
                    )
                }
            }
            val yt = YtTrack(
                videoId = videoId,
                title = failedTrack.title,
                artist = failedTrack.artist,
                durationMs = failedTrack.durationMs,
                artworkUrl = "",
                isSong = true,
            )
            resolveYouTubeViaAddons(yt, failedTrack)?.let { return it }
        }
        val sourceId = failedTrack.addonSourceId ?: failedTrack.pendingAddonSourceId
        val addonTrackId = failedTrack.addonTrackId ?: failedTrack.pendingAddonTrackId
        if (sourceId != null && addonTrackId != null) {
            val config = AddonClient.loadConfigs(appContext)
                .firstOrNull { it.id == sourceId && it.enabled }
            val stream = config?.let {
                AddonClient.resolveStream(it, addonTrackId).getOrNull()
            }
            if (stream != null && YouTubeMusic.probeUrlLoose(stream.url)) {
                return failedTrack.copy(
                    uri = Uri.parse(stream.url),
                    pendingAddonSourceId = null,
                    pendingAddonTrackId = null,
                )
            }
        }
        return null
    }

    /**
     * Replace only the failed timeline item, then retry it at position zero.
     * No queue rebuild, no `play()` call, so a recovery cannot race/undo a
     * subsequent Next press and cannot reset the rest of the queue.
     */
    private fun replaceFailedItemInPlace(failedTrack: Track, recovered: Track) {
        val activeController = controller ?: return
        val index = activeController.currentMediaItemIndex.takeIf { it >= 0 }
            ?: return
        val stillFailed = activeController.currentMediaItem?.mediaId == failedTrack.id.toString()
        if (!stillFailed) return
        queue = replaceInQueue(queue, failedTrack.id, recovered)
        catalogById = catalogById + (recovered.id to recovered)
        catalog = catalogById.values.toList()
        activeController.replaceMediaItem(index, mediaItemFor(recovered))
        activeController.seekTo(index, 0L)
        activeController.prepare()
        activeController.play()
        currentTrack = recovered
        errorMessage = null
        setEnhanceState(
            if (recovered.uri.host?.contains("googlevideo.com") == true)
                AudioFidelity.ENHANCE_ORIGINAL
            else
                AudioFidelity.ENHANCE_ENHANCED,
        )
    }

    /** Last resort after a source failure: skip on instead of halting. */
    private suspend fun skipAfterFailure(failedTrack: Track) {
        delay(200)
        if (released || currentTrack?.id != failedTrack.id) return
        val connectedController = controller ?: return
        for (attempt in 0 until 3) {
            if (!connectedController.hasNextMediaItem()) break
            val nextIndex = connectedController.currentMediaItemIndex + 1
            val nextTrack = queue.getOrNull(nextIndex)
                ?: findTrack(connectedController.getMediaItemAt(nextIndex))
            if (nextTrack != null && nextTrack.isPending) {
                val resolved = resolvePendingShared(nextTrack)
                    ?: recoverFailedTrackBeforePlay(nextTrack)
                if (resolved != null) {
                    queue = replaceInQueue(queue, nextTrack.id, resolved)
                    catalogById = catalogById + (resolved.id to resolved)
                    catalog = catalogById.values.toList()
                    connectedController.replaceMediaItem(nextIndex, mediaItemFor(resolved))
                }
            }
            connectedController.seekToNextMediaItem()
            connectedController.play()
            // Wait for the new track to actually start (or reach READY).
            // The old fixed 350ms check skipped healthy tracks that were
            // still buffering — the "Next jumps 3 songs" bug.
            var waited = 0
            while (waited < 4_000 && !connectedController.isPlaying) {
                if (released) return
                val state = connectedController.playbackState
                if (state == Player.STATE_READY || state == Player.STATE_ENDED) break
                delay(150)
                waited += 150
            }
            if (connectedController.isPlaying || connectedController.playbackState == Player.STATE_READY) {
                errorMessage = null
                return
            }
        }
        errorMessage = "Couldn't load the next track."
    }

    private fun replaceInQueue(list: List<Track>, trackId: Long, resolved: Track): List<Track> =
        list.map { if (it.id == trackId) resolved else it }

    /**
     * Resolves the next TWO queue entries in the background while the
     * current track plays, swapping their media items in place so skips
     * and auto-advance are seamless. Shares in-flight resolutions with
     * the skip/error paths (no duplicate resolves). Failures are left to
     * the error-path resolver.
     */
    private fun prefetchNextPending() {
        val connectedController = controller ?: return
        val currentIndex = connectedController.currentMediaItemIndex
        for (offset in 1..2) {
            val nextIndex = currentIndex + offset
            if (nextIndex !in 0 until connectedController.mediaItemCount) continue
            val nextTrack = queue.getOrNull(nextIndex)
                ?: findTrack(connectedController.getMediaItemAt(nextIndex)) ?: continue
            if (!nextTrack.isPending || !prefetchAttempts.add(nextTrack.id)) continue
            scope.launch {
                val resolved = resolvePendingShared(nextTrack) ?: return@launch
                if (released) return@launch
                queue = replaceInQueue(queue, nextTrack.id, resolved)
                catalogById = catalogById + (resolved.id to resolved)
                catalog = catalogById.values.toList()
                val activeController = controller ?: return@launch
                if (
                    nextIndex in 0 until activeController.mediaItemCount &&
                    activeController.getMediaItemAt(nextIndex).mediaId == nextTrack.id.toString()
                ) {
                    activeController.replaceMediaItem(nextIndex, mediaItemFor(resolved))
                }
            }
        }
    }

    /**
     * Refresh stale YouTube/googlevideo entries for the next two tracks
     * before ExoPlayer opens them. This covers resolved YT items (not only
     * placeholders), and is separate from [prefetchNextPending].
     */
    private fun prefetchNextPlayable() {
        val connectedController = controller ?: return
        val currentIndex = connectedController.currentMediaItemIndex
        for (offset in 1..2) {
            val nextIndex = currentIndex + offset
            if (nextIndex !in 0 until connectedController.mediaItemCount) continue
            val track = queue.getOrNull(nextIndex)
                ?: findTrack(connectedController.getMediaItemAt(nextIndex)) ?: continue
            // Only refresh pending entries and expiring googlevideo URLs.
            // Addon FLAC entries must never be replaced by a YouTube URL.
            val isGooglevideo = track.uri.host?.contains("googlevideo.com") == true
            val shouldRefresh = track.isPending || isGooglevideo
            if (!shouldRefresh || !playablePrefetchAttempts.add(track.id)) continue
            scope.launch {
                val refreshed = withTimeoutOrNull(8_000) { resolveFreshPlayableTrack(track) }
                if (refreshed == null || released) return@launch
                queue = replaceInQueue(queue, track.id, refreshed)
                catalogById = catalogById + (refreshed.id to refreshed)
                catalog = catalogById.values.toList()
                val active = controller ?: return@launch
                if (
                    nextIndex in 0 until active.mediaItemCount &&
                    active.getMediaItemAt(nextIndex).mediaId == track.id.toString()
                ) {
                    active.replaceMediaItem(nextIndex, mediaItemFor(refreshed))
                }
            }
        }
    }

    /** Shared fresh-source resolver for Next/Previous/prefetch/error paths. */
    private suspend fun resolveFreshPlayableTrack(track: Track): Track? {
        track.pendingVideoId?.let { videoId ->
            YouTubeMusic.resolveStream(videoId, appContext).getOrNull()?.let { stream ->
                return track.copy(uri = Uri.parse(stream.url), pendingVideoId = null)
            }
        }
        track.sourceVideoId?.let { videoId ->
            YouTubeMusic.resolveStream(videoId, appContext).getOrNull()?.let { stream ->
                return track.copy(
                    uri = Uri.parse(stream.url),
                    pendingVideoId = null,
                    pendingAddonSourceId = null,
                    pendingAddonTrackId = null,
                )
            }
        }
        return recoverFailedTrackBeforePlay(track)
    }

    /**
     * Spotify-Autoplay-style endless queue: when playback gets within a few
     * tracks of the end, generate more songs related to the queue's tail and
     * append them to the live timeline (deduped against everything already
     * heard in this session). Skipped for repeat-one/all (those loop the
     * written queue) and when the Autoplay setting is off. Runs again on
     * every later transition, so the queue keeps growing indefinitely.
     */
    private fun maybeExtendQueue() {
        if (released || extendingQueue) return
        val connectedController = controller ?: return
        val autoplayOn = appContext.getSharedPreferences(
            AudioFidelity.PREFS_NAME,
            android.content.Context.MODE_PRIVATE,
        ).getBoolean(AudioFidelity.KEY_AUTOPLAY, true)
        if (!autoplayOn) return
        if (
            connectedController.repeatMode == Player.REPEAT_MODE_ALL ||
            connectedController.repeatMode == Player.REPEAT_MODE_ONE
        ) {
            return
        }
        // Wait until the timeline holds the whole queue (background
        // expansion / related tail still adding) so the "near the end"
        // check uses the real queue length, not a partial timeline.
        if (connectedController.mediaItemCount < queue.size) return
        val count = connectedController.mediaItemCount
        if (count == 0) return
        val currentQueueIndex = queue.indexOfFirst { it.id == currentTrack?.id }
            .takeIf { it >= 0 } ?: connectedController.currentMediaItemIndex
        if (queue.size - 1 - currentQueueIndex > 4) return
        val seed = queue.lastOrNull()
            ?: findTrack(connectedController.getMediaItemAt(count - 1)) ?: return
        if (extendFailedForId == seed.id) return
        extendingQueue = true
        scope.launch {
            try {
                val fresh = generateContinuation(seed)
                if (fresh.isEmpty()) {
                    extendFailedForId = seed.id
                    return@launch
                }
                if (released) return@launch
                val activeController = controller ?: return@launch
                val seenKeys = sessionSeenKeys + queue.map { SmartQueue.keyFor(it) }
                val seenIds = queue.mapTo(mutableSetOf()) { it.id }
                val toAdd = fresh.filter { track ->
                    track.id !in seenIds && SmartQueue.keyFor(track) !in seenKeys
                }
                if (toAdd.isEmpty()) {
                    extendFailedForId = seed.id
                    return@launch
                }
                queue = queue + toAdd
                val mediaItems = withContext(Dispatchers.Default) {
                    toAdd.map(::mediaItemFor)
                }
                if (released) return@launch
                activeController.addMediaItems(mediaItems)
                android.util.Log.d("Autoplay", "appended ${toAdd.size} tracks after ${seed.title}")
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (error: Exception) {
                android.util.Log.d("Autoplay", "extension failed: ${error.message}")
                extendFailedForId = seed.id
            } finally {
                extendingQueue = false
            }
        }
    }

    /** Related songs to continue a queue after [seed], same kind as the queue. */
    private suspend fun generateContinuation(seed: Track): List<Track> {
        val seedIsLocal = seed.uri.scheme == "content" || seed.uri.scheme == "file"
        return if (seedIsLocal) {
            val localPool = catalog.filter {
                it.uri.scheme == "content" || it.uri.scheme == "file"
            }
            // related() returns the seed first; the continuation follows it.
            RelatedQueue.related(
                start = seed,
                pool = localPool,
                limit = 21,
                engagement = engagement,
                taste = MusicTaste.snapshot(appContext),
            ).drop(1).take(20)
        } else {
            buildRelatedQueue(
                seedTitle = seed.title,
                seedArtist = seed.artist,
                seedDurationMs = seed.durationMs,
                seedVideoId = seed.sourceVideoId ?: seed.pendingVideoId,
            ).take(20)
        }
    }

    private fun mediaItemFor(item: Track): MediaItem =
        MediaItem.Builder()
            .setMediaId(item.id.toString())
            .setUri(item.uri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(item.title)
                    .setArtist(item.artist)
                    .setAlbumTitle(item.album)
                    .setArtworkUri(item.artworkUri)
                    .build(),
            )
            .build()

    /**
     * BitChord-style quality upgrade: while a YouTube (lossy) stream plays,
     * quietly look for a lossless addon copy of the same recording and swap
     * to it mid-track (position preserved) once one is verified playable.
     */
    private fun maybeUpgradeInBackground(track: Track) {
        // Local (offline) files never go through FLAC upgrade logic.
        if (track.uri.scheme == "content" || track.uri.scheme == "file") return
        val videoId = track.sourceVideoId ?: run {
            android.util.Log.d("Upgrade", "scan skipped: no videoId uri=${track.uri}")
            return
        }
        // Hostnames and CDN aliases vary (googlevideo.com, rr*.googlevideo.com,
        // signed-host aliases, and cached-resolver copies). The source identity
        // is the YouTube video ID — not one literal host string.
        val scheme = track.uri.scheme
        if (scheme != "http" && scheme != "https") return
        // Matrix: scan ONLY the YouTube Music stream. A track that already
        // plays FLAC/DAC (addon host) must never be scanned or swapped again;
        // re-scanning it caused the early switch and the audio stop on Next.
        if (track.uri.host?.contains("googlevideo.com") != true) {
            android.util.Log.d("Upgrade", "scan skipped: already lossless host=${track.uri.host}")
            return
        }
        if (videoId in upgradeSuppressed) {
            android.util.Log.d("Upgrade", "scan skipped: suppressed (manually set to YT) $videoId")
            return
        }
        synchronized(upgradeJobs) {
            if (upgradeJobs.containsKey(videoId)) return
        }
        // A proved copy skips the 10s search, but still follows the matrix:
        // YouTube plays first, "Enhancing Music" shows while waiting, then the
        // smooth swap runs only once YouTube is audible.
        val shelved = synchronized(shelvedUpgrades) { shelvedUpgrades[videoId] }
        val job = scope.launch {
            try {
                setEnhanceState(AudioFidelity.ENHANCE_ENHANCING)
                if (shelved != null) {
                    val (proven, _) = shelved
                    val shelvedIndex = queue.indexOfFirst { it.sourceVideoId == videoId }
                    if (released || shelvedIndex < 0) {
                        if (!released && currentTrack?.sourceVideoId == videoId) {
                            setEnhanceState(AudioFidelity.ENHANCE_ORIGINAL, clearFormat = true)
                        }
                        return@launch
                    }
                    val swapped = smoothSwapTo(proven, shelvedIndex)
                    if (swapped) {
                        synchronized(shelvedUpgrades) { shelvedUpgrades.remove(videoId) }
                    } else if (!released && currentTrack?.sourceVideoId == videoId) {
                        setEnhanceState(AudioFidelity.ENHANCE_ORIGINAL, clearFormat = true)
                    }
                    return@launch
                }
                // Schema: YouTube is already playing — keep scanning in the
                // background for as long as this YouTube track is current.
                // Each attempt gets a bounded budget (search + resolve +
                // probe, parallel where possible); on success we
                // smooth-swap without stopping the music, otherwise the
                // track simply stays on YouTube and we retry shortly.
                // ONE full attempt inside the 10s matrix window. The old
                // 4s-per-attempt cap cancelled cold Monochrome resolves
                // (search + play can legitimately take 5-8s) and then gave
                // up — manual switching worked because it has no such cap.
                val attemptStartedAt = android.os.SystemClock.elapsedRealtime()
                val found = withTimeoutOrNull(10_000) {
                    scanForFlac(track, videoId)
                }
                val attemptMs = android.os.SystemClock.elapsedRealtime() - attemptStartedAt
                android.util.Log.d(
                    "Upgrade",
                    "scan attempt videoId=$videoId found=${found != null} elapsedMs=$attemptMs",
                )
                var settled = false
                if (found != null) {
                    settled = true
                    val (match, stream) = found
                    val index = queue.indexOfFirst { it.sourceVideoId == videoId }
                    if (
                        !released &&
                        currentTrack?.sourceVideoId == videoId &&
                        videoId !in upgradeSuppressed &&
                        index >= 0
                    ) {
                        val upgraded = match.toTrack(stream.url).copy(
                            sourceVideoId = videoId,
                            addonSourceId = match.sourceId,
                            addonTrackId = match.id,
                        )
                        synchronized(shelvedUpgrades) {
                            shelvedUpgrades[videoId] = upgraded to index
                        }
                        val swapped = smoothSwapTo(upgraded, index)
                        if (swapped) {
                            synchronized(shelvedUpgrades) {
                                shelvedUpgrades.remove(videoId)
                            }
                        } else if (
                            !released &&
                            currentTrack?.sourceVideoId == videoId &&
                            currentTrack?.uri?.host?.contains("googlevideo.com") == true
                        ) {
                            // Swap aborted before the handoff: still YouTube,
                            // retain the proven copy on the shelf for a re-offer.
                            setEnhanceState(AudioFidelity.ENHANCE_ORIGINAL, clearFormat = true)
                        }
                    } else if (!released && currentTrack?.sourceVideoId == videoId) {
                        setEnhanceState(AudioFidelity.ENHANCE_ORIGINAL, clearFormat = true)
                    }
                }
                if (!settled && !released && currentTrack?.sourceVideoId == videoId) {
                    setEnhanceState(AudioFidelity.ENHANCE_ORIGINAL, clearFormat = true)
                }
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (error: Exception) {
                android.util.Log.d("Upgrade", "scan failed for $videoId: ${error.message}")
            } finally {
                synchronized(upgradeJobs) {
                    if (upgradeJobs[videoId] === coroutineContext[kotlinx.coroutines.Job]) {
                        upgradeJobs.remove(videoId)
                    }
                }
            }
        }
        synchronized(upgradeJobs) { upgradeJobs[videoId] = job }
    }

    private data class LosslessMatch(
        val match: AddonTrack,
        val stream: AddonStream,
        val sourceName: String,
    )

    /**
     * Matrix search across online sources: every enabled source is searched
     * in parallel for the same recording, then each source's best match is
     * resolved + probed. The first playable lossless copy wins, so when a
     * song is not on Qobuz it falls through to Monochrome FLAC (and any
     * other enabled online source), and only then stays on YouTube Music.
     *
     * [preferredSourceId] (a manual source choice) searches and resolves only
     * that source.
     */
    private suspend fun findLosslessCopy(
        yt: YtTrack,
        queryText: String,
        preferredSourceId: String? = null,
        requireLossless: Boolean = true,
        searchTimeoutMs: Long = 2_000L,
        resolveTimeoutMs: Long = 7_500L,
    ): LosslessMatch? {
        val allConfigs = AddonClient.loadConfigs(appContext).filter { it.enabled }
        if (allConfigs.isEmpty()) return null
        val configs = if (preferredSourceId != null) {
            allConfigs.filter { it.id == preferredSourceId }
        } else {
            allConfigs
        }
        if (configs.isEmpty()) return null
        val matched = coroutineScope {
            configs.map { config ->
                async {
                    val candidates = withTimeoutOrNull(searchTimeoutMs) {
                        AddonClient.search(config, queryText).getOrDefault(emptyList())
                    } ?: emptyList()
                    YouTubeMusic.bestMatch(yt, candidates)?.let { match -> config to match }
                }
            }.awaitAll().filterNotNull()
        }
        if (matched.isEmpty()) {
            android.util.Log.d("Upgrade", "scan reject no-match query='$queryText' sources=${configs.size}")
            return null
        }

        suspend fun resolveOne(pair: Pair<AddonConfig, AddonTrack>): LosslessMatch? {
            val (config, match) = pair
            val stream = withTimeoutOrNull(resolveTimeoutMs) {
                AddonClient.resolveStream(config, match.id).getOrNull()
            } ?: run {
                android.util.Log.d("Upgrade", "scan reject resolve-failed ${config.name} ${match.title}")
                return null
            }
            // BitChord/ReChord verify against the actual decoder in the silent
            // audition player, not a range-read MIME label. Monochrome commonly
            // serves FLAC as application/octet-stream; rejecting that Content-Type
            // here was the blocker even though MonoResolve returned quality=lossless.
            if (!YouTubeMusic.probeUrlLoose(stream.url)) {
                android.util.Log.d("Upgrade", "scan reject probe-failed ${config.name} ${match.title}")
                return null
            }
            if (requireLossless && !isLosslessStream(stream)) {
                android.util.Log.d(
                    "Upgrade",
                    "scan reject not-lossless source=${config.name} format='${stream.format}' quality='${stream.quality}'",
                )
                return null
            }
            android.util.Log.d("Upgrade", "lossless candidate ${config.name} ${match.title}")
            return LosslessMatch(match, stream, config.name)
        }

        // Manual choice: only that source, in source order.
        if (preferredSourceId != null) {
            return resolveOne(matched.first())
        }
        // Automatic enhancing: race each source's best match; whichever
        // source actually serves audio first wins (Qobuz or Monochrome).
        return coroutineScope {
            val deferred = matched.map { pair -> async { resolveOne(pair) } }
            var winner: LosslessMatch? = null
            val remaining = deferred.toMutableList()
            while (winner == null && remaining.isNotEmpty()) {
                val done = select<Deferred<LosslessMatch?>> {
                    remaining.forEach { pending -> pending.onAwait { pending } }
                }
                remaining.remove(done)
                winner = done.await()
            }
            remaining.forEach { it.cancel() }
            winner
        }
    }

    private fun isLosslessStream(stream: AddonStream): Boolean {
        val declaredLossless = stream.format.contains("flac", ignoreCase = true) ||
            stream.format.contains("alac", ignoreCase = true) ||
            stream.format.contains("lossless", ignoreCase = true) ||
            stream.format.contains("wav", ignoreCase = true) ||
            stream.quality.contains("lossless", ignoreCase = true) ||
            stream.quality.contains("hi_res", ignoreCase = true) ||
            stream.quality.contains("hires", ignoreCase = true) ||
            stream.url.contains(".flac", ignoreCase = true) ||
            stream.url.contains(".wav", ignoreCase = true) ||
            stream.url.contains("monochrome", ignoreCase = true)
        // Older addon manifests may return format="" or an opaque CDN URL.
        // For these, a successful playable probe is enough to cross into
        // the proven standby player; the exact decoder format is then shown
        // from ExoPlayer's actual audioFormat, not guessed from the URL.
        val addonFormatBlankOrUnknown =
            stream.format.isBlank() ||
                stream.format.equals("unknown", ignoreCase = true) ||
                stream.format.equals("lossless", ignoreCase = true)
        return declaredLossless || addonFormatBlankOrUnknown
    }

    /** Automatic-enhancing scan: Qobuz / Monochrome FLAC with YouTube fallback. */
    private suspend fun scanForFlac(track: Track, videoId: String): Pair<AddonTrack, AddonStream>? {
        val ytTrack = YtTrack(
            videoId = videoId,
            title = track.title,
            artist = track.artist,
            durationMs = track.durationMs,
            artworkUrl = "",
            isSong = true,
        )
        val query = "${track.title} ${track.artist}".trim()
        val found = findLosslessCopy(
            yt = ytTrack,
            queryText = query,
            requireLossless = true,
        ) ?: return null
        android.util.Log.d("Upgrade", "FLAC candidate reachable for $videoId via ${found.sourceName}")
        return found.match to found.stream
    }

    /**
     * User-chosen source switch for the current song. [targetSourceId] is
     * [SOURCE_YOUTUBE] for the direct YouTube Music stream, or the id of an
     * enabled online source (builtin:qobuz, builtin:monochrome, or a custom
     * addon). Resolves first and only swaps once the new stream is ready, so
     * the current playback never stops for a dead source. The automatic
     * enhancing scan stays untouched for normal YouTube playback.
     */
    fun switchPlaybackSource(targetSourceId: String) {
        val track = currentTrack ?: return
        val isHttp = track.uri.scheme == "http" || track.uri.scheme == "https"
        if (!isHttp && track.sourceVideoId == null) return
        val isYouTubeSource = track.uri.host?.contains("googlevideo.com") == true
        val currentAddonId = track.addonSourceId ?: track.pendingAddonSourceId
        if (targetSourceId == SOURCE_YOUTUBE) {
            if (isYouTubeSource) return
        } else if (!isYouTubeSource && currentAddonId == targetSourceId) {
            return
        }
        val startPosition = controller?.currentPosition?.coerceAtLeast(0L) ?: positionMs
        // A manual source choice takes over from the background scan for
        // this song; the scan resumes if the manual switch fails.
        track.sourceVideoId?.let { videoId ->
            synchronized(upgradeJobs) { upgradeJobs.remove(videoId)?.cancel() }
        }
        scope.launch {
            errorMessage = null
            if (targetSourceId == SOURCE_YOUTUBE) {
                setEnhanceState(AudioFidelity.ENHANCE_ORIGINAL, clearFormat = true)
                val videoId = track.sourceVideoId
                    ?: YouTubeMusic.search("${track.title} ${track.artist}".trim(), appContext)
                        .getOrDefault(emptyList())
                        .firstOrNull { it.isSong }
                        ?.videoId
                if (videoId == null) {
                    if (currentTrack?.id == track.id) {
                        errorMessage = "Couldn't find this song on YouTube Music."
                        restoreEnhanceStateAfterManualSwitch(isYouTubeSource)
                        if (isYouTubeSource) maybeUpgradeInBackground(track)
                    }
                    return@launch
                }
                val resolved = YouTubeMusic.resolveStream(videoId, appContext).getOrNull()
                if (resolved == null) {
                    if (currentTrack?.id == track.id) {
                        errorMessage = "YouTube Music playback is unavailable for this song."
                        restoreEnhanceStateAfterManualSwitch(isYouTubeSource)
                        if (isYouTubeSource) maybeUpgradeInBackground(track)
                    }
                    return@launch
                }
                if (released || currentTrack?.id != track.id) return@launch
                // User explicitly chose YouTube: keep the automatic enhancing
                // scan from swapping this song back to a lossless source.
                upgradeSuppressed.add(videoId)
                val switched = track.copy(
                    uri = Uri.parse(resolved.url),
                    sourceVideoId = videoId,
                    pendingVideoId = null,
                    pendingAddonSourceId = null,
                    pendingAddonTrackId = null,
                    addonSourceId = null,
                    addonTrackId = null,
                )
                swapCurrentSourceNow(track, switched, startPosition)
                setEnhanceState(AudioFidelity.ENHANCE_ORIGINAL, clearFormat = true)
                return@launch
            }

            setEnhanceState(AudioFidelity.ENHANCE_ENHANCING)
            val config = AddonClient.loadConfigs(appContext)
                .firstOrNull { it.id == targetSourceId && it.enabled }
            if (config == null) {
                if (currentTrack?.id == track.id) {
                    errorMessage = "That online source is turned off."
                    restoreEnhanceStateAfterManualSwitch(isYouTubeSource)
                    if (isYouTubeSource) maybeUpgradeInBackground(track)
                }
                return@launch
            }
            val yt = track.sourceVideoId?.let { videoId ->
                YtTrack(videoId, track.title, track.artist, track.durationMs, "", true)
            } ?: YouTubeMusic.search("${track.title} ${track.artist}".trim(), appContext)
                .getOrDefault(emptyList())
                .firstOrNull { it.isSong }
            if (yt == null) {
                if (currentTrack?.id == track.id) {
                    errorMessage = "Couldn't find this song on YouTube Music."
                    restoreEnhanceStateAfterManualSwitch(isYouTubeSource)
                    if (isYouTubeSource) maybeUpgradeInBackground(track)
                }
                return@launch
            }
            val found = findLosslessCopy(
                yt = yt,
                queryText = "${track.title} ${track.artist}".trim(),
                preferredSourceId = config.id,
                requireLossless = false,
            )
            if (found == null) {
                if (currentTrack?.id == track.id) {
                    errorMessage = "No ${config.name} copy found for this song. Keeping the current source."
                    restoreEnhanceStateAfterManualSwitch(isYouTubeSource)
                    if (isYouTubeSource) maybeUpgradeInBackground(track)
                }
                return@launch
            }
            if (released || currentTrack?.id != track.id) return@launch
            val switched = found.match.toTrack(found.stream.url).copy(
                id = track.id,
                sourceVideoId = yt.videoId,
                pendingVideoId = null,
                pendingAddonSourceId = null,
                pendingAddonTrackId = null,
                addonSourceId = found.match.sourceId,
                addonTrackId = found.match.id,
            )
            val switchIndex = queue.indexOfFirst { it.id == track.id }
            val swapped = if (switchIndex >= 0) {
                smoothSwapTo(switched, switchIndex)
            } else {
                false
            }
            if (!swapped && currentTrack?.id == track.id && !released) {
                // Paused/skip-race fallback: swap the current item in place.
                swapCurrentSourceNow(track, switched, startPosition)
                setEnhanceState(AudioFidelity.ENHANCE_ENHANCED)
            }
        }
    }

    private fun restoreEnhanceStateAfterManualSwitch(wasYouTube: Boolean) {
        setEnhanceState(
            if (wasYouTube) AudioFidelity.ENHANCE_ORIGINAL else AudioFidelity.ENHANCE_ENHANCED,
        )
    }

    /** Immediate in-place source replacement (manual switches, paused state). */
    private fun swapCurrentSourceNow(track: Track, switched: Track, startPosition: Long) {
        val active = controller
        val index = queue.indexOfFirst { it.id == track.id }
        val replacedQueue = replaceInQueue(queue, track.id, switched)
        catalogById = catalogById + (switched.id to switched)
        catalog = catalogById.values.toList()
        if (active == null || index < 0 || active.currentMediaItem?.mediaId != track.id.toString()) {
            play(switched, replacedQueue, startPosition)
            return
        }
        val wasPlaying = active.isPlaying || active.playWhenReady
        queue = replacedQueue
        localTrackCache.clear()
        try {
            active.replaceMediaItem(index, mediaItemFor(switched))
            active.seekTo(index, startPosition)
            active.prepare()
            if (wasPlaying) active.play()
            currentTrack = switched
        } catch (_: Exception) {
            play(switched, replacedQueue, startPosition)
        }
    }

    /**
     * Smooth source transition (YouTube → FLAC): fade out, swap the current
     * media item in place at the live position, wait briefly for READY,
     * then fade back in. Avoids the hard setMediaItems cut (and its
     * audible timestamp-discontinuity glitch) when the lossless copy lands.
     */
    private suspend fun smoothSwapTo(upgraded: Track, queueIndex: Int): Boolean {
        val player = controller ?: return false
        if (released) return false
        val expectedId = queue.getOrNull(queueIndex)?.id?.toString() ?: return false
        if (player.currentMediaItem?.mediaId != expectedId) return false
        // Matrix step 2: YouTube Music plays FIRST. Keep "Enhancing Music"
        // visible while we wait for the first audible frames, and never start
        // the FLAC/DAC handoff before the YouTube stream is actually playing.
        setEnhanceState(AudioFidelity.ENHANCE_ENHANCING)
        val playDeadline = android.os.SystemClock.elapsedRealtime() + 10_000L
        while (!player.isPlaying && android.os.SystemClock.elapsedRealtime() < playDeadline) {
            if (released || player.currentMediaItem?.mediaId != expectedId) return false
            delay(150)
        }
        if (released || player.currentMediaItem?.mediaId != expectedId) return false
        if (!player.isPlaying) {
            android.util.Log.d("Upgrade", "swap skipped: YouTube stream is not playing yet")
            return false
        }
        val newQueue = queue.toMutableList().also { list ->
            if (queueIndex in list.indices) list[queueIndex] = upgraded
        }
        val livePosition = player.currentPosition.coerceAtLeast(0L)
        // Queue/currentTrack are committed only after the service confirms
        // the swap (below) — an aborted swap (e.g. Next pressed during
        // preparation) must leave the UI on the YouTube track. The catalog
        // lookup alone is pre-registered (when the FLAC copy carries a new
        // id) so syncQueue() can map the swapped item after the handoff
        // instead of dropping it from the queue; on abort the timeline
        // still carries the old id, so the extra entry is never resolved.
        if (upgraded.id.toString() != expectedId) {
            catalogById = catalogById + (upgraded.id to upgraded)
            catalog = catalogById.values.toList()
        }
        // Hand off to the service's standby player: it preloads the new
        // source at the live position while the current player keeps
        // playing, then crossfades volumes and swaps the session player.
        // No stop, no seek reset, no buffering gap on the audible path.
        val args = android.os.Bundle().apply {
            putStringArrayList(MELO_SWAP_URIS, ArrayList(newQueue.map { it.uri.toString() }))
            putStringArrayList(MELO_SWAP_IDS, ArrayList(newQueue.map { it.id.toString() }))
            putStringArrayList(MELO_SWAP_TITLES, ArrayList(newQueue.map { it.title }))
            putStringArrayList(MELO_SWAP_ARTISTS, ArrayList(newQueue.map { it.artist }))
            putStringArrayList(MELO_SWAP_ALBUMS, ArrayList(newQueue.map { it.album }))
            putStringArrayList(
                MELO_SWAP_ARTWORKS,
                ArrayList(newQueue.map { it.artworkUri?.toString() ?: "" }),
            )
            putInt(MELO_SWAP_INDEX, queueIndex)
            putLong(MELO_SWAP_POSITION, livePosition)
            putString("melo_swap_expected_id", expectedId)
        }
        val succeeded = try {
            val future = player.sendCustomCommand(
                androidx.media3.session.SessionCommand(MELO_SWAP_ACTION, args),
                args,
            )
            // Service completes the future only when the swap is done
            // (handoff) or aborted (stale skip, not ready, error).
            withTimeoutOrNull(20_000) { future.awaitSwapResult() } == true
        } catch (error: kotlinx.coroutines.CancellationException) {
            throw error
        } catch (error: Exception) {
            android.util.Log.d("Upgrade", "custom command failed: ${error.message}")
            // Fallback: in-place replace on the controller (brief gap),
            // only if the same track is still current.
            if (!released && player.currentMediaItem?.mediaId == expectedId) {
                player.replaceMediaItem(queueIndex, mediaItemFor(upgraded))
                player.seekTo(queueIndex, livePosition)
                player.prepare()
                true
            } else {
                false
            }
        }
        if (!succeeded || released) {
            android.util.Log.d("Upgrade", "swap aborted, UI kept on current source")
            return false
        }
        android.util.Log.d("Upgrade", "swap confirmed, committing FLAC entry")
        catalogById = catalogById + (upgraded.id to upgraded)
        catalog = catalogById.values.toList()
        val commitIndex = queue.indexOfFirst {
            it.id == upgraded.id || it.id.toString() == expectedId
        }
        if (commitIndex >= 0) {
            queue = queue.toMutableList().also { it[commitIndex] = upgraded }
        }
        // Rebuild from the live timeline (now resolvable via the catalog):
        // repairs any entry syncQueue() dropped during the handoff window
        // and re-points currentTrack at the upgraded track if still current.
        syncQueue()
        return true
    }

    /** Awaits a Media3 custom-command future as a plain success flag. */
    private suspend fun com.google.common.util.concurrent.ListenableFuture<
        androidx.media3.session.SessionResult,
    >.awaitSwapResult(): Boolean = suspendCancellableCoroutine { continuation ->
        addListener(
            {
                if (continuation.isActive) {
                    val code = runCatching { get().resultCode }
                        .getOrDefault(androidx.media3.session.SessionResult.RESULT_ERROR_UNKNOWN)
                    continuation.resume(
                        code == androidx.media3.session.SessionResult.RESULT_SUCCESS,
                    ) { }
                }
            },
            Executor { command -> command.run() },
        )
        continuation.invokeOnCancellation { cancel(true) }
    }

    fun togglePlayback() {
        val connectedController = controllerOrReportError() ?: return
        if (connectedController.mediaItemCount == 0) {
            // Nothing loaded: no-op silently (no misleading "local track" text).
        } else if (connectedController.isPlaying) {
            connectedController.pause()
        } else {
            errorMessage = null
            connectedController.play()
        }

    }

    fun stopPlayback() {
        val connectedController = controller ?: return
        connectedController.stop()
        connectedController.clearMediaItems()
        positionMs = 0L
        isPlaying = false
    }

    fun skipToNext() {
        val connectedController = controllerOrReportError() ?: return
        if (!connectedController.hasNextMediaItem()) {
            errorMessage = "There is no next track in the queue."
            return
        }
        val nextIndex = connectedController.currentMediaItemIndex + 1
        val nextTrack = queue.getOrNull(nextIndex)
            ?: findTrack(connectedController.getMediaItemAt(nextIndex))
        val needsResolve = nextTrack != null && (
            nextTrack.isPending ||
                nextTrack.uri.host?.contains("googlevideo.com") == true
            )
        if (nextTrack != null && needsResolve) {
            // Resolve the next stream BEFORE advancing so Next never lands
            // on an unresolved placeholder (which errored and skipped songs).
            val fromId = connectedController.currentMediaItem?.mediaId
            errorMessage = null
            skipJob?.cancel()
            skipJob = scope.launch {
                val resolved = withTimeoutOrNull(6_000) { resolveFreshPlayableTrack(nextTrack) }
                if (released) return@launch
                val active = controller ?: return@launch
                if (active.currentMediaItem?.mediaId != fromId) return@launch
                if (resolved != null) {
                    queue = replaceInQueue(queue, nextTrack.id, resolved)
                    catalogById = catalogById + (resolved.id to resolved)
                    catalog = catalogById.values.toList()
                    if (
                        nextIndex in 0 until active.mediaItemCount &&
                        active.getMediaItemAt(nextIndex).mediaId == nextTrack.id.toString()
                    ) {
                        active.replaceMediaItem(nextIndex, mediaItemFor(resolved))
                    }
                }
                if (active.currentMediaItem?.mediaId != fromId) return@launch
                if (active.hasNextMediaItem()) {
                    active.seekToNextMediaItem()
                    active.play()
                }
            }
            return
        }
        // Matrix: YouTube plays FIRST. Just advance; background upgrade
        // will scan for FLAC/DAC and smooth-swap if found within 10s.
        connectedController.seekToNextMediaItem()
        connectedController.play()
        errorMessage = null
    }

    fun skipToPrevious() {
        val connectedController = controllerOrReportError() ?: return
        if (connectedController.mediaItemCount == 0) {
            return
        }
        if (connectedController.currentPosition > PREVIOUS_RESTART_THRESHOLD_MS ||
            !connectedController.hasPreviousMediaItem()
        ) {
            connectedController.seekTo(0L)
        } else {
            // Matrix: YouTube plays first; background upgrade handles FLAC.
            connectedController.seekToPreviousMediaItem()
            connectedController.play()
            errorMessage = null
        }
    }

    /** Reorders the queue (drag in the Queue dialog), preserving position. */
    fun moveQueueItem(from: Int, to: Int) {
        val connectedController = controller ?: return
        if (from == to || from !in queue.indices || to !in queue.indices) return
        val newQueue = queue.toMutableList().apply { add(to, removeAt(from)) }
        queue = newQueue
        catalogById = (catalog + newQueue).associateBy { it.id }
        catalog = catalogById.values.toList()
        try {
            // Move in the live timeline: playback keeps going (no reload).
            connectedController.moveMediaItem(from, to)
        } catch (_: Exception) {
            applyQueueChange(connectedController, newQueue)
        }
    }

    /** Removes a queue entry (swipe in the Queue dialog). */
    fun removeQueueItem(index: Int) {
        val connectedController = controller ?: return
        if (index !in queue.indices) return
        if (queue.size == 1) {
            stopPlayback()
            return
        }
        val newQueue = queue.toMutableList().apply { removeAt(index) }
        val wasCurrent = connectedController.currentMediaItemIndex == index
        queue = newQueue
        catalogById = (catalog + newQueue).associateBy { it.id }
        catalog = catalogById.values.toList()
        try {
            connectedController.removeMediaItem(index)
            if (wasCurrent) connectedController.play()
        } catch (_: Exception) {
            applyQueueChange(connectedController, newQueue)
        }
    }

    private fun applyQueueChange(player: MediaController, newQueue: List<Track>) {
        val oldIndex = player.currentMediaItemIndex
        val currentId = queue.getOrNull(oldIndex)?.id
        val wasPlaying = player.isPlaying
        val currentPosition = player.currentPosition.coerceAtLeast(0L)
        val mappedIndex = newQueue.indexOfFirst { it.id == currentId }
        val newIndex = if (mappedIndex >= 0) {
            mappedIndex
        } else {
            oldIndex.coerceIn(0, newQueue.lastIndex)
        }
        val resumeAtSameTrack = mappedIndex >= 0
        queue = newQueue
        catalogById = (catalog + newQueue).associateBy { it.id }
        catalog = catalogById.values.toList()
        localTrackCache.clear()
        scope.launch {
            val mediaItems = withContext(Dispatchers.Default) {
                newQueue.map(::mediaItemFor)
            }
            if (released) return@launch
            try {
                player.setMediaItems(
                    mediaItems,
                    newIndex,
                    if (resumeAtSameTrack) currentPosition else 0L,
                )
                player.prepare()
                if (wasPlaying) player.play()
            } catch (_: IllegalStateException) {
                // Controller raced a stop; queue state remains consistent.
            }
        }
    }

    fun playFromQueue(track: Track) {
        val connectedController = controller
        val index = queue.indexOfFirst { it.id == track.id }
        if (connectedController != null && index >= 0 && index < connectedController.mediaItemCount) {
            // Jump inside the existing queue: keep the order and shuffle state.
            errorMessage = null
            connectedController.seekTo(index, 0L)
            connectedController.play()
            currentTrack = track
            return
        }
        val activeQueue = queue
        play(track, activeQueue.ifEmpty { catalog })
    }

    /** Player volume (0..1), shared with the playback service. */
    fun updateVolume(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        volume = clamped
        controller?.volume = clamped
        appContext.getSharedPreferences(AudioFidelity.PREFS_NAME, android.content.Context.MODE_PRIVATE)
            .edit().putFloat(AudioFidelity.KEY_PLAYER_VOLUME, clamped).apply()
    }

    fun seekTo(position: Long) {
        val connectedController = controllerOrReportError() ?: return
        if (connectedController.mediaItemCount == 0) {
            return
        }
        val duration = connectedController.duration.takeIf { it > 0L }
        val target = duration?.let { position.coerceIn(0L, it) } ?: position.coerceAtLeast(0L)
        connectedController.seekTo(target)
        refreshPosition()
    }

    fun refreshPosition() {
        val position = controller?.currentPosition?.coerceAtLeast(0L) ?: 0L
        positionMs = position
        if (position > maxPositionThisTrackMs) maxPositionThisTrackMs = position
    }

    /**
     * Learns from how the outgoing track was left: auto-advance or ≥80%
     * heard counts as a play, bailing before halfway counts as a skip.
     * Partial listens via seek give no signal. Persisted for SmartQueue.
     */
    private fun recordEngagementFor(track: Track, reason: Int) {
        val listenedMs = android.os.SystemClock.elapsedRealtime() - enteredAtElapsedMs
        if (listenedMs < 3_000L && reason != Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) return
        val durationMs = track.durationMs
        val heardMs = maxOf(maxPositionThisTrackMs, 0L)
        val completed = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
            (durationMs > 0 && heardMs >= durationMs * 4 / 5)
        val skipped = !completed && durationMs > 0 && heardMs < durationMs / 2
        if (!completed && !skipped) return
        val key = SmartQueue.keyFor(track)
        val now = System.currentTimeMillis()
        val current = engagement[key] ?: Engagement()
        val updated = if (completed) {
            current.copy(plays = current.plays + 1, lastPlayedAtMs = now)
        } else {
            current.copy(skips = current.skips + 1)
        }
        engagement = engagement + (key to updated)
        val snapshot = engagement
        scope.launch(Dispatchers.IO) { EngagementStore.save(appContext, snapshot) }
    }

    /**
     * Smart Shuffle (Spotify-style): instead of ExoPlayer's blind random,
     * the upcoming queue is reordered by engagement — favourites the
     * listener finishes, woven with discovery, artists rested between
     * plays. Toggling off restores the order the queue had before.
     */
    fun toggleShuffle() {
        val connectedController = controllerOrReportError() ?: return
        if (connectedController.mediaItemCount == 0) return
        connectedController.shuffleModeEnabled = false
        if (shuffleEnabled) {
            shuffleEnabled = false
            val original = preSmartShuffleQueue ?: return
            preSmartShuffleQueue = null
            val knownIds = queue.mapTo(mutableSetOf()) { it.id }
            val restored = original.filter { it.id in knownIds } +
                queue.filter { queued -> original.none { it.id == queued.id } }
            if (restored.size == queue.size && restored != queue) {
                applyQueueChange(connectedController, restored)
            }
            return
        }
        val currentIndex = connectedController.currentMediaItemIndex
        if (currentIndex !in queue.indices) return
        val upcoming = queue.drop(currentIndex + 1)
        if (upcoming.isEmpty()) {
            shuffleEnabled = true
            return
        }
        preSmartShuffleQueue = queue
        val reordered = SmartQueue.smartShuffleOrder(
            upcoming = upcoming,
            seed = queue[currentIndex],
            engagement = engagement,
            nowMs = System.currentTimeMillis(),
        )
        shuffleEnabled = true
        applyQueueChange(connectedController, queue.take(currentIndex + 1) + reordered)
    }

    fun toggleRepeat() {
        val connectedController = controllerOrReportError() ?: return
        connectedController.repeatMode = when (connectedController.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        repeatEnabled = connectedController.repeatMode != Player.REPEAT_MODE_OFF
    }

    fun release() {
        if (released) return
        released = true
        scope.cancel()
        controller?.removeListener(listener)
        MediaController.releaseFuture(controllerFuture)
        controller = null
    }

    private fun setQueueAndPlay(
        player: MediaController,
        track: Track,
        tracks: List<Track>,
        startPositionMs: Long = 0L,
    ) {
        val startIndex = tracks.indexOfFirst { it.id == track.id }
        if (startIndex < 0) {
            errorMessage = "This track is no longer available."
            return
        }
        queue = tracks
        // Last write wins per id: a freshly resolved copy must shadow its
        // pending placeholder in the catalog lookups.
        catalogById = (catalog + tracks).associateBy { it.id }
        catalog = catalogById.values.toList()
        localTrackCache.clear()
        // First-play cold path: never build the whole library queue before
        // the selected track starts. Load only the tapped item now, then
        // expand the timeline in the background; this removes the 3–5s
        // first-tap pause on large local libraries.
        try {
            val activeItem = mediaItemFor(track)
            player.setMediaItems(listOf(activeItem), 0, startPositionMs)
            player.prepare()
            player.play()
            preloadNextArtwork()
            prefetchNextPending()
            prefetchNextPlayable()
            errorMessage = null
        } catch (error: IllegalStateException) {
            errorMessage = error.message ?: "Could not start this track."
            return
        }

        if (tracks.size > 1) {
            scope.launch(Dispatchers.Default) {
                // Let the tapped track start first. Expanding the full queue
                // in the same frame competed with ExoPlayer start-up.
                delay(250)
                val before = tracks.take(startIndex).map(::mediaItemFor)
                val after = tracks.drop(startIndex + 1).map(::mediaItemFor)
                if (released) return@launch
                withContext(Dispatchers.Main) {
                    if (released) return@withContext
                    try {
                        // Bulk IPC: one call per side instead of one binder call
                        // per song. A large library otherwise blocked the main
                        // thread for seconds on first play.
                        if (before.isNotEmpty()) {
                            player.addMediaItems(0, before)
                        }
                        if (after.isNotEmpty()) {
                            player.addMediaItems(player.mediaItemCount, after)
                        }
                        preloadNextArtwork()
                        prefetchNextPending()
                        prefetchNextPlayable()
                    } catch (error: IllegalStateException) {
                        // Playback of the active item is already running; a
                        // timeline expansion failure must never restart/stop it.
                        android.util.Log.d("LocalPlay", "queue expansion failed: ${error.message}")
                    }
                }
            }
        }
    }

    private fun syncQueue() {
        val connectedController = controller ?: return
        val snapshotIndex = connectedController.currentMediaItemIndex
        val snapshotPlaying = connectedController.isPlaying
        val snapshotPosition = connectedController.currentPosition.coerceAtLeast(0L)

        // Local/offline queues are already in `queue` and have not changed
        // shape for normal track transitions. This fast path is O(1) and
        // avoids iterating thousands of MediaItems + metadata lookups on
        // every position/timeline callback (the source of local-only jank).
        if (queue.isNotEmpty() && connectedController.mediaItemCount == queue.size) {
            val current = queue.getOrNull(snapshotIndex)
                ?: connectedController.currentMediaItem?.let(::findTrack)
            if (current != null) currentTrack = current
            isPlaying = snapshotPlaying
            positionMs = snapshotPosition
            return
        }

        val snapshotSize = connectedController.mediaItemCount
        val snapshotItems = (0 until snapshotSize).map { connectedController.getMediaItemAt(it) }
        scope.launch(Dispatchers.Default) {
            val mediaItems = snapshotItems.mapNotNull(::findTrackFromSnapshot)
            val snapshotCurrent = snapshotItems.getOrNull(snapshotIndex)
                ?.let(::findTrackFromSnapshot)
            // The timeline can be a PARTIAL view of the queue while the
            // background expansion or the related tail is still adding
            // items. Never replace the real queue with that partial list
            // (that wiped the queue to 1 item and broke Next/Queue).
            val timelineIds = snapshotItems.mapNotNull { it.mediaId.toLongOrNull() }
            val queueIds = queue.mapTo(mutableSetOf()) { it.id }
            val timelineIsSubset = timelineIds.isNotEmpty() && timelineIds.all { it in queueIds }
            withContext(Dispatchers.Main) {
                if (released) return@withContext
                if (!timelineIsSubset) queue = mediaItems
                snapshotCurrent?.let { currentTrack = it }
                isPlaying = snapshotPlaying
                positionMs = snapshotPosition
            }
        }
    }

    private fun findTrackFromSnapshot(mediaItem: MediaItem): Track? = findTrack(mediaItem)

    private fun controllerOrReportError(): MediaController? =
        controller ?: run {
            errorMessage = "Playback is connecting. Try again in a moment."
            null
        }

    private fun findTrack(mediaItem: MediaItem): Track? {
        val mediaId = mediaItem.mediaId.toLongOrNull() ?: return null
        catalogById[mediaId]?.let { return it }
        queue.firstOrNull { it.id == mediaId }?.let { return it }
        // Catalog/queue lagging the player timeline (swap handoff window,
        // catalog reload): never report "no song playing" for an item the
        // player is actually playing — rebuild it from the media item. The
        // real Track replaces this on the next sync once it is registered.
        val metadata = mediaItem.mediaMetadata
        val uri = mediaItem.localConfiguration?.uri ?: Uri.EMPTY
        val isLocal = uri.scheme == "content" || uri.scheme == "file"
        if (isLocal) {
            // Cache synthesized local tracks to avoid re-parsing metadata on every sync
            return localTrackCache.getOrPut(mediaId) {
                android.util.Log.d("LocalPlay", "unmapped mediaId=$mediaId, synthesized from timeline item")
                Track(
                    id = mediaId,
                    title = metadata.title?.toString()?.takeIf { it.isNotBlank() } ?: "Unknown title",
                    artist = metadata.artist?.toString()?.takeIf { it.isNotBlank() } ?: "Unknown artist",
                    album = metadata.albumTitle?.toString().orEmpty(),
                    durationMs = 0L,
                    uri = uri,
                    artworkUri = metadata.artworkUri,
                    pendingVideoId = if (uri.scheme == "melo-yt") uri.host else null,
                )
            }
        }
        android.util.Log.d("LocalPlay", "unmapped mediaId=$mediaId, synthesized from timeline item")
        return Track(
            id = mediaId,
            title = metadata.title?.toString()?.takeIf { it.isNotBlank() } ?: "Unknown title",
            artist = metadata.artist?.toString()?.takeIf { it.isNotBlank() } ?: "Unknown artist",
            album = metadata.albumTitle?.toString().orEmpty(),
            durationMs = 0L,
            uri = uri,
            artworkUri = metadata.artworkUri,
            pendingVideoId = if (uri.scheme == "melo-yt") uri.host else null,
        )
    }

    /** Warm the 1080px full-player poster cache while the mini-player shows. */
    private fun preloadCurrentPoster() {
        val artworkUri = currentTrack?.artworkUri ?: return
        appContext.imageLoader.enqueue(
            ImageRequest.Builder(appContext)
                .data(artworkUri)
                .size(1080, 1080)
                .build(),
        )
    }

    private fun preloadNextArtwork() {
        val connectedController = controller ?: return
        val nextIndex = connectedController.currentMediaItemIndex + 1
        if (nextIndex !in 0 until connectedController.mediaItemCount) return
        val nextTrack = findTrack(connectedController.getMediaItemAt(nextIndex)) ?: return
        val artworkUri = nextTrack.artworkUri ?: return
        appContext.imageLoader.enqueue(
            ImageRequest.Builder(appContext)
                .data(artworkUri)
                .size(192, 192)
                .build(),
        )
    }

    private companion object {
        const val PREVIOUS_RESTART_THRESHOLD_MS = 3_000L
        const val ADDON_PLACEHOLDER_URI = "melo-addon://pending"
        const val SOURCE_YOUTUBE = "yt"
    }
}
