package com.hiro.melomelo

import android.accounts.Account
import android.accounts.AccountManager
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
        val data = result.data
        if (data == null) {
            failed(googleAuthMessage(null))
        } else if (data.action == ActivityResultContracts.StartIntentSenderForResult.ACTION_INTENT_SENDER_REQUEST) {
            failed("Couldn’t open Google consent. Update Google Play services and retry.")
        } else {
            // Google can include a useful ApiException even when Android reports RESULT_CANCELED.
            runCatching { client.getAuthorizationResultFromIntent(data) }
                .onSuccess {
                    if (result.resultCode == RESULT_OK) verify(it.accessToken)
                    else failed(googleAuthMessage(null))
                }
                .onFailure { failed(googleAuthMessage((it as? ApiException)?.statusCode)) }
        }
    }

    private val chooseAccount = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val name = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
        if (result.resultCode != RESULT_OK || name.isNullOrBlank()) {
            failed("No Google account selected. Choose an account to continue.")
        } else {
            authorize(Account(name, "com.google"))
        }
    }

    private fun selectAccount() {
        checking = true
        error = null
        val picker = AccountManager.newChooseAccountIntent(
            null, null, arrayOf("com.google"), null, null, null, null,
        )
        runCatching { chooseAccount.launch(picker) }.onFailure { authorize(null) }
    }

    private fun failed(message: String = "Couldn’t connect to Google. Check Google Play services and try again.") {
        checking = false
        error = message
    }

    private fun authorize(account: Account?) {
        checking = true
        error = null
        client.authorize(YouTubeAccount.request(account)).addOnCompleteListener { task ->
            if (isFinishing || isDestroyed) return@addOnCompleteListener
            when {
                !task.isSuccessful -> failed(googleAuthMessage((task.exception as? ApiException)?.statusCode))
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
                        if (channel == null) selectAccount() else {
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

internal fun googleAuthMessage(code: Int?): String = when (code) {
    10, 12500 -> "Google sign-in setup error ($code). Check the Android OAuth client, package and signing SHA-1."
    7 -> "Google couldn’t connect (7). Check your internet connection and retry."
    16, 12501, null -> "Google didn’t complete consent. If you didn’t cancel, check the OAuth test users and Android client for this build." +
        (code?.let { " ($it)" } ?: "")
    else -> "Google authorization failed ($code). Check Google Play services and retry."
}
