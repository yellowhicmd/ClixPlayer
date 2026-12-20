package com.clix.player

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import java.security.MessageDigest

/** Local, portable Clix Player backup format. Credentials/tokens are intentionally excluded. */
object ClixBackup {
    private const val FORMAT_VERSION = 3

    enum class RestoreMode { REPLACE, MERGE }

    suspend fun write(
        context: Context,
        destination: Uri,
        songs: List<Song>,
        includeAudio: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val prefs = context.getSharedPreferences("clix_player_settings", Context.MODE_PRIVATE)
            context.contentResolver.openOutputStream(destination)?.use { output ->
                ZipOutputStream(BufferedOutputStream(output)).use { zip ->
                    val root = JSONObject()
                        .put("format", "clix-player-backup")
                        .put("version", FORMAT_VERSION)
                        .put("createdAt", System.currentTimeMillis())
                        .put("includesAudio", includeAudio)
                        .put("fileExtension", "clix")
                        .put("playlists", JSONArray(prefs.getString("playlists_json", "[]") ?: "[]"))
                        .put("songMetadataOverrides", JSONObject(prefs.getString("song_metadata_overrides", "{}") ?: "{}"))

                    val settings = JSONObject()
                    val safeKeys = listOf(
                        "theme_mode", "theme_color", "theme_color_manual", "launcher_icon", "playback_speed",
                        "copyright_text", "favorite_song_ids", "excluded_music_folders",
                        "library_tabs_visible", "library_tabs_hidden"
                    )
                    safeKeys.forEach { key ->
                        if (prefs.contains(key)) {
                            when (val value = prefs.all[key]) {
                                is String -> settings.put(key, value)
                                is Float -> settings.put(key, value.toDouble())
                                is Int -> settings.put(key, value)
                                is Long -> settings.put(key, value)
                                is Boolean -> settings.put(key, value)
                            }
                        }
                    }
                    if (!settings.has("favorite_song_ids")) {
                        settings.put("favorite_song_ids", prefs.getString("favorite_song_ids", "[]") ?: "[]")
                    }
                    root.put("settings", settings)

                    // Preserve the complete persistent app state, not only a short allow-list.
                    // Device performance telemetry and transient system sound picker URIs are
                    // deliberately excluded; active playback queue is never serialized.
                    val allPreferences = JSONObject()
                    prefs.all.forEach { (key, value) ->
                        if (key.startsWith("performance_") || key.startsWith("exoplayer_") ||
                            key == "pending_system_sound_uri") return@forEach
                        val encoded = when (value) {
                            is String -> JSONObject().put("type", "string").put("value", value)
                            is Boolean -> JSONObject().put("type", "boolean").put("value", value)
                            is Int -> JSONObject().put("type", "int").put("value", value)
                            is Long -> JSONObject().put("type", "long").put("value", value)
                            is Float -> JSONObject().put("type", "float").put("value", value.toDouble())
                            is Set<*> -> JSONObject().put("type", "stringSet").put("value", JSONArray(value.filterIsInstance<String>().sorted()))
                            else -> null
                        }
                        if (encoded != null) allPreferences.put(key, encoded)
                    }
                    root.put("preferences", allPreferences)

                    // Custom artist/song artwork is stored in app-private files. Embed those
                    // bytes and remember their old file URIs so restore can relink references.
                    val artworkManifest = JSONArray()
                    val artworkDir = java.io.File(context.filesDir, "artwork")
                    artworkDir.walkTopDown().filter { it.isFile && it.length() > 0L }.forEachIndexed { index, file ->
                        val relative = file.relativeTo(artworkDir).invariantSeparatorsPath
                        val entry = "artwork/$relative"
                        zip.putNextEntry(ZipEntry(entry))
                        file.inputStream().use { it.copyTo(zip, 32 * 1024) }
                        zip.closeEntry()
                        artworkManifest.put(JSONObject()
                            .put("entry", entry)
                            .put("relativePath", relative)
                            .put("oldUri", Uri.fromFile(file).toString()))
                    }
                    root.put("artwork", artworkManifest)

                    val audioManifest = JSONArray()
                    if (includeAudio) {
                        songs.forEachIndexed { index, song ->
                            val uri = song.uri
                            val extension = extensionFor(song, context.contentResolver)
                            val entryName = "audio/${index}_${safeName(song.title)}.$extension"
                            context.contentResolver.openInputStream(uri)?.use { input ->
                                zip.putNextEntry(ZipEntry(entryName))
                                val digest = MessageDigest.getInstance("SHA-256")
                                val buffer = ByteArray(64 * 1024)
                                var totalBytes = 0L
                                while (true) {
                                    val count = input.read(buffer)
                                    if (count <= 0) break
                                    digest.update(buffer, 0, count)
                                    zip.write(buffer, 0, count)
                                    totalBytes += count
                                }
                                zip.closeEntry()
                                audioManifest.put(
                                    JSONObject()
                                        .put("entry", entryName)
                                        .put("sha256", digest.digest().joinToString("") { "%02x".format(it) })
                                        .put("sizeBytes", totalBytes)
                                        .put("durationMs", song.duration)
                                        .put("sourceId", song.id)
                                        .put("title", song.title)
                                        .put("artist", song.artist)
                                        .put("album", song.album)
                                        .put("mime", mimeFor(song, context.contentResolver))
                                    )
                            }
                        }
                    }
                    root.put("audio", audioManifest)
                    zip.putNextEntry(ZipEntry("clix-backup.json"))
                    zip.write(root.toString(2).toByteArray(Charsets.UTF_8))
                    zip.closeEntry()
                }
            } ?: error("Could not open the selected backup location")
        }
    }

    suspend fun restore(
        context: Context,
        source: Uri,
        mode: RestoreMode = RestoreMode.REPLACE
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            var restoredAudio = 0
            ZipFileDescriptor.open(context, source).use { zip ->
                val manifest = JSONObject(zip.readText("clix-backup.json"))
                require(manifest.optString("format") == "clix-player-backup") { "Not a Clix Player backup" }
                require(manifest.optInt("version", 0) in 1..FORMAT_VERSION) { "Unsupported backup version" }

                val prefs = context.getSharedPreferences("clix_player_settings", Context.MODE_PRIVATE)
                val editor = prefs.edit()
                if (mode == RestoreMode.REPLACE) editor.clear()
                val allPreferences = manifest.optJSONObject("preferences")
                if (allPreferences != null) {
                    val keys = allPreferences.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val item = allPreferences.optJSONObject(key) ?: continue
                        if (mode == RestoreMode.MERGE && prefs.contains(key)) continue
                        val value = item.opt("value")
                        when (item.optString("type")) {
                            "string" -> editor.putString(key, value as? String ?: "")
                            "boolean" -> editor.putBoolean(key, value as? Boolean ?: false)
                            "int" -> editor.putInt(key, (value as? Number)?.toInt() ?: 0)
                            "long" -> editor.putLong(key, (value as? Number)?.toLong() ?: 0L)
                            "float" -> editor.putFloat(key, (value as? Number)?.toFloat() ?: 0f)
                            "stringSet" -> {
                                val array = item.optJSONArray("value") ?: JSONArray()
                                editor.putStringSet(key, (0 until array.length()).map { array.optString(it) }.toSet())
                            }
                        }
                    }
                }
                val settings = manifest.optJSONObject("settings")
                if (settings != null && allPreferences == null) {
                    settings.keys().forEach { key ->
                        if (mode == RestoreMode.MERGE && prefs.contains(key)) return@forEach
                        when (val value = settings.get(key)) {
                            is String -> editor.putString(key, value)
                            is Boolean -> editor.putBoolean(key, value)
                            is Number -> editor.putFloat(key, value.toFloat())
                        }
                    }
                }
                if (allPreferences == null) {
                    if (mode == RestoreMode.REPLACE || !prefs.contains("playlists_json"))
                        editor.putString("playlists_json", manifest.optJSONArray("playlists")?.toString() ?: "[]")
                    if (mode == RestoreMode.REPLACE || !prefs.contains("song_metadata_overrides"))
                        editor.putString("song_metadata_overrides", manifest.optJSONObject("songMetadataOverrides")?.toString() ?: "{}")
                }

                val artworkUriRemap = mutableMapOf<String, String>()
                val artwork = manifest.optJSONArray("artwork") ?: JSONArray()
                for (i in 0 until artwork.length()) {
                    val item = artwork.optJSONObject(i) ?: continue
                    val entry = item.optString("entry")
                    val relative = item.optString("relativePath")
                    if (!entry.startsWith("artwork/") || entry.contains("..") || relative.isBlank() ||
                        relative.startsWith("/") || relative.split('/').any { it == ".." }) continue
                    if (!zip.containsEntry(entry)) error("The backup is missing artwork data")
                    val target = java.io.File(context.filesDir, "artwork/$relative")
                    val rootDir = java.io.File(context.filesDir, "artwork").canonicalFile
                    if (!target.canonicalFile.toPath().startsWith(rootDir.toPath())) continue
                    target.parentFile?.mkdirs()
                    val temp = java.io.File(target.parentFile, target.name + ".restore-tmp")
                    try {
                        zip.openStream(entry).use { input -> temp.outputStream().use { input.copyTo(it, 32 * 1024) } }
                        if (target.exists()) target.delete()
                        if (!temp.renameTo(target)) temp.copyTo(target, overwrite = true).also { temp.delete() }
                    } finally { if (temp.exists()) temp.delete() }
                    val oldUri = item.optString("oldUri")
                    if (oldUri.isNotBlank()) artworkUriRemap[oldUri] = Uri.fromFile(target).toString()
                }

                // Rewrite every stored reference to an embedded artwork file before commit.
                if (artworkUriRemap.isNotEmpty() && allPreferences != null) {
                    artworkUriRemap.forEach { (oldUri, newUri) ->
                        val keys = allPreferences.keys()
                        while (keys.hasNext()) {
                            val key = keys.next()
                            val item = allPreferences.optJSONObject(key) ?: continue
                            if (item.optString("type") == "string") {
                                val oldValue = item.optString("value")
                                if (oldValue.contains(oldUri)) item.put("value", oldValue.replace(oldUri, newUri))
                            }
                        }
                    }
                    val keys = allPreferences.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val item = allPreferences.optJSONObject(key) ?: continue
                        if (item.optString("type") == "string") {
                            val value = item.optString("value")
                            when (key) {
                                "artist_artwork_overrides", "song_metadata_overrides", "playlists_json" ->
                                    item.put("value", artworkUriRemap.entries.fold(value) { acc, pair -> acc.replace(pair.key, pair.value) })
                            }
                        }
                    }
                    // Rebuild editor entries after URI remapping.
                    val keys2 = allPreferences.keys()
                    while (keys2.hasNext()) {
                        val key = keys2.next()
                        val item = allPreferences.optJSONObject(key) ?: continue
                        if (item.optString("type") == "string") editor.putString(key, item.optString("value"))
                    }
                }
                if (allPreferences != null) {
                    if (mode == RestoreMode.REPLACE || !prefs.contains("playlists_json"))
                        allPreferences.optJSONObject("playlists_json")?.let { editor.putString("playlists_json", it.optString("value", "[]")) }
                    if (mode == RestoreMode.REPLACE || !prefs.contains("song_metadata_overrides"))
                        allPreferences.optJSONObject("song_metadata_overrides")?.let { editor.putString("song_metadata_overrides", it.optString("value", "{}")) }
                }
                editor.apply()

                val audio = manifest.optJSONArray("audio") ?: JSONArray()
                val restoredIds = mutableMapOf<Long, Long>()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    for (i in 0 until audio.length()) {
                        val item = audio.optJSONObject(i) ?: continue
                        val entry = item.optString("entry").takeIf {
                            it.isNotBlank() && it.startsWith("audio/") && !it.contains("..") && !it.startsWith("/")
                        } ?: continue
                        require(zip.containsEntry(entry)) { "The backup is missing an audio file" }
                        val displayName = safeName(item.optString("title", "Clix restored audio"))
                        val mime = item.optString("mime", "audio/mpeg")
                        val values = android.content.ContentValues().apply {
                            put(MediaStore.Audio.Media.DISPLAY_NAME, "$displayName.${extensionForMime(mime)}")
                            put(MediaStore.Audio.Media.MIME_TYPE, mime)
                            put(MediaStore.Audio.Media.TITLE, displayName)
                            put(MediaStore.Audio.Media.ARTIST, item.optString("artist", "Unknown artist"))
                            put(MediaStore.Audio.Media.ALBUM, item.optString("album", "Unknown album"))
                            put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_MUSIC + "/Clix Player")
                            put(MediaStore.Audio.Media.IS_PENDING, 1)
                        }
                        val target = context.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values) ?: continue
                        try {
                            context.contentResolver.openOutputStream(target)?.use { output -> zip.openStream(entry).use { it.copyTo(output, 64 * 1024) } }
                            values.clear()
                            values.put(MediaStore.Audio.Media.IS_PENDING, 0)
                            context.contentResolver.update(target, values, null, null)
                            item.optLong("sourceId", Long.MIN_VALUE).takeIf { it != Long.MIN_VALUE }?.let { restoredIds[it] = android.content.ContentUris.parseId(target) }
                            restoredAudio++
                        } catch (e: Exception) {
                            context.contentResolver.delete(target, null, null)
                            throw e
                        }
                    }
                }
                if (restoredIds.isNotEmpty()) {
                    val playlists = try { JSONArray(prefs.getString("playlists_json", "[]") ?: "[]") }
                        catch (_: Exception) { JSONArray(manifest.optJSONArray("playlists")?.toString() ?: "[]") }
                    for (i in 0 until playlists.length()) {
                        val playlist = playlists.optJSONObject(i) ?: continue
                        val ids = playlist.optJSONArray("songIds") ?: continue
                        val updated = JSONArray()
                        for (j in 0 until ids.length()) {
                            val oldId = ids.optLong(j)
                            updated.put(restoredIds[oldId] ?: oldId)
                        }
                        playlist.put("songIds", updated)
                    }

                    val oldOverrides = try { JSONObject(prefs.getString("song_metadata_overrides", "{}") ?: "{}") }
                        catch (_: Exception) { manifest.optJSONObject("songMetadataOverrides") ?: JSONObject() }
                    val remappedOverrides = JSONObject()
                    val overrideKeys = oldOverrides.keys()
                    while (overrideKeys.hasNext()) {
                        val oldKey = overrideKeys.next()
                        val newKey = oldKey.toLongOrNull()?.let { restoredIds[it]?.toString() } ?: oldKey
                        remappedOverrides.put(newKey, oldOverrides.get(oldKey))
                    }

                    val favoritesRaw = prefs.getString("favorite_song_ids", "[]") ?: "[]"
                    val oldFavorites = JSONArray(favoritesRaw)
                    val remappedFavorites = JSONArray()
                    for (i in 0 until oldFavorites.length()) {
                        val oldId = oldFavorites.optLong(i)
                        remappedFavorites.put(restoredIds[oldId] ?: oldId)
                    }

                    prefs.edit()
                        .putString("playlists_json", playlists.toString())
                        .putString("song_metadata_overrides", remappedOverrides.toString())
                        .putString("favorite_song_ids", remappedFavorites.toString())
                        .apply()
                }
            }
            restoredAudio
        }
    }

    private fun safeName(value: String): String = value.replace(Regex("[^A-Za-z0-9._-]"), "_").take(80).ifBlank { "track" }

    private fun extensionFor(song: Song, resolver: ContentResolver): String {
        val mime = mimeFor(song, resolver)
        return extensionForMime(mime)
    }

    private fun mimeFor(song: Song, resolver: ContentResolver): String =
        resolver.getType(song.uri) ?: "audio/mpeg"

    private fun extensionForMime(mime: String): String = when (mime.lowercase()) {
        "audio/flac" -> "flac"
        "audio/wav", "audio/x-wav" -> "wav"
        "audio/ogg" -> "ogg"
        "audio/mp4", "audio/m4a" -> "m4a"
        "audio/aac" -> "aac"
        else -> "mp3"
    }

    private class ZipFileDescriptor private constructor(private val zipFile: ZipFile, private val tempFile: java.io.File) : AutoCloseable {
        fun containsEntry(name: String): Boolean = zipFile.getEntry(name) != null
        fun readText(name: String): String {
            val entry = zipFile.getEntry(name) ?: error("This is not a valid Clix backup")
            require(entry.size in 0L..(4L * 1024L * 1024L)) { "Backup manifest is too large or invalid" }
            return zipFile.getInputStream(entry).bufferedReader().use { it.readText() }
        }
        fun openStream(name: String) = zipFile.getInputStream(zipFile.getEntry(name) ?: error("Missing audio data in backup"))
        override fun close() { zipFile.close(); tempFile.delete() }

        companion object {
            fun open(context: Context, uri: Uri): ZipFileDescriptor {
                val temp = java.io.File.createTempFile("clix-backup-", ".zip", context.cacheDir)
                context.contentResolver.openInputStream(uri)?.use { input -> temp.outputStream().use { input.copyTo(it) } }
                    ?: error("Could not read the backup")
                return ZipFileDescriptor(ZipFile(temp), temp)
            }
        }
    }
}
