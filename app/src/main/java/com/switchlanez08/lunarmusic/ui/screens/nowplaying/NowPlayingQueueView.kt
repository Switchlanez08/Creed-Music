package com.switchlanez08.lunarmusic.ui.screens.nowplaying

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.media3.common.Player
import com.switchlanez08.lunarmusic.PackableIcon
import com.switchlanez08.lunarmusic.PlayerManager
import com.switchlanez08.lunarmusic.PlayingTrack
import com.switchlanez08.lunarmusic.StaticOriginalImage
import java.util.UUID

@Suppress("unused")
@Composable
fun QueueContent(
    currentSongId: String?,
    currentTitle: String,
    currentArtist: String,
    currentArtUrl: String?,
    currentIsExplicit: Boolean,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    autoplayEnabled: Boolean,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleAutoplay: () -> Unit,
    onSongMenu: (id: String, title: String, artist: String, artUrl: String?, isExplicit: Boolean) -> Unit,
    scrollConnection: NestedScrollConnection,
    onAtTop: () -> Unit,
) {
    val listState = rememberLazyListState()
    val atTop by remember {
        derivedStateOf { (listState.firstVisibleItemIndex == 0) && (listState.firstVisibleItemScrollOffset == 0) }
    }
    LaunchedEffect(atTop) { if (atTop) onAtTop() }

    val queueList = PlayerManager.queue
    val currentIdx = remember(queueList, currentSongId) {
        queueList.indexOfFirst { (id) -> id.toString() == currentSongId }.coerceAtLeast(0)
    }
    val upNext = remember(queueList, currentIdx) {
        if ((queueList.isNotEmpty()) && (currentIdx + 1 < queueList.size)) {
            queueList.subList(currentIdx + 1, queueList.size)
        } else {
            emptyList()
        }
    }
    val historyList = NowPlayingHistory.items.asReversed()

    var draggingIdx by remember { mutableStateOf<Int?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val rowHeightPx = 68f

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = HPad, end = HPad, top = 8.dp, bottom = 120.dp),
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollConnection)
            .fadingEdges(top = 24.dp, bottom = 60.dp)
    ) {
        // ── Mode Pills: Shuffle · Repeat · Autoplay ──
        item(key = "mode_pills") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp)
            ) {
                TogglePill(
                    label = "Shuffle",
                    active = shuffleEnabled,
                    onClick = onToggleShuffle,
                    modifier = Modifier.weight(1f)
                ) { tint ->
                    PackableIcon(
                        iconKey = "playback_shuffle",
                        contentDescription = "Shuffle",
                        tint = tint,
                        fallbackVector = Icons.Filled.Shuffle,
                        modifier = Modifier.size(16.dp)
                    )
                }
                TogglePill(
                    label = if (repeatMode == Player.REPEAT_MODE_ONE) "Repeat 1" else "Repeat",
                    active = repeatMode != Player.REPEAT_MODE_OFF,
                    onClick = onCycleRepeat,
                    modifier = Modifier.weight(1f)
                ) { tint ->
                    PackableIcon(
                        iconKey = if (repeatMode == Player.REPEAT_MODE_ONE) "playback_repeat_one" else "playback_repeat_all",
                        contentDescription = "Repeat",
                        tint = tint,
                        fallbackVector = if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                        modifier = Modifier.size(16.dp)
                    )
                }
                TogglePill(
                    label = "Autoplay",
                    active = autoplayEnabled,
                    onClick = onToggleAutoplay,
                    modifier = Modifier.weight(1f)
                ) { tint ->
                    PackableIcon(
                        iconKey = "playback_autoplay",
                        contentDescription = "Autoplay",
                        tint = tint,
                        fallbackVector = Icons.AutoMirrored.Filled.PlaylistPlay,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // ── Now Playing ──
        item(key = "header_now_playing") {
            SectionHeader("Now Playing")
        }
        item(key = "current_song") {
            QueueSongRow(
                title = currentTitle,
                artist = currentArtist,
                artUrl = currentArtUrl,
                isExplicit = currentIsExplicit,
                isCurrent = true,
                onClick = { },
                onMenuClick = {
                    currentSongId?.let {
                        onSongMenu(it, currentTitle, currentArtist, currentArtUrl, currentIsExplicit)
                    }
                }
            )
        }

        // ── Up Next ──
        if (upNext.isNotEmpty()) {
            item(key = "header_up_next") {
                Spacer(modifier = Modifier.height(22.dp))
                SectionHeader("Up Next")
            }
            itemsIndexed(upNext, key = { idx, item -> "up_${item.id}_$idx" }) { idx, item ->
                val actualQueueIdx = currentIdx + 1 + idx
                val isDragging = draggingIdx == idx
                val artUrl = item.imageUrl
                val isExplicit = item.isExplicit
                QueueSongRow(
                    title = item.title,
                    artist = item.artist,
                    artUrl = artUrl,
                    isExplicit = isExplicit,
                    isCurrent = false,
                    trailingDrag = true,
                    dragOffsetY = if (isDragging) dragOffsetY else 0f,
                    isDragging = isDragging,
                    onDragStart = {
                        draggingIdx = idx
                        dragOffsetY = 0f
                    },
                    onDragDelta = { dy ->
                        dragOffsetY += dy
                        val steps = (dragOffsetY / rowHeightPx).toInt()
                        if (steps != 0) {
                            val targetIdx = (idx + steps).coerceIn(0, upNext.lastIndex)
                            if (targetIdx != idx) {
                                val targetQueueIdx = currentIdx + 1 + targetIdx
                                PlayerManager.moveQueueItem(actualQueueIdx, targetQueueIdx)
                                dragOffsetY -= steps * rowHeightPx
                                draggingIdx = targetIdx
                            }
                        }
                    },
                    onDragEnd = {
                        draggingIdx = null
                        dragOffsetY = 0f
                    },
                    onClick = { PlayerManager.playTracks(queueList, actualQueueIdx) },
                    onMenuClick = { onSongMenu(item.id.toString(), item.title, item.artist, artUrl, isExplicit) }
                )
            }
        }

        // ── History ──
        if (historyList.isNotEmpty()) {
            item(key = "header_history") {
                Spacer(modifier = Modifier.height(22.dp))
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SectionHeader("History")
                    Text(
                        text = "Clear",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SoftInk,
                        modifier = Modifier
                            .padding(bottom = 8.dp)
                            .clickable { NowPlayingHistory.clear() }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            itemsIndexed(historyList, key = { idx, (id) -> "hist_${id}_$idx" }) { _, item ->
                QueueSongRow(
                    title = item.title,
                    artist = item.artist,
                    artUrl = item.imageUrl,
                    isExplicit = item.isExplicit,
                    isCurrent = false,
                    onClick = {
                        val idx = queueList.indexOfFirst { (id) -> id.toString() == item.id }
                        if (idx >= 0) {
                            PlayerManager.playTracks(queueList, idx)
                        } else {
                            runCatching { UUID.fromString(item.id) }.getOrNull()?.let { uuid ->
                                val historyTrack = PlayingTrack(
                                    id = uuid,
                                    title = item.title,
                                    artist = item.artist,
                                    albumTitle = "History",
                                    imageUrl = item.imageUrl,
                                    isExplicit = item.isExplicit
                                )
                                PlayerManager.playTracks(listOf(historyTrack), 0)
                            }
                        }
                    },
                    onMenuClick = { onSongMenu(item.id, item.title, item.artist, item.imageUrl, item.isExplicit) }
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold,
        color = SoftInk,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}

@Composable
private fun QueueSongRow(
    title: String,
    artist: String,
    artUrl: String?,
    isExplicit: Boolean,
    isCurrent: Boolean,
    trailingDrag: Boolean = false,
    dragOffsetY: Float = 0f,
    isDragging: Boolean = false,
    onDragStart: () -> Unit = {},
    onDragDelta: (Float) -> Unit = {},
    onDragEnd: () -> Unit = {},
    onClick: () -> Unit,
    onMenuClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(if (isDragging) 10f else 0f)
            .graphicsLayer {
                translationY = dragOffsetY
                scaleX = if (isDragging) 1.03f else 1f
                scaleY = if (isDragging) 1.03f else 1f
            }
            .clip(RoundedCornerShape(10.dp))
            .background(if (isDragging) Ink.copy(alpha = 0.14f) else if (isCurrent) Ink.copy(alpha = 0.08f) else Color.Transparent)
            .clickable(enabled = !isCurrent, onClick = onClick)
            .padding(vertical = 7.dp, horizontal = 4.dp)
    ) {
        StaticOriginalImage(
            imageUrl = artUrl,
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(Ink.copy(alpha = 0.08f))
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                    color = Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isExplicit) {
                    Spacer(modifier = Modifier.width(5.dp))
                    ExplicitBadge()
                }
            }
            Text(
                text = artist,
                fontSize = 13.sp,
                color = SoftInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onMenuClick)
        ) {
            PackableIcon(
                iconKey = "action_more",
                contentDescription = "More options",
                tint = SoftInk,
                fallbackVector = Icons.Filled.MoreHoriz,
                modifier = Modifier.size(18.dp)
            )
        }
        if (trailingDrag) {
            Spacer(modifier = Modifier.width(4.dp))
            ReorderHandle(
                onDragStart = onDragStart,
                onDragDelta = onDragDelta,
                onDragEnd = onDragEnd
            )
        }
    }
}

@Composable
private fun TogglePill(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable (Color) -> Unit
) {
    val bg = if (active) Ink else PillBg
    val fg = if (active) ScreenBackground else Ink
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .height(PillHeight)
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .pointerInput(onClick) { detectTapGestures { onClick() } }
            .padding(horizontal = 10.dp)
    ) {
        icon(fg)
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ReorderHandle(
    onDragStart: () -> Unit,
    onDragDelta: (Float) -> Unit,
    onDragEnd: () -> Unit
) {
    val currentDragStart by rememberUpdatedState(onDragStart)
    val currentDragDelta by rememberUpdatedState(onDragDelta)
    val currentDragEnd by rememberUpdatedState(onDragEnd)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { currentDragStart() },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        currentDragDelta(dragAmount.y)
                    },
                    onDragEnd = { currentDragEnd() },
                    onDragCancel = { currentDragEnd() }
                )
            }
    ) {
        PackableIcon(
            iconKey = "action_drag_handle",
            contentDescription = "Reorder",
            tint = FaintInk,
            fallbackVector = Icons.Filled.DragHandle,
            modifier = Modifier.size(18.dp)
        )
    }
}
