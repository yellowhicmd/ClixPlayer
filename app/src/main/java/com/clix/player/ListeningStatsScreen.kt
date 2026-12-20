package com.clix.player

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

private data class HeavyRotationItem(
    val label: String,
    val playCount: Int,
    val song: Song? = null
)

private enum class RhythmMetric(val label: String) {
    LISTENING_TIME("Listening time"), PLAY_COUNT("Play count")
}

@Composable
internal fun ListeningStatsScreen(
    songs: List<Song>,
    events: List<ListeningPlayEvent>,
    dayDurations: Map<LocalDate, Long>,
    hourDurations: Map<String, Long>,
    onBack: () -> Unit,
    onPlay: (Song) -> Unit,
    onSongActions: (Song) -> Unit
) {
    var period by rememberSaveable { mutableStateOf(ListeningPeriod.TODAY) }
    var rotationTab by rememberSaveable { mutableStateOf("Tracks") }
    var rhythmMetric by rememberSaveable { mutableStateOf(RhythmMetric.LISTENING_TIME) }
    var manuallySelectedBucket by rememberSaveable { mutableIntStateOf(-1) }
    val zone = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now(zone) }
    val periodEvents = remember(events, period, zone, today) { events.forPeriod(period).filter { Instant.ofEpochMilli(it.playedAt).atZone(zone).toLocalDate() <= today } }
    val startDate = remember(period, today) { periodStart(period, today) }
    val periodDays = remember(dayDurations, startDate, today) {
        dayDurations.filterKeys { (startDate == null || it >= startDate) && it <= today }
    }
    val totalMs = periodDays.values.sum()
    val plays = periodEvents.size
    val sessionCount = remember(periodEvents) {
        val chronological = periodEvents.sortedBy { it.playedAt }
        if (chronological.isEmpty()) 0 else 1 + chronological.zipWithNext().count { (a, b) -> b.playedAt - a.playedAt > 30 * 60 * 1000L }
    }
    val averageSession = if (sessionCount > 0) totalMs / sessionCount else 0L
    val songMap = remember(songs) { songs.associateBy { it.id } }

    val durationBuckets = remember(hourDurations, startDate, today) {
        (0..5).map { bucket ->
            hourDurations.entries.sumOf { (key, value) ->
                val date = runCatching { LocalDate.parse(key.take(10)) }.getOrNull()
                val hour = key.substringAfterLast('-').toIntOrNull() ?: -1
                if (date != null && (startDate == null || date >= startDate) && date <= today && hour in (bucket * 4 until bucket * 4 + 4)) value else 0L
            }
        }
    }
    val playBuckets = remember(periodEvents, zone) {
        val counts = IntArray(6)
        periodEvents.forEach { event ->
            val hour = Instant.ofEpochMilli(event.playedAt).atZone(zone).hour
            counts[(hour / 4).coerceIn(0, 5)]++
        }
        counts.map { it.toLong() }
    }
    val rhythmValues = if (rhythmMetric == RhythmMetric.LISTENING_TIME) durationBuckets else playBuckets
    val bucketTotal = rhythmValues.sum()
    val highestBucket = rhythmValues.indices.maxByOrNull { rhythmValues[it] } ?: 0
    val selectedBucket = manuallySelectedBucket.takeIf { it in rhythmValues.indices } ?: highestBucket
    val selectedShare = if (bucketTotal > 0L) ((rhythmValues[selectedBucket] * 100L) / bucketTotal).toInt() else 0

    val rhythmTitle = when (period) {
        ListeningPeriod.TODAY -> "Daily Rhythm"
        ListeningPeriod.WEEK -> "Weekly Rhythm"
        ListeningPeriod.MONTH -> "Monthly Rhythm"
        ListeningPeriod.YEAR -> "Year at a glance"
        ListeningPeriod.ALL -> "Listening rhythm"
    }

    val topItems = remember(periodEvents, songs, rotationTab) {
        if (rotationTab == "Tracks") {
            periodEvents.mapNotNull { songMap[it.songId] }
                .groupingBy { it.id }
                .eachCount()
                .entries
                .sortedWith(compareByDescending<Map.Entry<Long, Int>> { it.value }.thenBy { it.key })
                .take(5)
                .mapNotNull { entry -> songMap[entry.key]?.let { HeavyRotationItem(it.title, entry.value, it) } }
        } else {
            val labels = when (rotationTab) {
                "Artists" -> periodEvents.mapNotNull { songMap[it.songId]?.artist?.takeIf(String::isNotBlank) }
                "Albums" -> periodEvents.mapNotNull { songMap[it.songId]?.album?.takeIf(String::isNotBlank) }
                else -> periodEvents.mapNotNull { songMap[it.songId]?.genre?.takeIf(String::isNotBlank) }
            }
            labels.groupingBy { it }.eachCount().entries
                .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
                .take(5)
                .map { HeavyRotationItem(it.key, it.value) }
        }
    }
    val topSong = periodEvents.mapNotNull { songMap[it.songId] }
        .groupingBy { it.id }.eachCount().maxByOrNull { it.value }?.key?.let(songMap::get)
    val habitDays = periodDays.keys.sorted()
    val longestStreak = remember(habitDays) {
        var best = 0
        var current = 0
        var previous: LocalDate? = null
        habitDays.forEach { day ->
            current = if (previous != null && day == previous!!.plusDays(1)) current + 1 else 1
            best = maxOf(best, current)
            previous = day
        }
        best
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp).verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back", tint = MaterialTheme.colorScheme.onBackground) }
            Text("Listening Stats", color = MaterialTheme.colorScheme.onBackground, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(end = 12.dp))
        }
        Spacer(Modifier.height(8.dp))
        PeriodPills(period, onSelect = { period = it; manuallySelectedBucket = -1 })
        Spacer(Modifier.height(18.dp))

        Text(rhythmTitle, color = MaterialTheme.colorScheme.onBackground, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        RhythmChartCard(
            metric = rhythmMetric,
            onMetricChange = { rhythmMetric = it; manuallySelectedBucket = -1 },
            summary = if (rhythmMetric == RhythmMetric.LISTENING_TIME) formatListeningTime(totalMs) else "$plays ${if (plays == 1) "play" else "plays"}",
            selectedShare = selectedShare,
            values = rhythmValues,
            selectedBucket = selectedBucket,
            onBucketSelected = { manuallySelectedBucket = it }
        )

        Spacer(Modifier.height(22.dp))
        Text("Heavy rotation", color = MaterialTheme.colorScheme.onBackground, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        Text("What you kept coming back to in this range.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf("Tracks", "Artists", "Albums", "Genres").forEach { tab ->
                val selected = tab == rotationTab
                Surface(
                    onClick = { rotationTab = tab },
                    shape = RoundedCornerShape(18.dp),
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(tab, color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            if (topItems.isEmpty()) {
                Text("Play some music to build your heavy rotation.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(20.dp))
            } else Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                topItems.forEachIndexed { index, entry ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text((index + 1).toString(), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, modifier = Modifier.width(24.dp))
                        Column(Modifier.weight(1f)) {
                            Text(entry.label, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${entry.playCount} plays", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                        }
                        entry.song?.let { song ->
                            Row {
                                IconButton(onClick = { onPlay(song) }) { Icon(Icons.Default.PlayArrow, "Play ${song.title}") }
                                IconButton(onClick = { onSongActions(song) }) { Icon(Icons.Default.MoreVert, "${song.title} options") }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(22.dp))
        Text("Listening habits", color = MaterialTheme.colorScheme.onBackground, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatsMetricCard("Avg. session", formatListeningTime(averageSession), "Across $sessionCount sessions", MaterialTheme.colorScheme.surfaceVariant, Modifier.weight(1f))
            StatsMetricCard("Longest streak", "$longestStreak ${if (longestStreak == 1) "day" else "days"}", "Days with listening", MaterialTheme.colorScheme.surfaceVariant, Modifier.weight(1f))
        }
        Spacer(Modifier.height(24.dp))
        topSong?.let { song ->
            Text("Top track", color = MaterialTheme.colorScheme.onBackground, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            HomeSongLine(song, onClick = { onPlay(song) }, onMore = { onSongActions(song) })
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun RhythmChartCard(
    metric: RhythmMetric,
    onMetricChange: (RhythmMetric) -> Unit,
    summary: String,
    selectedShare: Int,
    values: List<Long>,
    selectedBucket: Int,
    onBucketSelected: (Int) -> Unit
) {
    val labels = listOf("12 AM", "4 AM", "8 AM", "12 PM", "4 PM", "8 PM")
    val maximum = values.maxOrNull()?.coerceAtLeast(1L) ?: 1L
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(28.dp),
        modifier = Modifier.fillMaxWidth().animateContentSize(tween(220))
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 16.dp)) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(MaterialTheme.colorScheme.surface).padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                RhythmMetric.entries.forEach { option ->
                    val selected = option == metric
                    Surface(
                        onClick = { onMetricChange(option) },
                        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            option.label,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(summary, color = MaterialTheme.colorScheme.onSurface, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("$selectedShare% of total", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth().height(188.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
                values.forEachIndexed { index, value ->
                    val selected = index == selectedBucket
                    val targetHeight = if (value <= 0L) 0.dp else (112f * (value.toFloat() / maximum).coerceIn(0f, 1f)).dp
                    val animatedHeight by animateDpAsState(targetHeight, tween(320), label = "RhythmBar-$index")
                    Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                        Box(
                            Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(20.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .clickable { onBucketSelected(index) },
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                Modifier.fillMaxWidth().height(animatedHeight).clip(RoundedCornerShape(20.dp))
                                    .background(if (value <= 0L) Color.Transparent else if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.48f)),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                if (selected && value > 0L) {
                                    Image(
                                        painter = painterResource(R.drawable.clix_tick_mark),
                                        contentDescription = if (metric == RhythmMetric.LISTENING_TIME) "Most active listening time" else "Most active play period",
                                        modifier = Modifier.padding(top = 7.dp).size(16.dp),
                                        colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onPrimary)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(7.dp))
                        Text(
                            labels[index],
                            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                if (metric == RhythmMetric.LISTENING_TIME) "Listening time is grouped by the hour it was played." else "Play counts are grouped by the hour each track was started.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp
            )
            Spacer(Modifier.height(2.dp))
        }
    }
}

@Composable
private fun StatsMetricCard(title: String, value: String, subtitle: String, background: Color, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = background)) {
        Column(Modifier.fillMaxWidth().padding(15.dp)) {
            Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(9.dp))
            Text(value, color = MaterialTheme.colorScheme.onSurface, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
            Spacer(Modifier.height(6.dp))
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, maxLines = 2)
        }
    }
}
