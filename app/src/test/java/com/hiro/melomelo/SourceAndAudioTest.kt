package com.hiro.melomelo

import com.hiro.melomelo.ui.interleaveResults
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class SourceAndAudioTest {
    @Test fun preservesQueryKeysAndPathCase() {
        val url = " HTTPS://Music.Example:443/MySource/manifest.json/?k=a%2Fb+z&other=1#unused "
        assertEquals("https://music.example/MySource?k=a%2Fb+z&other=1", AddonClient.checkedBase(url))
        assertEquals("https://music.example/MySource/search?k=a%2Fb+z&other=1&q=A%26B",
            AddonClient.endpoint(url, "search", mapOf("q" to "A&B")))
        assertEquals("https://music.example/MySource/stream/123?k=a%2Fb+z&other=1&quality=FLAC",
            AddonClient.endpoint(url, "stream/123", mapOf("quality" to "FLAC")))
    }

    @Test fun rejectInvalidSources() {
        listOf("https://", "https://user:pass@source.example", "http://bad", "file:///tmp", "unknown")
            .forEach { assertThrows(IllegalArgumentException::class.java) { AddonClient.checkedBase(it) } }
        listOf("{}", """{"name":"Unknown","resources":["search"]}""",
            """{"error":"offline"}""").forEach {
            assertThrows(IllegalStateException::class.java) { AddonClient.parseManifest(JSONObject(it)) }
        }
    }

    @Test fun parsesAdvertisedQualityAndAppliesUserChoice() {
        val manifest = AddonClient.parseManifest(JSONObject("""{
            "name":"Hi-Fi","resources":["search","stream"],
            "settings":[{"key":"region","default":"PH"},{"key":"audioQuality",
            "options":["CD",{"value":"MAX","label":"Hi-Res FLAC"}],"default":"CD"}]}"""))
        assertEquals(listOf("CD" to "CD", "MAX" to "Hi-Res FLAC"), manifest.qualityOptions)
        val source = AddonConfig(name = manifest.name, baseUrl = "https://music.example", quality = "MAX",
            qualityKey = manifest.qualityKey, settings = manifest.settingsDefaults)
        assertEquals(mapOf("audioQuality" to "MAX", "region" to "PH"), source.queryParams())
        assertEquals("CD", manifest.defaultQuality)
    }

    @Test fun importAndRoundRobin() {
        val candidates = AddonClient.parseImport("""{"sources":[{"url":"https://music.example/manifest.json?k=2","quality":"MAX"}]}""")
        assertEquals(AddonClient.ImportCandidate(null, "https://music.example?k=2", "MAX"), candidates.single())
        assertEquals(listOf(1, 4, 2), interleaveResults(listOf(listOf(1, 2, 3), emptyList(), listOf(4)), 3))
    }

    @Test fun standardClearsUsbAndExactDoesNotFallBackToAnotherDevice() {
        assertNull(preferredOutput("standard", "DAC", "BT"))
        assertNull(preferredOutput("exact", "DAC", null))
        assertEquals("BT", preferredOutput("exact", "DAC", "BT"))
        assertEquals("DAC", preferredOutput("usb", "DAC", "BT"))
        assertNull(preferredOutput("usb", null, "BT"))
        assertEquals("DAC", preferredOutput("auto", "DAC", "BT"))
        assertEquals("standard", effectiveMode("auto", false))
        assertEquals("usb", effectiveMode("auto", true))
        assertEquals("standard", effectiveMode("standard", true))
    }

    @Test fun switchOverlapsAtHalfVolumeWithoutMuting() {
        assertEquals(0f, sourceMix(0f), 0f)
        assertEquals(.5f, sourceMix(.5f), 0f)
        assertEquals(1f, sourceMix(1f), 0f)
        val levels = (0..12).map { sourceMix(it / 12f) }
        assertTrue(levels.zipWithNext().all { (a, b) -> a < b })
    }

    @Test fun emptyAndPartialResponsesNeverSignIn() {
        listOf("{}", """{"items":[]}""", """{"items":[{"id":"x"}]}""",
            """{"items":[{"snippet":{"title":"Test"}}]}""").forEach {
            assertNull(verifiedChannel(JSONObject(it)))
        }
        assertEquals(YouTubeProfile("x", "Test"),
            verifiedChannel(JSONObject("""{"items":[{"id":"x","snippet":{"title":"Test"}}]}""")))
    }

    @Test fun likedSongsAreLimitedToMusic() {
        val likes = likedMusic(JSONObject("""{"items":[
            {"id":"a","snippet":{"categoryId":"10","channelTitle":"Artist - Topic","title":"Song"},
             "contentDetails":{"duration":"PT3M5S"}},
            {"id":"b","snippet":{"categoryId":"22"}}]}"""))
        assertEquals(185000L, likes.single().durationMs)
        assertEquals("Artist", likes.single().artist)
    }
}
