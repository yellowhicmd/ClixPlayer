package com.clix.player

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

internal data class ListeningPlayEvent(val songId: Long, val playedAt: Long)

/** Small, local-only history store. It never stores file paths, titles or artist names. */
internal object ListeningStatsStore {
    private const val PREFS = "clix_player_settings"
    private const val EVENTS_KEY = "listening_play_events"
    private const val LEGACY_DAY_MS_KEY = "listening_day_ms"
    private const val LEGACY_HOUR_MS_KEY = "listening_hour_ms"
    private const val DAY_MS_PREFIX = "listening_day_ms_"
    private const val HOUR_MS_PREFIX = "listening_hour_ms_"
    private const val DURATION_MIGRATED_KEY = "listening_duration_keys_migrated"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun recordPlay(context: Context, songId: Long, at: Long = System.currentTimeMillis()) {
        if (songId <= 0L) return
        synchronized(this) {
            val existing = try { JSONArray(prefs(context).getString(EVENTS_KEY, "[]") ?: "[]") } catch (_: Exception) { JSONArray() }
            val last = if (existing.length() > 0) existing.optJSONObject(existing.length() - 1) else null
            if (last != null && last.optLong("id") == songId && at - last.optLong("at") < 4_000L) return
            val next = JSONArray()
            val start = maxOf(0, existing.length() - 999)
            for (i in start until existing.length()) next.put(existing.getJSONObject(i))
            next.put(JSONObject().put("id", songId).put("at", at))
            prefs(context).edit().putString(EVENTS_KEY, next.toString()).apply()
        }
    }

    fun addListeningTime(context: Context, songId: Long, durationMs: Long, at: Long = System.currentTimeMillis()) {
        if (songId <= 0L || durationMs <= 0L) return
        val zone = ZoneId.systemDefault()
        val dateTime = Instant.ofEpochMilli(at).atZone(zone)
        val dayKey = dateTime.toLocalDate().toString()
        val hourKey = "$dayKey-${dateTime.hour.toString().padStart(2, '0')}"
        synchronized(this) {
            val p = prefs(context)
            migrateLegacyDurationMaps(p)
            val dayPreferenceKey = DAY_MS_PREFIX + dayKey
            val hourPreferenceKey = HOUR_MS_PREFIX + hourKey
            p.edit()
                .putLong(dayPreferenceKey, p.getLong(dayPreferenceKey, 0L) + durationMs)
                .putLong(hourPreferenceKey, p.getLong(hourPreferenceKey, 0L) + durationMs)
                .apply()
        }
    }

    fun readEvents(context: Context): List<ListeningPlayEvent> {
        val raw = prefs(context).getString(EVENTS_KEY, "[]") ?: "[]"
        return try {
            val json = JSONArray(raw)
            buildList {
                for (i in 0 until json.length()) {
                    val item = json.optJSONObject(i) ?: continue
                    val id = item.optLong("id")
                    val at = item.optLong("at")
                    if (id > 0L && at > 0L) add(ListeningPlayEvent(id, at))
                }
            }.asReversed()
        } catch (_: Exception) { emptyList() }
    }

    fun readDayDurations(context: Context): Map<LocalDate, Long> {
        val p = prefs(context)
        migrateLegacyDurationMaps(p)
        return buildMap {
            p.all.forEach { (key, value) ->
                if (key.startsWith(DAY_MS_PREFIX)) {
                    val date = runCatching { LocalDate.parse(key.removePrefix(DAY_MS_PREFIX)) }.getOrNull()
                    val duration = (value as? Number)?.toLong()
                    if (date != null && duration != null && duration > 0L) put(date, duration)
                }
            }
        }
    }

    fun readHourDurations(context: Context): Map<String, Long> {
        val p = prefs(context)
        migrateLegacyDurationMaps(p)
        return buildMap {
            p.all.forEach { (key, value) ->
                if (key.startsWith(HOUR_MS_PREFIX)) {
                    val hourKey = key.removePrefix(HOUR_MS_PREFIX)
                    val duration = (value as? Number)?.toLong()
                    if (hourKey.length == 13 && duration != null && duration > 0L) put(hourKey, duration)
                }
            }
        }
    }

