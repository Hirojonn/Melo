package com.hiro.melomelo

import android.annotation.SuppressLint
import android.content.Context
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay

/**
 * Melo's own YouTube Music sign-in interface.
 *
 * The user never signs in on the public YouTube Music site chrome: Melo
 * presents a branded landing + status flow, embeds Google's secure
 * sign-in page in a WebView only for the credential step, harvests the
 * session cookie locally (encrypted via [YtAuthStore]), and shows a
 * confirmation state before returning. Credentials never touch app code.
 * An advanced option lets the user paste a SAPISID cookie instead.
 */
class GoogleSignInActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CookieManager.getInstance().setAcceptCookie(true)
        setContent {
            SignInFlow(
                alreadySignedIn = YtAuthStore.isSignedIn(this),
                accountEmail = YtAuthStore.email(this),
                onFinished = { success ->
                    setResult(if (success) RESULT_OK else RESULT_CANCELED)
                    finish()
                },
                onSignOut = {
                    YtAuthStore.clear(this)
                    CookieManager.getInstance().removeAllCookies(null)
                },
            )
        }
    }

    /** Returns true (and persists cookies) once a SAPISID session cookie exists. */
    internal fun harvestCookies(): Boolean {
        val context: Context = this
        val manager = CookieManager.getInstance()
        val collected = linkedMapOf<String, String>()
        for (url in listOf("https://music.youtube.com", "https://www.youtube.com", "https://accounts.google.com")) {
            val cookieHeader = manager.getCookie(url) ?: continue
            cookieHeader.split(";").forEach { part ->
                val trimmed = part.trim()
                val eq = trimmed.indexOf('=')
                if (eq > 0) collected[trimmed.substring(0, eq)] = trimmed.substring(eq + 1)
            }
        }
        val sapisid = collected["SAPISID"] ?: return false
        val cookieHeader = collected.entries.joinToString("; ") { "${it.key}=${it.value}" }
        YtAuthStore.save(context, cookieHeader, sapisid)
        return true
    }
}

private enum class SignInStep { Landing, WebView, Success }

