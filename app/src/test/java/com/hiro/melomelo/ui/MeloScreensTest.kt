package com.hiro.melomelo.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.mutableStateOf
import androidx.activity.ComponentActivity
import androidx.core.view.drawToBitmap
import com.hiro.melomelo.GoogleSignInActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.hiro.melomelo.Track
import com.hiro.melomelo.toPlaybackTrack
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MeloScreensTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun snapshot(name: String) = rule.runOnIdle {
        val bitmap = rule.activity.findViewById<android.view.View>(android.R.id.content).drawToBitmap()
        val file = File("build/reports/screens/$name.png")
        file.parentFile?.mkdirs()
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        Unit
    }

    @Test fun settingsShowsLiveStatusAndModeChoices() {
        rule.setContent { MeloTheme(false, false) { SettingsScreen(true, {}, "system", {}) } }
        rule.onNodeWithText("Canvas").assertIsDisplayed()
        snapshot("settings")
        rule.onNodeWithText("Audio pipeline").performClick()
        rule.onNodeWithText("Audio pipeline status").assertExists()
        rule.onNodeWithContentDescription("Close").performClick()
        rule.onNodeWithText("Output mode").performScrollTo().performClick()
        rule.onNodeWithText("USB DAC").assertExists()
        rule.onNodeWithText("Standard").performClick()
        rule.onNode(hasText("Output mode") and hasText("Standard")).assertExists()
        rule.onNode(hasText("Audio pipeline") and hasText("Standard")).assertExists()
    }

    @Test fun newSourceCanBeCheckedAndQualityCanBeChanged() {
        val context = rule.activity
        val client = com.hiro.melomelo.AddonClient
        val manifest = client.parseManifest(org.json.JSONObject("""{
            "name":"My music","settings":[{"key":"quality","default":"CD","options":["CD","MAX"]}]
        }"""))
        val base = client.checkedBase("https://music.example/manifest.json?k=value")
        val added = client.saveSource(context, base, manifest, "MAX")
        org.junit.Assert.assertEquals("MAX", client.loadConfigs(context).single { it.id == added.id }.quality)
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            client.saveSource(context, base, manifest, "MAX")
        }
        client.saveSource(context, base, manifest, "CD", editingId = added.id)
        org.junit.Assert.assertEquals("CD", client.loadConfigs(context).single { it.id == added.id }.quality)
        rule.setContent { MeloTheme(false, false) { OnlineSourcesCard() } }
        rule.onNodeWithText("Add source").performClick()
        rule.onNodeWithText("Source URL").performTextInput("invalid site")
        rule.onNodeWithText("Check source").performClick()
        rule.onNodeWithText("Use an HTTPS source", substring = true).assertExists()
    }

    @Test fun canvasOptionsAreAccessibleFromPlayer() {
        val track = Track(1, "Night Bloom", "Harbor Lights", "After Hours", 240_000,
            Uri.parse("content://media/external/audio/media/1")).toPlaybackTrack()
        val state = PlayerUiState(track, true, mutableStateOf(65_000L), listOf(track), null, false, false)
        val actions = PlayerActions({}, { _, _ -> }, { _, _ -> }, { _, _, _ -> }, {}, { _, _ -> },
            {}, {}, {}, {}, {}, {}, {}, {}, {})
        rule.setContent {
            MeloTheme(true, false) { NowPlayingScreen(state, actions, DefaultArtworkPalette, false, {}, {}) }
        }
        rule.onNodeWithText("Night Bloom").assertIsDisplayed()
        snapshot("player")
        rule.onNodeWithText("Canvas").performClick()
        rule.onNodeWithText("Choose video").assertExists()
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SignInScreenTest {
    @get:Rule val rule = createAndroidComposeRule<GoogleSignInActivity>()

    @Test fun openingSignInDoesNotConnectAnAccount() {
        rule.onNodeWithText("Continue with Google").assertIsDisplayed()
        rule.onNodeWithText("Connect this channel").assertDoesNotExist()
        rule.runOnIdle {
            val bitmap = rule.activity.findViewById<android.view.View>(android.R.id.content).drawToBitmap()
            val file = File("build/reports/screens/sign-in.png")
            file.parentFile?.mkdirs()
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        rule.onNodeWithText("Cancel").performClick()
        org.junit.Assert.assertNull(com.hiro.melomelo.YouTubeAccount.profile.value)
    }
}
