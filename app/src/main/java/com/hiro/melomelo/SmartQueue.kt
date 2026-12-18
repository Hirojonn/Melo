package com.hiro.melomelo

import kotlin.math.ln
import kotlin.random.Random

/**
 * Listening-engagement signals for one track, learned from real playback in
 * this app (the same class of signal Spotify/Apple Music use to rank queues):
 * full plays boost a track, quick skips bury it, and very recent plays are
 * rested so a session feels varied instead of looping the same favourites.
 */
data class Engagement(
    val plays: Int = 0,
    val skips: Int = 0,
    val lastPlayedAtMs: Long = 0L,
)

/**
 * Spotify-style queue ordering ("Smart Shuffle" / Autoplay): a queue is not
 * pure random and not pure favourites — it is a familiarity/discovery mix,
 * ranked by engagement, with artist clustering and repetition actively
 * avoided. Pure functions of (tracks, engagement, now) so the ordering is
 * deterministic under a seeded [Random] and easy to reason about.
 */
internal object SmartQueue {
    private const val DISCOVERY_EVERY = 4 // ~1 discovery track per 4 familiar picks
    private const val RECENT_WINDOW_MS = 30 * 60_000L
    private const val RECENT_FADE_MS = 2 * 60 * 60_000L

    /** Stable per-recording key for engagement lookups across sources. */
    fun keyFor(track: Track): String = when {
        track.sourceVideoId != null -> "yt:${track.sourceVideoId}"
        track.pendingVideoId != null -> "yt:${track.pendingVideoId}"
        track.addonTrackId != null -> "a:${track.addonSourceId.orEmpty()}|${track.addonTrackId}"
        track.pendingAddonTrackId != null ->
            "a:${track.pendingAddonSourceId.orEmpty()}|${track.pendingAddonTrackId}"
        track.uri.scheme == "content" || track.uri.scheme == "file" -> "l:${track.id}"
        else -> "t:${track.title.lowercase().trim()}|${track.artist.lowercase().trim()}"
    }

    fun engagementFor(track: Track, engagement: Map<String, Engagement>): Engagement =
        engagement[keyFor(track)] ?: Engagement()

    /**
     * Engagement adjustment added to a relatedness score: logarithmic play
     * bonus (the 20th play matters less than the 2nd), skip penalty, and a
     * recency rest that decays over two hours.
     */
    fun engagementAdjustment(engagement: Engagement, nowMs: Long): Int {
        var adjustment = 0
        if (engagement.plays > 0) adjustment += (ln(1.0 + engagement.plays) * 8).toInt()
        adjustment -= minOf(engagement.skips, 8) * 5
        val sincePlayed = nowMs - engagement.lastPlayedAtMs
        if (engagement.lastPlayedAtMs > 0 && sincePlayed in 0 until RECENT_WINDOW_MS) {
            adjustment -= 14
        } else if (engagement.lastPlayedAtMs > 0 && sincePlayed in RECENT_WINDOW_MS until RECENT_FADE_MS) {
            adjustment -= 6
        }
        return adjustment
    }

    fun isFamiliar(engagement: Engagement): Boolean =
        engagement.plays > 0 && engagement.plays >= engagement.skips

    private fun artistKey(track: Track): String = track.artist.lowercase().trim()

    /**
     * Reorders [upcoming] the Smart Shuffle way: mostly familiar tracks the
     * listener actually finishes, discovery tracks woven in (seeded by the
     * artists already in the queue), no artist twice in a row, and no artist
     * repeated within a small window unless the queue leaves no choice.
     * [seed] is the track playing now (its artist is rested first).
     */
    fun smartShuffleOrder(
        upcoming: List<Track>,
        seed: Track?,
        engagement: Map<String, Engagement>,
        nowMs: Long,
        random: Random = Random.Default,
    ): List<Track> {
        if (upcoming.size <= 1) return upcoming
        // Discovery is seeded by the artists the listener already knows
        // from this queue (plus the current track's artist), not arbitrary.
        val familiarArtists = upcoming
            .filter { isFamiliar(engagementFor(it, engagement)) }
            .mapTo(mutableSetOf()) { artistKey(it) }
        seed?.let { familiarArtists += artistKey(it) }
        val scored = upcoming.map { track ->
            val signals = engagementFor(track, engagement)
            var score = engagementAdjustment(signals, nowMs).toDouble()
            if (!isFamiliar(signals) && artistKey(track) in familiarArtists) score += 4.0
            if (seed != null && track.album.isNotBlank() && track.album == seed.album) score += 3.0
            // Jitter keeps Smart Shuffle feeling alive run-to-run without
            // letting a never-played track outrank a proven favourite.
            score += random.nextDouble() * 10.0
            track to score
        }.sortedByDescending { it.second }

        val familiar = scored.filter { isFamiliar(engagementFor(it.first, engagement)) }
            .map { it.first }.toMutableList()
        val discovery = scored.filterNot { isFamiliar(engagementFor(it.first, engagement)) }
            .map { it.first }.toMutableList()

        val result = mutableListOf<Track>()
        val recentArtists = mutableListOf<String>()
        seed?.let { recentArtists += artistKey(it) }
        var sinceDiscovery = 0

        fun pickIndex(pool: List<Track>): Int {
            // Prefer: artist not in the recent window. Relax progressively.
            var index = pool.indexOfFirst { artistKey(it) !in recentArtists }
            if (index < 0) index = pool.indexOfFirst { artistKey(it) != recentArtists.lastOrNull() }
            if (index < 0) index = 0
            return index
        }

        while (familiar.isNotEmpty() || discovery.isNotEmpty()) {
            val wantDiscovery = discovery.isNotEmpty() &&
                (familiar.isEmpty() || sinceDiscovery >= DISCOVERY_EVERY - 1)
            val pool = if (wantDiscovery) discovery else familiar
            val activePool = if (pool.isEmpty()) {
                if (wantDiscovery) familiar else discovery
            } else {
                pool
            }
            val next = activePool.removeAt(pickIndex(activePool))
            result += next
            recentArtists += artistKey(next)
            while (recentArtists.size > 3) recentArtists.removeAt(0)
            sinceDiscovery = if (wantDiscovery && pool === discovery) 0 else sinceDiscovery + 1
        }
        return result
    }

}

/**
 * Apple Music / Spotify crossfade timing, made adaptive instead of fixed:
 * the fade never eats more than a quarter of the outgoing track (short
 * interludes and jingles stay punchy), never exceeds the user's setting,
 * and is skipped entirely for very short tracks.
 */
internal object CrossfadeTiming {
    const val OFF = 0L
    const val SHORT_MS = 3_000L
    const val MEDIUM_MS = 6_000L
    const val LONG_MS = 12_000L

    /** How long before the outgoing track ends the incoming one must be ready. */
    const val PRELOAD_LEAD_MS = 2_000L

    fun effectiveFadeMs(preferenceMs: Long, outgoingDurationMs: Long): Long {
        if (preferenceMs <= OFF || outgoingDurationMs <= 0) return OFF
        if (outgoingDurationMs < 8_000L) return OFF
        val capped = minOf(preferenceMs, outgoingDurationMs / 4)
        return capped.coerceAtLeast(800L)
    }

    fun labelFor(preferenceMs: Long): String = when (preferenceMs) {
        OFF -> "Off"
        SHORT_MS -> "3 seconds"
        MEDIUM_MS -> "6 seconds"
        LONG_MS -> "12 seconds"
        else -> "${preferenceMs / 1000} seconds"
    }
}
