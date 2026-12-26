package com.hiro.melomelo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hiro.melomelo.OnlineHistory
import com.hiro.melomelo.OnlineHistoryEntry
import com.hiro.melomelo.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal enum class LibraryTab(val label: String) {
    Songs("On device"),
    Online("Online"),
    Liked("Liked"),
    Artists("Artists"),
    Albums("Albums"),
}

private enum class SortMode(val label: String) {
    Title("Title"),
    Artist("Artist"),
    Duration("Duration"),
}

/** An artist or album: a named group of tracks. */
private data class TrackGroup(val name: String, val subtitle: String, val tracks: List<Track>) {
    val artwork: Any? get() = tracks.firstOrNull { it.artworkUri != null }?.artworkUri
}

@Composable
internal fun LibraryScreen(
    library: LibraryUiState,
    player: PlayerUiState,
    actions: PlayerActions,
    selectedTab: LibraryTab,
    onSelectedTabChange: (LibraryTab) -> Unit,
    likedTracks: List<Track>,
    onRequestPermission: () -> Unit,
) {
    val context = LocalContext.current
    val tracks = library.tracks
    var history by remember { mutableStateOf(HomeFeed.recent) }
    LaunchedEffect(Unit) {
        history = withContext(Dispatchers.IO) { OnlineHistory.load(context) }
    }
    var sortMode by rememberSaveable { mutableStateOf(SortMode.Title) }
    var filter by rememberSaveable { mutableStateOf("") }
    // Saved by name, so an open album survives a trip to the player.
    var openGroup by rememberSaveable { mutableStateOf<String?>(null) }

    val songs = remember(tracks, sortMode, filter) { tracks.filterAndSort(filter, sortMode) }
    val liked = remember(likedTracks, sortMode, filter) { likedTracks.filterAndSort(filter, sortMode) }
    val online = remember(history, sortMode, filter) { history.filterAndSortOnline(filter, sortMode) }
    val artists = remember(tracks) {
        tracks.groupBy { it.artist }.map { (name, group) -> TrackGroup(name, counted(group.size, "song"), group) }
    }
    val albums = remember(tracks) {
        tracks.groupBy { it.album }.map { (name, group) -> TrackGroup(name, group.first().artist, group) }
    }
    val groups = when (selectedTab) {
        LibraryTab.Artists -> artists
        LibraryTab.Albums -> albums
        else -> emptyList()
    }

    val group = groups.firstOrNull { it.name == openGroup }
    BackHandler(enabled = group != null) { openGroup = null }
    if (group != null) {
        TrackGroupDetail(group, player, actions, onBack = { openGroup = null })
        return
    }

    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val columns = when {
        screenWidthDp >= 840 -> 4
        screenWidthDp >= 600 -> 3
        else -> 2
    }
    val groupRows = remember(groups, columns) { groups.chunked(columns) }
    val rowMargin = Modifier.padding(horizontal = MeloSpacing.screen)
    val isList = selectedTab in listOf(LibraryTab.Songs, LibraryTab.Online, LibraryTab.Liked)
    val unfilteredCount = when (selectedTab) {
        LibraryTab.Songs -> tracks.size
        LibraryTab.Online -> history.size
        LibraryTab.Liked -> likedTracks.size
        else -> 0
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = rememberLazyListState(),
        contentPadding = PaddingValues(top = MeloSpacing.sm, bottom = MeloSpacing.bottomBar),
    ) {
        item(key = "title") { ScreenTitle("Library", rowMargin) }
        item(key = "tabs") {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    .padding(horizontal = MeloSpacing.screen),
                horizontalArrangement = Arrangement.spacedBy(MeloSpacing.sm),
            ) {
                LibraryTab.entries.forEach { tab ->
                    MeloChip(tab.label, tab == selectedTab, Role.Tab) { onSelectedTabChange(tab) }
                }
            }
        }
        if (isList && unfilteredCount > 0) {
            item(key = "filter") {
                Column(rowMargin.padding(top = MeloSpacing.xs)) {
                    MeloSearchField(filter, { filter = it }, "Filter by title or artist")
                    SortMenu(sortMode, onChange = { sortMode = it })
                }
            }
        }

        val needsDevice = selectedTab != LibraryTab.Online
        library.error?.takeIf { needsDevice && library.permissionGranted }?.let { error ->
            item(key = "error") {
                Text(
                    error,
                    rowMargin.padding(vertical = MeloSpacing.md),
                    color = LocalMeloPalette.current.error,
                    style = MeloType.Body,
                )
            }
        }
        when {
            needsDevice && !library.permissionGranted -> item(key = "permission") {
                MeloEmptyState(
                    title = "Show the music on this device",
                    body = "Melo needs access to your audio files to list and play them.",
                    modifier = rowMargin,
                ) { MeloPrimaryButton("Allow access", onRequestPermission) }
            }
            needsDevice && library.loading && tracks.isEmpty() -> item(key = "loading") {
                SkeletonRows(6, rowMargin)
            }
            selectedTab == LibraryTab.Songs -> trackRows(songs, player, rowMargin) { _, track ->
                actions.playTrack(track)
            }
            selectedTab == LibraryTab.Liked -> trackRows(liked, player, rowMargin) { _, track ->
                actions.playTrackQueue(track, liked)
            }
            selectedTab == LibraryTab.Online -> itemsIndexed(
                online,
                key = { index, entry -> "online-$index-${entry.title}-${entry.artist}" },
            ) { index, entry ->
                TrackRow(
                    title = entry.title,
                    subtitle = sourceSubtitle(entry.artist, entry.sourceName, entry.format),
                    durationMs = entry.durationMs,
                    artwork = entry.artworkUrl,
                    artSeed = index,
                    isCurrent = player.track?.title == entry.title && player.track.artist == entry.artist,
                    isPlaying = player.isPlaying,
                    onClick = { actions.playOnlineQueue(online.map { it.toAddonTrack() }, index, entry.videoId) },
                    modifier = rowMargin,
                )
            }
            else -> itemsIndexed(groupRows, key = { _, row -> "group-${row.first().name}" }) { _, row ->
                Row(
                    modifier = rowMargin.fillMaxWidth().padding(top = MeloSpacing.sm, bottom = MeloSpacing.md),
                    horizontalArrangement = Arrangement.spacedBy(MeloSpacing.lg),
                ) {
                    row.forEach { item -> GroupTile(item, Modifier.weight(1f)) { openGroup = item.name } }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }

        val shown = when (selectedTab) {
            LibraryTab.Songs -> songs.size
            LibraryTab.Online -> online.size
            LibraryTab.Liked -> liked.size
            else -> groups.size
        }
        val settled = !needsDevice || (library.permissionGranted && !library.loading)
        if (shown == 0 && settled) {
            item(key = "empty") {
                if (unfilteredCount > 0) {
                    MeloEmptyState("No matches", "Nothing here matches “$filter”.", rowMargin, IconType.Search)
                } else {
                    val (title, body) = emptyMessage(selectedTab)
                    MeloEmptyState(title, body, rowMargin, if (selectedTab == LibraryTab.Liked) IconType.Heart else IconType.Note)
                }
            }
        }
    }
}

private fun emptyMessage(tab: LibraryTab): Pair<String, String> = when (tab) {
    LibraryTab.Online -> "No online plays yet" to "Songs you play from Search are kept here."
    LibraryTab.Liked -> "No liked songs yet" to "Tap the heart in the player to save a song from this device."
    else -> "No music on this device" to "Add audio files to your phone and they will show up here."
}

private fun LazyListScope.trackRows(
    tracks: List<Track>,
    player: PlayerUiState,
    modifier: Modifier,
    onPlay: (Int, Track) -> Unit,
) {
    itemsIndexed(tracks, key = { _, track -> "track-${track.id}" }) { index, track ->
        LocalTrackRow(track, index, player, modifier) { onPlay(index, track) }
    }
}

private fun List<Track>.filterAndSort(filter: String, sort: SortMode): List<Track> {
    val matching = if (filter.isBlank()) {
        this
    } else {
        filter {
            it.title.contains(filter, ignoreCase = true) ||
                it.artist.contains(filter, ignoreCase = true) ||
                it.album.contains(filter, ignoreCase = true)
        }
    }
    return when (sort) {
        SortMode.Title -> matching.sortedBy { it.title.lowercase() }
        SortMode.Artist -> matching.sortedWith(compareBy({ it.artist.lowercase() }, { it.title.lowercase() }))
        SortMode.Duration -> matching.sortedBy { it.durationMs }
    }
}

private fun List<OnlineHistoryEntry>.filterAndSortOnline(filter: String, sort: SortMode): List<OnlineHistoryEntry> {
    val matching = if (filter.isBlank()) {
        this
    } else {
        filter { it.title.contains(filter, ignoreCase = true) || it.artist.contains(filter, ignoreCase = true) }
    }
    return when (sort) {
        SortMode.Title -> matching.sortedBy { it.title.lowercase() }
        SortMode.Artist -> matching.sortedWith(compareBy({ it.artist.lowercase() }, { it.title.lowercase() }))
        SortMode.Duration -> matching.sortedBy { it.durationMs }
    }
}

@Composable
private fun SortMenu(selected: SortMode, onChange: (SortMode) -> Unit) {
    val palette = LocalMeloPalette.current
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier.clickable(role = Role.Button) { open = true }.padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Sorted by ${selected.label.lowercase()}", color = palette.muted, style = MeloType.Caption)
            MeloIcon(IconType.ChevronDown, Modifier.padding(start = 2.dp).size(18.dp), palette.muted)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            SortMode.entries.forEach { mode ->
                DropdownMenuItem(
                    text = { Text(mode.label, color = palette.foreground, style = MeloType.RowTitle) },
                    trailingIcon = if (mode == selected) {
                        { MeloIcon(IconType.Check, Modifier.size(18.dp), palette.accentText) }
                    } else {
                        null
                    },
                    onClick = {
                        onChange(mode)
                        open = false
                    },
                )
            }
        }
    }
}

