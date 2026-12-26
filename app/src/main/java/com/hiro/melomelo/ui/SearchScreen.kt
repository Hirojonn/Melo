package com.hiro.melomelo.ui

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hiro.melomelo.AddonClient
import com.hiro.melomelo.AddonConfig
import com.hiro.melomelo.AddonTrack
import com.hiro.melomelo.YouTubeMusic
import com.hiro.melomelo.YtTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private const val YOUTUBE_RESULTS = 12
private const val SOURCE_RESULTS = 24
private const val DEBOUNCE_MS = 350L
private const val SOURCE_TIMEOUT_MS = 8_000L

/** Online search. Music on the device has its own filter in Library. */
@Composable
internal fun SearchScreen(
    player: PlayerUiState,
    actions: PlayerActions,
    query: String,
    onQueryChange: (String) -> Unit,
) {
    val palette = LocalMeloPalette.current
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val term = query.trim()

    var addonConfigs by remember { mutableStateOf<List<AddonConfig>?>(null) }
    LaunchedEffect(Unit) {
        addonConfigs = withContext(Dispatchers.IO) { AddonClient.loadConfigs(context) }
    }
    var sourceTracks by remember { mutableStateOf(emptyList<AddonTrack>()) }
    var sourcesLoading by remember { mutableStateOf(false) }
    var ytTracks by remember { mutableStateOf(emptyList<YtTrack>()) }
    var ytLoading by remember { mutableStateOf(false) }
    // The term the YouTube results belong to; "no results" waits for it.
    var searchedTerm by remember { mutableStateOf("") }
    var resolvingKey by remember { mutableStateOf<String?>(null) }

    val prefs = remember { context.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE) }
    var recentSearches by remember {
        mutableStateOf(
            prefs.getString("search_history", null)?.split("\n")?.filter { it.isNotBlank() } ?: emptyList(),
        )
    }
    fun recordSearch() {
        if (term.length < 2) return
        val updated = (listOf(term) + recentSearches.filterNot { it.equals(term, ignoreCase = true) }).take(8)
        recentSearches = updated
        prefs.edit().putString("search_history", updated.joinToString("\n")).apply()
    }

    // Each source gets its own timeout so a slow one cannot block the others.
    LaunchedEffect(term, addonConfigs) {
        val enabled = addonConfigs.orEmpty().filter { it.enabled }
        if (term.isEmpty() || enabled.isEmpty()) {
            sourceTracks = emptyList()
            sourcesLoading = false
            return@LaunchedEffect
        }
        sourcesLoading = true
        delay(DEBOUNCE_MS)
        sourceTracks = coroutineScope {
            enabled.map { config ->
                async {
                    withTimeoutOrNull(SOURCE_TIMEOUT_MS) {
                        AddonClient.search(config, term).getOrDefault(emptyList())
                    } ?: emptyList()
                }
            }.awaitAll().let { groups -> interleaveResults(groups, SOURCE_RESULTS) }
        }
        sourcesLoading = false
    }
    LaunchedEffect(term) {
        if (term.isEmpty()) {
            ytTracks = emptyList()
            ytLoading = false
            return@LaunchedEffect
        }
        ytLoading = true
        delay(DEBOUNCE_MS)
        ytTracks = (
            withTimeoutOrNull(SOURCE_TIMEOUT_MS) {
                YouTubeMusic.search(term, context).getOrDefault(emptyList())
            } ?: emptyList()
            ).take(YOUTUBE_RESULTS)
        searchedTerm = term
        ytLoading = false
    }
    // Prefetch the top results so the first tap plays at once.
    LaunchedEffect(ytTracks) {
        ytTracks.take(2).forEach { track ->
            launch { YouTubeMusic.prefetchStream(track.videoId, context) }
        }
    }
    // Remember settled searches even when the user never presses Enter.
    LaunchedEffect(term, ytLoading, sourcesLoading) {
        if (searchedTerm == term && !ytLoading && !sourcesLoading) recordSearch()
    }

    val rowMargin = Modifier.padding(horizontal = MeloSpacing.screen)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = rememberLazyListState(),
        contentPadding = PaddingValues(top = MeloSpacing.sm, bottom = MeloSpacing.bottomBar),
    ) {
        item(key = "title") { ScreenTitle("Search", rowMargin) }
        item(key = "field") {
            MeloSearchField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = "Songs, artists or albums",
                modifier = rowMargin.padding(top = MeloSpacing.sm),
                onSubmit = {
                    recordSearch()
                    keyboard?.hide()
                },
            )
        }

        if (term.isEmpty()) {
            if (recentSearches.isEmpty()) {
                item(key = "intro") {
                    MeloEmptyState(
                        title = "Find something to play",
                        body = "Results come from YouTube Music and the online sources you add in Settings.",
                        modifier = rowMargin.padding(top = MeloSpacing.xl),
                        icon = IconType.Search,
                    )
                }
            } else {
                item(key = "recent-title") {
                    SectionHeader(
                        "Recent searches",
                        Modifier.padding(start = MeloSpacing.screen, end = MeloSpacing.sm, top = MeloSpacing.lg),
                        actionLabel = "Clear",
                        onAction = {
                            recentSearches = emptyList()
                            prefs.edit().remove("search_history").apply()
                        },
                    )
                }
                items(recentSearches, key = { "recent-$it" }) { recent ->
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .clickable(role = Role.Button) { onQueryChange(recent) }
                            .heightIn(min = 52.dp)
                            .then(rowMargin),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MeloIcon(IconType.Search, Modifier.size(18.dp), palette.muted)
                        Text(
                            recent,
                            modifier = Modifier.weight(1f).padding(start = 14.dp),
                            color = palette.foreground,
                            style = MeloType.RowTitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            return@LazyColumn
        }

        player.error?.let { error ->
            item(key = "player-error") {
                Text(error, rowMargin.padding(top = MeloSpacing.md), color = palette.error, style = MeloType.Body)
            }
        }

        if (ytLoading || ytTracks.isNotEmpty()) {
            item(key = "yt-title") {
                SectionHeader("YouTube Music", rowMargin.padding(top = MeloSpacing.lg))
            }
        }
        if (ytLoading) {
            item(key = "yt-loading") { SkeletonRows(5, rowMargin) }
        } else {
            itemsIndexed(ytTracks, key = { index, track -> "yt-$index-${track.videoId}" }) { index, track ->
                val key = "yt:${track.videoId}"
                val isCurrent = player.track?.localTrack?.sourceVideoId == track.videoId
                TrackRow(
                    title = track.title,
                    subtitle = if (resolvingKey == key && !isCurrent && player.error == null) "Loading…" else track.artist,
                    durationMs = track.durationMs,
                    artwork = track.artworkUrl,
                    artSeed = index,
                    isCurrent = isCurrent,
                    isPlaying = player.isPlaying,
                    // The whole section becomes the queue.
                    onClick = {
                        recordSearch()
                        resolvingKey = key
                        actions.playYouTubeQueue(ytTracks, index)
                    },
                    modifier = rowMargin,
                )
            }
        }

        if (sourcesLoading || sourceTracks.isNotEmpty()) {
            item(key = "sources-title") {
                SectionHeader("Your online sources", rowMargin.padding(top = MeloSpacing.lg))
            }
        }
        if (sourcesLoading) {
            item(key = "sources-loading") { SkeletonRows(3, rowMargin) }
        } else {
            itemsIndexed(sourceTracks, key = { index, track -> "src-$index-${track.sourceId}-${track.id}" }) { index, track ->
                val key = "${track.sourceId}:${track.id}"
                val placeholderId = remember(track) { track.toTrack("melo-addon://pending").id }
                val isCurrent = player.track?.localTrack?.id == placeholderId
                TrackRow(
                    title = track.title,
                    subtitle = if (resolvingKey == key && !isCurrent && player.error == null) {
                        "Loading…"
                    } else {
                        sourceSubtitle(track.artist, track.sourceName, track.format)
                    },
                    durationMs = track.durationMs,
                    artwork = track.artworkUrl,
                    artSeed = index,
                    isCurrent = isCurrent,
                    isPlaying = player.isPlaying,
                    onClick = {
                        recordSearch()
                        resolvingKey = key
                        actions.playOnlineQueue(sourceTracks, index, matchingVideoId(track, ytTracks))
                    },
                    modifier = rowMargin,
                )
            }
        }

        if (searchedTerm == term && !ytLoading && !sourcesLoading && ytTracks.isEmpty() && sourceTracks.isEmpty()) {
            item(key = "no-results") {
                MeloEmptyState(
                    title = "No results for “$term”",
                    body = "Check the spelling and your connection, or try the artist’s name.",
                    modifier = rowMargin.padding(top = MeloSpacing.lg),
                    icon = IconType.Search,
                )
            }
        }
    }
}

internal fun sourceSubtitle(artist: String, source: String, format: String): String =
    listOf(artist, source, format.uppercase()).filter { it.isNotBlank() }.joinToString(" · ")

/** The YouTube result for the same song, so playback can start there while the source resolves. */
private fun matchingVideoId(track: AddonTrack, ytTracks: List<YtTrack>): String? =
    YouTubeMusic.bestMatch(
        YtTrack(
            videoId = "",
            title = track.title,
            artist = track.artist,
            durationMs = track.durationMs,
            artworkUrl = "",
            isSong = true,
        ),
        ytTracks.map { yt ->
            AddonTrack(
                sourceId = "yt",
                sourceName = "YouTube Music",
                id = yt.videoId,
                title = yt.title,
                artist = yt.artist,
                album = "",
                durationMs = yt.durationMs,
                artworkUrl = yt.artworkUrl,
                format = "",
            )
        },
    )?.id

/** Don't let a full page from the first provider hide newly added sources. */
internal fun <T> interleaveResults(groups: List<List<T>>, limit: Int): List<T> = buildList {
    for (row in 0 until (groups.maxOfOrNull { it.size } ?: 0)) {
        for (group in groups) {
            if (size >= limit) return@buildList
            if (row < group.size) add(group[row])
        }
    }
}
