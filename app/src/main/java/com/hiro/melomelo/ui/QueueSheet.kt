package com.hiro.melomelo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.hiro.melomelo.PlaybackTrack
import kotlin.math.roundToInt

/** The play queue: tap to jump, hold and drag to reorder, swipe left to remove. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QueueSheet(player: PlayerUiState, actions: PlayerActions, onDismiss: () -> Unit) {
    val palette = LocalMeloPalette.current
    val queue = player.queue
    MeloSheet(
        title = "Queue",
        onDismiss = onDismiss,
        subtitle = if (queue.isEmpty()) null else "${counted(queue.size, "song")}. Hold to reorder, swipe left to remove.",
    ) {
        if (queue.isEmpty()) {
            MeloEmptyState("Queue is empty", "Songs you play next will show up here.", icon = IconType.Queue)
            return@MeloSheet
        }
        val currentIndex = queue.indexOfFirst { it.id == player.track?.id }
        val listState = rememberLazyListState(initialFirstVisibleItemIndex = (currentIndex - 1).coerceAtLeast(0))
        val lastIndex by rememberUpdatedState(queue.lastIndex)
        var draggingIndex by remember { mutableStateOf<Int?>(null) }
        var dragOffsetY by remember { mutableFloatStateOf(0f) }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(MeloSpacing.xs),
        ) {
            itemsIndexed(queue, key = { index, item -> "q-${item.id}-$index" }) { index, item ->
                val isDragging = draggingIndex == index
                val dismissState = rememberSwipeToDismissBoxState(
                    confirmValueChange = { value ->
                        (value == SwipeToDismissBoxValue.EndToStart).also { if (it) actions.removeQueueItem(index) }
                    },
                )
                SwipeToDismissBox(
                    state = dismissState,
                    enableDismissFromStartToEnd = false,
                    modifier = Modifier.zIndex(if (isDragging) 1f else 0f),
                    backgroundContent = {
                        // Only while swiping: a dragged row would otherwise uncover it.
                        if (dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                            Box(
                                Modifier.fillMaxSize().clip(RoundedCornerShape(MeloRadius.lg))
                                    .background(palette.surfaceVariant).padding(horizontal = MeloSpacing.lg),
                                contentAlignment = Alignment.CenterEnd,
                            ) { Text("Remove", color = palette.error, style = MeloType.Button) }
                        }
                    },
                ) {
                    QueueRow(
                        item = item,
                        isCurrent = index == currentIndex,
                        isPlaying = player.isPlaying,
                        isDragging = isDragging,
                        modifier = Modifier
                            .offset { IntOffset(0, if (isDragging) dragOffsetY.roundToInt() else 0) }
                            .pointerInput(index) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        draggingIndex = index
                                        dragOffsetY = 0f
                                    },
                                    onDragEnd = {
                                        val rowPx = listState.layoutInfo.visibleItemsInfo
                                            .firstOrNull { it.index == index }?.size?.toFloat()
                                            ?: 64.dp.toPx()
                                        val step = rowPx + MeloSpacing.xs.toPx()
                                        val target = (index + (dragOffsetY / step).roundToInt()).coerceIn(0, lastIndex)
                                        if (target != index) actions.moveQueueItem(index, target)
                                        draggingIndex = null
                                        dragOffsetY = 0f
                                    },
                                    onDragCancel = {
                                        draggingIndex = null
                                        dragOffsetY = 0f
                                    },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        dragOffsetY += amount.y
                                    },
                                )
                            }
                            .semantics {
                                customActions = buildList {
                                    fun action(label: String, run: () -> Unit) = add(
                                        CustomAccessibilityAction(label) {
                                            run()
                                            true
                                        },
                                    )
                                    if (index > 0) action("Move up") { actions.moveQueueItem(index, index - 1) }
                                    if (index < queue.lastIndex) action("Move down") { actions.moveQueueItem(index, index + 1) }
                                    action("Remove from queue") { actions.removeQueueItem(index) }
                                }
                            },
                        onClick = {
                            actions.playQueueTrack(item)
                            onDismiss()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueRow(
    item: PlaybackTrack,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isDragging: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val palette = LocalMeloPalette.current
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 64.dp)
            .clip(RoundedCornerShape(MeloRadius.lg))
            .background(if (isDragging) palette.surfaceVariant else if (isCurrent) palette.surface else palette.background)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = MeloSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GeometricCover(
            index = item.id.hashCode().and(Int.MAX_VALUE),
            modifier = Modifier.size(46.dp),
            shape = RoundedCornerShape(MeloRadius.sm),
            artwork = item.artwork,
        )
        TitleAndSubtitle(
            item.title,
            item.artist,
            Modifier.weight(1f).padding(horizontal = MeloSpacing.md),
            subtitleMaxLines = 1,
        )
        if (isCurrent) {
            EqualizerBars(palette.accentText, isPlaying)
        } else if (item.durationMs > 0) {
            Text(formatTime(item.durationMs), color = palette.muted, style = MeloType.Caption)
        }
        MeloIcon(IconType.Grip, Modifier.padding(start = MeloSpacing.md).size(20.dp), palette.muted)
    }
}
