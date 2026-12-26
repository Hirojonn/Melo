package com.hiro.melomelo

import com.hiro.melomelo.ui.youtubeCanvasId
import org.junit.Assert.*
import org.junit.Test

class CanvasAndLoginTest {
    @Test fun extractsOnlyVideoIds() {
        val id = "Abcd-12_XYZ"
        listOf(id, "https://youtu.be/$id?t=3", "https://music.youtube.com/watch?list=LL&v=$id",
            "https://www.youtube.com/shorts/$id").forEach { assertEquals(id, youtubeCanvasId(it)) }
        listOf("https://fake.example/watch?v=$id", "https://youtube.com.evil.test/watch?v=$id",
            "javascript:alert(1)", "bad").forEach { assertNull(youtubeCanvasId(it)) }
    }

    @Test fun distinguishesSetupNetworkAndMissingConsent() {
        assertTrue(googleAuthMessage(10).contains("SHA-1"))
        assertTrue(googleAuthMessage(7).contains("internet"))
        assertTrue(googleAuthMessage(null).contains("consent"))
        assertTrue(googleAuthMessage(42).contains("42"))
    }
}
