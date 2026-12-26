package com.hiro.melomelo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.hiro.melomelo.ui.*
import kotlinx.coroutines.launch

class GoogleSignInActivity : ComponentActivity() {
    private val client by lazy { Identity.getAuthorizationClient(this) }
    private var checking by mutableStateOf(false)
    private var error by mutableStateOf<String?>(null)
    private var verified by mutableStateOf<YouTubeProfile?>(null)
    private val consent = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode != RESULT_OK) {
            failed("Sign-in cancelled. No account was connected.")
        } else {
            runCatching { client.getAuthorizationResultFromIntent(result.data).accessToken }
                .onSuccess(::verify).onFailure { failed() }
        }
    }

    private fun failed(message: String = "Couldn’t connect to Google. Check Google Play services and try again.") {
        checking = false
        error = message
    }

    private fun authorize() {
        checking = true
        error = null
        client.authorize(YouTubeAccount.request()).addOnCompleteListener { task ->
            if (isFinishing || isDestroyed) return@addOnCompleteListener
            when {
                (task.exception as? ApiException)?.statusCode == 10 ->
                    failed("Google sign-in isn’t configured for this build. Register its Android OAuth client.")
                !task.isSuccessful -> failed()
                task.result.hasResolution() -> {
                    val intent = task.result.pendingIntent ?: return@addOnCompleteListener failed()
                    runCatching { consent.launch(IntentSenderRequest.Builder(intent).build()) }.onFailure { failed() }
                }
                else -> verify(task.result.accessToken)
            }
        }
    }

    private fun verify(token: String?) {
        checking = true
        lifecycleScope.launch {
            runCatching { YouTubeAccount.verify(token) }
                .onSuccess { verified = it; checking = false }
                .onFailure {
                    failed((it as? IllegalStateException)?.message ?: "Couldn’t reach YouTube. Check your connection and retry.")
                }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val dark = when (getSharedPreferences(UI_PREFS, MODE_PRIVATE).getString("theme_mode", null)) {
                "dark" -> true
                "light" -> false
                else -> isSystemInDarkTheme()
            }
            MeloTheme(dark, false) {
                val colors = LocalMeloPalette.current
                val channel = verified
                Column(Modifier.fillMaxSize().background(colors.background).systemBarsPadding()
                    .verticalScroll(rememberScrollState()).padding(MeloSpacing.screen),
                    verticalArrangement = Arrangement.spacedBy(MeloSpacing.lg)) {
                    ActionIcon(IconType.Close, "Cancel", { finish() })
                    Box(Modifier.fillMaxWidth().height(196.dp).clip(RoundedCornerShape(MeloRadius.xl))
                        .background(Ink), contentAlignment = Alignment.Center) {
                        MotionCanvas(Lime, 7, false, Modifier.fillMaxSize())
                        Box(Modifier.size(82.dp).clip(CircleShape).background(Lime), contentAlignment = Alignment.Center) {
                            MeloIcon(if (channel == null) IconType.Play else IconType.Check, Modifier.size(38.dp), Ink, true)
                        }
                    }
                    Text(channel?.name ?: "Connect to\nYouTube Music", style = MeloType.ScreenTitle, color = colors.foreground)
                    Text(if (channel == null) "Bring recent music you’ve liked on YouTube to your Melo home screen."
                        else "YouTube verified this channel. Connect it to Melo on this device?",
                        style = MeloType.RowTitle, color = colors.muted)
                    MeloCard {
                        TitleAndSubtitle("Read-only access",
                            "Google handles sign-in. Melo reads your channel and likes. Your password stays with Google.")
                    }
                    error?.let { Text(it, color = colors.error, style = MeloType.Body) }
                    if (checking) LinearProgressIndicator(Modifier.fillMaxWidth())
                    MeloPrimaryButton(when {
                        checking -> "Checking account…"
                        channel != null -> "Connect this channel"
                        else -> "Continue with Google"
                    }, {
                        if (channel == null) authorize() else {
                            YouTubeAccount.connect(this@GoogleSignInActivity, channel)
                            setResult(RESULT_OK)
                            finish()
                        }
                    }, Modifier.fillMaxWidth(), enabled = !checking)
                    MeloGhostButton("Cancel", { finish() }, Modifier.fillMaxWidth())
                }
            }
        }
    }
}
