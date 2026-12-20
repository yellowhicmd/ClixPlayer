package com.clix.player

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ArtistDetailScreen(
    artistName: String,
    songs: List<Song>,
    artworkUri: String?,
    favoriteIds: Set<Long>,
    onBack: () -> Unit,
    onPlaySongs: (List<Song>, Song, String) -> Unit,
    onShuffleSongs: (List<Song>) -> Unit,
    onSongClick: (List<Song>, Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onSaveSongMetadata: (Song) -> Unit,
    onToggleFavorite: (Song) -> Unit,
    onSaveArtistArtwork: (String, String?) -> Unit,
    onOpenSongActions: (Song) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var menuExpanded by remember { mutableStateOf(false) }
    var importingArtwork by remember { mutableStateOf(false) }

    val artworkPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                importingArtwork = true
                val savedUri = withContext(Dispatchers.IO) {
                    persistArtistArtworkImage(context, uri, artistName)
                }
                if (savedUri != null) {
                    onSaveArtistArtwork(artistName, savedUri)
                } else {
                    android.widget.Toast.makeText(context, "Couldn't import that artist photo.", android.widget.Toast.LENGTH_LONG).show()
                }
                importingArtwork = false
            }
        }
    }

    val totalDuration = remember(songs) { songs.sumOf { it.duration.coerceAtLeast(0L) } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
            }
            Text(
                text = "Artist",
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 14.sp
            )
            Box {
                IconButton(onClick = { menuExpanded = true }, enabled = !importingArtwork) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Artist options", tint = MaterialTheme.colorScheme.onBackground)
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text(if (artworkUri.isNullOrBlank()) "Choose artist photo" else "Change artist photo") },
                        leadingIcon = { Icon(Icons.Default.Image, null) },
                        onClick = {
                            menuExpanded = false
                            artworkPicker.launch(arrayOf("image/*"))
                        }
                    )
                    if (!artworkUri.isNullOrBlank()) {
                        DropdownMenuItem(
                            text = { Text("Remove artist photo") },
                            leadingIcon = { Icon(Icons.Default.Close, null, tint = MaterialTheme.colorScheme.error) },
                            onClick = {
                                menuExpanded = false
                                onSaveArtistArtwork(artistName, null)
                            }
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!artworkUri.isNullOrBlank()) {
                SongArtwork(artworkUri, Modifier.size(112.dp), cornerRadius = 22.dp)
            } else if (songs.firstOrNull() != null) {
                ResolvedSongArtwork(
                    song = songs.first(),
                    modifier = Modifier.size(112.dp),
                    iconSize = 44.dp,
                    cornerRadius = 22.dp,
                    maxDimension = 384
                )
            } else {
                Box(
                    Modifier.size(112.dp).clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Person, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(48.dp))
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    artistName,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${songs.size} songs · ${formatTime(totalDuration)}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp
                )
                Text(
                    if (!artworkUri.isNullOrBlank()) "Custom artist photo" else "Artist library",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp
                )
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Button(
                onClick = { songs.firstOrNull()?.let { onPlaySongs(songs, it, artistName) } },
                enabled = songs.isNotEmpty(),
                modifier = Modifier.weight(1f).height(48.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(5.dp))
                Text("Play", maxLines = 1, softWrap = false)
            }
            FilledTonalButton(
                onClick = { if (songs.isNotEmpty()) onShuffleSongs(songs) },
                enabled = songs.isNotEmpty(),
                modifier = Modifier.weight(1f).height(48.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Default.Shuffle, null, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(5.dp))
                Text("Shuffle", maxLines = 1, softWrap = false)
            }
        }

        Spacer(Modifier.height(13.dp))
        Text("Songs", color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
        Spacer(Modifier.height(6.dp))

        if (songs.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("No songs found for this artist.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(7.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                itemsIndexed(songs, key = { _, song -> song.id }, contentType = { _, _ -> "artist-song" }) { _, song ->
                    SongRow(
                        song = song,
                        onClick = { onSongClick(songs, song) },
                        onAddToQueue = { onAddToQueue(song) },
                        onEdit = onSaveSongMetadata,
                        isFavorite = song.id in favoriteIds,
                        onToggleFavorite = { onToggleFavorite(song) },
                        onOpenSongActions = onOpenSongActions
                    )
                }
            }
        }
    }
}
