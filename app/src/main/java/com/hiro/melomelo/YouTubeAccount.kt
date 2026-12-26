package com.hiro.melomelo

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Duration

internal data class YouTubeProfile(val id: String, val name: String, val likes: List<YtTrack> = emptyList())

internal fun verifiedChannel(response: JSONObject): YouTubeProfile? {
    val item = response.optJSONArray("items")?.optJSONObject(0) ?: return null
    val id = (item.opt("id") as? String)?.trim()?.takeIf(String::isNotEmpty) ?: return null
    val name = (item.optJSONObject("snippet")?.opt("title") as? String)?.trim()
        ?.takeIf(String::isNotEmpty) ?: return null
    return YouTubeProfile(id, name)
}

internal fun likedMusic(response: JSONObject): List<YtTrack> {
    val items = response.optJSONArray("items") ?: return emptyList()
    return (0 until items.length()).mapNotNull { index ->
        val item = items.optJSONObject(index) ?: return@mapNotNull null
        val snippet = item.optJSONObject("snippet") ?: return@mapNotNull null
        if (snippet.optString("categoryId") != "10") return@mapNotNull null
        val id = item.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val duration = runCatching {
            Duration.parse(item.getJSONObject("contentDetails").getString("duration")).toMillis()
        }.getOrDefault(0L)
        YtTrack(id, snippet.optString("title"), snippet.optString("channelTitle").removeSuffix(" - Topic"),
            duration, snippet.optJSONObject("thumbnails")?.optJSONObject("high")?.optString("url").orEmpty(), true)
    }
}

/** Google Play services owns authorization. Persist only the confirmed channel ID. */
internal object YouTubeAccount {
    val profile = MutableStateFlow<YouTubeProfile?>(null)
    private var revision = 0
    private const val LINKED = "youtube_channel"
    private fun prefs(context: Context) = context.getSharedPreferences("melo_account", Context.MODE_PRIVATE)

    fun request(account: android.accounts.Account? = null): AuthorizationRequest = AuthorizationRequest.builder()
        .apply { if (account != null) setAccount(account) }
        .setRequestedScopes(listOf(Scope("https://www.googleapis.com/auth/youtube.readonly")))
        .build()

    fun connect(context: Context, account: YouTubeProfile?) {
        revision++
        prefs(context).edit().putString(LINKED, account?.id).apply()
        profile.value = account
    }

    fun restore(activity: ComponentActivity) {
        // Drop legacy cookie storage without using it as evidence of a login.
        activity.deleteSharedPreferences("yt_auth")
        val expected = prefs(activity).getString(LINKED, null) ?: return
        val attempt = ++revision
        Identity.getAuthorizationClient(activity).authorize(request())
            .addOnCompleteListener { task ->
                if (revision != attempt) return@addOnCompleteListener
                val result = if (task.isSuccessful) task.result else null
                val token = result?.takeUnless { it.hasResolution() }?.accessToken
                activity.lifecycleScope.launch {
                    val account = runCatching { verify(token) }.getOrNull()
                    if (revision == attempt) profile.value = account?.takeIf { it.id == expected }
                }
            }
    }

    suspend fun verify(token: String?): YouTubeProfile = withContext(Dispatchers.IO) {
        check(!token.isNullOrBlank()) { "Google didn’t grant access. Try signing in again." }
        val channel = verifiedChannel(get("channels?part=snippet&mine=true", token))
            ?: error("No YouTube channel was found. Choose another account or create a channel in YouTube.")
        val likes = runCatching {
            likedMusic(get("videos?part=snippet,contentDetails&myRating=like&maxResults=50", token))
        }.getOrDefault(emptyList())
        channel.copy(likes = likes)
    }

    private fun get(path: String, token: String): JSONObject {
        val connection = URL("https://youtube.googleapis.com/youtube/v3/$path").openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 8_000
            connection.readTimeout = 8_000
            connection.setRequestProperty("Authorization", "Bearer $token")
            when (connection.responseCode) {
                200 -> return JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                401 -> error("Google access expired. Sign in again.")
                403 -> error("YouTube denied access. Check the app’s YouTube Data API setup and permissions.")
                else -> error("YouTube couldn’t verify your account. Try again later.")
            }
        } finally {
            connection.disconnect()
        }
    }
}
