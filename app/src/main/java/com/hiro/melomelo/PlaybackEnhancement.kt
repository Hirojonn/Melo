package com.hiro.melomelo

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withTimeoutOrNull

/** One attempt per playing item, even if Media3 reports several ready/buffering cycles. */
internal class PlaybackEnhancement(private val scope: CoroutineScope) {
    private var attempt: Job? = null
    private val playbackActive = MutableStateFlow(false)

    fun startIfPlaying(playing: Boolean, run: suspend () -> Unit) {
        playbackActive.value = playing
        if (!playing || attempt != null) return
        attempt = scope.launch { run() }
    }

    /** Keep a ready result across a rebuffer or pause without ever forcing play. */
    suspend fun awaitPlayback() {
        playbackActive.first { it }
    }

    fun reset() {
        attempt?.cancel()
        attempt = null
    }
}

internal const val ENHANCEMENT_WINDOW_MS = 10_000L

internal fun isLosslessAudio(sampleMimeType: String?): Boolean = when (sampleMimeType?.lowercase()) {
    "audio/flac", "audio/x-flac", "audio/alac", "audio/raw", "audio/pcm", "audio/wav", "audio/x-wav" -> true
    else -> false
}

/**
 * Race entire source pipelines (search, resolve and probe) under one deadline.
 * A blocking HTTP read can outlive cancellation. Own the workers in the player's
 * scope so cancelling a loser never delays delivery of a winner or a timeout.
 */
internal suspend fun <S, T : Any> CoroutineScope.firstPlayable(
    sources: List<S>,
    timeoutMs: Long,
    resolve: suspend (S) -> T?,
): T? = withTimeoutOrNull(timeoutMs) {
    val pending = sources.map { source ->
        this@firstPlayable.async {
            try {
                resolve(source)
            } catch (_: CancellationException) {
                currentCoroutineContext().ensureActive()
                null
            } catch (_: Exception) {
                null
            }
        }
    }.toMutableList()
    try {
        while (pending.isNotEmpty()) {
            val completed = select<Deferred<T?>> {
                pending.forEach { worker -> worker.onAwait { worker } }
            }
            pending.remove(completed)
            completed.await()?.let { return@withTimeoutOrNull it }
        }
        null
    } finally {
        pending.forEach { it.cancel() }
    }
}

/** A transient failure may recover while the original search window is still open. */
internal suspend fun <T : Any> retrySourceRequest(request: suspend () -> Result<T>): T? {
    request().getOrNull()?.let { return it }
    currentCoroutineContext().ensureActive()
    delay(300)
    return request().getOrNull()
}
