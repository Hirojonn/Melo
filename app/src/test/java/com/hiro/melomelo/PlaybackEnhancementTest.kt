package com.hiro.melomelo

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlaybackEnhancementTest {
    @Test fun coldStartDoesNotSpendTheSearchBudgetWhileBuffering() = runTest {
        val enhancement = PlaybackEnhancement(this)
        val events = mutableListOf<String>()
        fun playbackChanged(playing: Boolean) {
            enhancement.startIfPlaying(playing) {
                events += "search"
                val result = firstPlayable(listOf("FLAC"), ENHANCEMENT_WINDOW_MS) {
                    delay(2_200) // A cold search may exceed the previous two-second cutoff.
                    delay(7_600) // Resolution still fits the total window.
                    it
                }
                result?.let { events += it }
            }
        }
        playbackChanged(false)
        advanceTimeBy(12_000)
        assertTrue(events.isEmpty())
        events += "YouTube"
        playbackChanged(true)
        runCurrent()
        playbackChanged(true)
        advanceTimeBy(9_800)
        runCurrent()
        assertEquals(listOf("YouTube", "search", "FLAC"), events)
        playbackChanged(false)
        playbackChanged(true)
        runCurrent()
        assertEquals(3, events.size)
    }

    @Test fun resultDuringRebufferWaitsForPlaybackWithoutStartingAnotherSearch() = runTest {
        val enhancement = PlaybackEnhancement(this)
        var switched = false
        enhancement.startIfPlaying(true) {
            delay(500)
            enhancement.awaitPlayback()
            switched = true
        }
        advanceTimeBy(100)
        enhancement.startIfPlaying(false) { error("started while buffering") }
        advanceTimeBy(800)
        assertFalse(switched)
        enhancement.startIfPlaying(true) { error("duplicate search") }
        runCurrent()
        assertTrue(switched)
    }

    @Test fun slowProviderCannotDelayAnEarlyMatch() = runTest {
        val result = firstPlayable(listOf("slow", "unavailable", "ready"), ENHANCEMENT_WINDOW_MS) {
            when (it) {
                "slow" -> withContext(NonCancellable) { delay(15_000); it }
                "unavailable" -> error("offline")
                else -> { delay(620); it }
            }
        }
        assertEquals("ready", result)
        assertEquals(620L, currentTime)
    }

    @Test fun timeoutKeepsOriginalEvenIfABlockingRequestCompletesLate() = runTest {
        val result = firstPlayable(listOf("late"), ENHANCEMENT_WINDOW_MS) {
            withContext(NonCancellable) { delay(12_000); it }
        }
        assertNull(result)
        assertEquals(10_000L, currentTime)
    }

    @Test fun retryAfterTransientFailureUsesTheSameDeadline() = runTest {
        var attempts = 0
        val result = firstPlayable(listOf("source"), ENHANCEMENT_WINDOW_MS) {
            retrySourceRequest {
                if (++attempts == 1) {
                    delay(8_740)
                    Result.failure(IllegalStateException("cold provider"))
                } else {
                    delay(400)
                    Result.success("FLAC")
                }
            }
        }
        assertEquals("FLAC", result)
        assertEquals(2, attempts)
        assertEquals(9_440L, currentTime)
    }

    @Test fun changingTracksCancelsPendingHandoffAndArmsNextPlay() = runTest {
        val enhancement = PlaybackEnhancement(this)
        val swaps = mutableListOf<String>()
        enhancement.startIfPlaying(true) {
            firstPlayable(listOf("previous"), ENHANCEMENT_WINDOW_MS) {
                withContext(NonCancellable) { delay(3_000); it }
            }?.let { swaps += it }
        }
        advanceTimeBy(500)
        enhancement.reset()
        enhancement.startIfPlaying(true) { swaps += "current" }
        advanceTimeBy(4_000)
        assertEquals(listOf("current"), swaps)
    }

    @Test fun noAvailableSourcesDoesNotTriggerAHandoff() = runTest {
        assertNull(firstPlayable(emptyList<String>(), ENHANCEMENT_WINDOW_MS) { it })
        assertNull(firstPlayable(listOf("a", "b"), ENHANCEMENT_WINDOW_MS) { null })
    }

    @Test fun decoderMustConfirmLosslessAudio() {
        assertTrue(isLosslessAudio("audio/flac"))
        assertTrue(isLosslessAudio("audio/alac"))
        assertFalse(isLosslessAudio("audio/opus"))
        assertFalse(isLosslessAudio("audio/mp4a-latm"))
        assertFalse(isLosslessAudio(null))
    }
}
