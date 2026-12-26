package com.hiro.melomelo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hiro.melomelo.YouTubeAccount
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hiro.melomelo.OnlineHistoryEntry
import com.hiro.melomelo.Track
import com.hiro.melomelo.YouTubeMusic
import kotlinx.coroutines.launch
import java.util.Calendar

@Composable
internal fun HomeScreen(
    library: LibraryUiState,
    player: PlayerUiState,
    actions: PlayerActions,
    likedCount: Int,
    onToggleNightMode: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenLibrary: (LibraryTab) -> Unit,
) {
    val palette = LocalMeloPalette.current
    val context = LocalContext.current
    val tracks = library.tracks
    val currentTrack = player.track
    val account by YouTubeAccount.profile.collectAsStateWithLifecycle()
    val youtubeLikes = account?.likes.orEmpty()

    var picks by remember { mutableStateOf(HomeFeed.cachedPicks()) }
    var picksLoading by remember { mutableStateOf(picks.isEmpty()) }
    var recent by remember { mutableStateOf(HomeFeed.recent) }
    var resolvingId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        recent = HomeFeed.loadRecent(context)
        if (picks.isEmpty()) {
            picks = HomeFeed.loadPicks(context)
            picksLoading = false
        }
    }
    // Warm stream URLs for the likeliest taps, so the first play starts
    // without a network wait.
    LaunchedEffect(picks, recent) {
        (recent.take(2).mapNotNull { it.videoId } + picks.take(3).map { it.videoId })
            .distinct()
            .forEach { id -> launch { YouTubeMusic.prefetchStream(id, context) } }
    }

    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good morning"
            in 12..17 -> "Good afternoon"
            else -> "Good evening"
        }
    }
    val artistCount = remember(tracks) { tracks.distinctBy { it.artist }.size }
    val albumCount = remember(tracks) { tracks.distinctBy { it.album }.size }
    val deviceTracks = remember(tracks) { tracks.take(8) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = rememberLazyListState(),
        contentPadding = PaddingValues(top = MeloSpacing.sm, bottom = MeloSpacing.bottomBar),
    ) {
        item(key = "header") {
            ScreenTitle(greeting, Modifier.padding(start = MeloSpacing.screen, end = MeloSpacing.sm)) {
                ActionIcon(
                    type = if (palette.isDark) IconType.Sun else IconType.Moon,
                    label = if (palette.isDark) "Switch to light mode" else "Switch to dark mode",
                    onClick = onToggleNightMode,
                )
            }
        }

        item(key = "hero") {
            val margin = Modifier.padding(start = MeloSpacing.screen, end = MeloSpacing.screen, top = MeloSpacing.md)
            val suggestion = tracks.firstOrNull()
            when {
                currentTrack != null -> HeroCard(
                    eyebrow = if (player.isPlaying) "Now playing" else "Paused",
                    title = currentTrack.title,
                    artist = currentTrack.artist,
                    artwork = currentTrack.artwork,
                    artSeed = currentTrack.id.hashCode().and(Int.MAX_VALUE),
                    isPlaying = player.isPlaying,
                    onOpen = onOpenNowPlaying,
                    onPlay = actions.playPause,
                    modifier = margin,
                )
                suggestion != null -> HeroCard(
                    eyebrow = "From your library",
                    title = suggestion.title,
                    artist = suggestion.artist,
                    artwork = suggestion.artworkUri,
                    artSeed = suggestion.id.hashCode().and(Int.MAX_VALUE),
                    isPlaying = false,
                    onOpen = { actions.playTrack(suggestion) },
                    onPlay = { actions.playTrack(suggestion) },
                    modifier = margin,
                )
                else -> MeloCard(margin) {
                    Text("What do you want to hear?", color = palette.foreground, style = MeloType.Display)
                    Text(
                        "Search for any song, or play music saved on this device.",
                        modifier = Modifier.padding(top = MeloSpacing.xs, bottom = MeloSpacing.lg),
                        color = palette.muted,
                        style = MeloType.Body,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(MeloSpacing.sm)) {
                        MeloPrimaryButton("Search music", onOpenSearch)
                        MeloGhostButton("Open library", { onOpenLibrary(LibraryTab.Songs) })
                    }
                }
            }
        }
        player.error?.let { error ->
            item(key = "player-error") {
                Text(
                    error,
                    modifier = Modifier.padding(horizontal = MeloSpacing.screen, vertical = MeloSpacing.sm),
                    color = palette.error,
                    style = MeloType.Body,
                )
            }
        }

        if (recent.isNotEmpty()) {
            item(key = "recent") {
                SectionHeader(
                    "Recently played",
                    Modifier.padding(start = MeloSpacing.screen, end = MeloSpacing.sm, top = MeloSpacing.lg),
                    actionLabel = "See all",
                    onAction = { onOpenLibrary(LibraryTab.Online) },
                )
                RecentRow(recent) { index ->
                    actions.playOnlineQueue(recent.map { it.toAddonTrack() }, index, recent[index].videoId)
                }
            }
        }

        if (youtubeLikes.isNotEmpty()) {
            item(key = "youtube-likes") {
                SectionHeader("Liked on YouTube", Modifier.padding(start = MeloSpacing.screen,
                    top = MeloSpacing.lg, end = MeloSpacing.screen))
            }
            itemsIndexed(youtubeLikes.take(4), key = { _, song -> "liked-${song.videoId}" }) { index, song ->
                TrackRow(title = song.title, subtitle = song.artist, artwork = song.artworkUrl,
                    durationMs = song.durationMs, artSeed = index,
                    isCurrent = currentTrack?.localTrack?.sourceVideoId == song.videoId,
                    isPlaying = player.isPlaying, onClick = { actions.playYouTubeQueue(youtubeLikes, index) },
                    modifier = Modifier.padding(horizontal = MeloSpacing.screen))
            }
        }

        item(key = "library") {
            Column(Modifier.padding(horizontal = MeloSpacing.screen)) {
                SectionHeader("Your library", Modifier.padding(top = MeloSpacing.lg, bottom = MeloSpacing.xs))
                Column(verticalArrangement = Arrangement.spacedBy(MeloSpacing.sm)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(MeloSpacing.sm)) {
                        LibraryShortcut(IconType.Note, "Songs", counted(tracks.size, "song"), Modifier.weight(1f)) {
                            onOpenLibrary(LibraryTab.Songs)
                        }
                        LibraryShortcut(IconType.Heart, "Liked", counted(likedCount, "song"), Modifier.weight(1f)) {
                            onOpenLibrary(LibraryTab.Liked)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(MeloSpacing.sm)) {
                        LibraryShortcut(IconType.User, "Artists", counted(artistCount, "artist"), Modifier.weight(1f)) {
                            onOpenLibrary(LibraryTab.Artists)
                        }
                        LibraryShortcut(IconType.Disc, "Albums", counted(albumCount, "album"), Modifier.weight(1f)) {
                            onOpenLibrary(LibraryTab.Albums)
                        }
                    }
                }
            }
        }

        val rowMargin = Modifier.padding(horizontal = MeloSpacing.screen)
        if (picksLoading || picks.isNotEmpty()) {
            item(key = "picks-title") {
                SectionHeader("Fresh picks", rowMargin.padding(top = MeloSpacing.lg))
            }
        }
        if (picksLoading) {
            item(key = "picks-loading") { SkeletonRows(4, rowMargin) }
        }
        itemsIndexed(picks, key = { _, pick -> "pick-${pick.videoId}" }) { index, pick ->
            val isCurrent = currentTrack?.localTrack?.sourceVideoId == pick.videoId
            TrackRow(
                title = pick.title,
                subtitle = if (resolvingId == pick.videoId && !isCurrent && player.error == null) "Loading…" else pick.artist,
                durationMs = pick.durationMs,
                artwork = pick.artworkUrl,
                artSeed = index,
                isCurrent = isCurrent,
                isPlaying = player.isPlaying,
                onClick = {
                    resolvingId = pick.videoId
                    actions.playYouTubeQueue(picks, index)
                },
                modifier = rowMargin,
            )
        }

        if (deviceTracks.isNotEmpty()) {
            item(key = "device-title") {
                SectionHeader(
                    "On this device",
                    Modifier.padding(start = MeloSpacing.screen, end = MeloSpacing.sm, top = MeloSpacing.lg),
                    actionLabel = "See all",
                    onAction = { onOpenLibrary(LibraryTab.Songs) },
                )
            }
        }
        itemsIndexed(deviceTracks, key = { _, track -> "device-${track.id}" }) { index, track ->
            LocalTrackRow(track, index, player, rowMargin) { actions.playTrackQueue(track, deviceTracks) }
        }
    }
}

