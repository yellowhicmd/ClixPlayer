package com.clix.player

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun PeriodPills(
    selected: ListeningPeriod,
    onSelect: (ListeningPeriod) -> Unit,
    showTodayIcon: Boolean = false
) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        ListeningPeriod.entries.forEach { period ->
            val active = selected == period
            Surface(
                onClick = { onSelect(period) },
                shape = RoundedCornerShape(22.dp),
                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = if (showTodayIcon && period == ListeningPeriod.TODAY) 14.dp else 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (showTodayIcon && period == ListeningPeriod.TODAY) {
                        Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Text(period.label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun HomeActionIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.size(46.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = description, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun HomeSectionHeader(title: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = MaterialTheme.colorScheme.onBackground, fontSize = 21.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (actionLabel != null && onAction != null) {
            Surface(onClick = onAction, shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(actionLabel, color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.Default.ArrowForward, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
internal fun ClixHomeScreen(
    dailyMix: List<Song>,
    recentSongs: List<Song>,
    listeningWeekMs: Long,
    weekPlays: Int,
    averagePerDayMs: Long,
    weekDayDurations: List<Long>,
    topTrack: Song?,
    topTrackPlays: Int,
    onOpenDailyMix: () -> Unit,
    onOpenRecentlyPlayed: () -> Unit,
    onOpenListeningStats: () -> Unit,
    onPlaySong: (Song) -> Unit,
    onOpenSongActions: (Song) -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 10.dp)) {
        Spacer(Modifier.height(22.dp))
        Card(shape = RoundedCornerShape(30.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.fillMaxWidth()) {
            Column {
                Box(
                    Modifier.fillMaxWidth().height(132.dp).background(
                        Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary))
                    ).clickable(onClick = onOpenDailyMix).padding(horizontal = 24.dp, vertical = 22.dp)
                ) {
                    Column(Modifier.align(Alignment.CenterStart)) {
                        Text("DAILY MIX", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                        Text("A mix shaped by your listening", color = Color.White.copy(alpha = 0.86f), fontSize = 14.sp)
                    }
                    Row(Modifier.align(Alignment.CenterEnd), horizontalArrangement = Arrangement.spacedBy((-12).dp)) {
                        dailyMix.take(3).forEachIndexed { index, song ->
                            Box(
                                Modifier.size(if (index == 1) 58.dp else 50.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(2.dp, Color.White.copy(alpha = 0.82f), RoundedCornerShape(16.dp))
                            ) {
                                ResolvedSongArtwork(song, Modifier.fillMaxSize(), iconSize = 27.dp, cornerRadius = 14.dp, showBorder = false)
                            }
                        }
                    }
                }
                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    if (dailyMix.isEmpty()) {
                        Text("Add music to your library to create a mix.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(12.dp))
                    } else dailyMix.take(4).forEach { song ->
                        HomeSongLine(song = song, onClick = { onPlaySong(song) }, onMore = { onOpenSongActions(song) })
                    }
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).clickable(onClick = onOpenDailyMix).padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Check all of Daily Mix", color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Icon(Icons.Default.ArrowForward, null, tint = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }

        Spacer(Modifier.height(25.dp))
        HomeSectionHeader("Recently Played", "See all", onOpenRecentlyPlayed)
        Spacer(Modifier.height(12.dp))
        if (recentSongs.isEmpty()) {
            Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.History, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("Your recently played songs will appear here.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                }
            }
        } else {
            LazyRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(end = 4.dp)) {
                items(recentSongs.take(10), key = { it.id }) { song ->
                    Surface(onClick = { onPlaySong(song) }, shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.width(208.dp)) {
                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            ResolvedSongArtwork(song, Modifier.size(54.dp), iconSize = 26.dp, cornerRadius = 18.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(song.title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(song.artist, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = { onOpenSongActions(song) }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Default.MoreVert, contentDescription = "${song.title} options", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(25.dp))
        Card(shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenListeningStats)) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Listening stats", color = MaterialTheme.colorScheme.onSurface, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Text("Week to Date", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                    }
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                        Icon(Icons.Default.ArrowForward, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.padding(12.dp))
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(formatListeningTime(listeningWeekMs), color = MaterialTheme.colorScheme.onSurface, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("Total plays", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        Text(weekPlays.toString(), color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Avg. per day", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        Text(formatListeningTime(averagePerDayMs), color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                topTrack?.let { track ->
                    Spacer(Modifier.height(13.dp))
                    Text("Top track", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        ResolvedSongArtwork(track, Modifier.size(42.dp), iconSize = 22.dp, cornerRadius = 13.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(track.title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${track.artist} · $topTrackPlays ${if (topTrackPlays == 1) "play" else "plays"}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Spacer(Modifier.height(15.dp))
                val maxDay = weekDayDurations.maxOrNull()?.coerceAtLeast(1L) ?: 1L
                val mostActiveDay = weekDayDurations.indices.maxByOrNull { weekDayDurations[it] } ?: -1
                val days = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
                Row(Modifier.fillMaxWidth().height(72.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                    weekDayDurations.take(7).forEachIndexed { index, value ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                            Box(Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surface)) {
                                if (value > 0L) {
                                    Box(
                                        Modifier.fillMaxWidth()
                                            .fillMaxHeight((value.toFloat() / maxDay).coerceIn(0.04f, 1f))
                                            .align(Alignment.BottomCenter)
                                            .clip(RoundedCornerShape(20.dp))
                                            .background(if (index == mostActiveDay) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.48f)),
                                        contentAlignment = Alignment.TopCenter
                                    ) {
                                        if (index == mostActiveDay) {
                                            Image(
                                                painter = painterResource(R.drawable.clix_tick_mark),
                                                contentDescription = null,
                                                modifier = Modifier.padding(top = 4.dp).size(12.dp),
                                                colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onPrimary)
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(5.dp))
                            Text(days.getOrElse(index) { "" }, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text("Tap to explore your listening habits", color = MaterialTheme.colorScheme.primary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
internal fun HomeSongLine(song: Song, onClick: () -> Unit, onMore: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surface).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        ResolvedSongArtwork(song, Modifier.size(42.dp), iconSize = 22.dp, cornerRadius = 13.dp)
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(song.title, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(song.artist, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = onMore, modifier = Modifier.size(38.dp)) {
            Icon(Icons.Default.MoreVert, contentDescription = "${song.title} options", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun DailyMixScreen(
    songs: List<Song>,
    onBack: () -> Unit,
    onPlaySong: (Song) -> Unit,
    onPlayMix: (List<Song>) -> Unit,
    onShuffle: (List<Song>) -> Unit,
    onSongActions: (Song) -> Unit
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") }
            Text("Daily Mix", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
        }
        Card(shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column {
                Box(Modifier.fillMaxWidth().height(165.dp).background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)))) {
                    if (songs.isNotEmpty()) {
                        ResolvedSongArtwork(songs.first(), Modifier.align(Alignment.CenterEnd).padding(end = 22.dp).size(112.dp), iconSize = 48.dp, cornerRadius = 24.dp, showBorder = false, maxDimension = 384)
                        if (songs.size > 1) {
                            ResolvedSongArtwork(songs[1], Modifier.align(Alignment.CenterEnd).padding(end = 104.dp, top = 35.dp).size(66.dp), iconSize = 30.dp, cornerRadius = 17.dp, showBorder = false)
                        }
                    } else {
                        Icon(Icons.Default.MusicNote, null, tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.align(Alignment.CenterEnd).padding(end = 35.dp).size(94.dp))
                    }
                    Column(Modifier.align(Alignment.BottomStart).padding(18.dp)) {
                        Text("DAILY MIX", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
                        Text("Based on your listening", color = Color.White.copy(alpha = 0.86f), fontSize = 13.sp)
                    }
                }
                Text("${songs.size} songs · ${formatTime(songs.sumOf { it.duration })}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 18.dp, vertical = 13.dp))
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp).padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { onPlayMix(songs) }, enabled = songs.isNotEmpty(), modifier = Modifier.weight(1f), shape = RoundedCornerShape(20.dp)) {
                        Icon(Icons.Default.PlayArrow, null); Spacer(Modifier.width(6.dp)); Text("Play it")
                    }
                    FilledTonalButton(onClick = { onShuffle(songs) }, enabled = songs.isNotEmpty(), modifier = Modifier.weight(1f), shape = RoundedCornerShape(20.dp)) {
                        Icon(Icons.Default.Shuffle, null); Spacer(Modifier.width(6.dp)); Text("Shuffle")
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        if (songs.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Your mix will appear when music is added to the library.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(7.dp), contentPadding = PaddingValues(bottom = 12.dp)) {
                itemsIndexed(songs, key = { _, song -> song.id }) { _, song ->
                    HomeSongLine(song, onClick = { onPlaySong(song) }, onMore = { onSongActions(song) })
                }
            }
        }
    }
}

@Composable
internal fun RecentlyPlayedScreen(
    songs: List<Song>,
    events: List<ListeningPlayEvent>,
    onBack: () -> Unit,
    onPlay: (Song) -> Unit,
    onShuffle: (List<Song>) -> Unit,
    onSongActions: (Song) -> Unit
) {
    var period by rememberSaveable { mutableStateOf(ListeningPeriod.TODAY) }
    val songMap = remember(songs) { songs.associateBy { it.id } }
    val visibleEvents = remember(events, period, songMap) { events.forPeriod(period).filter { it.songId in songMap } }
    // The event list is newest-first. Keep the first occurrence of each song so
    // replaying one track updates its position instead of filling this screen
    // with repeated copies of the same row.
    val uniqueEvents = remember(visibleEvents) { visibleEvents.distinctBy { it.songId } }
    val visibleSongs = remember(uniqueEvents, songMap) { uniqueEvents.mapNotNull { songMap[it.songId] } }
    val zone = remember { ZoneId.systemDefault() }
    val dateGroups = remember(uniqueEvents, zone) {
        uniqueEvents.groupBy { Instant.ofEpochMilli(it.playedAt).atZone(zone).toLocalDate() }
    }
    val today = remember(zone) { LocalDate.now(zone) }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()) }
    val hourFormatter = remember { DateTimeFormatter.ofPattern("h a", Locale.getDefault()) }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back", tint = MaterialTheme.colorScheme.onBackground) }
            Text("Recently Played", color = MaterialTheme.colorScheme.onBackground, fontSize = 23.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        PeriodPills(period, onSelect = { period = it }, showTodayIcon = true)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { visibleSongs.firstOrNull()?.let(onPlay) }, enabled = visibleSongs.isNotEmpty(), modifier = Modifier.weight(1f), shape = RoundedCornerShape(20.dp)) {
                Icon(Icons.Default.PlayArrow, null); Spacer(Modifier.width(6.dp)); Text("Play latest")
            }
            FilledTonalButton(onClick = { onShuffle(visibleSongs) }, enabled = visibleSongs.isNotEmpty(), modifier = Modifier.weight(1f), shape = RoundedCornerShape(20.dp)) {
                Icon(Icons.Default.Shuffle, null); Spacer(Modifier.width(6.dp)); Text("Shuffle")
            }
        }
        Spacer(Modifier.height(10.dp))
        if (uniqueEvents.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No listening history for this period yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(7.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
                dateGroups.forEach { (date, eventsForDate) ->
                    val dateLabel = when (date) {
                        today -> "Today"
                        today.minusDays(1) -> "Yesterday"
                        else -> date.format(dateFormatter)
                    }
                    item(key = "recent-date-$date") {
                        RecentDateDivider(dateLabel)
                    }
                    eventsForDate.groupBy { Instant.ofEpochMilli(it.playedAt).atZone(zone).hour }.forEach { (hour, eventsInHour) ->
                        val timeLabel = Instant.ofEpochMilli(eventsInHour.first().playedAt).atZone(zone).format(hourFormatter)
                        item(key = "recent-time-$date-$hour") {
                            RecentTimeDivider(timeLabel)
                        }
                        eventsInHour.forEach { event ->
                            songMap[event.songId]?.let { song ->
                                item(key = "recent-song-${song.id}") {
                                    HomeSongLine(song, onClick = { onPlay(song) }, onMore = { onSongActions(song) })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentDateDivider(label: String) {
    Row(Modifier.fillMaxWidth().padding(top = 7.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(18.dp)) {
            Text(label, color = MaterialTheme.colorScheme.onPrimaryContainer, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp))
        }
        Box(Modifier.weight(1f).height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
    }
}

@Composable
private fun RecentTimeDivider(label: String) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(18.dp)) {
            Row(Modifier.padding(horizontal = 13.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Box(Modifier.size(7.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary))
                Text(label, color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Box(Modifier.weight(1f).height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
    }
}

