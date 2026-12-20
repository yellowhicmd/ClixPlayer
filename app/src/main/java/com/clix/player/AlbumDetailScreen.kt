package com.clix.player

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AlbumDetailScreen(
    albumName: String,
    songs: List<Song>,
    favoriteIds: Set<Long>,
    onBack: () -> Unit,
    onPlaySongs: (List<Song>, Song, String) -> Unit,
    onShuffleSongs: (List<Song>) -> Unit,
    onSongClick: (List<Song>, Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onSaveSongMetadata: (Song) -> Unit,
    onToggleFavorite: (Song) -> Unit,
    onOpenSongActions: (Song) -> Unit = {}
) {
    val totalDuration = remember(songs) { songs.sumOf { it.duration.coerceAtLeast(0L) } }
    val artists = remember(songs) { songs.map { it.artist.ifBlank { "Unknown artist" } }.distinct() }
    val artistSummary = remember(artists) {
        when {
            artists.isEmpty() -> "Unknown artist"
            artists.size == 1 -> artists.first()
            artists.size == 2 -> artists.joinToString(" · ")
            else -> "${artists.take(2).joinToString(" · ")} +${artists.size - 2}"
        }
    }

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
                text = "Album",
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 14.sp
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val firstSong = songs.firstOrNull()
            if (firstSong != null) {
                ResolvedSongArtwork(
                    song = firstSong,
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
                    Icon(Icons.Default.Album, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(48.dp))
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    albumName,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(artistSummary, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    "${songs.size} songs · ${formatTime(totalDuration)}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp
                )
                Text("Album library", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Button(
                onClick = { songs.firstOrNull()?.let { onPlaySongs(songs, it, albumName) } },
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
                Text("No songs found for this album.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(7.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                itemsIndexed(songs, key = { _, song -> song.id }, contentType = { _, _ -> "album-song" }) { _, song ->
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
