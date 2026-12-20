package com.clix.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Compact playback surface. A committed upward swipe opens Now Playing; a committed
 * horizontal swipe closes the mini-player and stops the active playback session.
 * Track changes remain on the explicit transport buttons.
 */
@Composable
internal fun ClixMiniPlayer(
    song: Song,
    isPlaying: Boolean,
    sourcePlaylistName: String?,
    progress: Float,
    onClick: () -> Unit,
    onSwipeUp: () -> Unit = onClick,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onHorizontalDismiss: (Int) -> Unit
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val offsetX = remember { Animatable(0f) }
    val offsetY = remember { Animatable(0f) }
    var horizontalGesture by remember { mutableStateOf<Boolean?>(null) }
    var dragging by remember { mutableStateOf(false) }
    var rawDragX by remember { mutableFloatStateOf(0f) }
    var rawDragY by remember { mutableFloatStateOf(0f) }
    var trackDirection by remember { mutableIntStateOf(1) }
    val latestOnClick by rememberUpdatedState(onClick)
    val latestOnSwipeUp by rememberUpdatedState(onSwipeUp)
    val latestOnPlayPause by rememberUpdatedState(onPlayPause)
    val latestOnNext by rememberUpdatedState(onNext)
    val latestOnPrevious by rememberUpdatedState(onPrevious)
    val latestOnDismiss by rememberUpdatedState(onHorizontalDismiss)
    val dismissSwipe = with(density) { 108.dp.toPx() }
    val verticalSwipe = with(density) { 82.dp.toPx() }
    val axisLockSlop = with(density) { 8.dp.toPx() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                val shownX = if (dragging) rawDragX else offsetX.value
                val shownY = if (dragging) rawDragY else offsetY.value
                translationX = shownX
                translationY = shownY
                val distance = maxOf(abs(shownX), abs(shownY))
                val fade = (1f - distance / 900f).coerceIn(0.82f, 1f)
                alpha = fade
            }
            .pointerInput(song.id) {
                val dragWidth = size.width.toFloat()
                val dragHeight = size.height.toFloat()
                detectDragGestures(
                    onDragStart = {
                        horizontalGesture = null
                        rawDragX = 0f
                        rawDragY = 0f
                        dragging = true
                    },
                    onDrag = { change, amount ->
                        change.consume()
                        if (horizontalGesture == null) {
                            rawDragX += amount.x
                            rawDragY += amount.y
                            if (abs(rawDragX) >= axisLockSlop || abs(rawDragY) >= axisLockSlop) {
                                horizontalGesture = abs(rawDragX) >= abs(rawDragY)
                                if (horizontalGesture == true) rawDragY = 0f else rawDragX = 0f
                            }
                        } else if (horizontalGesture == true) {
                            rawDragX = (rawDragX + amount.x).coerceIn(-dragWidth * 1.15f, dragWidth * 1.15f)
                        } else {
                            rawDragY = (rawDragY + amount.y).coerceIn(-dragHeight * 1.4f, dragHeight * 1.4f)
                        }
                    },
                    onDragEnd = {
                        val x = rawDragX
                        val y = rawDragY
                        val horizontal = horizontalGesture
                        horizontalGesture = null
                        scope.launch {
                            offsetX.snapTo(x)
                            offsetY.snapTo(y)
                            when {
                                horizontal == true && abs(x) >= dismissSwipe -> {
                                    val direction = if (x < 0f) -1 else 1
                                    offsetY.animateTo(0f, tween(100))
                                    offsetX.animateTo(
                                        if (direction < 0) -dragWidth else dragWidth,
                                        tween(190)
                                    )
                                    latestOnDismiss(direction)
                                }
                                horizontal == false && y <= -verticalSwipe -> {
                                    offsetX.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium))
                                    offsetY.animateTo(-dragHeight, tween(180))
                                    latestOnSwipeUp()
                                    offsetY.snapTo(0f)
                                }
                                else -> {
                                    launch {
                                        offsetX.animateTo(0f, spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMedium))
                                    }
                                    offsetY.animateTo(0f, spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMedium))
                                }
                            }
                            dragging = false
                            rawDragX = 0f
                            rawDragY = 0f
                        }
                    },
                    onDragCancel = {
                        horizontalGesture = null
                        scope.launch {
                            offsetX.snapTo(rawDragX)
                            offsetY.snapTo(rawDragY)
                            offsetX.animateTo(0f, spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMedium))
                            offsetY.animateTo(0f, spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMedium))
                            dragging = false
                            rawDragX = 0f
                            rawDragY = 0f
                        }
                    }
                )
            }
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = latestOnClick)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(20.dp)),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            tonalElevation = 2.dp,
            shadowElevation = 3.dp
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 7.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AnimatedContent(
                        targetState = song,
                        contentKey = { it.id },
                        transitionSpec = {
                            if (trackDirection >= 0) {
                                (slideInHorizontally(tween(205)) { it } + fadeIn(tween(150))) togetherWith
                                    (slideOutHorizontally(tween(165)) { -it } + fadeOut(tween(120)))
                            } else {
                                (slideInHorizontally(tween(205)) { -it } + fadeIn(tween(150))) togetherWith
                                    (slideOutHorizontally(tween(165)) { it } + fadeOut(tween(120)))
                            }
                        },
                        modifier = Modifier.weight(1f),
                        label = "MiniPlayerTrackContent"
                    ) { currentSong ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ResolvedSongArtwork(
                                song = currentSong,
                                modifier = Modifier.size(42.dp),
                                iconSize = 24.dp,
                                cornerRadius = 12.dp
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    currentSong.title,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    currentSong.artist,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!sourcePlaylistName.isNullOrBlank()) {
                                    Text(
                                        sourcePlaylistName,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                        fontSize = 9.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                    MiniPlayerControlButton(onClick = { trackDirection = -1; latestOnPrevious() }, description = "Previous song") {
                        Icon(Icons.Default.SkipPrevious, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(19.dp))
                    }
                    Surface(
                        onClick = latestOnPlayPause,
                        modifier = Modifier.size(36.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Crossfade(targetState = isPlaying, animationSpec = tween(140), label = "MiniPlayerPlayPause") { playing ->
                                Icon(
                                    if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (playing) "Pause" else "Play",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                    }
                    MiniPlayerControlButton(onClick = { trackDirection = 1; latestOnNext() }, description = "Next song") {
                        Icon(Icons.Default.SkipNext, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(19.dp))
                    }
                }
                Box(
                    Modifier.fillMaxWidth().height(2.dp)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.52f))
                ) {
                    Box(
                        Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).fillMaxHeight()
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniPlayerControlButton(
    onClick: () -> Unit,
    description: String,
    content: @Composable () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(32.dp).semantics { contentDescription = description },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.58f)
    ) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}