/** [TrackRow] for a track stored on the device. */
@Composable
internal fun LocalTrackRow(
    track: Track,
    index: Int,
    player: PlayerUiState,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    TrackRow(
        title = track.title,
        subtitle = track.artist,
        durationMs = track.durationMs,
        artwork = track.artworkUri,
        artSeed = index,
        isCurrent = player.track?.id == "local:${track.id}",
        isPlaying = player.isPlaying,
        onClick = onClick,
        modifier = modifier,
    )
}

internal fun counted(count: Int, noun: String): String = "$count ${if (count == 1) noun else noun + "s"}"

@Composable
private fun HeroCard(
    eyebrow: String,
    title: String,
    artist: String,
    artwork: Any?,
    artSeed: Int,
    isPlaying: Boolean,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val press = rememberPressInteractionSource()
    val scrim = remember {
        Brush.verticalGradient(0f to Color.Transparent, 0.4f to Ink.copy(alpha = 0.3f), 1f to Ink.copy(alpha = 0.92f))
    }
    Box(
        modifier = modifier.fillMaxWidth().height(232.dp)
            .pressScale(press)
            .clip(RoundedCornerShape(MeloRadius.xl))
            .clickable(interactionSource = press, indication = null, role = Role.Button, onClick = onOpen),
    ) {
        GeometricCover(artSeed, Modifier.fillMaxSize(), RectangleShape, artwork)
        Box(Modifier.fillMaxSize().background(scrim))
        MotionCanvas(Lime, artSeed, false, Modifier.fillMaxSize())
        Box(Modifier.align(Alignment.TopStart).padding(16.dp).clip(RoundedCornerShape(MeloRadius.pill))
            .background(Ink.copy(alpha = 0.78f)).padding(horizontal = 12.dp, vertical = 7.dp)) {
            Text(eyebrow.uppercase(), color = Lime, style = MeloType.Caption)
        }
        Row(
            modifier = Modifier.align(Alignment.BottomStart).padding(20.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(Modifier.weight(1f).padding(end = MeloSpacing.lg)) {
                Text(
                    title,
                    modifier = Modifier.padding(top = 2.dp),
                    color = Paper,
                    style = MeloType.Display,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    artist,
                    modifier = Modifier.padding(top = 2.dp),
                    color = Paper.copy(alpha = 0.8f),
                    style = MeloType.Body,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            ActionIcon(
                type = if (isPlaying) IconType.Pause else IconType.Play,
                label = if (isPlaying) "Pause" else "Play $title",
                onClick = onPlay,
                fill = Lime,
                iconColor = Ink,
                size = 56.dp,
            )
        }
    }
}

@Composable
private fun RecentRow(entries: List<OnlineHistoryEntry>, onPlay: (Int) -> Unit) {
    val palette = LocalMeloPalette.current
    LazyRow(
        modifier = Modifier.fillMaxWidth().padding(top = MeloSpacing.xs),
        contentPadding = PaddingValues(horizontal = MeloSpacing.screen),
        horizontalArrangement = Arrangement.spacedBy(MeloSpacing.md),
    ) {
        itemsIndexed(entries, key = { index, entry -> "$index-${entry.title}-${entry.artist}" }) { index, entry ->
            Column(Modifier.width(128.dp).clickable(role = Role.Button) { onPlay(index) }) {
                GeometricCover(
                    index = (entry.title + entry.artist).hashCode().and(Int.MAX_VALUE),
                    modifier = Modifier.size(128.dp),
                    shape = RoundedCornerShape(MeloRadius.lg),
                    artwork = entry.artworkUrl,
                )
                Text(
                    entry.title,
                    modifier = Modifier.padding(top = MeloSpacing.sm),
                    color = palette.foreground,
                    style = MeloType.RowTitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    entry.artist,
                    color = palette.muted,
                    style = MeloType.Caption,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun LibraryShortcut(
    icon: IconType,
    label: String,
    detail: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val palette = LocalMeloPalette.current
    Row(
        modifier = modifier.heightIn(min = 64.dp)
            .clip(RoundedCornerShape(MeloRadius.lg))
            .background(palette.surface)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MeloIcon(icon, Modifier.size(22.dp), palette.foreground)
        TitleAndSubtitle(label, detail, Modifier.weight(1f).padding(start = MeloSpacing.md), subtitleMaxLines = 1)
    }
}
