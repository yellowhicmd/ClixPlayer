package com.clix.player

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.Piano
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.foundation.shape.CutCornerShape
import androidx.activity.compose.BackHandler
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

// A playlist stores stable MediaStore IDs, never list positions.
data class MusicPlaylist(
    val id: String,
    val name: String,
    val songIds: List<Long>,
    val coverImageUri: String? = null,
    val coverColorArgb: Int? = null,
    val coverIconName: String = "MusicNote",
    val coverShapeType: String = "Rounded"
)

data class QueueEntry(val index: Int, val song: Song?, val title: String, val artist: String, val isCurrent: Boolean, val stableKey: String)

object PlaylistStore {
    fun encode(playlists: List<MusicPlaylist>): String {
        val root = JSONArray()
        playlists.forEach { playlist ->
            val item = JSONObject()
            item.put("id", playlist.id)
            item.put("name", playlist.name)
            val ids = JSONArray()
            playlist.songIds.forEach { ids.put(it) }
            item.put("songIds", ids)
            item.put("coverImageUri", playlist.coverImageUri)
            if (playlist.coverColorArgb != null) item.put("coverColorArgb", playlist.coverColorArgb)
            item.put("coverIconName", playlist.coverIconName)
            item.put("coverShapeType", playlist.coverShapeType)
            root.put(item)
        }
        return root.toString()
    }

    fun decode(raw: String?): List<MusicPlaylist> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val root = JSONArray(raw)
            buildList {
                for (i in 0 until root.length()) {
                    val item = root.getJSONObject(i)
                    val ids = item.optJSONArray("songIds") ?: JSONArray()
                    val songIds = buildList {
                        for (j in 0 until ids.length()) add(ids.getLong(j))
                    }
                    val coverUri = item.optString("coverImageUri").takeIf { it.isNotBlank() && it != "null" }
                    val coverColor = if (item.has("coverColorArgb") && !item.isNull("coverColorArgb")) item.optInt("coverColorArgb") else null
                    add(MusicPlaylist(
                        item.optString("id"), item.optString("name"), songIds,
                        coverUri, coverColor,
                        item.optString("coverIconName", "MusicNote"),
                        item.optString("coverShapeType", "Rounded")
                    ))
                }
            }
        } catch (_: Exception) { emptyList() }
    }
}

