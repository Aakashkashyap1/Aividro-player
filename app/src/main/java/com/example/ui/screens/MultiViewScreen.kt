package com.example.ui.screens

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.MediaItemEntity
import com.example.player.MediaPlayerHelper
import com.example.ui.MultiViewSlot
import com.example.ui.components.FormatBadge
import com.example.ui.components.LivePulseDot

@Composable
fun MultiViewScreen(
    allMedia: List<MediaItemEntity>,
    slots: List<MultiViewSlot>,
    layoutCount: Int,
    preferRtspTcp: Boolean,
    onLayoutChange: (Int) -> Unit,
    onAssignSlot: (Int, Long) -> Unit,
    onToggleMute: (Int) -> Unit,
    onOpenFullscreen: (MediaItemEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var pickingSlotIndex by remember { mutableStateOf<Int?>(null) }
    val visibleSlots = slots.take(layoutCount)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Multi-View Wall",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Play multiple CCTV & videos simultaneously",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(1 to "1×1", 2 to "1×2", 4 to "2×2").forEach { (count, label) ->
                    FilterChip(
                        selected = layoutCount == count,
                        onClick = { onLayoutChange(count) },
                        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("multiview_layout_$count")
                    )
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (layoutCount) {
                1 -> {
                    MultiViewFeedTile(
                        slot = visibleSlots[0],
                        media = allMedia.firstOrNull { it.id == visibleSlots[0].mediaId },
                        preferRtspTcp = preferRtspTcp,
                        onToggleMute = { onToggleMute(0) },
                        onSwapClick = { pickingSlotIndex = 0 },
                        onExpandClick = { media -> onOpenFullscreen(media) },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                2 -> {
                    visibleSlots.forEach { slot ->
                        MultiViewFeedTile(
                            slot = slot,
                            media = allMedia.firstOrNull { it.id == slot.mediaId },
                            preferRtspTcp = preferRtspTcp,
                            onToggleMute = { onToggleMute(slot.slotIndex) },
                            onSwapClick = { pickingSlotIndex = slot.slotIndex },
                            onExpandClick = { media -> onOpenFullscreen(media) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    }
                }
                else -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        visibleSlots.take(2).forEach { slot ->
                            MultiViewFeedTile(
                                slot = slot,
                                media = allMedia.firstOrNull { it.id == slot.mediaId },
                                preferRtspTcp = preferRtspTcp,
                                onToggleMute = { onToggleMute(slot.slotIndex) },
                                onSwapClick = { pickingSlotIndex = slot.slotIndex },
                                onExpandClick = { media -> onOpenFullscreen(media) },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        visibleSlots.drop(2).take(2).forEach { slot ->
                            MultiViewFeedTile(
                                slot = slot,
                                media = allMedia.firstOrNull { it.id == slot.mediaId },
                                preferRtspTcp = preferRtspTcp,
                                onToggleMute = { onToggleMute(slot.slotIndex) },
                                onSwapClick = { pickingSlotIndex = slot.slotIndex },
                                onExpandClick = { media -> onOpenFullscreen(media) },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                            )
                        }
                    }
                }
            }
        }
    }

    pickingSlotIndex?.let { slotIdx ->
        AlertDialog(
            onDismissRequest = { pickingSlotIndex = null },
            title = { Text("Assign Feed to Camera Slot ${slotIdx + 1}") },
            text = {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    modifier = Modifier.height(320.dp)
                ) {
                    items(allMedia, key = { it.id }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable {
                                    onAssignSlot(slotIdx, item.id)
                                    pickingSlotIndex = null
                                }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FormatBadge(format = item.format, isLive = item.isLiveStream)
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pickingSlotIndex = null }) { Text("Close") }
            }
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun MultiViewFeedTile(
    slot: MultiViewSlot,
    media: MediaItemEntity?,
    preferRtspTcp: Boolean,
    onToggleMute: () -> Unit,
    onSwapClick: () -> Unit,
    onExpandClick: (MediaItemEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isBuffering by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var retryCounter by remember { mutableIntStateOf(0) }

    val player = remember(slot.slotIndex) {
        MediaPlayerHelper.buildPlayer(context, lowLatencyMode = true)
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    errorMsg = null
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                errorMsg = media?.let { MediaPlayerHelper.explainPlaybackError(error, it) }
                    ?: "Stream playback error"
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(media?.id, media?.playbackUri, preferRtspTcp, retryCounter) {
        if (media != null) {
            errorMsg = null
            isBuffering = true
            MediaPlayerHelper.prepareMedia(
                player = player,
                item = media,
                preferRtspTcp = preferRtspTcp,
                autoPlay = true
            )
            player.volume = if (slot.isMuted) 0f else 1f
        } else {
            player.stop()
            player.clearMediaItems()
            isBuffering = false
        }
    }

    LaunchedEffect(slot.isMuted) {
        player.volume = if (slot.isMuted) 0f else 1f
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
    ) {
        if (media == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(onClick = onSwapClick)
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "Assign stream",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Slot ${slot.slotIndex + 1} · Tap to add",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        this.player = player
                    }
                },
                update = { view ->
                    if (view.player !== player) {
                        view.player = player
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // Top HUD bar
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.65f))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LivePulseDot(
                    sizeDp = 6,
                    color = if (errorMsg != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
                )
                Text(
                    text = "CH ${slot.slotIndex + 1} · ${media.format.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            if (isBuffering && errorMsg == null) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(26.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            errorMsg?.let { message ->
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background.copy(alpha = 0.86f))
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    IconButton(onClick = { retryCounter++ }) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Retry stream",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Bottom quick action bar (48dp touch targets preserved)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.72f)),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onToggleMute) {
                    Icon(
                        imageVector = if (slot.isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = if (slot.isMuted) "Unmute channel" else "Mute channel",
                        tint = if (slot.isMuted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onSwapClick) {
                    Icon(
                        imageVector = Icons.Filled.SwapHoriz,
                        contentDescription = "Change feed",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = { onExpandClick(media) }) {
                    Icon(
                        imageVector = Icons.Filled.OpenInFull,
                        contentDescription = "Open fullscreen with AI translate",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
