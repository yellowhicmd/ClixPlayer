package com.clix.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.withContext
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SongActionsSheet(
    song: Song,
    favorite: Boolean,
    playlists: List<MusicPlaylist>,
    onDismiss: () -> Unit,
    onEdit: (Song) -> Unit = {},
    onPlay: (Song) -> Unit,
    onToggleFavorite: (Song) -> Unit,
    onShare: (Song) -> Unit,
    onSetAsSound: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToPlaylist: (Song, MusicPlaylist) -> Unit,
    onDelete: (Song) -> Unit,
    extraActionLabel: String? = null,
    onExtraAction: (() -> Unit)? = null
) {
    var infoTab by rememberSaveable(song.id) { mutableStateOf(false) }
    var choosePlaylist by rememberSaveable(song.id) { mutableStateOf(false) }
    var confirmDelete by rememberSaveable(song.id) { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp), dragHandle = { BottomSheetDefaults.DragHandle() }) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 22.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                ResolvedSongArtwork(song, Modifier.size(62.dp), iconSize = 30.dp, cornerRadius = 17.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(song.title, color = MaterialTheme.colorScheme.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(song.artist, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { onEdit(song); onDismiss() }, modifier = Modifier.size(42.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit song details", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(17.dp))
            if (!infoTab) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = { onPlay(song); onDismiss() }, modifier = Modifier.weight(1.2f).height(68.dp), shape = RoundedCornerShape(18.dp)) {
                        Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(23.dp)); Spacer(Modifier.width(8.dp)); Text("Play", fontSize = 18.sp)
                    }
                    FilledTonalButton(onClick = { onToggleFavorite(song) }, modifier = Modifier.size(68.dp), shape = CircleShape, contentPadding = PaddingValues(0.dp)) {
                        Icon(if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, if (favorite) "Remove from favourites" else "Add to favourites", tint = if (favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(29.dp))
                    }
                    FilledTonalButton(onClick = { onShare(song) }, modifier = Modifier.size(68.dp), shape = CircleShape, contentPadding = PaddingValues(0.dp)) {
                        Icon(androidx.compose.material.icons.Icons.Default.Share, "Share song", modifier = Modifier.size(29.dp))
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ActionTile("Add to queue", Icons.Default.QueueMusic, Modifier.weight(1f)) { onAddToQueue(song); onDismiss() }
                    ActionTile("Next", Icons.Default.PlayArrow, Modifier.weight(1f)) { onPlayNext(song); onDismiss() }
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ActionTile("Playlist", Icons.Default.LibraryMusic, Modifier.weight(1f)) { choosePlaylist = true }
                    ActionTile("Delete", Icons.Default.Delete, Modifier.weight(1f), destructive = true) { confirmDelete = true }
                }
                Spacer(Modifier.height(10.dp))
                ActionTile("Set as sound", Icons.Default.Notifications, Modifier.fillMaxWidth()) { onSetAsSound(song); onDismiss() }
                if (!extraActionLabel.isNullOrBlank() && onExtraAction != null) {
                    Spacer(Modifier.height(9.dp))
                    ActionTile(extraActionLabel, Icons.Default.Delete, Modifier.fillMaxWidth(), destructive = true) {
                        onExtraAction()
                        onDismiss()
                    }
                }
            } else {
                SongInfoRows(song)
            }
            Spacer(Modifier.height(16.dp))
            Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    val optionsActive = !infoTab
                    Surface(onClick = { infoTab = false }, shape = RoundedCornerShape(24.dp), color = if (optionsActive) MaterialTheme.colorScheme.primary else Color.Transparent, modifier = Modifier.weight(1f)) {
                        Row(Modifier.padding(vertical = 14.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Tune, null, tint = if (optionsActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(8.dp)); Text("OPTIONS", color = if (optionsActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                        }
                    }
                    Surface(onClick = { infoTab = true }, shape = RoundedCornerShape(24.dp), color = if (infoTab) MaterialTheme.colorScheme.primary else Color.Transparent, modifier = Modifier.weight(1f)) {
                        Row(Modifier.padding(vertical = 14.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Info, null, tint = if (infoTab) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(8.dp)); Text("INFO", color = if (infoTab) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete song?") },
            text = { Text("Android will ask for permission to delete ${song.title} from your device.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; onDelete(song); onDismiss() }) { Text("Continue", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
        )
    }
    if (choosePlaylist) {
        AlertDialog(
            onDismissRequest = { choosePlaylist = false },
            title = { Text("Add to playlist") },
            text = {
                if (playlists.isEmpty()) Text("Create a playlist in Library first.")
                else Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    playlists.forEach { playlist ->
                        TextButton(onClick = { onAddToPlaylist(song, playlist); choosePlaylist = false; onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                            Text(playlist.name, modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { choosePlaylist = false }) { Text("Close") } }
        )
    }
}

@Composable
private fun ActionTile(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier, destructive: Boolean = false, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(16.dp), color = if (destructive) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer, modifier = modifier.height(68.dp)) {
        Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = if (destructive) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer)
            Spacer(Modifier.width(8.dp))
            Text(label, color = if (destructive) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        }
    }
}

@Composable
private fun SongInfoRows(song: Song) {
    val context = LocalContext.current
    var fileName by remember(song.id, song.uri) { mutableStateOf(song.uri.lastPathSegment ?: song.title) }
    var mediaDetails by remember(song.id, song.uri) { mutableStateOf("Audio file") }
    LaunchedEffect(song.uri) {
        val details = withContext(kotlinx.coroutines.Dispatchers.IO) {
            var displayName = song.uri.lastPathSegment ?: song.title
            var detail = "Audio file"
            runCatching {
                context.contentResolver.query(song.uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) displayName = cursor.getString(0) ?: displayName
                }
            }
            runCatching {
                val retriever = android.media.MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, song.uri)
                    val mime = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
                        ?: context.contentResolver.getType(song.uri)
                    val bitrate = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull()
                    val sampleRate = if (android.os.Build.VERSION.SDK_INT >= 31) {
                        retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toLongOrNull()
                    } else null
                    val extension = displayName.substringAfterLast('.', "").uppercase(Locale.getDefault())
                    val format = when {
                        extension in setOf("MP3", "M4A", "AAC", "FLAC", "WAV", "OGG", "OPUS", "WMA", "AMR") -> extension
                        mime.equals("audio/mpeg", ignoreCase = true) -> "MP3"
                        mime.equals("audio/mp4", ignoreCase = true) -> "M4A"
                        mime.equals("audio/flac", ignoreCase = true) -> "FLAC"
                        mime.equals("audio/wav", ignoreCase = true) || mime.equals("audio/x-wav", ignoreCase = true) -> "WAV"
                        mime.equals("audio/ogg", ignoreCase = true) -> "OGG"
                        mime.equals("audio/aac", ignoreCase = true) -> "AAC"
                        else -> mime?.substringAfter('/')?.uppercase(Locale.getDefault()) ?: "AUDIO"
                    }
                    val pieces = mutableListOf<String>()
                    sampleRate?.takeIf { it > 0L }?.let { pieces.add(String.format(Locale.getDefault(), "%.1f kHz", it / 1000f)) }
                    bitrate?.takeIf { it > 0L }?.let { pieces.add("${(it / 1000L).coerceAtLeast(1L)} kbps") }
                    pieces.add(format)
                    song.genre.takeIf { it.isNotBlank() && it != "Unknown genre" }?.let(pieces::add)
                    detail = pieces.joinToString(" · ")
                } finally {
                    retriever.release()
                }
            }
            displayName to detail
        }
        fileName = details.first
        mediaDetails = details.second
    }
    val path = buildString {
        song.folderPath.takeIf { it.isNotBlank() && it != "Unknown folder" }?.let { append(it.trimEnd('/')) }
        if (isNotEmpty() && fileName.isNotBlank()) append('/')
        append(fileName)
    }
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        SongInfoRow("Duration", formatTime(song.duration), Icons.Default.CalendarMonth)
        SongInfoRow("Album", song.album, Icons.Default.Album)
        SongInfoRow("Artist", song.artist, Icons.Default.Person)
        SongInfoRow("Song info", mediaDetails, Icons.Default.Info)
        SongInfoRow("Path", path, Icons.Default.Folder)
    }
}

@Composable
private fun SongInfoRow(title: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(19.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(23.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(value.ifBlank { "Unknown" }, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}
