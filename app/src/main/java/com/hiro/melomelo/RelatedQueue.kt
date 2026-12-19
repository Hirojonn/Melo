package com.hiro.melomelo

import kotlin.math.abs

/**
 * Builds a "related songs" queue around a starting track (Spotify song-radio
 * / Autoplay style) from the local library:
 * - variant dedupe: same core title by the same artist (or within 5 s
 *   duration) is one recording — covers/remixes/alternate takes collapse
 *   to the best-scored copy instead of flooding the queue,
 * - balanced scoring: same artist matters, same album helps a little,
 *   title-word overlap helps, but no single factor dominates,
 * - engagement: tracks the listener actually finishes are boosted, quick
 *   skips are demoted, and anything played in the last half hour is rested,
 * - caps: an artist is rested for a small window between picks, at most
 *   4 tracks per artist and 3 per album in the generated tail.
 */
internal object RelatedQueue {
    private val stopWords = setOf(
        "feat", "ft", "featuring", "official", "video", "audio", "the", "and", "of", "a", "an",
        "remastered", "remaster", "version", "edit", "mix",
    )

    fun related(
        start: Track,
        pool: List<Track>,
        limit: Int = 60,
        engagement: Map<String, Engagement> = emptyMap(),
        nowMs: Long = System.currentTimeMillis(),
        taste: TasteSnapshot? = null,
    ): List<Track> {
        if (pool.size <= 1) return listOf(start)
        val startTitleTokens = tokens(start.title)
        val startArtistTokens = tokens(start.artist)
        val scored = pool
            .filter { it.id != start.id }
            .map { track ->
                var score = 0
                if (track.album.isNotBlank() && track.album == start.album) score += 10
                score += tokens(track.title).intersect(startTitleTokens).size * 8
                score += tokens(track.artist).intersect(startArtistTokens).size * 6
                if (tokens(track.artist) == startArtistTokens) score += 8
                val diff = abs(track.durationMs - start.durationMs)
                if (diff in 1..15_000) score += 8 else if (diff <= 45_000) score += 3
                score += SmartQueue.engagementAdjustment(
                    SmartQueue.engagementFor(track, engagement),
                    nowMs,
                )
                // Genre taste: a Pop-heavy history keeps queueing Pop.
                score += taste?.candidateBoost(track.title, track.artist) ?: 0
                track to score
            }
            .sortedByDescending { it.second }

        // Variant dedupe in ranked order: keep the best copy of each
        // recording (same core title + same artist or near-equal duration).
        val kept = mutableListOf<Track>()
        for ((track, _) in scored) {
            val core = coreTitle(track.title)
            val artistTokens = tokens(track.artist)
            val isVariant = kept.any { other ->
                coreTitle(other.title) == core &&
                    (tokens(other.artist).intersect(artistTokens).isNotEmpty() ||
                        abs(other.durationMs - track.durationMs) <= 5_000)
            }
            if (!isVariant) kept += track
        }

        val result = mutableListOf(start)
        val remaining = kept.toMutableList()
        val artistCounts = mutableMapOf<String, Int>()
        val albumCounts = mutableMapOf<String, Int>()
        artistCounts[artistKey(start.artist)] = 1
        if (start.album.isNotBlank()) albumCounts[start.album.lowercase()] = 1
        // Artist rest window: an artist picked a moment ago sits out the
        // next couple of picks (relaxed only when nothing else qualifies).
        val recentArtists = mutableListOf(artistKey(start.artist))
        while (result.size < limit && remaining.isNotEmpty()) {
            var index = remaining.indexOfFirst { candidate ->
                val artist = artistKey(candidate.artist)
                artist !in recentArtists &&
                    (artistCounts[artist] ?: 0) < 4 &&
                    (candidate.album.isBlank() ||
                        (albumCounts[candidate.album.lowercase()] ?: 0) < 3)
            }
            if (index < 0) {
                index = remaining.indexOfFirst {
                    artistKey(it.artist) != recentArtists.lastOrNull()
                }.let { if (it < 0) 0 else it }
            }
            val next = remaining.removeAt(index)
            result += next
            val artist = artistKey(next.artist)
            artistCounts[artist] = (artistCounts[artist] ?: 0) + 1
            if (next.album.isNotBlank()) {
                val albumKey = next.album.lowercase()
                albumCounts[albumKey] = (albumCounts[albumKey] ?: 0) + 1
            }
            recentArtists += artist
            while (recentArtists.size > 3) recentArtists.removeAt(0)
        }
        return result
    }

    private fun artistKey(artist: String): String = artist.lowercase().trim()

    /** Title with bracketed/featured suffixes stripped, for variant matching. */
    private fun coreTitle(title: String): String =
        title.lowercase()
            .replace(Regex("""\s*[\(\[][^()\[\]]*[\)\]]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()

    private fun tokens(text: String): Set<String> =
        text.lowercase()
            .split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.length > 2 && it !in stopWords }
            .toSet()
}