@Composable
fun SearchField(value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        placeholder = { Text("Search songs, artists, or albums") },
        leadingIcon = { Icon(Icons.Default.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        shape = RoundedCornerShape(14.dp)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueBottomSheet(
    songs: List<Song>,
    player: MediaController?,
    onDismiss: () -> Unit,
    onOpenSongActions: (Song) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val queueListState = rememberLazyListState()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var entries by remember { mutableStateOf<List<QueueEntry>>(emptyList()) }
    var reorderPreviewEntries by remember { mutableStateOf<List<QueueEntry>?>(null) }
    var repeatMode by remember(player) { mutableIntStateOf(player?.repeatMode ?: Player.REPEAT_MODE_OFF) }
    var shuffleEnabled by remember(player) { mutableStateOf(player?.shuffleModeEnabled ?: false) }
    var historyVisible by remember { mutableStateOf(false) }
    var showRepeatMenu by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingRemovedItem by remember { mutableStateOf<Pair<Int, MediaItem>?>(null) }
    var undoSnackbarJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val songByMediaId = remember(songs) { songs.associateBy { it.id.toString() } }
    val context = LocalContext.current
    val showQueueHistory = remember { context.getSharedPreferences("clix_player_settings", android.content.Context.MODE_PRIVATE).getBoolean("show_queue_history", false) }
    val historySongs = remember(songs, showQueueHistory) {
        if (!showQueueHistory) emptyList() else {
            val raw = context.getSharedPreferences("clix_player_settings", android.content.Context.MODE_PRIVATE).getString("queue_history", "[]") ?: "[]"
            val ids = try {
                val json = JSONArray(raw)
                buildList { for (i in 0 until json.length()) json.optString(i).toLongOrNull()?.let { add(it) } }
            } catch (_: Exception) { emptyList() }
            ids.mapNotNull { id -> songByMediaId[id.toString()] }.distinctBy { it.id }.take(15)
        }
    }

    fun readQueue(): List<QueueEntry> {
        val p = player ?: return emptyList()
        val occurrences = mutableMapOf<String, Int>()
        return (0 until p.mediaItemCount).map { index ->
            val item = p.getMediaItemAt(index)
            val song = songByMediaId[item.mediaId]
            val occurrence = occurrences[item.mediaId] ?: 0
            occurrences[item.mediaId] = occurrence + 1
            QueueEntry(
                index = index,
                song = song,
                title = item.mediaMetadata.title?.toString() ?: song?.title ?: "Unknown track",
                artist = item.mediaMetadata.artist?.toString() ?: song?.artist ?: "Unknown artist",
                isCurrent = index == p.currentMediaItemIndex,
                stableKey = "${item.mediaId}#$occurrence"
            )
        }
    }

    // Queue state is event-driven rather than polled. This avoids rebuilding the
    // whole queue every 180 ms while the user is simply reading or scrolling it.
    DisposableEffect(player, songs) {
        if (player == null) return@DisposableEffect onDispose { }

        val listener = object : Player.Listener {
            private fun refresh() {
                if (reorderPreviewEntries == null) entries = readQueue()
                repeatMode = player.repeatMode
                shuffleEnabled = player.shuffleModeEnabled
            }

            override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) = refresh()
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = refresh()
            override fun onRepeatModeChanged(mode: Int) { repeatMode = mode }
            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) { shuffleEnabled = shuffleModeEnabled }
        }

        entries = readQueue()
        repeatMode = player.repeatMode
        shuffleEnabled = player.shuffleModeEnabled
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    val displayEntries = reorderPreviewEntries ?: entries
    val currentDisplayIndex = displayEntries.indexOfFirst { it.isCurrent }

    fun clearPreview() {
        reorderPreviewEntries = null
    }

    fun actualIndexForStableKey(stableKey: String): Int {
        val p = player ?: return -1
        val occurrences = mutableMapOf<String, Int>()
        for (index in 0 until p.mediaItemCount) {
            val id = p.getMediaItemAt(index).mediaId
            val occurrence = occurrences[id] ?: 0
            occurrences[id] = occurrence + 1
            if ("$id#$occurrence" == stableKey) return index
        }
        return -1
    }

    fun commitPreview() {
        val preview = reorderPreviewEntries ?: return
        val p = player ?: run { clearPreview(); return }
        val currentIndex = p.currentMediaItemIndex
        if (currentIndex < 0) { clearPreview(); return }

        val previewCurrentIndex = preview.indexOfFirst { it.isCurrent }
        if (previewCurrentIndex < 0) { clearPreview(); return }

        // Only upcoming tracks are reordered. The current track and history stay locked.
        val desiredKeys = preview.drop(previewCurrentIndex + 1).map { it.stableKey }
        val firstUpcoming = currentIndex + 1

        fun currentStableKeys(): List<String> {
            val occurrences = mutableMapOf<String, Int>()
            return (0 until p.mediaItemCount).map { index ->
                val id = p.getMediaItemAt(index).mediaId
                val occurrence = occurrences[id] ?: 0
                occurrences[id] = occurrence + 1
                "$id#$occurrence"
            }
        }

        desiredKeys.forEachIndexed { offset, key ->
            val targetIndex = firstUpcoming + offset
            if (targetIndex >= p.mediaItemCount) return@forEachIndexed
            val fromIndex = currentStableKeys().indexOf(key)
            if (fromIndex >= 0 && fromIndex != targetIndex) {
                p.moveMediaItem(fromIndex, targetIndex)
            }
        }

        entries = readQueue()
        clearPreview()
    }

    fun removeQueueItem(index: Int) {
        val p = player ?: return
        if (index !in 0 until p.mediaItemCount || index == p.currentMediaItemIndex) return
        val removedItem = p.getMediaItemAt(index)
        p.removeMediaItem(index)
        pendingRemovedItem = index to removedItem
        clearPreview()
        entries = readQueue()
        undoSnackbarJob?.cancel()
        undoSnackbarJob = scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = "Removed from queue",
                actionLabel = "Undo",
                withDismissAction = true,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                pendingRemovedItem?.let { (originalIndex, item) ->
                    p.addMediaItem(originalIndex.coerceIn(0, p.mediaItemCount), item)
                    entries = readQueue()
                }
            }
            pendingRemovedItem = null
        }
    }

    val reorderableState = rememberReorderableLazyListState(queueListState) { from, to ->
        val list = (reorderPreviewEntries ?: entries).toMutableList()
        val currentIndex = list.indexOfFirst { it.isCurrent }
        // History rows are non-reorderable items placed before the queue. Convert
        // LazyColumn's absolute positions back to queue-local indices before moving.
        val historyOffset = if (showQueueHistory && historyVisible) maxOf(historySongs.size, 1) + 2 else 0
        val fromIndex = from.index - historyOffset
        val toIndex = to.index - historyOffset

        // Current and already-played tracks are locked. Every upcoming item,
        // including the first upcoming item, may move to another upcoming slot.
        if (currentIndex < 0 || fromIndex <= currentIndex || toIndex <= currentIndex) {
            return@rememberReorderableLazyListState
        }
        if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) {
            return@rememberReorderableLazyListState
        }

        list.add(toIndex, list.removeAt(fromIndex))
        reorderPreviewEntries = list
    }

    val isDragging by remember { derivedStateOf { reorderableState.isAnyItemDragging } }

    // Locate the current song only when the sheet opens or playback actually
    // advances. Scrolling the queue itself must never trigger an auto-scroll loop.
    LaunchedEffect(displayEntries.firstOrNull { it.isCurrent }?.stableKey) {
        if (!historyVisible && currentDisplayIndex >= 0 && currentDisplayIndex < displayEntries.size && !isDragging) {
            val first = queueListState.firstVisibleItemIndex
            val last = queueListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: first
            if (currentDisplayIndex !in first..last) {
                if (kotlin.math.abs(currentDisplayIndex - first) > 20) {
                    queueListState.scrollToItem(currentDisplayIndex)
                } else {
                    queueListState.animateScrollToItem(currentDisplayIndex)
                }
            }
        }
    }

    LaunchedEffect(historyVisible) {
        if (showQueueHistory && historyVisible) {
            queueListState.scrollToItem(0)
        } else if (currentDisplayIndex >= 0 && currentDisplayIndex < displayEntries.size) {
            queueListState.scrollToItem(currentDisplayIndex)
        }
    }

    ModalBottomSheet(
        onDismissRequest = { clearPreview(); onDismiss() },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Next up", fontSize = 25.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Text("${displayEntries.size} tracks lined up", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                }
                IconButton(onClick = {
                    val p = player ?: return@IconButton
                    val firstUpcoming = p.currentMediaItemIndex + 1
                    if (firstUpcoming >= 0 && p.mediaItemCount - firstUpcoming > 1) {
                        val shuffled = (firstUpcoming until p.mediaItemCount).map { p.getMediaItemAt(it) }.shuffled()
                        p.removeMediaItems(firstUpcoming, p.mediaItemCount)
                        p.addMediaItems(firstUpcoming, shuffled)
                        p.shuffleModeEnabled = false
                    }
                }) {
                    Icon(Icons.Default.Shuffle, contentDescription = "Shuffle upcoming songs", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Box {
                    IconButton(onClick = { showRepeatMenu = true }) {
                        Icon(
                            if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                            contentDescription = "Repeat options",
                            tint = if (repeatMode == Player.REPEAT_MODE_OFF) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                        )
                    }
                    DropdownMenu(
                        expanded = showRepeatMenu,
                        onDismissRequest = { showRepeatMenu = false },
                        modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surface)
                    ) {
                        listOf(
                            Triple(Player.REPEAT_MODE_OFF, "Repeat off", Icons.Default.Repeat),
                            Triple(Player.REPEAT_MODE_ALL, "Repeat all", Icons.Default.QueueMusic),
                            Triple(Player.REPEAT_MODE_ONE, "Repeat current", Icons.Default.RepeatOne)
                        ).forEach { (mode, label, icon) ->
                            DropdownMenuItem(
                                text = { Text(label, color = MaterialTheme.colorScheme.onSurface) },
                                leadingIcon = {
                                    Icon(icon, contentDescription = null, tint = if (repeatMode == mode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                                },
                                trailingIcon = {
                                    if (repeatMode == mode) {
                                        Image(
                                            painter = painterResource(R.drawable.clix_tick_mark),
                                            contentDescription = "Selected",
                                            modifier = Modifier.size(23.dp),
                                            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.primary)
                                        )
                                    }
                                },
                                onClick = {
                                    player?.repeatMode = mode
                                    repeatMode = mode
                                    showRepeatMenu = false
                                }
                            )
                        }
                    }
                }
                IconButton(onClick = {
                    if (currentDisplayIndex >= 0) {
                        val historyOffset = if (showQueueHistory && historyVisible) maxOf(historySongs.size, 1) + 2 else 0
                        scope.launch { queueListState.animateScrollToItem(currentDisplayIndex + historyOffset) }
                    }
                }) {
                    Icon(
                        Icons.Default.MyLocation,
                        contentDescription = "Locate now playing",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (showQueueHistory) {
                    IconButton(onClick = { historyVisible = !historyVisible }) {
                        Icon(
                            Icons.Default.History,
                            contentDescription = if (historyVisible) "Hide queue history" else "Show queue history",
                            tint = if (historyVisible) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))

            val showHistoryList = showQueueHistory && historyVisible
            if (displayEntries.isEmpty() && (!showHistoryList || historySongs.isEmpty())) {
                Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                    Text(
                        if (showHistoryList) "No recently played songs yet" else "Your queue is empty",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (displayEntries.isNotEmpty() || (showHistoryList && historySongs.isNotEmpty())) {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    state = queueListState,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 26.dp)
                ) {
                    if (showHistoryList) {
                        item(key = "history-header") {
                            Column(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 2.dp)) {
                                Text("History", color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Text("Recently played", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                            }
                        }
                        if (historySongs.isEmpty()) {
                            item(key = "history-empty") {
                                Text("No recently played songs yet", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(vertical = 10.dp))
                            }
                        }
                        itemsIndexed(historySongs, key = { _, song -> "history-${song.id}" }) { _, song ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
                                    Text(song.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                }
                            }
                        }
                        item(key = "history-divider") { Spacer(Modifier.height(4.dp)) }
                    }
                    itemsIndexed(
                        displayEntries,
                        key = { _, entry -> entry.stableKey },
                        contentType = { _, _ -> "queue_song" }
                    ) { displayIndex, entry ->
                        val stableId = entry.stableKey
                        val canReorder = currentDisplayIndex >= 0 && displayIndex > currentDisplayIndex
                        val canRemove = canReorder
                        var swipeOffset by remember(stableId) { mutableFloatStateOf(0f) }
                        var isRemoving by remember(stableId) { mutableStateOf(false) }
                        val animatedSwipe by androidx.compose.animation.core.animateFloatAsState(
                            targetValue = swipeOffset,
                            animationSpec = tween(150),
                            label = "QueueSwipe"
                        )
                        val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }

                        ReorderableItem(
                            reorderableState,
                            key = stableId,
                            enabled = canReorder,
                            animateItemModifier = Modifier.animateItem(
                                fadeInSpec = tween(120),
                                fadeOutSpec = tween(100),
                                placementSpec = spring(
                                    dampingRatio = 0.82f,
                                    stiffness = 500f
                                )
                            )
                        ) { isItemDragging ->
                            val reorderScope = this
                            Box(Modifier.fillMaxWidth().heightIn(min = 70.dp)) {
                                // Gmail-style swipe action: the action is behind the
                                // card and is revealed only while the card moves left.
                                Row(
                                    Modifier
                                        .matchParentSize()
                                        .padding(horizontal = 12.dp)
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(MaterialTheme.colorScheme.errorContainer),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Remove",
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(end = 22.dp)
                                    )
                                }

                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp)
                                        .graphicsLayer { translationX = animatedSwipe }
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (canReorder) {
                                        IconButton(
                                            onClick = {},
                                            modifier = with(reorderScope) {
                                                Modifier.longPressDraggableHandle(
                                                    interactionSource = interactionSource,
                                                    onDragStopped = { commitPreview() }
                                                )
                                            }
                                        ) {
                                            Icon(
                                                Icons.Default.DragIndicator,
                                                contentDescription = "Reorder song",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    } else if (entry.isCurrent) {
                                        Icon(
                                            Icons.Default.PlayArrow,
                                            contentDescription = "Now playing",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(start = 8.dp, end = 12.dp).size(24.dp)
                                        )
                                    } else {
                                        Spacer(Modifier.width(44.dp))
                                    }

                                    Row(
                                        Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(18.dp))
                                            .clickable(
                                                enabled = !isRemoving && !isItemDragging,
                                                interactionSource = interactionSource,
                                                indication = null
                                            ) {
                                                val index = actualIndexForStableKey(stableId)
                                                if (index >= 0) {
                                                    player?.seekTo(index, 0L)
                                                    player?.play()
                                                }
                                            }
                                            .then(
                                                if (canRemove && !isItemDragging) Modifier.pointerInput(stableId) {
                                                    detectHorizontalDragGestures(
                                                        onHorizontalDrag = { change, amount ->
                                                            if (amount < 0f || swipeOffset < 0f) {
                                                                change.consume()
                                                                swipeOffset = (swipeOffset + amount).coerceIn(-size.width.toFloat(), 0f)
                                                            }
                                                        },
                                                        onDragEnd = {
                                                            if (swipeOffset < -size.width * 0.34f && !isRemoving) {
                                                                isRemoving = true
                                                                swipeOffset = -size.width.toFloat()
                                                                scope.launch {
                                                                    delay(160)
                                                                    val indexNow = actualIndexForStableKey(stableId)
                                                                    if (indexNow >= 0 && indexNow != player?.currentMediaItemIndex) {
                                                                        removeQueueItem(indexNow)
                                                                    }
                                                                    swipeOffset = 0f
                                                                    isRemoving = false
                                                                }
                                                            } else {
                                                                swipeOffset = 0f
                                                            }
                                                        },
                                                        onDragCancel = { swipeOffset = 0f }
                                                    )
                                                } else Modifier
                                            )
                                            .padding(horizontal = 4.dp, vertical = 13.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (entry.song != null) {
                                            ResolvedSongArtwork(
                                                song = entry.song,
                                                modifier = Modifier.size(44.dp),
                                                iconSize = 24.dp,
                                                cornerRadius = 11.dp,
                                                circular = entry.isCurrent
                                            )
                                        } else {
                                            val artworkShape = if (entry.isCurrent) {
                                                androidx.compose.foundation.shape.CircleShape
                                            } else {
                                                RoundedCornerShape(11.dp)
                                            }
                                            Box(
                                                Modifier.size(44.dp)
                                                    .clip(artworkShape)
                                                    .background(MaterialTheme.colorScheme.surface)
                                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, artworkShape),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    Icons.Default.MusicNote,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(24.dp)
                                                )
                                            }
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                entry.title,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                fontWeight = if (entry.isCurrent) FontWeight.Bold else FontWeight.Medium
                                            )
                                            Text(
                                                if (entry.isCurrent) "NOW PLAYING" else entry.artist,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                fontSize = 12.sp,
                                                fontWeight = if (entry.isCurrent) FontWeight.Bold else FontWeight.Normal,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    entry.song?.let { queueSong ->
                                        IconButton(
                                            onClick = { onOpenSongActions(queueSong) },
                                            enabled = !isItemDragging
                                        ) {
                                            Icon(Icons.Default.MoreVert, contentDescription = "${queueSong.title} options", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    if (canRemove) {
                                        IconButton(
                                            onClick = {
                                                val index = actualIndexForStableKey(stableId)
                                                if (index >= 0) removeQueueItem(index)
                                            },
                                            enabled = !isItemDragging
                                        ) {
                                            Icon(
                                                Icons.Default.RemoveCircleOutline,
                                                contentDescription = "Remove from queue",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    } else {
                                        Spacer(Modifier.width(48.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            SnackbarHost(hostState = snackbarHostState)
        }
    }
}

@Composable
fun PlaylistCover(
    playlist: MusicPlaylist,
    songs: List<Song>,
    modifier: Modifier = Modifier,
    resolveEmbeddedArtwork: Boolean = false,
    songsById: Map<Long, Song>? = null
) {
    val shape: androidx.compose.ui.graphics.Shape = when (playlist.coverShapeType) {
        "Circle" -> androidx.compose.foundation.shape.CircleShape
        "Square" -> RoundedCornerShape(4.dp)
        "Cut" -> androidx.compose.foundation.shape.CutCornerShape(18.dp)
        else -> RoundedCornerShape(22.dp)
    }
    val coverSongs = remember(playlist.songIds, songs, songsById) {
        val lookup = songsById ?: songs.associateBy { it.id }
        playlist.songIds.take(4).mapNotNull { id -> lookup[id] }
    }
    Box(modifier.clip(shape).background(
        playlist.coverColorArgb?.let { Color(it) } ?: MaterialTheme.colorScheme.surfaceVariant
    )) {
        when {
            !playlist.coverImageUri.isNullOrBlank() -> SongArtwork(playlist.coverImageUri, Modifier.fillMaxSize())
            playlist.coverColorArgb != null -> {
                val icon = when (playlist.coverIconName) {
                    "Headphones" -> Icons.Default.Headphones
                    "Album" -> Icons.Default.Album
                    "Mic" -> Icons.Default.Mic
                    "Speaker" -> Icons.Default.Speaker
                    "Favorite" -> Icons.Default.Favorite
                    "Queue" -> Icons.Default.QueueMusic
                    "Piano" -> Icons.Default.Piano
                    else -> Icons.Default.MusicNote
                }
                Icon(icon, contentDescription = null, tint = Color.White.copy(alpha = 0.94f), modifier = Modifier.fillMaxSize().padding(8.dp))
            }
            coverSongs.isNotEmpty() -> {
                Column(Modifier.fillMaxSize()) {
                    Row(Modifier.weight(1f)) {
                        PlaylistCoverTile(coverSongs.getOrNull(0), resolveEmbeddedArtwork, Modifier.weight(1f).fillMaxHeight())
                        PlaylistCoverTile(coverSongs.getOrNull(1), resolveEmbeddedArtwork, Modifier.weight(1f).fillMaxHeight())
                    }
                    Row(Modifier.weight(1f)) {
                        PlaylistCoverTile(coverSongs.getOrNull(2), resolveEmbeddedArtwork, Modifier.weight(1f).fillMaxHeight())
                        PlaylistCoverTile(coverSongs.getOrNull(3), resolveEmbeddedArtwork, Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
            else -> Icon(Icons.Default.QueueMusic, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxSize().padding(8.dp))
        }
    }
}

@Composable
private fun PlaylistCoverTile(
    song: Song?,
    resolveEmbeddedArtwork: Boolean,
    modifier: Modifier = Modifier
) {
    if (song == null) {
        Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant))
    } else if (resolveEmbeddedArtwork) {
        ResolvedSongArtwork(
            song = song,
            modifier = modifier,
            iconSize = 22.dp,
            cornerRadius = 0.dp,
            showBorder = false
        )
    } else {
        SongArtwork(
            artworkUri = song.artworkUri,
            modifier = modifier,
            cornerRadius = 0.dp,
            showBorder = false
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistScreen(
    songs: List<Song>,
    playlists: List<MusicPlaylist>,
    currentSong: Song?,
    isPlaying: Boolean,
    selectedPlaylistId: String?,
    onSelectedPlaylistChange: (String?) -> Unit,
    onSave: (List<MusicPlaylist>) -> Unit,
    onPlay: (MusicPlaylist) -> Unit,
    onShuffle: (MusicPlaylist) -> Unit,
    onPlaySong: (MusicPlaylist, Song) -> Unit,
    onBack: () -> Unit,
    backHandlerEnabled: Boolean = true,
    onAddToQueue: (Song) -> Unit = {},
    favoriteIds: Set<Long> = emptySet(),
    onToggleFavorite: (Song) -> Unit = {},
    onOpenSongActions: ((Song, () -> Unit) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentPlaylist = playlists.firstOrNull { it.id == selectedPlaylistId }
    // One shared O(n) index serves playlist detail, cover collages and play actions.
    // URI/title indexes are only needed when the user explicitly imports an M3U file,
    // so defer their O(n) construction until that action is used.
    val songsById = remember(songs) { songs.associateBy { it.id } }
    val songsByUri = remember(songs) {
        lazy(LazyThreadSafetyMode.NONE) { songs.associateBy { it.uri.toString() } }
    }
    val songsByTitle = remember(songs) {
        lazy(LazyThreadSafetyMode.NONE) { songs.associateBy { it.title.trim().lowercase() } }
    }
    var editingPlaylistId by remember { mutableStateOf<String?>(null) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showAddSongs by remember { mutableStateOf(false) }
    var showOptions by remember { mutableStateOf(false) }
    var playlistCardMenuId by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showCreateDeleteConfirm by remember { mutableStateOf(false) }
    var songMenuId by remember { mutableStateOf<Long?>(null) }
    var editName by remember { mutableStateOf("") }
    var editCoverImageUri by remember { mutableStateOf<String?>(null) }
    var editCoverColorArgb by remember { mutableStateOf<Int?>(null) }
    var editCoverIconName by remember { mutableStateOf("MusicNote") }
    var editCoverShapeType by remember { mutableStateOf("Rounded") }
    var removeMode by remember { mutableStateOf(false) }
    var reorderMode by remember { mutableStateOf(false) }
    var sortBy by remember(currentPlaylist?.id) { mutableStateOf("Playlist order") }
    var sortDescending by remember(currentPlaylist?.id) { mutableStateOf(false) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var songSearch by remember { mutableStateOf("") }
    var exportTarget by remember { mutableStateOf<MusicPlaylist?>(null) }
    val selectedIds = remember(currentPlaylist?.id) { mutableStateListOf<Long>() }
    val localOrderIds = remember(currentPlaylist?.id) { mutableStateListOf<Long>().apply { addAll(currentPlaylist?.songIds.orEmpty()) } }
    val songListState = rememberLazyListState()

    BackHandler(enabled = backHandlerEnabled) {
        when {
            showAddSongs -> showAddSongs = false
            showEditDialog -> showEditDialog = false
            showOptions -> showOptions = false
            showDeleteConfirm -> showDeleteConfirm = false
            showCreateDeleteConfirm -> showCreateDeleteConfirm = false
            currentPlaylist != null -> onSelectedPlaylistChange(null)
            else -> onBack()
        }
    }

    LaunchedEffect(currentPlaylist?.id, currentPlaylist?.songIds) {
        localOrderIds.clear()
        localOrderIds.addAll(currentPlaylist?.songIds.orEmpty())
    }
    LaunchedEffect(currentPlaylist?.id) {
        removeMode = false
        reorderMode = false
        songMenuId = null
        songListState.scrollToItem(0)
    }
    LaunchedEffect(showAddSongs, currentPlaylist?.id) {
        if (showAddSongs) {
            selectedIds.clear()
            selectedIds.addAll(currentPlaylist?.songIds.orEmpty())
            songSearch = ""
        }
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            editCoverImageUri = uri.toString()
        }
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/x-mpegurl")) { uri ->
        val target = exportTarget
        if (uri != null && target != null) {
            scope.launch {
                val result = withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching {
                        val writer = context.contentResolver.openOutputStream(uri)?.bufferedWriter()
                            ?: error("Unable to open the selected file")
                        writer.use {
                            it.write("#EXTM3U\n")
                            target.songIds.forEach { id ->
                                val song = songsById[id] ?: return@forEach
                                it.write("#EXTINF:${(song.duration / 1000L).coerceAtLeast(0L)},${song.artist} - ${song.title}\n")
                                it.write(song.uri.toString())
                                it.write("\n")
                            }
                        }
                    }
                }
                android.widget.Toast.makeText(context, if (result.isSuccess) "Playlist exported" else "Playlist export failed", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val imported = withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readLines() }.orEmpty() }.getOrDefault(emptyList())
                }
                val matchedIds = linkedSetOf<Long>()
                var pendingTitle: String? = null
                imported.forEach { line ->
                    when {
                        line.startsWith("#EXTINF:") -> pendingTitle = line.substringAfter(',').substringAfter(" - ").trim()
                        line.isNotBlank() && !line.startsWith("#") -> {
                            val exact = songsByUri.value[line.trim()]
                            val byTitle = pendingTitle?.let { title -> songsByTitle.value[title.trim().lowercase()] }
                            (exact ?: byTitle)?.let { matchedIds.add(it.id) }
                            pendingTitle = null
                        }
                    }
                }
                val importedName = (uri.lastPathSegment ?: "Imported playlist").substringAfterLast('/').substringBeforeLast('.').ifBlank { "Imported playlist" }
                if (matchedIds.isNotEmpty()) onSave(playlists + MusicPlaylist(java.util.UUID.randomUUID().toString(), importedName, matchedIds.toList()))
                android.widget.Toast.makeText(context, if (matchedIds.isNotEmpty()) "Imported ${matchedIds.size} songs" else "No matching songs found in this playlist", android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }

    fun beginEdit(playlist: MusicPlaylist?) {
        editingPlaylistId = playlist?.id
        editName = playlist?.name.orEmpty()
        editCoverImageUri = playlist?.coverImageUri
        editCoverColorArgb = playlist?.coverColorArgb
        editCoverIconName = playlist?.coverIconName ?: "MusicNote"
        editCoverShapeType = playlist?.coverShapeType ?: "Rounded"
        showEditDialog = true
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(horizontal = 16.dp, vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (currentPlaylist != null) {
                IconButton(onClick = { onSelectedPlaylistChange(null); removeMode = false; reorderMode = false }) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back to playlists", tint = MaterialTheme.colorScheme.onBackground)
                }
            }
            Column(Modifier.weight(1f)) {
                Text(currentPlaylist?.name ?: "Playlists", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (currentPlaylist != null) {
                    val count = currentPlaylist.songIds.size
                    Text("$count songs", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                } else {
                    Text("${playlists.size} playlists", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                }
            }
            if (currentPlaylist == null) {
                IconButton(onClick = { beginEdit(null) }) { Icon(Icons.Default.Add, "Create playlist", tint = MaterialTheme.colorScheme.primary) }
                IconButton(onClick = { importLauncher.launch(arrayOf("audio/x-mpegurl", "application/x-mpegURL", "text/plain", "*/*")) }) { Icon(Icons.Default.FileOpen, "Import M3U", tint = MaterialTheme.colorScheme.onSurface) }
            } else {
                IconButton(onClick = { sortMenuExpanded = true }) { Icon(Icons.Default.Sort, "Sort playlist", tint = MaterialTheme.colorScheme.onSurface) }
                IconButton(onClick = { showOptions = true }) { Icon(Icons.Default.MoreVert, "Playlist options", tint = MaterialTheme.colorScheme.onSurface) }
                DropdownMenu(expanded = sortMenuExpanded, onDismissRequest = { sortMenuExpanded = false }) {
                    listOf("Playlist order", "Title", "Artist", "Album", "Duration").forEach { option ->
                        DropdownMenuItem(text = { Text(option) }, onClick = { sortBy = option; sortMenuExpanded = false; reorderMode = false })
                    }
                    DropdownMenuItem(text = { Text(if (sortDescending) "Ascending" else "Descending") }, onClick = { sortDescending = !sortDescending; sortMenuExpanded = false })
                }
            }
        }

        if (currentPlaylist == null) {
            if (playlists.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.QueueMusic, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
                        Text("Create a playlist to get started", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FilledTonalButton(onClick = { beginEdit(null) }) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(6.dp)); Text("Create playlist") }
                    }
                }
            } else {
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
                    itemsIndexed(playlists, key = { _, playlist -> playlist.id }, contentType = { _, _ -> "playlist-card" }) { _, playlist ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surface)
                                .clickable { onSelectedPlaylistChange(playlist.id) }.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PlaylistCover(playlist, songs, Modifier.size(58.dp), resolveEmbeddedArtwork = true, songsById = songsById)
                            Spacer(Modifier.width(13.dp))
                            Column(Modifier.weight(1f)) {
                                Text(playlist.name, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${playlist.songIds.size} songs", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Box {
                                IconButton(onClick = { playlistCardMenuId = playlist.id }) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "${playlist.name} options", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                DropdownMenu(
                                    expanded = playlistCardMenuId == playlist.id,
                                    onDismissRequest = { playlistCardMenuId = null }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Edit playlist") },
                                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                        onClick = { playlistCardMenuId = null; beginEdit(playlist) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Export as M3U") },
                                        leadingIcon = { Icon(Icons.Default.FileUpload, contentDescription = null) },
                                        onClick = {
                                            playlistCardMenuId = null
                                            exportTarget = playlist
                                            exportLauncher.launch("${playlist.name}.m3u")
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Delete playlist", color = MaterialTheme.colorScheme.error) },
                                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                        onClick = {
                                            playlistCardMenuId = null
                                            editingPlaylistId = playlist.id
                                            showDeleteConfirm = true
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val playlistSongsByOrder = remember(currentPlaylist.songIds, songsById) { currentPlaylist.songIds.mapNotNull { id -> songsById[id] } }
            val sortedSongs = remember(playlistSongsByOrder, sortBy, sortDescending) {
                val base = when (sortBy) {
                    "Title" -> playlistSongsByOrder.sortedBy { it.title.lowercase() }
                    "Artist" -> playlistSongsByOrder.sortedBy { it.artist.lowercase() }
                    "Album" -> playlistSongsByOrder.sortedBy { it.album.lowercase() }
                    "Duration" -> playlistSongsByOrder.sortedBy { it.duration }
                    else -> playlistSongsByOrder
                }
                if (sortDescending) base.reversed() else base
            }
            val displayedSongs = if (sortBy == "Playlist order" || reorderMode) localOrderIds.mapNotNull { id -> songsById[id] } else sortedSongs
            val displayedPlaylist = currentPlaylist.copy(songIds = displayedSongs.map { it.id })
            val totalDuration = playlistSongsByOrder.sumOf { it.duration }
            Column(Modifier.weight(1f)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    PlaylistCover(currentPlaylist, songs, Modifier.size(96.dp), resolveEmbeddedArtwork = true, songsById = songsById)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(currentPlaylist.name, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 19.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text("${playlistSongsByOrder.size} songs · ${formatTime(totalDuration)}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        Text("${if (currentPlaylist.coverImageUri != null) "Custom cover" else if (currentPlaylist.coverColorArgb != null) "Custom colour cover" else "Automatic artwork"}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Button(
                        onClick = { onPlay(displayedPlaylist) },
                        enabled = playlistSongsByOrder.isNotEmpty(),
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Play", maxLines = 1, softWrap = false)
                    }
                    FilledTonalButton(
                        onClick = { onShuffle(displayedPlaylist) },
                        enabled = playlistSongsByOrder.isNotEmpty(),
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Icon(Icons.Default.Shuffle, null, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Shuffle", maxLines = 1, softWrap = false)
                    }
                }
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { showAddSongs = true },
                        modifier = Modifier.height(40.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                    ) {
                        Icon(Icons.Default.Add, null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add", maxLines = 1, softWrap = false, fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = { removeMode = !removeMode; reorderMode = false },
                        modifier = Modifier.height(40.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = if (removeMode) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                    ) {
                        Icon(Icons.Default.RemoveCircleOutline, null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (removeMode) "Done" else "Remove", maxLines = 1, softWrap = false, fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            if (reorderMode) {
                                reorderMode = false
                                onSave(playlists.map { if (it.id == currentPlaylist.id) it.copy(songIds = localOrderIds.toList()) else it })
                            } else {
                                reorderMode = true
                                removeMode = false
                                sortBy = "Playlist order"
                            }
                        },
                        modifier = Modifier.height(40.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                    ) {
                        Icon(Icons.Default.DragIndicator, null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (reorderMode) "Done" else "Reorder", maxLines = 1, softWrap = false, fontSize = 12.sp)
                    }
                }
                if (displayedSongs.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
                        Text(
                            if (currentPlaylist.songIds.isNotEmpty()) {
                                "The saved songs could not be matched in your library. Refresh the library, then add the missing songs again."
                            } else {
                                "This playlist is empty. Add songs to it."
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                } else {
                    val reorderableState = rememberReorderableLazyListState(songListState) { from, to ->
                        if (reorderMode && sortBy == "Playlist order" && from.index in localOrderIds.indices && to.index in localOrderIds.indices) {
                            localOrderIds.add(to.index, localOrderIds.removeAt(from.index))
                        }
                    }
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp),
                        state = songListState,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(bottom = 12.dp)
                    ) {
                        itemsIndexed(displayedSongs, key = { _, song -> song.id }, contentType = { _, _ -> "playlist-song" }) { _, song ->
                            ReorderableItem(
                                reorderableState,
                                key = song.id,
                                enabled = reorderMode && sortBy == "Playlist order",
                                animateItemModifier = Modifier.animateItem()
                            ) { dragging ->
                                Row(
                                    Modifier.fillMaxWidth().graphicsLayer { if (dragging) scaleX = 1.02f; if (dragging) scaleY = 1.02f }
                                        .clip(RoundedCornerShape(16.dp)).background(if (currentSong?.id == song.id) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surface)
                                        .clickable(enabled = !removeMode && !reorderMode) { onPlaySong(displayedPlaylist, song) }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (reorderMode) {
                                        IconButton(onClick = {}, modifier = Modifier.longPressDraggableHandle(onDragStopped = {
                                            onSave(playlists.map { if (it.id == currentPlaylist.id) it.copy(songIds = localOrderIds.toList()) else it })
                                        })) { Icon(Icons.Default.DragIndicator, "Reorder song", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                                    }
                                    ResolvedSongArtwork(
                                        song = song,
                                        modifier = Modifier.size(46.dp),
                                        iconSize = 22.dp,
                                        cornerRadius = 10.dp
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(song.title, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = if (currentSong?.id == song.id) FontWeight.Bold else FontWeight.Medium)
                                        Text(song.artist, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Text(formatTime(song.duration), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                    if (removeMode) {
                                        IconButton(onClick = { onSave(playlists.map { if (it.id == currentPlaylist.id) it.copy(songIds = it.songIds - song.id) else it }) }) {
                                            Icon(Icons.Default.Close, "Remove song from playlist", tint = MaterialTheme.colorScheme.error)
                                        }
                                    } else {
                                        if (currentSong?.id == song.id && isPlaying) {
                                            Icon(Icons.Default.GraphicEq, "Now playing", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 6.dp))
                                        }
                                        Box {
                                            IconButton(onClick = {
                                                if (onOpenSongActions != null) {
                                                    onOpenSongActions(song) {
                                                        onSave(playlists.map { playlist ->
                                                            if (playlist.id == currentPlaylist.id) playlist.copy(songIds = playlist.songIds - song.id) else playlist
                                                        })
                                                    }
                                                } else {
                                                    songMenuId = song.id
                                                }
                                            }) { Icon(Icons.Default.MoreVert, "Song options", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                                            DropdownMenu(expanded = songMenuId == song.id, onDismissRequest = { songMenuId = null }) {
                                                DropdownMenuItem(text = { Text("Play") }, onClick = { songMenuId = null; onPlaySong(displayedPlaylist, song) })
                                                DropdownMenuItem(text = { Text("Add to queue") }, onClick = { songMenuId = null; onAddToQueue(song) })
                                                DropdownMenuItem(text = { Text(if (song.id in favoriteIds) "Remove from favourites" else "Add to favourites") }, onClick = { songMenuId = null; onToggleFavorite(song) })
                                                DropdownMenuItem(text = { Text("Remove from playlist", color = MaterialTheme.colorScheme.error) }, onClick = { songMenuId = null; onSave(playlists.map { if (it.id == currentPlaylist.id) it.copy(songIds = it.songIds - song.id) else it }) })
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

    }

    if (showEditDialog) {
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text(if (editingPlaylistId == null) "Create playlist" else "Edit playlist") },
            text = {
                Column(Modifier.heightIn(max = 470.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = editName, onValueChange = { editName = it }, label = { Text("Playlist name") }, singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        val previewPlaylist = MusicPlaylist("preview", editName, emptyList(), editCoverImageUri, editCoverColorArgb, editCoverIconName, editCoverShapeType)
                        PlaylistCover(previewPlaylist, songs, Modifier.size(76.dp), songsById = songsById)
                        Column {
                            TextButton(onClick = { imagePicker.launch(arrayOf("image/*")) }) { Icon(Icons.Default.Image, null); Spacer(Modifier.width(5.dp)); Text("Choose cover image") }
                            TextButton(onClick = { editCoverImageUri = null; editCoverColorArgb = null }) { Text("Use automatic collage") }
                        }
                    }
                    Text("Cover colour", fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        listOf(0xFF2459B8.toInt(), 0xFF6B4EFF.toInt(), 0xFF008577.toInt(), 0xFFB44B72.toInt(), 0xFFB7791F.toInt(), 0xFF424A55.toInt()).forEach { color ->
                            Box(Modifier.size(32.dp).clip(androidx.compose.foundation.shape.CircleShape).background(Color(color)).clickable { editCoverColorArgb = color; editCoverImageUri = null })
                        }
                    }
                    Text("Cover icon", fontWeight = FontWeight.SemiBold)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf("MusicNote", "Headphones", "Album", "Mic", "Speaker", "Favorite", "Queue").forEach { name ->
                            FilterChip(selected = editCoverIconName == name, onClick = { editCoverIconName = name }, label = { Text(name.take(3)) })
                        }
                    }
                    Text("Cover shape", fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Rounded", "Circle", "Square", "Cut").forEach { shape ->
                            FilterChip(selected = editCoverShapeType == shape, onClick = { editCoverShapeType = shape }, label = { Text(shape) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val name = editName.trim()
                        if (name.isNotEmpty()) {
                            val existing = playlists.firstOrNull { it.id == editingPlaylistId }
                            val updated = if (existing == null) playlists + MusicPlaylist(java.util.UUID.randomUUID().toString(), name, emptyList(), editCoverImageUri, editCoverColorArgb, editCoverIconName, editCoverShapeType)
                            else playlists.map { playlist -> if (playlist.id == existing.id) playlist.copy(name = name, coverImageUri = editCoverImageUri, coverColorArgb = editCoverColorArgb, coverIconName = editCoverIconName, coverShapeType = editCoverShapeType) else playlist }
                            onSave(updated)
                            showEditDialog = false
                        } else {
                            android.widget.Toast.makeText(context, "Add at least a name", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    },
                    shape = RoundedCornerShape(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = Color.White)
                ) { Text("Save", color = Color.White) }
            },
            dismissButton = {
                Button(
                    onClick = { showEditDialog = false },
                    shape = RoundedCornerShape(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = Color.White)
                ) { Text("Cancel", color = Color.White) }
            }
        )
    }

    if (showAddSongs && currentPlaylist != null) {
        val filteredSongs = songs.filter { song -> songSearch.isBlank() || song.title.contains(songSearch, true) || song.artist.contains(songSearch, true) || song.album.contains(songSearch, true) }
        AlertDialog(
            onDismissRequest = { showAddSongs = false },
            title = { Text("Add songs") },
            text = {
                Column {
                    OutlinedTextField(value = songSearch, onValueChange = { songSearch = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Search songs") }, leadingIcon = { Icon(Icons.Default.Search, null) })
                    LazyColumn(Modifier.heightIn(max = 390.dp)) {
                        itemsIndexed(filteredSongs, key = { _, song -> song.id }) { _, song ->
                            Row(Modifier.fillMaxWidth().clickable { if (selectedIds.contains(song.id)) selectedIds.remove(song.id) else selectedIds.add(song.id) }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = selectedIds.contains(song.id), onCheckedChange = { checked -> if (checked) { if (!selectedIds.contains(song.id)) selectedIds.add(song.id) } else selectedIds.remove(song.id) })
                                Column(Modifier.weight(1f)) { Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis); Text(song.artist, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { onSave(playlists.map { if (it.id == currentPlaylist.id) it.copy(songIds = (it.songIds + selectedIds).distinct()) else it }); showAddSongs = false }) { Text("Save songs") } },
            dismissButton = { TextButton(onClick = { showAddSongs = false }) { Text("Cancel") } }
        )
    }

    if (showOptions && currentPlaylist != null) {
        ModalBottomSheet(onDismissRequest = { showOptions = false }, containerColor = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Playlist options", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                listOf("Edit playlist", "Export as M3U", "Delete playlist").forEach { action ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable {
                        showOptions = false
                        when (action) {
                            "Edit playlist" -> beginEdit(currentPlaylist)
                            "Export as M3U" -> { exportTarget = currentPlaylist; exportLauncher.launch("${currentPlaylist.name}.m3u") }
                            else -> { editingPlaylistId = currentPlaylist.id; showDeleteConfirm = true }
                        }
                    }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(when (action) { "Edit playlist" -> Icons.Default.Edit; "Export as M3U" -> Icons.Default.FileUpload; else -> Icons.Default.Delete }, null, tint = if (action == "Delete playlist") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(14.dp))
                        Text(action, color = if (action == "Delete playlist") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    if (showDeleteConfirm || showCreateDeleteConfirm) {
        val targetId = editingPlaylistId ?: currentPlaylist?.id
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false; showCreateDeleteConfirm = false },
            title = { Text("Delete playlist?") },
            text = { Text("This removes the playlist, not the music files on your device.") },
            confirmButton = { TextButton(onClick = {
                if (targetId != null) onSave(playlists.filterNot { it.id == targetId })
                if (currentPlaylist?.id == targetId) onSelectedPlaylistChange(null)
                showDeleteConfirm = false; showCreateDeleteConfirm = false
            }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false; showCreateDeleteConfirm = false }) { Text("Cancel") } }
        )
    }
}