@Composable
private fun GroupTile(group: TrackGroup, modifier: Modifier, onClick: () -> Unit) {
    val palette = LocalMeloPalette.current
    Column(modifier.clickable(role = Role.Button, onClick = onClick)) {
        GeometricCover(
            index = group.name.hashCode().and(Int.MAX_VALUE),
            modifier = Modifier.fillMaxWidth().aspectRatio(1f),
            shape = RoundedCornerShape(MeloRadius.lg),
            artwork = group.artwork,
        )
        Text(
            group.name,
            modifier = Modifier.padding(top = MeloSpacing.sm),
            color = palette.foreground,
            style = MeloType.RowTitle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            group.subtitle,
            color = palette.muted,
            style = MeloType.Caption,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TrackGroupDetail(group: TrackGroup, player: PlayerUiState, actions: PlayerActions, onBack: () -> Unit) {
    val palette = LocalMeloPalette.current
    val rowMargin = Modifier.padding(horizontal = MeloSpacing.screen)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = MeloSpacing.sm, bottom = MeloSpacing.bottomBar),
    ) {
        item(key = "back") {
            ActionIcon(IconType.Back, "Back to library", onBack, Modifier.padding(start = MeloSpacing.sm))
        }
        item(key = "header") {
            Column(rowMargin.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                GeometricCover(
                    index = group.name.hashCode().and(Int.MAX_VALUE),
                    modifier = Modifier.size(200.dp),
                    shape = RoundedCornerShape(MeloRadius.xl),
                    artwork = group.artwork,
                )
                Text(
                    group.name,
                    modifier = Modifier.padding(top = MeloSpacing.lg),
                    color = palette.foreground,
                    style = MeloType.Display,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOf(group.subtitle, counted(group.tracks.size, "song")).distinct().joinToString(" · "),
                    modifier = Modifier.padding(top = MeloSpacing.xs),
                    color = palette.muted,
                    style = MeloType.Body,
                    textAlign = TextAlign.Center,
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = MeloSpacing.lg),
                    horizontalArrangement = Arrangement.spacedBy(MeloSpacing.sm),
                ) {
                    MeloPrimaryButton(
                        text = "Play",
                        onClick = { actions.playTrackQueue(group.tracks.first(), group.tracks) },
                        modifier = Modifier.weight(1f),
                    )
                    MeloGhostButton(
                        text = "Shuffle",
                        onClick = {
                            val shuffled = group.tracks.shuffled()
                            actions.playTrackQueue(shuffled.first(), shuffled)
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        trackRows(group.tracks, player, rowMargin) { _, track -> actions.playTrackQueue(track, group.tracks) }
    }
}