    /** Migrate the first prototype's JSON totals to O(1) per-day/per-hour preferences. */
    private fun migrateLegacyDurationMaps(preferences: android.content.SharedPreferences) {
        if (preferences.getBoolean(DURATION_MIGRATED_KEY, false)) return
        synchronized(this) {
            if (preferences.getBoolean(DURATION_MIGRATED_KEY, false)) return
            val editor = preferences.edit()
            runCatching {
                val legacyDays = JSONObject(preferences.getString(LEGACY_DAY_MS_KEY, "{}") ?: "{}")
                val keys = legacyDays.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val value = legacyDays.optLong(key)
                    if (runCatching { LocalDate.parse(key) }.isSuccess && value > 0L) editor.putLong(DAY_MS_PREFIX + key, value)
                }
            }
            runCatching {
                val legacyHours = JSONObject(preferences.getString(LEGACY_HOUR_MS_KEY, "{}") ?: "{}")
                val keys = legacyHours.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val value = legacyHours.optLong(key)
                    if (key.length == 13 && value > 0L) editor.putLong(HOUR_MS_PREFIX + key, value)
                }
            }
            editor.remove(LEGACY_DAY_MS_KEY)
                .remove(LEGACY_HOUR_MS_KEY)
                .putBoolean(DURATION_MIGRATED_KEY, true)
                .apply()
        }
    }
}

internal enum class ListeningPeriod(val label: String) {
    TODAY("Today"), WEEK("Week to Date"), MONTH("Month to Date"), YEAR("Year to Date"), ALL("All Time")
}

internal fun periodStart(period: ListeningPeriod, today: LocalDate = LocalDate.now()): LocalDate? = when (period) {
    ListeningPeriod.TODAY -> today
    ListeningPeriod.WEEK -> today.minusDays((today.dayOfWeek.value - 1).toLong())
    ListeningPeriod.MONTH -> today.withDayOfMonth(1)
    ListeningPeriod.YEAR -> today.withDayOfYear(1)
    ListeningPeriod.ALL -> null
}

internal fun List<ListeningPlayEvent>.forPeriod(period: ListeningPeriod): List<ListeningPlayEvent> {
    val start = periodStart(period) ?: return this
    val zone = ZoneId.systemDefault()
    return filter { Instant.ofEpochMilli(it.playedAt).atZone(zone).toLocalDate() >= start }
}

internal fun formatListeningTime(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return when {
        hours > 0 -> "${hours}h ${minutes}m"
        minutes > 0 -> "${minutes}m"
        else -> "${seconds}s"
    }
}

internal fun createDailyMix(songs: List<Song>, events: List<ListeningPlayEvent>, favorites: Set<Long>): List<Song> {
    if (songs.isEmpty()) return emptyList()
    val songById = songs.associateBy { it.id }
    val counts = events.groupingBy { it.songId }.eachCount()
    val topArtistKeys = events.mapNotNull { event -> songById[event.songId]?.artist }
        .filter { it.isNotBlank() }
        .groupingBy { it.trim().lowercase(Locale.ROOT) }.eachCount().entries.sortedByDescending { it.value }
        .take(4).map { it.key }.toSet()
    val favoriteSongs = songs.filter { it.id in favorites }
    val familiar = songs.filter { it.artist.trim().lowercase(Locale.ROOT) in topArtistKeys }
    val ranked = songs.sortedWith(compareByDescending<Song> { counts[it.id] ?: 0 }.thenByDescending { it.id in favorites })
    val pool = (ranked.take(10) + favoriteSongs + familiar + ranked).distinctBy { it.id }
    val seed = LocalDate.now().toEpochDay().toInt()
    return (pool.take(18) + pool.drop(18).shuffled(kotlin.random.Random(seed))).distinctBy { it.id }.take(27)
}

