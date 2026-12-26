package com.hiro.melomelo

import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StartupTest {
    @Test fun tapJoinsPrefetchEvenWhenScreenCloses() = runTest {
        val shared = SharedLoads<String, Int>(this)
        var calls = 0
        val prefetch = launch { shared.load("song") { calls++; delay(500); 1 } }
        runCurrent()
        prefetch.cancel()
        assertEquals(1, shared.load("song") { calls++; 2 })
        assertEquals(1, calls)
        assertEquals(2, shared.load("song") { 2 })
    }

    @Test fun firstReadyStreamDoesNotWaitForSlowCleanup() = runTest {
        val winner = firstPlayable(listOf(1, 2), 5000) {
            if (it == 1) {
                try { awaitCancellation() } finally { withContext(NonCancellable) { delay(3000) } }
            } else {
                delay(100)
                "ready"
            }
        }
        assertEquals("ready", winner)
        assertEquals(100L, currentTime)
    }
}