@Composable
private fun SignInFlow(
    alreadySignedIn: Boolean,
    accountEmail: String?,
    onFinished: (Boolean) -> Unit,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as GoogleSignInActivity
    var step by remember { mutableStateOf(SignInStep.Landing) }
    var signedInNow by remember { mutableStateOf(alreadySignedIn) }
    var showCookieOption by remember { mutableStateOf(false) }
    var cookieInput by remember { mutableStateOf("") }
    var cookieError by remember { mutableStateOf<String?>(null) }

    BackHandler {
        when (step) {
            SignInStep.WebView -> step = SignInStep.Landing
            SignInStep.Success -> onFinished(true)
            SignInStep.Landing -> onFinished(false)
        }
    }

    // Poll for the session cookie while the Google page is open.
    LaunchedEffect(step) {
        if (step != SignInStep.WebView) return@LaunchedEffect
        while (true) {
            delay(1_000)
            if (activity.harvestCookies()) {
                signedInNow = true
                step = SignInStep.Success
                break
            }
        }
    }

    LaunchedEffect(step) {
        if (step == SignInStep.Success) {
            delay(1_400)
            onFinished(true)
        }
    }

    Column(Modifier.fillMaxSize().background(Paper)) {
        SignInTopBar(
            title = when (step) {
                SignInStep.WebView -> "Google sign-in"
                SignInStep.Success -> "Signed in"
                SignInStep.Landing -> "YouTube Music sign-in"
            },
            onBack = {
                when (step) {
                    SignInStep.WebView -> step = SignInStep.Landing
                    else -> onFinished(step == SignInStep.Success)
                }
            },
            trailing = if (step == SignInStep.WebView) {
                {
                    Text(
                        "Cancel",
                        color = Paper,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { step = SignInStep.Landing }.padding(8.dp),
                    )
                }
            } else {
                null
            },
        )

        when (step) {
            SignInStep.Landing -> Column(
                modifier = Modifier.fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 20.dp),
            ) {
                Box(
                    Modifier.size(64.dp).clip(CircleShape).background(Ink),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("M", color = Lime, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                }
                Spacer(Modifier.height(20.dp))
                Text(
                    "Sign in to YouTube Music",
                    color = Ink,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    "Melo uses your YouTube Music session only to unlock direct playback for songs and videos. " +
                        "Signing in happens on Google's secure sign-in page, shown inside Melo — your password " +
                        "is never seen or stored by this app.",
                    color = Color(0xFF5E5E57),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    modifier = Modifier.padding(top = 10.dp),
                )

                if (signedInNow) {
                    Spacer(Modifier.height(20.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White)
                            .border(1.dp, Color(0xFFE3E3DA), RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier.size(36.dp).clip(CircleShape).background(Lime),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("✓", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text("Signed in", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text(
                                accountEmail ?: "YouTube Music session is active on this device.",
                                color = Color(0xFF5E5E57),
                                fontSize = 12.sp,
                                maxLines = 1,
                            )
                        }
                        Text(
                            "SIGN OUT",
                            color = Ink,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clip(RoundedCornerShape(18.dp))
                                .border(1.dp, Color(0xFFE3E3DA), RoundedCornerShape(18.dp))
                                .clickable {
                                    onSignOut()
                                    signedInNow = false
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }

                Spacer(Modifier.height(24.dp))
                Box(
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Ink)
                        .clickable { step = SignInStep.WebView }
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (signedInNow) "Switch account" else "Continue with Google",
                        color = Paper,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Spacer(Modifier.height(22.dp))
                listOf(
                    "Direct playback fallback for YouTube tracks",
                    "Higher-quality streams where your account allows",
                    "Session kept encrypted on this device only",
                ).forEach { benefit ->
                    Row(
                        modifier = Modifier.padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("✓", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                        Text(
                            benefit,
                            color = Ink,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(start = 10.dp),
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))
                Text(
                    if (showCookieOption) "Paste SAPISID cookie" else "Use a session cookie instead",
                    color = Ink,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { showCookieOption = !showCookieOption }.padding(vertical = 6.dp),
                )
                if (showCookieOption) {
                    Text(
                        "Advanced: in a browser signed in to YouTube Music, copy the SAPISID cookie value " +
                            "(DevTools → Application → Cookies → music.youtube.com) and paste it here.",
                        color = Color(0xFF5E5E57),
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    OutlinedTextField(
                        value = cookieInput,
                        onValueChange = { cookieInput = it; cookieError = null },
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                        label = { Text("SAPISID value") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Ink,
                            unfocusedBorderColor = Color(0xFFC9C9BE),
                            focusedLabelColor = Ink,
                        ),
                    )
                    cookieError?.let {
                        Text(
                            it,
                            color = Color(0xFF9B2E1E),
                            fontSize = 12.sp,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    Box(
                        modifier = Modifier.padding(top = 12.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Lime)
                            .clickable {
                                val value = cookieInput.trim()
                                if (value.length < 20 || value.contains(';')) {
                                    cookieError = "That doesn't look like a SAPISID value. Paste only the value, no name or semicolons."
                                } else {
                                    YtAuthStore.save(context, "SAPISID=$value", value)
                                    signedInNow = true
                                    step = SignInStep.Success
                                }
                            }
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                    ) {
                        Text("Save session", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(24.dp))
            }

            SignInStep.WebView -> Column(Modifier.fillMaxSize()) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(3.dp),
                    color = Lime,
                    trackColor = Ink.copy(alpha = 0.15f),
                )
                Text(
                    "Waiting for sign-in to complete…",
                    color = Ink,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
                GoogleWebView(Modifier.weight(1f))
            }

            SignInStep.Success -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(80.dp).clip(CircleShape).background(Lime),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("✓", color = Ink, fontSize = 38.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Text(
                        "You're signed in",
                        color = Ink,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(top = 18.dp),
                    )
                    Text(
                        accountEmail ?: "YouTube Music is connected.",
                        color = Color(0xFF5E5E57),
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    Spacer(Modifier.height(18.dp))
                    CircularProgressIndicator(color = Ink, modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}

@Composable
private fun SignInTopBar(
    title: String,
    onBack: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth().statusBarsPadding().navigationBarsPadding()
            .background(Ink).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "‹",
            color = Paper,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.clickable { onBack() }.padding(horizontal = 10.dp, vertical = 2.dp),
        )
        Text(
            title,
            color = Paper,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center,
        )
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            trailing?.invoke()
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun GoogleWebView(modifier: Modifier = Modifier) {
    AndroidView(
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                webViewClient = object : WebViewClient() {}
                loadUrl("https://music.youtube.com")
            }
        },
        modifier = modifier,
    )
}
