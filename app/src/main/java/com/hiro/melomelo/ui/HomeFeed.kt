package com.hiro.melomelo.ui

import android.content.Context
import android.os.SystemClock
import com.hiro.melomelo.OnlineHistory
import com.hiro.melomelo.OnlineHistoryEntry
import com.hiro.melomelo.YouTubeMusic
import com.hiro.melomelo.YtTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

/**
 * Home's online content. Results outlive the screen, so returning to Home
 * neither refetches nor starts from a skeleton (which would lose scroll).
 */
internal object HomeFeed {
    private const val MAX_AGE_MS = 30 * 60_000L

    @Volatile private var picks: List<YtTrack> = emptyList()
    @Volatile private var fetchedAtMs = 0L

    @Volatile var recent: List<OnlineHistoryEntry> = emptyList()
        private set

    /** Current picks, or empty when they are missing or too old. */
    fun cachedPicks(): List<YtTrack> =
        picks.takeIf { SystemClock.elapsedRealtime() - fetchedAtMs in 0..MAX_AGE_MS }.orEmpty()

    suspend fun loadRecent(context: Context): List<OnlineHistoryEntry> {
        val history = withContext(Dispatchers.IO) { OnlineHistory.load(context) }
        recent = history.distinctBy {
            it.title.lowercase().trim() + "|" + it.artist.lowercase().trim()
        }
        return recent
    }

    suspend fun loadPicks(context: Context): List<YtTrack> {
        val history = withContext(Dispatchers.IO) { OnlineHistory.load(context) }
        // Personalized seeds: artists from the user's own online history
        // first, then a stable pop fallback list. Generic "viral/trending"
        // queries are NOT used — YouTube Music fills those with regional
        // viral content the user never asked for.
        val historyArtists = history
            .groupingBy { it.artist }
            .eachCount()
            .filter { (artist, count) ->
                count >= 2 && artist.isNotBlank() && !YouTubeMusic.containsIndicScript(artist)
            }
            .keys
            .toList()
        val opmArtists = listOf(
            "Cup of Joe", "SB19", "Bini", "Ben&Ben", "Zack Tabudlo",
            "Adie", "Arthur Nery", "Lola Amour", "IV of Spades", "Moira Dela Torre",
        )
        val popArtists = listOf(
            "Bruno Mars", "The Weeknd", "Adele", "Billie Eilish",
            "Ed Sheeran", "Taylor Swift", "Coldplay", "Alan Walker",
        )
        // Filipino (OPM) artists are prioritized right after the user's own
        // repeatedly-played artists, ahead of international pop.
        val seedArtists = (historyArtists + opmArtists + popArtists).distinct().take(8)
        // 4 parallel searches are enough for 8 picks and keep launch fast.
        val queries = seedArtists.take(4).map { "$it greatest hits" }
        val fetched = coroutineScope {
            queries.map { query ->
                async { YouTubeMusic.search(query, context).getOrDefault(emptyList()) }
            }.awaitAll().flatten()
        }
        val songs = fetched
            .filter { it.isSong }
            .filter {
                !YouTubeMusic.containsIndicScript(it.title) &&
                    !YouTubeMusic.containsIndicScript(it.artist)
            }
            .ifEmpty { fetched.filter { it.isSong } }
        // Cap 2 tracks per artist and drop same-title variants so the
        // picks feel like a varied set, not one artist's discography.
        val distinctSongs = songs.distinctBy { it.videoId }
        val artistCounts = mutableMapOf<String, Int>()
        val seenCores = mutableSetOf<String>()
        val capped = mutableListOf<YtTrack>()
        val overflow = mutableListOf<YtTrack>()
        for (track in distinctSongs) {
            val artistKey = track.artist.lowercase().trim()
            val core = YouTubeMusic.normalize(track.title)
                .replace(Regex("""\s*[\(\[][^()\[\]]*[\)\]]"""), " ")
                .replace(Regex("""\s+"""), " ")
                .trim()
            val count = artistCounts[artistKey] ?: 0
            if (count < 2 && core !in seenCores) {
                capped += track
                artistCounts[artistKey] = count + 1
                seenCores += core
            } else {
                overflow += track
            }
        }
        picks = (capped + overflow).take(8)
        fetchedAtMs = SystemClock.elapsedRealtime()
        return picks
    }
}
