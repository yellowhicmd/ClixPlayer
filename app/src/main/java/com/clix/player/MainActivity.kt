
package com.clix.player

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.graphics.BitmapFactory
import android.graphics.Bitmap
import android.util.LruCache
import android.util.Log
import android.graphics.drawable.ColorDrawable
import android.content.res.Configuration
import android.content.ContentUris
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.media.MediaMetadataRetriever
import android.media.RingtoneManager
import android.provider.OpenableColumns
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Job

// --------------------------------------------------
// CLIX PLAYER COLOURS
// --------------------------------------------------


// Edit this URL once the exact Clix Player repository URL is finalized.
private const val GITHUB_PROFILE_URL = "https://github.com/yellowhicmd/ClixPlayer"
private const val SONG_DELETE_REQUEST_CODE = 702

// --------------------------------------------------
// SONG DATA
// --------------------------------------------------

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val duration: Long,
    val uri: android.net.Uri,
    val artworkUri: String? = null,
    val genre: String = "Unknown genre",
    val folderPath: String = "Unknown folder",
    val sourceTitle: String = title,
    val sourceArtist: String = artist,
    val sourceAlbum: String = album,
    val sourceDuration: Long = duration
)

private data class LibraryCategoryIndexes(
    val albums: Map<String, Int>,
    val artists: Map<String, Int>,
    val genres: Map<String, Int>,
    val folders: Map<String, Int>
)

// Artwork is cached at a bounded resolution. The small in-memory LRU is shared by
// the edit preview, full player and mini-player so they do not repeatedly decode
// the same large source image during recomposition.
private object ArtworkBitmapCache {
    private val cache = object : LruCache<String, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    @Synchronized fun get(key: String): Bitmap? = cache.get(key)
    @Synchronized fun put(key: String, bitmap: Bitmap) { cache.put(key, bitmap) }
    @Synchronized fun remove(key: String) { cache.remove(key) }
}

// Album-art URI state is isolated per album identity so discovering one cover
// only invalidates composables that observe that specific album.
private object ArtworkResolutionState {
    // Each album identity owns its own observable state. A shared SnapshotStateMap
    // invalidates every reader when any album cover is discovered; isolated states
    // limit recomposition to rows that actually use the changed album artwork.
    private val states = java.util.concurrent.ConcurrentHashMap<String, androidx.compose.runtime.MutableState<String?>>()

    private fun stateFor(identity: String) = states.computeIfAbsent(identity) { mutableStateOf(null) }

    fun get(identity: String): String? = stateFor(identity).value

    fun set(identity: String, uri: String) {
        stateFor(identity).value = uri
    }

    fun clear() {
        states.values.forEach { state -> state.value = null }
    }

    fun invalidateUri(uri: String) {
        states.values.forEach { state ->
            if (state.value == uri) state.value = null
        }
    }
}

private fun songArtworkIdentity(song: Song): String {
    fun normalize(value: String) = value.trim().lowercase(java.util.Locale.ROOT).replace(Regex("\\s+"), " ")
    return if (song.album.isNotBlank() && song.album != "Unknown album") {
        "album:${normalize(song.artist)}:${normalize(song.album)}"
    } else {
        "track:${song.uri}"
    }
}

private fun artworkSampleSize(width: Int, height: Int, maxDimension: Int): Int {
    if (width <= 0 || height <= 0) return 1
    var sample = 1
    while (width / sample > maxDimension || height / sample > maxDimension) {
        sample *= 2
    }
    return sample
}

private val inFlightArtworkDecodes = java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.CompletableFuture<Bitmap?>>()

private fun decodeArtworkUri(context: android.content.Context, artworkUri: String, maxDimension: Int = 768): Bitmap? {
    // Include target size in the key: a small thumbnail must not satisfy a later
    // request for larger player artwork with an undersized bitmap.
    val cacheKey = "$maxDimension:$artworkUri"
    ArtworkBitmapCache.get(cacheKey)?.let { return it }

    val promise = java.util.concurrent.CompletableFuture<Bitmap?>()
    val existing = inFlightArtworkDecodes.putIfAbsent(cacheKey, promise)
    if (existing != null) {
        return try {
            existing.get()
        } catch (interrupted: InterruptedException) {
            Thread.currentThread().interrupt()
            null
        } catch (_: java.util.concurrent.ExecutionException) {
            null
        }
    }

    try {
        // Recheck after claiming the in-flight key to close the cache-miss race.
        ArtworkBitmapCache.get(cacheKey)?.let {
            promise.complete(it)
            return it
        }
        val uri = Uri.parse(artworkUri)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            promise.complete(null)
            return null
        }

        val options = BitmapFactory.Options().apply {
            inSampleSize = artworkSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        }
        if (decoded != null) ArtworkBitmapCache.put(cacheKey, decoded)
        promise.complete(decoded)
        return decoded
    } catch (_: Exception) {
        promise.complete(null)
        return null
    } finally {
        inFlightArtworkDecodes.remove(cacheKey, promise)
    }
}

private fun sha256(value: String): String = java.security.MessageDigest.getInstance("SHA-256")
    .digest(value.toByteArray(Charsets.UTF_8))
    .joinToString("") { "%02x".format(it) }

private fun artworkFingerprint(title: String, artist: String, album: String, duration: Long): String {
    fun normalize(value: String): String = value.trim().lowercase(java.util.Locale.ROOT)
        .replace(Regex("\\s+"), " ")
    val stableDuration = (duration.coerceAtLeast(0L) / 1000L).toString()
    return sha256(listOf(title, artist, album, stableDuration).joinToString("\\u0000") { normalize(it) })
}

private fun artworkFingerprint(song: Song): String = artworkFingerprint(
    song.sourceTitle,
    song.sourceArtist,
    song.sourceAlbum,
    song.sourceDuration
)

// Embedded album covers are also persisted on disk. Keep this cache bounded so
// repeated library scans cannot turn it into an ever-growing source of storage use.
private const val MAX_EMBEDDED_ARTWORK_CACHE_BYTES = 128L * 1024 * 1024
private const val EMBEDDED_ARTWORK_CACHE_TRIM_TARGET_BYTES = 102L * 1024 * 1024
private val embeddedArtworkCommitLock = Any()

private fun trimEmbeddedArtworkDiskCache(directory: java.io.File) {
    val files = directory.listFiles { file -> file.isFile && file.extension.equals("jpg", ignoreCase = true) }
        ?.toList() ?: return
    var totalBytes = files.sumOf { it.length() }
    if (totalBytes <= MAX_EMBEDDED_ARTWORK_CACHE_BYTES) return

    // Retain the most recently used covers and trim in one pass after a write.
    files.sortedBy { it.lastModified() }.forEach { file ->
        if (totalBytes <= EMBEDDED_ARTWORK_CACHE_TRIM_TARGET_BYTES) return
        val size = file.length()
        if (file.delete()) {
            totalBytes -= size
            val deletedUri = Uri.fromFile(file).toString()
            EmbeddedArtworkResolutionCache.entries.entries.removeIf { it.value == deletedUri }
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                ArtworkResolutionState.invalidateUri(deletedUri)
            }
        }
    }
}

private fun cacheEmbeddedArtworkBytes(
    context: android.content.Context,
    sourceUri: Uri,
    artworkBytes: ByteArray,
    cacheIdentity: String = sourceUri.toString()
): String? {
    if (artworkBytes.isEmpty() || artworkBytes.size > 20 * 1024 * 1024) return null
    return try {
        val key = sha256(cacheIdentity)
        val directory = java.io.File(context.filesDir, "artwork/embedded").apply { mkdirs() }
        val target = java.io.File(directory, "$key.jpg")
        if (target.isFile && target.length() > 0L) {
            target.setLastModified(System.currentTimeMillis())
            return Uri.fromFile(target).toString()
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(artworkBytes, 0, artworkBytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = artworkSampleSize(bounds.outWidth, bounds.outHeight, 768)
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        val bitmap = BitmapFactory.decodeByteArray(artworkBytes, 0, artworkBytes.size, options) ?: return null
        val temp = java.io.File(directory, "$key-${java.util.UUID.randomUUID()}.tmp")
        try {
            java.io.FileOutputStream(temp).use { stream ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 90, stream)) return null
                stream.flush()
            }
            val committed = synchronized(embeddedArtworkCommitLock) {
                val stored = if (target.isFile && target.length() > 0L) {
                    target.setLastModified(System.currentTimeMillis())
                    true
                } else {
                    if (target.exists()) target.delete()
                    if (temp.renameTo(target)) true
                    else runCatching { temp.copyTo(target, overwrite = false) }.isSuccess
                }
                if (stored) {
                    target.setLastModified(System.currentTimeMillis())
                    trimEmbeddedArtworkDiskCache(directory)
                }
                stored
            }
            if (!committed || !target.isFile || target.length() <= 0L) return null
            target.setLastModified(System.currentTimeMillis())
            Uri.fromFile(target).toString()
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
            if (temp.exists()) temp.delete()
        }
    } catch (_: Exception) {
        null
    }
}

private val inFlightEmbeddedArtwork = java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.CompletableFuture<String?>>()

private object EmbeddedArtworkResolutionCache {
    // Empty string is a negative result for one source track only. A different
    // track in the same album may still contain the shared album picture. The
    // cache is cleared on refresh so newly edited metadata can be discovered.
    val entries = java.util.concurrent.ConcurrentHashMap<String, String>()
    fun clear() = entries.clear()
}

private fun cacheEmbeddedArtwork(
    context: android.content.Context,
    sourceUri: Uri,
    cacheIdentity: String = sourceUri.toString()
): String? {
    val cacheKey = sha256(cacheIdentity)
    val missingTrackKey = "missing:${sha256(sourceUri.toString())}"
    EmbeddedArtworkResolutionCache.entries[cacheKey]?.let { cached ->
        if (cached.isBlank()) return null
        val cachedFilePath = runCatching { Uri.parse(cached).path }.getOrNull()
        val cachedFile = cachedFilePath?.let { java.io.File(it) }
        if (cachedFile == null || cachedFile.isFile) {
            cachedFile?.setLastModified(System.currentTimeMillis())
            return cached
        }
        EmbeddedArtworkResolutionCache.entries.remove(cacheKey, cached)
    }
    if (EmbeddedArtworkResolutionCache.entries.containsKey(missingTrackKey)) return null

    val cachedFile = java.io.File(
        java.io.File(context.filesDir, "artwork/embedded"),
        "$cacheKey.jpg"
    )
    if (cachedFile.isFile && cachedFile.length() > 0L) {
        cachedFile.setLastModified(System.currentTimeMillis())
        return Uri.fromFile(cachedFile).toString().also { EmbeddedArtworkResolutionCache.entries[cacheKey] = it }
    }

    // Deduplicate the same source track only. Different tracks in the same album
    // must still be checked independently because some files have no embedded art.
    val inFlightKey = "$cacheKey:${sha256(sourceUri.toString())}"
    val promise = java.util.concurrent.CompletableFuture<String?>()
    val existing = inFlightEmbeddedArtwork.putIfAbsent(inFlightKey, promise)
    if (existing != null) {
        return try {
            existing.get()
        } catch (interrupted: InterruptedException) {
            Thread.currentThread().interrupt()
            null
        } catch (_: java.util.concurrent.ExecutionException) {
            null
        }
    }

    try {
        EmbeddedArtworkResolutionCache.entries[cacheKey]?.let { cached ->
            val result = cached.takeIf { it.isNotEmpty() }
            promise.complete(result)
            return result
        }
        if (EmbeddedArtworkResolutionCache.entries.containsKey(missingTrackKey)) {
            promise.complete(null)
            return null
        }
        if (cachedFile.isFile && cachedFile.length() > 0L) {
            val result = Uri.fromFile(cachedFile).toString()
            EmbeddedArtworkResolutionCache.entries[cacheKey] = result
            promise.complete(result)
            return result
        }

        val resolved = try {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context.applicationContext, sourceUri)
                val bytes = retriever.embeddedPicture
                if (bytes == null) null else cacheEmbeddedArtworkBytes(context.applicationContext, sourceUri, bytes, cacheIdentity)
            } finally {
                retriever.release()
            }
        } catch (_: Exception) {
            null
        }
        if (resolved == null) {
            // Negative-cache this file only. Another song in the same album may
            // still contain the shared album picture and populate the shared album file.
            EmbeddedArtworkResolutionCache.entries[missingTrackKey] = ""
        } else {
            EmbeddedArtworkResolutionCache.entries[cacheKey] = resolved
        }
        promise.complete(resolved)
        return resolved
    } catch (_: Exception) {
        promise.complete(null)
        return null
    } finally {
        inFlightEmbeddedArtwork.remove(inFlightKey, promise)
    }
}

// Copy a user-picked image into app-private storage. That makes artwork survive the
// picker closing and avoids relying on temporary provider URI grants at playback time.
private fun persistArtworkImage(
    context: android.content.Context,
    sourceUri: Uri,
    songId: Long
): String? {
    return try {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(sourceUri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val mimeType = resolver.getType(sourceUri).orEmpty().lowercase()
        val keepPng = mimeType == "image/png"
        val extension = if (keepPng) "png" else "jpg"
        val options = BitmapFactory.Options().apply {
            inSampleSize = artworkSampleSize(bounds.outWidth, bounds.outHeight, 768)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap = resolver.openInputStream(sourceUri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: return null

        val directory = java.io.File(context.filesDir, "artwork/custom").apply { mkdirs() }
        // A fresh path is important: it invalidates Compose and bitmap-cache keys even
        // when the user replaces a JPG with another JPG for the same song.
        val target = java.io.File(directory, "song_${songId}_${System.nanoTime()}.$extension")
        val temp = java.io.File(directory, "${target.name}.tmp")
        try {
            java.io.FileOutputStream(temp).use { stream ->
                val format = if (keepPng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                if (!bitmap.compress(format, if (keepPng) 100 else 91, stream)) return null
                stream.flush()
            }
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            if (!target.isFile || target.length() <= 0L) return null
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
            if (temp.exists()) temp.delete()
        }
        Uri.fromFile(target).toString().also { ArtworkBitmapCache.remove(it) }
    } catch (_: Exception) {
        null
    }
}

private fun resolveSongArtworkUri(context: android.content.Context, song: Song): String? {
    val customUri = song.artworkUri?.takeIf { it.isNotBlank() }
    if (customUri != null && decodeArtworkUri(context, customUri, maxDimension = 512) != null) {
        return customUri
    }
    return cacheEmbeddedArtwork(context, song.uri, songArtworkIdentity(song))
}

private fun loadSongArtworkBitmap(context: android.content.Context, song: Song): Bitmap? {
    val resolvedUri = resolveSongArtworkUri(context, song) ?: return null
    return decodeArtworkUri(context, resolvedUri, maxDimension = 512)
}

private fun normalizeArtistIdentity(name: String): String =
    java.text.Normalizer.normalize(name, java.text.Normalizer.Form.NFKC)
        .filterNot { it == '\u00AD' || it == '\u200B' || it == '\u200E' || it == '\u200F' || it == '\u2060' || it == '\uFEFF' }
        .trim()
        .lowercase(java.util.Locale.ROOT)
        .replace(Regex("\\s+"), " ")

private fun artistArtworkKey(name: String): String = normalizeArtistIdentity(name)

private fun readArtistArtworkOverrides(context: android.content.Context): Map<String, String> {
    return try {
        val raw = context.getSharedPreferences("clix_player_settings", android.content.Context.MODE_PRIVATE)
            .getString("artist_artwork_overrides", "{}") ?: "{}"
        val json = org.json.JSONObject(raw)
        buildMap {
            val keys = json.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                json.optString(key).takeIf { it.isNotBlank() && it != "null" }?.let {
                    // Normalize legacy keys as they are loaded so existing artist
                    // artwork remains attached after identity normalization.
                    put(artistArtworkKey(key), it)
                }
            }
        }
    } catch (_: Exception) { emptyMap() }
}

internal fun persistArtistArtworkImage(
    context: android.content.Context,
    sourceUri: Uri,
    artistName: String
): String? {
    return try {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(sourceUri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = artworkSampleSize(bounds.outWidth, bounds.outHeight, 768)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap = resolver.openInputStream(sourceUri)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return null
        val directory = java.io.File(context.filesDir, "artwork/artists").apply { mkdirs() }
        val prefix = "artist_${sha256(artistArtworkKey(artistName)).take(20)}"
        val target = java.io.File(directory, "${prefix}_${System.nanoTime()}.jpg")
        val temp = java.io.File(directory, "${target.name}.tmp")
        try {
            java.io.FileOutputStream(temp).use { stream ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 92, stream)) return null
                stream.flush()
            }
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            if (!target.isFile || target.length() <= 0L) return null
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
            if (temp.exists()) temp.delete()
        }
        directory.listFiles()?.filter { it.name.startsWith(prefix + "_") && it != target }?.forEach { it.delete() }
        Uri.fromFile(target).toString().also { ArtworkBitmapCache.remove(it) }
    } catch (_: Exception) { null }
}

// --------------------------------------------------
// MAIN ACTIVITY
// --------------------------------------------------

private data class MiniPlayerUndoSnapshot(
    val mediaItems: List<MediaItem>,
    val currentIndex: Int,
    val currentPositionMs: Long,
    val wasPlaying: Boolean,
    val activePlaylistId: String?
)

class MainActivity : ComponentActivity() {

    private fun updateWindowThemeBackground(themeMode: String) {
        val systemDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val dark = when (themeMode) {
            "Dark" -> true
            "Light" -> false
            else -> systemDark
        }
        val background = if (dark) android.graphics.Color.rgb(16, 17, 20) else android.graphics.Color.rgb(238, 243, 248)
        window.setBackgroundDrawable(ColorDrawable(background))
        window.statusBarColor = background
        window.navigationBarColor = background
    }

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var externalIntentJob: Job? = null

    private val controllerState =
        mutableStateOf<MediaController?>(null)

    private val songs = mutableStateOf<List<Song>>(emptyList())
    private val currentSong = mutableStateOf<Song?>(null)
    private val externalSong = mutableStateOf<Song?>(null)
    private val isPlaying = mutableStateOf(false)
    private val externalModeState = mutableStateOf(false)
    private var pendingSongId: Long? = null
    private var pendingShuffleSongIds: List<Long>? = null
    private var pendingCollectionSongIds: List<Long>? = null
    private var pendingCollectionSelectedId: Long? = null
    // Prevent a late Media3 callback from restoring the previous song while a
    // newly selected folder/song item is replacing the controller timeline.
    private var pendingExpectedMediaId: String? = null
    private val playlistsState = mutableStateOf<List<MusicPlaylist>>(emptyList())
    private val activePlaylistIdState = mutableStateOf<String?>(null)
    private val playbackSpeedState = mutableStateOf(1f)
    private val favoriteIdsState = mutableStateOf<Set<Long>>(emptySet())
    private val availableFoldersState = mutableStateOf<List<String>>(emptyList())
    private val folderSongCountsState = mutableStateOf<Map<String, Int>>(emptyMap())
    private val excludedFoldersState = mutableStateOf<Set<String>>(emptySet())
    private val mediaPermissionGrantedState = mutableStateOf(false)
    private val batteryOptimizationExemptState = mutableStateOf(false)
    private var pendingBackupIncludeAudio: Boolean = false
    private var miniPlayerUndoSnapshot: MiniPlayerUndoSnapshot? = null

    // Artwork discovery can complete for many visible rows at once. Keep the UI
    // update immediate, but batch the SharedPreferences JSON merge/write on IO.
    private val pendingArtworkMetadataLock = Any()
    private val songMetadataPrefsLock = Any()
    private val pendingArtworkMetadata = LinkedHashMap<Long, String>()
    private var artworkMetadataPersistJob: Job? = null

    override fun onResume() {
        super.onResume()
        batteryOptimizationExemptState.value = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            getSystemService(android.os.PowerManager::class.java)?.isIgnoringBatteryOptimizations(packageName) == true
        } else true
        ClixPerformanceDiagnostics.refresh(this)
        val preferences = getSharedPreferences("clix_player_settings", MODE_PRIVATE)
        val pendingSoundUri = preferences.getString("pending_system_sound_uri", null)
        if (!pendingSoundUri.isNullOrBlank()) {
            if (android.provider.Settings.System.canWrite(this)) {
                runCatching {
                    RingtoneManager.setActualDefaultRingtoneUri(
                        this,
                        RingtoneManager.TYPE_RINGTONE,
                        Uri.parse(pendingSoundUri)
                    )
                }.onSuccess {
                    android.widget.Toast.makeText(this, "Default ringtone updated", android.widget.Toast.LENGTH_SHORT).show()
                }.onFailure {
                    android.widget.Toast.makeText(this, "Couldn't set this song as your ringtone", android.widget.Toast.LENGTH_LONG).show()
                }
            } else {
                android.widget.Toast.makeText(this, "Sound permission wasn't granted", android.widget.Toast.LENGTH_SHORT).show()
            }
            preferences.edit().remove("pending_system_sound_uri").apply()
        }
    }

    override fun onPause() {
        ClixPerformanceDiagnostics.pause(this)
        super.onPause()
    }

    private val permissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            mediaPermissionGrantedState.value = granted
        }

    private data class PendingSongMetadataWrite(val song: Song, val uri: Uri)
    private var pendingSongMetadataWrite: PendingSongMetadataWrite? = null

    private val metadataWriteLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val pending = pendingSongMetadataWrite
        pendingSongMetadataWrite = null
        if (pending == null) {
            Log.w("ClixMetadata", "MediaStore write-consent callback arrived without a pending song")
            return@registerForActivityResult
        }
        Log.d(
            "ClixMetadata",
            "MediaStore write-consent result=${result.resultCode} uri=${pending.uri}"
        )
        if (result.resultCode == RESULT_OK) {
            Log.d("ClixMetadata", "Write consent granted; starting metadata update")
            applySongMetadata(pending.song, pending.uri)
        } else {
            Log.w("ClixMetadata", "Write consent was not granted")
            showMetadataPermissionDenied()
        }
    }

    private val legacyMetadataPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val pending = pendingSongMetadataWrite
        pendingSongMetadataWrite = null
        if (pending == null) return@registerForActivityResult
        if (granted) applySongMetadata(pending.song, pending.uri) else showMetadataPermissionDenied()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("clix_player_settings", MODE_PRIVATE)
        val initialTheme = prefs.getString("theme_mode", "Dark") ?: "Dark"
        val initialThemeColor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            prefs.getString("theme_color", "Dynamic") ?: "Dynamic"
        } else {
            val savedColor = prefs.getString("theme_color", null)
            if (savedColor == "Dynamic") prefs.getString("theme_color_manual", "Blue") ?: "Blue"
            else savedColor ?: "Blue"
        }
        val initialIcon = prefs.getString("launcher_icon", "Light") ?: "Light"
        applyLauncherIcon(initialIcon)
        updateWindowThemeBackground(initialTheme)
        playlistsState.value = PlaylistStore.decode(prefs.getString("playlists_json", null))
        playbackSpeedState.value = prefs.getFloat("playback_speed", 1f).coerceIn(0.5f, 2f)
        favoriteIdsState.value = decodeFavoriteIds(prefs.getString("favorite_song_ids", "[]"))
        excludedFoldersState.value = decodeExcludedFolderPaths(prefs.getString("excluded_music_folders", "[]"))
        mediaPermissionGrantedState.value = hasAudioPermission()
        batteryOptimizationExemptState.value = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            getSystemService(android.os.PowerManager::class.java)?.isIgnoringBatteryOptimizations(packageName) == true
        } else true

        setContent {
            var themeMode by remember { mutableStateOf(initialTheme) }
            var themeColor by remember { mutableStateOf(initialThemeColor) }
            var iconMode by remember { mutableStateOf(initialIcon) }
            var showFirstLaunch by rememberSaveable {
                mutableStateOf(!prefs.getBoolean("first_launch_setup_complete", false))
            }
            LaunchedEffect(showFirstLaunch, mediaPermissionGrantedState.value) {
                if (!showFirstLaunch && !mediaPermissionGrantedState.value) checkAudioPermission()
            }
            val scope = rememberCoroutineScope()
            val backupStatus = remember { mutableStateOf<String?>(null) }
            val firstLaunchBackupStatus = remember { mutableStateOf<String?>(null) }
            var restoreUriForChoice by remember { mutableStateOf<Uri?>(null) }
            LaunchedEffect(mediaPermissionGrantedState.value) {
                if (mediaPermissionGrantedState.value) loadSongs()
            }
            val createBackupLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("application/octet-stream")
            ) { uri ->
                if (uri != null) {
                    scope.launch {
                        val result = ClixBackup.write(this@MainActivity, uri, songs.value, includeAudio = pendingBackupIncludeAudio)
                        backupStatus.value = result.fold({ "Backup created successfully." }, { "Backup failed: ${it.message ?: "unknown error"}" })
                    }
                }
            }
            val restoreBackupLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument()
            ) { uri -> if (uri != null) restoreUriForChoice = uri }

            fun performBackupRestore(uri: Uri, mode: ClixBackup.RestoreMode) {
                scope.launch {
                    val result = ClixBackup.restore(this@MainActivity, uri, mode)
                    result.onSuccess { restored ->
                        themeMode = prefs.getString("theme_mode", themeMode) ?: themeMode
                        themeColor = prefs.getString("theme_color", themeColor) ?: themeColor
                        iconMode = prefs.getString("launcher_icon", iconMode) ?: iconMode
                        applyLauncherIcon(iconMode)
                        updateWindowThemeBackground(themeMode)
                        favoriteIdsState.value = decodeFavoriteIds(prefs.getString("favorite_song_ids", "[]"))
                        excludedFoldersState.value = decodeExcludedFolderPaths(prefs.getString("excluded_music_folders", "[]"))
                        playlistsState.value = PlaylistStore.decode(prefs.getString("playlists_json", null))
                        loadSongs()
                        val message = "Backup restored. $restored audio file(s) restored."
                        backupStatus.value = message
                        firstLaunchBackupStatus.value = message
                    }.onFailure {
                        val message = "Restore failed: ${it.message ?: "unknown error"}"
                        backupStatus.value = message
                        firstLaunchBackupStatus.value = message
                    }
                }
            }

            restoreUriForChoice?.let { selectedBackup ->
                AlertDialog(
                    onDismissRequest = { restoreUriForChoice = null },
                    title = { Text("Restore backup") },
                    text = { Text("Choose how the backup should affect the data already on this device.") },
                    confirmButton = {
                        TextButton(onClick = {
                            restoreUriForChoice = null
                            performBackupRestore(selectedBackup, ClixBackup.RestoreMode.REPLACE)
                        }) { Text("Replace existing data") }
                    },
                    dismissButton = {
                        Row {
                            TextButton(onClick = {
                                restoreUriForChoice = null
                                performBackupRestore(selectedBackup, ClixBackup.RestoreMode.MERGE)
                            }) { Text("Merge") }
                            TextButton(onClick = { restoreUriForChoice = null }) { Text("Cancel") }
                        }
                    }
                )
            }

            LaunchedEffect(backupStatus.value) {
                backupStatus.value?.let { message ->
                    android.widget.Toast.makeText(this@MainActivity, message, android.widget.Toast.LENGTH_LONG).show()
                    backupStatus.value = null
                }
            }
            ClixTheme(themeMode = themeMode, themeColor = themeColor) {
                Box(Modifier.fillMaxSize()) {
                if (showFirstLaunch) {
                    ClixFirstLaunchFlow(
                        themeMode = themeMode,
                        hasMediaPermission = mediaPermissionGrantedState.value,
                        availableFolders = availableFoldersState.value,
                        folderSongCounts = folderSongCountsState.value,
                        initialExcludedFolders = excludedFoldersState.value,
                        backupStatus = firstLaunchBackupStatus.value,
                        batteryOptimizationExempt = batteryOptimizationExemptState.value,
                        onRequestMediaPermission = { checkAudioPermission() },
                        onImportBackup = { restoreBackupLauncher.launch(arrayOf("application/octet-stream", "application/zip", "*/*")) },
                        onOpenRepository = { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(GITHUB_PROFILE_URL))) },
                        onThemeChange = { value ->
                            themeMode = value
                            prefs.edit().putString("theme_mode", value).apply()
                            updateWindowThemeBackground(value)
                        },
                        onExcludedFoldersChange = { selected ->
                            excludedFoldersState.value = selected
                            prefs.edit().putString("excluded_music_folders", org.json.JSONArray(selected.sorted()).toString()).apply()
                            loadSongs()
                        },
                        onRefreshFolders = { loadSongs() },
                        onOpenBatterySettings = {
                            runCatching {
                                startActivity(Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                            }.onFailure {
                                runCatching {
                                    startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
                                }
                            }
                        },
                        onComplete = {
                            prefs.edit()
                                .putBoolean("first_launch_setup_complete", true)
                                .putBoolean("star_prompt_seen", true)
                                .apply()
                            showFirstLaunch = false
                        }
                    )
                } else ClixPlayerApp(
                    songs = songs.value,
                    currentSong = currentSong.value,
                    isPlaying = isPlaying.value,
                    player = controllerState.value,
                    themeMode = themeMode,
                    themeColor = themeColor,
                    iconMode = iconMode,
                    externalMode = externalModeState.value,
                    externalSong = externalSong.value,
                    availableFolders = availableFoldersState.value,
                    folderSongCounts = folderSongCountsState.value,
                    excludedFolders = excludedFoldersState.value,
                    onExcludedFoldersChange = { selected ->
                        excludedFoldersState.value = selected
                        prefs.edit().putString("excluded_music_folders", org.json.JSONArray(selected.sorted()).toString()).apply()
                        loadSongs()
                    },
                    onRefreshFolders = { loadSongs() },
                    playlists = playlistsState.value,
                    activePlaylistId = activePlaylistIdState.value,
                    playbackSpeed = playbackSpeedState.value,
                    favoriteIds = favoriteIdsState.value,
                    onSavePlaylists = { updated ->
                        playlistsState.value = updated
                        prefs.edit().putString("playlists_json", PlaylistStore.encode(updated)).apply()
                    },
                    onClearPlaylistSource = { activePlaylistIdState.value = null },
                    onPlayPlaylist = { playlist -> playPlaylist(playlist) },
                    onShufflePlaylist = { playlist -> playPlaylist(playlist, shuffleSongs = true) },
                    onPlayPlaylistSong = { playlist, song -> playPlaylist(playlist, song.id) },
                    onSpeedChange = { speed ->
                        playbackSpeedState.value = speed
                        prefs.edit().putFloat("playback_speed", speed).apply()
                        controllerState.value?.setPlaybackParameters(PlaybackParameters(speed, 1f))
                    },
                    onAddToQueue = { song -> addSongToQueue(song) },
                    onShuffleSongs = { selectedSongs -> shuffleSongs(selectedSongs) },
                    onPlaySongCollection = { collection, selected, sourceName ->
                        playSongCollection(collection, selected, sourceName)
                    },
                    onSaveSongMetadata = { editedSong -> requestSongMetadataWrite(editedSong) },
                    onToggleFavorite = { song ->
                        val updated = favoriteIdsState.value.toMutableSet().apply {
                            if (!add(song.id)) remove(song.id)
                        }.toSet()
                        favoriteIdsState.value = updated
                        prefs.edit().putString("favorite_song_ids", encodeFavoriteIds(updated)).apply()
                    },
                    onThemeChange = { value ->
                        themeMode = value
                        prefs.edit().putString("theme_mode", value).apply()
                        updateWindowThemeBackground(value)
                    },
                    onThemeColorChange = { value ->
                        val effective = when (value) {
                            "Dynamic" -> {
                                if (themeColor != "Dynamic") prefs.edit().putString("theme_color_manual", themeColor).apply()
                                "Dynamic"
                            }
                            "ManualRestore" -> prefs.getString("theme_color_manual", "Blue") ?: "Blue"
                            else -> value
                        }
                        themeColor = effective
                        if (effective != "Dynamic") prefs.edit().putString("theme_color_manual", effective).apply()
                        prefs.edit().putString("theme_color", effective).apply()
                    },
                    onIconChange = { value ->
                        iconMode = value
                        prefs.edit().putString("launcher_icon", value).apply()
                        applyLauncherIcon(value)
                    },
                    onCreateBackup = { includeAudio ->
                        pendingBackupIncludeAudio = includeAudio
                        createBackupLauncher.launch("ClixPlayer_Backup_${System.currentTimeMillis()}.clix")
                    },
                    onRestoreBackup = {
                        restoreBackupLauncher.launch(arrayOf("application/octet-stream", "application/zip", "*/*"))
                    },
                    onExternalExit = { finish() },
                    onSongClick = { song -> playSong(song) },
                    onDismissMiniPlayer = {
                        // Capture the complete timeline before stopping so Undo can
                        // restore the current item, queue order, position and play state.
                        controllerState.value?.let { controller ->
                            miniPlayerUndoSnapshot = if (controller.mediaItemCount > 0) {
                                MiniPlayerUndoSnapshot(
                                    mediaItems = (0 until controller.mediaItemCount).map { index -> controller.getMediaItemAt(index) },
                                    currentIndex = controller.currentMediaItemIndex,
                                    currentPositionMs = controller.currentPosition,
                                    wasPlaying = controller.playWhenReady,
                                    activePlaylistId = activePlaylistIdState.value
                                )
                            } else null
                            controller.stop()
                            controller.clearMediaItems()
                        }
                        pendingExpectedMediaId = null
                        currentSong.value = null
                        externalSong.value = null
                        externalModeState.value = false
                        activePlaylistIdState.value = null
                        pendingSongId = null
                        pendingShuffleSongIds = null
                        pendingCollectionSongIds = null
                        pendingCollectionSelectedId = null
                    },
                    onUndoDismissMiniPlayer = {
                        val snapshot = miniPlayerUndoSnapshot
                        val controller = controllerState.value
                        if (snapshot != null && controller != null && snapshot.mediaItems.isNotEmpty()) {
                            controller.setMediaItems(
                                snapshot.mediaItems,
                                snapshot.currentIndex.coerceIn(0, snapshot.mediaItems.lastIndex),
                                snapshot.currentPositionMs
                            )
                            controller.prepare()
                            activePlaylistIdState.value = snapshot.activePlaylistId
                            if (snapshot.wasPlaying) controller.play() else controller.pause()
                        }
                        miniPlayerUndoSnapshot = null
                    }
                )
                }
            }
        }

        connectController()
        handleIncomingIntent(intent)
    }

    @Deprecated("Deprecated in Android API; retained for the system media-delete confirmation flow")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == SONG_DELETE_REQUEST_CODE && resultCode == RESULT_OK) {
            loadSongs()
        }
    }

    fun refreshLibraryAfterDirectDelete(onComplete: (() -> Unit)? = null) {
        loadSongs(onComplete)
    }

    fun refreshLibrary(onComplete: () -> Unit) {
        loadSongs(onComplete)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val action = intent?.action ?: return
        val uri = intent.data ?: return
        if (action != Intent.ACTION_VIEW || !isAudioIntent(intent)) return

        // Keep the URI readable for the service when the provider offers a
        // persistable grant. Some providers only supply a temporary grant.
        try {
            val takeFlags = intent.flags and
                (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            if (takeFlags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0) {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } catch (_: Exception) {
            // A non-persistable provider URI can still be read using the launch grant.
        }

        externalModeState.value = true
        externalSong.value = null
        currentSong.value = null
        externalIntentJob?.cancel()
        externalIntentJob = lifecycleScope.launch {
            val song = withContext(Dispatchers.IO) { songFromExternalUri(uri) }
            if (isFinishing || isDestroyed) return@launch
            externalSong.value = song
            // Do not depend on controller connection timing. Whether the
            // controller connected before or after metadata extraction, this
            // path submits the external item exactly once for this intent.
            controllerState.value?.let { playExternalSong(song, it) }
        }
    }

    private fun isAudioIntent(intent: Intent): Boolean {
        val type = intent.type ?: return true
        return type.startsWith("audio/")
    }

    private fun songFromExternalUri(uri: Uri): Song {
        var title = "Unknown title"
        var artist = "Unknown artist"
        var album = "Unknown album"
        var duration = 0L
        var artworkUri: String? = null

        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                cursor.getString(cursor.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME))
                    ?.substringBeforeLast('.')
                    ?.takeIf { it.isNotBlank() }
                    ?.let { title = it }
            }
        }

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(this, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.let { title = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.let { artist = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.let { album = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.let { duration = it }
            artworkUri = retriever.embeddedPicture?.let { bytes ->
                cacheEmbeddedArtworkBytes(this, uri, bytes)
            }
        } catch (_: Exception) {
        } finally {
            retriever.release()
        }

        val sourceTitle = title
        val sourceArtist = artist
        val sourceAlbum = album
        val externalId = Long.MIN_VALUE + (uri.toString().hashCode().toLong() and 0x7FFFFFFFL)
        val allOverrides = try {
            org.json.JSONObject(getSharedPreferences("clix_player_settings", MODE_PRIVATE)
                .getString("song_metadata_overrides", "{}") ?: "{}")
        } catch (_: Exception) {
            org.json.JSONObject()
        }
        val override = allOverrides.optJSONObject("uri:${sha256(uri.toString())}")
            ?: allOverrides.optJSONObject("fingerprint:${artworkFingerprint(sourceTitle, sourceArtist, sourceAlbum, duration)}")
            ?: allOverrides.optJSONObject(externalId.toString())
        if (override != null) {
            title = override.optString("title", title).ifBlank { title }
            artist = override.optString("artist", artist).ifBlank { artist }
            album = override.optString("album", album).ifBlank { album }
            artworkUri = override.optString("artworkUri").takeIf { it.isNotBlank() && it != "null" } ?: artworkUri
        }

        return Song(
            id = externalId,
            title = title,
            artist = artist,
            album = album,
            duration = duration,
            uri = uri,
            artworkUri = artworkUri,
            sourceTitle = sourceTitle,
            sourceArtist = sourceArtist,
            sourceAlbum = sourceAlbum,
            sourceDuration = duration
        )
    }

    private fun decodeFavoriteIds(raw: String?): Set<Long> = try {
        val array = org.json.JSONArray(raw ?: "[]")
        buildSet { for (i in 0 until array.length()) add(array.getLong(i)) }
    } catch (_: Exception) { emptySet() }

    private fun encodeFavoriteIds(ids: Set<Long>): String = org.json.JSONArray().apply {
        ids.sorted().forEach { put(it) }
    }.toString()

    private fun decodeExcludedFolderPaths(raw: String?): Set<String> = try {
        val array = org.json.JSONArray(raw ?: "[]")
        buildSet {
            for (i in 0 until array.length()) {
                array.optString(i).trim().trim('/').takeIf { it.isNotBlank() }?.let(::add)
            }
        }
    } catch (_: Exception) { emptySet() }

    private fun applyLauncherIcon(mode: String) {
        val pm = packageManager
        val light = ComponentName(this, "com.clix.player.LightIconAlias")
        val dark = ComponentName(this, "com.clix.player.DarkIconAlias")
        val useLight = mode != "Dark"
        pm.setComponentEnabledSetting(light, if (useLight) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        pm.setComponentEnabledSetting(dark, if (useLight) PackageManager.COMPONENT_ENABLED_STATE_DISABLED else PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
    }

    // --------------------------------------------------
    // CONNECT TO BACKGROUND PLAYBACK SERVICE
    // --------------------------------------------------

    private fun connectController() {

        val sessionToken = SessionToken(
            this,
            ComponentName(this, PlaybackService::class.java)
        )

        controllerFuture =
            MediaController.Builder(this, sessionToken)
                .buildAsync()

        controllerFuture?.addListener({

            try {
                val controller = controllerFuture?.get()
                    ?: return@addListener

                controllerState.value = controller

                controller.addListener(object : Player.Listener {

                    override fun onIsPlayingChanged(playing: Boolean) {
                        isPlaying.value = playing
                    }

                    override fun onShuffleModeEnabledChanged(enabled: Boolean) {
                        val settings = getSharedPreferences("clix_player_settings", MODE_PRIVATE)
                        if (settings.getBoolean("persistent_shuffle", false)) {
                            settings.edit().putBoolean("shuffle_enabled", enabled).apply()
                        }
                    }

                    override fun onMediaItemTransition(
                        mediaItem: MediaItem?,
                        reason: Int
                    ) {
                        updateCurrentSong(controller)
                        recordQueueHistory(mediaItem?.mediaId)
                    }

                    override fun onPlaybackStateChanged(
                        playbackState: Int
                    ) {
                        updateCurrentSong(controller)
                    }
                })

                isPlaying.value = controller.isPlaying
                controller.setPlaybackParameters(PlaybackParameters(playbackSpeedState.value, 1f))
                val settings = getSharedPreferences("clix_player_settings", MODE_PRIVATE)
                if (settings.getBoolean("persistent_shuffle", false)) {
                    controller.shuffleModeEnabled = settings.getBoolean("shuffle_enabled", false)
                }
                updateCurrentSong(controller)

                externalSong.value?.let { external ->
                    val expectedExternalId = "external:${external.uri}"
                    if (externalModeState.value && controller.currentMediaItem?.mediaId != expectedExternalId) {
                        // The service may reconnect with an older queue item. The
                        // incoming ACTION_VIEW URI still takes precedence; only skip
                        // if this exact external item is already loaded.
                        playExternalSong(external, controller)
                    }
                }

                pendingCollectionSongIds?.let { requestedIds ->
                    val selectedId = pendingCollectionSelectedId
                    pendingCollectionSongIds = null
                    pendingCollectionSelectedId = null
                    val byId = songs.value.associateBy { it.id }
                    val collection = requestedIds.mapNotNull(byId::get)
                    if (collection.isNotEmpty()) {
                        val index = collection.indexOfFirst { it.id == selectedId }.takeIf { it >= 0 } ?: 0
                        externalModeState.value = false
                        externalSong.value = null
                        activePlaylistIdState.value = null
                        controller.shuffleModeEnabled = false
                        pendingExpectedMediaId = collection[index].id.toString()
                        currentSong.value = collection[index]
                        controller.setMediaItems(collection.map { mediaItemFor(it) }, index, 0L)
                        controller.prepare()
                        controller.play()
                    }
                }

                pendingShuffleSongIds?.let { requestedIds ->
                    pendingShuffleSongIds = null
                    val shuffled = requestedIds.mapNotNull { id -> songs.value.firstOrNull { it.id == id } }
                    if (shuffled.isNotEmpty()) {
                        pendingSongId = null
                        controller.shuffleModeEnabled = false
                        pendingExpectedMediaId = shuffled.first().id.toString()
                        currentSong.value = shuffled.first()
                        controller.setMediaItems(shuffled.map { mediaItemFor(it) }, 0, 0L)
                        controller.prepare()
                        controller.play()
                    }
                }

                pendingSongId?.let { requestedId ->
                    pendingSongId = null
                    songs.value.firstOrNull { it.id == requestedId }?.let { playSong(it) }
                }

            } catch (exception: Exception) {
                exception.printStackTrace()
            }

        }, ContextCompat.getMainExecutor(this))
    }

    private fun recordQueueHistory(mediaId: String?) {
        if (mediaId.isNullOrBlank() || mediaId.startsWith("external:")) return
        val prefs = getSharedPreferences("clix_player_settings", MODE_PRIVATE)
        val raw = prefs.getString("queue_history", "[]") ?: "[]"
        val existing = try { org.json.JSONArray(raw) } catch (_: Exception) { org.json.JSONArray() }
        val values = buildList {
            for (i in 0 until existing.length()) {
                existing.optString(i).takeIf { it.isNotBlank() }?.let(::add)
            }
        }.toMutableList()
        values.remove(mediaId)
        values.add(0, mediaId)
        while (values.size > 50) values.removeAt(values.lastIndex)
        prefs.edit().putString("queue_history", org.json.JSONArray(values).toString()).apply()
    }

    private fun updateCurrentSong(controller: MediaController) {
        val mediaId = controller.currentMediaItem?.mediaId
        val expectedMediaId = pendingExpectedMediaId
        if (expectedMediaId != null) {
            if (mediaId != expectedMediaId) {
                // setMediaItems/setMediaItem can emit an intermediate callback for
                // the old or empty timeline. Do not let it overwrite the user's
                // latest selection before Media3 acknowledges the requested item.
                return
            }
            pendingExpectedMediaId = null
        }
        val resolvedSong = mediaId?.let { id ->
            songs.value.firstOrNull { it.id.toString() == id }
                ?: externalSong.value?.takeIf { "external:${it.uri}" == id }
        }
        when {
            resolvedSong != null -> currentSong.value = resolvedSong
            mediaId == null && controller.mediaItemCount == 0 && controller.playbackState == Player.STATE_IDLE -> currentSong.value = null
            // During Media3 item replacement/transition the timeline may briefly
            // report no current item. Keep the selected song until a real empty
            // queue is confirmed, otherwise the mini-player flashes away.
        }
    }

    private fun queueArtworkMetadataPersistence(songId: Long, artworkUri: String) {
        synchronized(pendingArtworkMetadataLock) {
            pendingArtworkMetadata[songId] = artworkUri
            if (artworkMetadataPersistJob?.isActive == true) return

            artworkMetadataPersistJob = lifecycleScope.launch(Dispatchers.IO) {
                while (true) {
                    // Coalesce a burst of visible-row artwork discoveries into one
                    // JSON parse and one preferences write instead of doing both
                    // synchronously on the main thread for every row.
                    delay(400L)
                    val batch = synchronized(pendingArtworkMetadataLock) {
                        if (pendingArtworkMetadata.isEmpty()) {
                            artworkMetadataPersistJob = null
                            emptyMap()
                        } else {
                            pendingArtworkMetadata.toMap().also { pendingArtworkMetadata.clear() }
                        }
                    }
                    if (batch.isEmpty()) break

                    runCatching {
                        synchronized(songMetadataPrefsLock) {
                            val prefs = getSharedPreferences("clix_player_settings", MODE_PRIVATE)
                            val root = org.json.JSONObject(prefs.getString("song_metadata_overrides", "{}") ?: "{}")
                            var changed = false
                            batch.forEach { (id, uri) ->
                                val key = id.toString()
                                val entry = root.optJSONObject(key) ?: org.json.JSONObject()
                                if (entry.optString("artworkUri").isBlank() || entry.optString("artworkUri") == "null") {
                                    entry.put("artworkUri", uri)
                                    root.put(key, entry)
                                    changed = true
                                }
                            }
                            if (changed) prefs.edit().putString("song_metadata_overrides", root.toString()).apply()
                        }
                    }
                }
            }
        }
    }

    fun updateResolvedSongArtwork(songId: Long, artworkUri: String) {
        if (artworkUri.isBlank() || isFinishing || isDestroyed) return
        val seed = songs.value.firstOrNull { it.id == songId }
            ?: currentSong.value?.takeIf { it.id == songId }
            ?: externalSong.value?.takeIf { it.id == songId }
            ?: return
        if (!seed.artworkUri.isNullOrBlank()) return

        // Publish only to composables observing this album identity. Independent
        // album artwork updates no longer invalidate every artwork row.
        ArtworkResolutionState.set(songArtworkIdentity(seed), artworkUri)
        val updatedSeed = seed.copy(artworkUri = artworkUri)
        if (currentSong.value?.id == songId) currentSong.value = updatedSeed
        if (externalSong.value?.id == songId) externalSong.value = updatedSeed

        // Disk persistence is deliberately deferred and batched off the UI thread.
        queueArtworkMetadataPersistence(songId, artworkUri)
    }

    // --------------------------------------------------
    // AUDIO PERMISSION
    // --------------------------------------------------

    private fun hasAudioPermission(): Boolean {
        val permission = if (Build.VERSION.SDK_INT >= 33) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else Manifest.permission.READ_EXTERNAL_STORAGE
        return ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
    }

    private fun checkAudioPermission() {
        val permission = if (Build.VERSION.SDK_INT >= 33) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else Manifest.permission.READ_EXTERNAL_STORAGE

        if (hasAudioPermission()) {
            mediaPermissionGrantedState.value = true
        } else {
            permissionLauncher.launch(permission)
        }
    }

    // --------------------------------------------------
    // SCAN LOCAL MUSIC
    // --------------------------------------------------

    private fun loadSongs(onComplete: (() -> Unit)? = null) {
        EmbeddedArtworkResolutionCache.clear()
        ArtworkResolutionState.clear()
        lifecycleScope.launch(Dispatchers.IO) {
            val result = mutableListOf<Song>()
            val metadataOverrides = readSongMetadataOverrides()
            val excludedFolders = decodeExcludedFolderPaths(
                getSharedPreferences("clix_player_settings", MODE_PRIVATE).getString("excluded_music_folders", "[]")
            )
            val discoveredFolders = linkedSetOf<String>()
            val discoveredFolderSongCounts = linkedMapOf<String, Int>()
            val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI

            val projection = buildList {
                add(MediaStore.Audio.Media._ID)
                add(MediaStore.Audio.Media.TITLE)
                add(MediaStore.Audio.Media.ARTIST)
                add(MediaStore.Audio.Media.ALBUM)
                add(MediaStore.Audio.Media.DURATION)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) add(MediaStore.Audio.Media.RELATIVE_PATH)
                else add(MediaStore.Audio.Media.DATA)
            }.toTypedArray()

            val genreByAudioId = mutableMapOf<Long, String>()
            runCatching {
                contentResolver.query(
                    MediaStore.Audio.Genres.EXTERNAL_CONTENT_URI,
                    arrayOf(MediaStore.Audio.Genres._ID, MediaStore.Audio.Genres.NAME),
                    null, null, null
                )?.use { genres ->
                    val idCol = genres.getColumnIndexOrThrow(MediaStore.Audio.Genres._ID)
                    val nameCol = genres.getColumnIndexOrThrow(MediaStore.Audio.Genres.NAME)
                    while (genres.moveToNext()) {
                        val genreId = genres.getLong(idCol)
                        val genreName = genres.getString(nameCol)?.takeIf { it.isNotBlank() } ?: continue
                        val membersUri = MediaStore.Audio.Genres.Members.getContentUri("external", genreId)
                        contentResolver.query(
                            membersUri,
                            arrayOf(MediaStore.Audio.Genres.Members.AUDIO_ID),
                            null, null, null
                        )?.use { members ->
                            val audioIdCol = members.getColumnIndexOrThrow(MediaStore.Audio.Genres.Members.AUDIO_ID)
                            while (members.moveToNext()) genreByAudioId[members.getLong(audioIdCol)] = genreName
                        }
                    }
                }
            }

            val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
            val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC, ${MediaStore.Audio.Media._ID} ASC"

            contentResolver.query(collection, projection, selection, null, sortOrder)?.use { cursor ->
                val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val folderColumn = cursor.getColumnIndexOrThrow(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) MediaStore.Audio.Media.RELATIVE_PATH
                    else MediaStore.Audio.Media.DATA
                )

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idColumn)
                    val title = cursor.getString(titleColumn) ?: "Unknown title"
                    val artist = cursor.getString(artistColumn) ?: "Unknown artist"
                    val album = cursor.getString(albumColumn) ?: "Unknown album"
                    val duration = cursor.getLong(durationColumn)
                    val rawFolder = cursor.getString(folderColumn).orEmpty()
                    val folderPath = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        rawFolder.trimEnd('/').ifBlank { "Music" }
                    } else {
                        rawFolder.substringBeforeLast('/', "Music")
                            .removePrefix(Environment.getExternalStorageDirectory().absolutePath)
                            .trim('/')
                            .ifBlank { "Music" }
                    }
                    discoveredFolders.add(folderPath)
                    discoveredFolderSongCounts[folderPath] = (discoveredFolderSongCounts[folderPath] ?: 0) + 1
                    if (excludedFolders.any { excluded -> folderPath == excluded || folderPath.startsWith("$excluded/") }) continue
                    val uri = ContentUris.withAppendedId(collection, id)
                    val baseSong = Song(
                        id = id, title = title, artist = artist, album = album, duration = duration,
                        uri = uri,
                        artworkUri = metadataOverrides[id]?.optString("artworkUri")?.takeIf { it.isNotBlank() && it != "null" },
                        genre = genreByAudioId[id] ?: "Unknown genre",
                        folderPath = folderPath
                    )
                    val override = metadataOverrides[id]
                    result.add(
                        if (override == null) baseSong else baseSong.copy(
                            title = override.optString("title", baseSong.title).ifBlank { baseSong.title },
                            artist = override.optString("artist", baseSong.artist).ifBlank { baseSong.artist }
                        )
                    )
                }
            }

            withContext(Dispatchers.Main.immediate) {
                availableFoldersState.value = discoveredFolders.sortedBy { it.lowercase(java.util.Locale.ROOT) }
                folderSongCountsState.value = discoveredFolderSongCounts
                excludedFoldersState.value = excludedFolders
                songs.value = result
                controllerState.value?.let { updateCurrentSong(it) }
                onComplete?.invoke()
            }
        }
    }

    // --------------------------------------------------
    // PLAY MUSIC THROUGH THE SERVICE
    // --------------------------------------------------

    private fun playSong(selectedSong: Song) {
        externalModeState.value = false
        externalSong.value = null
        activePlaylistIdState.value = null
        pendingExpectedMediaId = selectedSong.id.toString()
        pendingSongId = null
        pendingShuffleSongIds = null
        pendingCollectionSongIds = null
        pendingCollectionSelectedId = null
        currentSong.value = selectedSong
        val songList = songs.value
        val controller = controllerState.value

        // Keep a requested song visible while the MediaController connects.
        if (controller == null) {
            pendingSongId = selectedSong.id
            return
        }

        // Normally the MediaStore snapshot contains the row. If the user taps a
        // just-refreshed folder row during a snapshot swap, retain that selected
        // item rather than silently dropping the playback request.
        val existingIndex = songList.indexOfFirst { it.id == selectedSong.id }
        val playbackList = if (existingIndex >= 0) songList else songList + selectedSong
        val selectedIndex = if (existingIndex >= 0) existingIndex else playbackList.lastIndex
        controller.shuffleModeEnabled = false
        controller.setMediaItems(playbackList.map { song -> mediaItemFor(song) }, selectedIndex, 0L)
        currentSong.value = playbackList[selectedIndex]
        controller.prepare()
        controller.play()
    }

    private fun playSongCollection(collectionSongs: List<Song>, selectedSong: Song, @Suppress("UNUSED_PARAMETER") sourceName: String) {
        val ids = collectionSongs.map { it.id }.distinct()
        pendingCollectionSongIds = null
        pendingCollectionSelectedId = null
        if (ids.isEmpty() || selectedSong.id !in ids) return
        pendingSongId = null
        pendingShuffleSongIds = null
        pendingExpectedMediaId = selectedSong.id.toString()
        externalModeState.value = false
        externalSong.value = null
        activePlaylistIdState.value = null
        currentSong.value = selectedSong
        val controller = controllerState.value
        if (controller == null) {
            pendingCollectionSongIds = ids
            pendingCollectionSelectedId = selectedSong.id
            pendingSongId = null
            pendingShuffleSongIds = null
            return
        }
        val currentById = songs.value.associateBy { it.id }
        val resolved = ids.mapNotNull { id -> currentById[id] ?: collectionSongs.firstOrNull { it.id == id } }
        if (resolved.isEmpty()) return
        val selectedIndex = resolved.indexOfFirst { it.id == selectedSong.id }.takeIf { it >= 0 } ?: 0
        controller.shuffleModeEnabled = false
        controller.setMediaItems(resolved.map { mediaItemFor(it) }, selectedIndex, 0L)
        currentSong.value = resolved[selectedIndex]
        controller.prepare()
        controller.play()
    }

    private fun shuffleSongs(selectedSongs: List<Song>) {
        val requested = selectedSongs.shuffled()
        if (requested.isEmpty()) return
        val shuffledIds = requested.map { it.id }
        pendingSongId = null
        pendingCollectionSongIds = null
        pendingCollectionSelectedId = null
        pendingExpectedMediaId = shuffledIds.first().toString()
        externalModeState.value = false
        externalSong.value = null
        activePlaylistIdState.value = null
        currentSong.value = requested.first()
        val controller = controllerState.value
        if (controller == null) {
            pendingShuffleSongIds = shuffledIds
            return
        }
        val songById = songs.value.associateBy { it.id }
        val shuffled = requested.map { songById[it.id] ?: it }
        controller.shuffleModeEnabled = false
        controller.setMediaItems(shuffled.map { mediaItemFor(it) }, 0, 0L)
        currentSong.value = shuffled.first()
        controller.prepare()
        controller.play()
    }

    private fun mediaItemForExternalSong(song: Song): MediaItem = MediaItem.Builder()
        .setUri(song.uri)
        .setMediaId("external:${song.uri}")
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(song.title)
                .setArtist(song.artist)
                .setAlbumTitle(song.album)
                .apply { song.artworkUri?.let { setArtworkUri(Uri.parse(it)) } }
                .build()
        )
        .build()

    private fun playExternalSong(song: Song, controller: MediaController) {
        externalModeState.value = true
        externalSong.value = song
        activePlaylistIdState.value = null
        pendingExpectedMediaId = "external:${song.uri}"
        pendingSongId = null
        pendingShuffleSongIds = null
        pendingCollectionSongIds = null
        pendingCollectionSelectedId = null
        controller.setMediaItem(mediaItemForExternalSong(song))
        currentSong.value = song
        controller.prepare()
        controller.play()
    }

    private fun readSongMetadataOverrides(): Map<Long, org.json.JSONObject> {
        val raw = getSharedPreferences("clix_player_settings", MODE_PRIVATE)
            .getString("song_metadata_overrides", "{}") ?: "{}"
        return try {
            val json = org.json.JSONObject(raw)
            buildMap {
                val keys = json.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    key.toLongOrNull()?.let { put(it, json.optJSONObject(key) ?: org.json.JSONObject()) }
                }
            }
        } catch (_: Exception) { emptyMap() }
    }

    private fun showMetadataPermissionDenied() {
        android.widget.Toast.makeText(
            this,
            "Permission denied - unable to edit this file",
            android.widget.Toast.LENGTH_SHORT
        ).show()
    }

    /** Resolve a specific, existing MediaStore row on its real volume before requesting access. */
    private fun resolveSongWriteUri(song: Song): Uri? {
        if (song.id <= 0L) return null
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return song.uri

        val volumeName = runCatching {
            contentResolver.query(
                song.uri,
                arrayOf(MediaStore.Audio.Media.VOLUME_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()

        val candidates = buildList {
            if (!volumeName.isNullOrBlank() && volumeName != MediaStore.VOLUME_EXTERNAL) {
                add(MediaStore.Audio.Media.getContentUri(volumeName, song.id))
            }
            add(song.uri)
            add(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY, song.id))
        }.distinctBy(Uri::toString)

        return candidates.firstOrNull { candidate ->
            candidate.scheme == "content" && candidate.authority == "media" &&
                candidate.lastPathSegment?.toLongOrNull() == song.id &&
                runCatching {
                    contentResolver.query(candidate, arrayOf(MediaStore.Audio.Media._ID), null, null, null)
                        ?.use { cursor -> cursor.moveToFirst() && cursor.getLong(0) == song.id } == true
                }.getOrDefault(false)
        }
    }

    private fun requestSongMetadataWrite(song: Song) {
        val writeUri = resolveSongWriteUri(song)
        if (writeUri == null || writeUri.scheme != "content" || writeUri.authority != "media") {
            android.widget.Toast.makeText(this, "Unable to edit metadata", android.widget.Toast.LENGTH_SHORT).show()
            return
        }

        pendingSongMetadataWrite = PendingSongMetadataWrite(song, writeUri)
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                try {
                    // createWriteRequest requires a URI for one concrete MediaStore item,
                    // not a collection URI or an unverified/stale external-volume alias.
                    val request = MediaStore.createWriteRequest(contentResolver, listOf(writeUri))
                    metadataWriteLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build())
                } catch (error: Exception) {
                    Log.e("ClixMetadata", "Unable to request MediaStore write access for $writeUri", error)
                    pendingSongMetadataWrite = null
                    android.widget.Toast.makeText(
                        this,
                        "Unable to request permission to edit this file",
                        android.widget.Toast.LENGTH_LONG
                    ).show()
                }
            }
            Build.VERSION.SDK_INT == Build.VERSION_CODES.Q -> {
                try {
                    contentResolver.openFileDescriptor(writeUri, "rw")?.use { }
                        ?: error("Unable to open the selected audio file")
                    pendingSongMetadataWrite = null
                    applySongMetadata(song, writeUri)
                } catch (security: android.app.RecoverableSecurityException) {
                    try {
                        metadataWriteLauncher.launch(
                            IntentSenderRequest.Builder(security.userAction.actionIntent.intentSender).build()
                        )
                    } catch (_: Exception) {
                        pendingSongMetadataWrite = null
                        showMetadataPermissionDenied()
                    }
                } catch (_: SecurityException) {
                    pendingSongMetadataWrite = null
                    showMetadataPermissionDenied()
                } catch (_: Exception) {
                    pendingSongMetadataWrite = null
                    android.widget.Toast.makeText(this, "Unable to edit metadata", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
            checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED -> {
                pendingSongMetadataWrite = null
                applySongMetadata(song, writeUri)
            }
            else -> legacyMetadataPermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
    }

    private fun applySongMetadata(song: Song, writeUri: Uri) {
        lifecycleScope.launch {
            val error = withContext(Dispatchers.IO) {
                runCatching {
                    SongMetadataWriter.write(this@MainActivity, writeUri, song.title, song.artist, song.album, song.artworkUri)
                }.exceptionOrNull()
            }
            if (error != null) {
                Log.e("ClixMetadata", "Metadata write failed for ${song.uri}", error)
            }
            pendingSongMetadataWrite = null
            when (error) {
                null -> {
                    val prefs = getSharedPreferences("clix_player_settings", MODE_PRIVATE)
                    saveSongMetadata(song, prefs)
                    android.widget.Toast.makeText(
                        this@MainActivity,
                        "Metadata updated successfully",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
                is SecurityException -> showMetadataPermissionDenied()
                else -> android.widget.Toast.makeText(
                    this@MainActivity,
                    "Unable to edit metadata: ${error.localizedMessage ?: error.javaClass.simpleName}",
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun saveSongMetadata(song: Song, prefs: android.content.SharedPreferences) {
        synchronized(songMetadataPrefsLock) {
            val all = try { org.json.JSONObject(prefs.getString("song_metadata_overrides", "{}") ?: "{}") }
                catch (_: Exception) { org.json.JSONObject() }
            val overrideJson = org.json.JSONObject().apply {
                put("title", song.title)
                put("artist", song.artist)
                put("album", song.album)
                put("artworkUri", song.artworkUri ?: "")
            }
            all.put(song.id.toString(), overrideJson)
            all.put("fingerprint:${artworkFingerprint(song)}", org.json.JSONObject(overrideJson.toString()))
            if (song.id < 0L) {
                all.put("uri:${sha256(song.uri.toString())}", org.json.JSONObject(overrideJson.toString()))
            }
            prefs.edit().putString("song_metadata_overrides", all.toString()).apply()
        }
        val customArtworkDir = java.io.File(filesDir, "artwork/custom")
        val selectedArtworkFile = song.artworkUri?.let { runCatching { java.io.File(Uri.parse(it).path.orEmpty()) }.getOrNull() }
        customArtworkDir.listFiles()?.filter {
            it.name.startsWith("song_${song.id}_") && it != selectedArtworkFile
        }?.forEach { it.delete() }
        songs.value = songs.value.map { if (it.id == song.id) song else it }
        if (externalSong.value?.id == song.id) externalSong.value = song
        if (currentSong.value?.id == song.id) currentSong.value = song

        val controller = controllerState.value
        if (controller != null) {
            val expectedMediaId = if (song.id < 0L) "external:${song.uri}" else song.id.toString()
            val index = (0 until controller.mediaItemCount).firstOrNull {
                controller.getMediaItemAt(it).mediaId == expectedMediaId
            }
            if (index != null) {
                val updatedItem = if (song.id < 0L) mediaItemForExternalSong(song) else mediaItemFor(song)
                controller.replaceMediaItem(index, updatedItem)
            }
        }
    }

    private fun mediaItemFor(song: Song): MediaItem = MediaItem.Builder()
        .setUri(song.uri)
        .setMediaId(song.id.toString())
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(song.title)
                .setArtist(song.artist)
                .setAlbumTitle(song.album)
                .apply { song.artworkUri?.let { setArtworkUri(Uri.parse(it)) } }
                .build()
        )
        .build()

    @OptIn(UnstableApi::class)
    private fun applyHiFiMode(enabled: Boolean) {
        val controller = controllerState.value ?: return
        val offload = TrackSelectionParameters.AudioOffloadPreferences.Builder()
            .setAudioOffloadMode(
                if (enabled) TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_ENABLED
                else TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_DISABLED
            )
            .setIsGaplessSupportRequired(true)
            .setIsSpeedChangeSupportRequired(true)
            .build()
        controller.trackSelectionParameters = controller.trackSelectionParameters.buildUpon()
            .setForceHighestSupportedBitrate(enabled)
            .setAudioOffloadPreferences(offload)
            .build()
    }

    private fun addSongToQueue(song: Song) {
        val controller = controllerState.value
        if (controller == null) { pendingSongId = song.id; return }
        if (controller.mediaItemCount == 0) {
            pendingExpectedMediaId = song.id.toString()
            currentSong.value = song
            controller.setMediaItem(mediaItemFor(song))
            controller.prepare()
            controller.play()
        } else {
            controller.addMediaItem(mediaItemFor(song))
        }
    }

    private fun playPlaylist(
        playlist: MusicPlaylist,
        selectedSongId: Long? = null,
        shuffleSongs: Boolean = false
    ) {
        val controller = controllerState.value ?: return
        val orderedSongs = playlist.songIds.mapNotNull { id -> songs.value.firstOrNull { it.id == id } }
        if (orderedSongs.isEmpty()) return
        val playlistSongs = if (shuffleSongs) orderedSongs.shuffled() else orderedSongs
        externalModeState.value = false
        externalSong.value = null
        activePlaylistIdState.value = playlist.id
        pendingCollectionSongIds = null
        pendingCollectionSelectedId = null

        val selectedIndex = selectedSongId?.let { id ->
            playlistSongs.indexOfFirst { it.id == id }
        }?.takeIf { it >= 0 } ?: 0

        pendingExpectedMediaId = playlistSongs[selectedIndex].id.toString()
        pendingSongId = null
        pendingShuffleSongIds = null
        currentSong.value = playlistSongs[selectedIndex]
        controller.setMediaItems(playlistSongs.map { mediaItemFor(it) }, selectedIndex, 0L)
        controller.prepare()
        controller.play()
    }

    override fun onDestroy() {
        if (isFinishing) {
            val prefs = getSharedPreferences("clix_player_settings", MODE_PRIVATE)
            if (!prefs.getBoolean("keep_playing_after_close", true)) {
                controllerState.value?.stop()
                controllerState.value?.clearMediaItems()
            }
        }
        controllerFuture?.let {
            MediaController.releaseFuture(it)
        }

        controllerFuture = null
        externalIntentJob?.cancel()
        externalIntentJob = null
        controllerState.value = null

        super.onDestroy()
    }
}

// --------------------------------------------------
// MAIN APP INTERFACE
// --------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class, UnstableApi::class)
@Composable
fun ClixPlayerApp(
    songs: List<Song>,
    currentSong: Song?,
    isPlaying: Boolean,
    player: MediaController?,
    themeMode: String,
    themeColor: String,
    iconMode: String,
    externalMode: Boolean,
    externalSong: Song?,
    availableFolders: List<String>,
    folderSongCounts: Map<String, Int>,
    excludedFolders: Set<String>,
    onExcludedFoldersChange: (Set<String>) -> Unit,
    onRefreshFolders: () -> Unit,
    playlists: List<MusicPlaylist>,
    activePlaylistId: String?,
    onClearPlaylistSource: () -> Unit,
    playbackSpeed: Float,
    favoriteIds: Set<Long>,
    onSavePlaylists: (List<MusicPlaylist>) -> Unit,
    onPlayPlaylist: (MusicPlaylist) -> Unit,
    onShufflePlaylist: (MusicPlaylist) -> Unit,
    onPlayPlaylistSong: (MusicPlaylist, Song) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onShuffleSongs: (List<Song>) -> Unit,
    onPlaySongCollection: (List<Song>, Song, String) -> Unit,
    onSaveSongMetadata: (Song) -> Unit,
    onToggleFavorite: (Song) -> Unit,
    onThemeChange: (String) -> Unit,
    onThemeColorChange: (String) -> Unit,
    onIconChange: (String) -> Unit,
    onCreateBackup: (Boolean) -> Unit,
    onRestoreBackup: () -> Unit,
    onExternalExit: () -> Unit,
    onSongClick: (Song) -> Unit,
    onDismissMiniPlayer: () -> Unit,
    onUndoDismissMiniPlayer: () -> Unit
) {

    var selectedTab by rememberSaveable { mutableStateOf("Home") }
    var selectedLibrarySection by rememberSaveable { mutableStateOf("Songs") }
    var selectedFolderPath by rememberSaveable { mutableStateOf<String?>(null) }

    var showDailyMix by rememberSaveable { mutableStateOf(false) }
    var showRecentlyPlayed by rememberSaveable { mutableStateOf(false) }
    var showListeningStats by rememberSaveable { mutableStateOf(false) }
    var showReorderLibrary by rememberSaveable { mutableStateOf(false) }
    var selectedSongActions by remember { mutableStateOf<Song?>(null) }
    var selectedSongActionExtraLabel by remember { mutableStateOf<String?>(null) }
    var selectedSongActionExtra by remember { mutableStateOf<(() -> Unit)?>(null) }
    val openSongActions: (Song) -> Unit = { song ->
        selectedSongActionExtraLabel = null
        selectedSongActionExtra = null
        selectedSongActions = song
    }
    var selectedSongToEdit by remember { mutableStateOf<Song?>(null) }
    var editedSongTitle by remember { mutableStateOf("") }
    var editedSongArtist by remember { mutableStateOf("") }
    var editedSongArtwork by remember { mutableStateOf<String?>(null) }
    var statsRevision by remember { mutableIntStateOf(0) }

    var showNowPlaying by rememberSaveable { mutableStateOf(false) }

    var showSettings by rememberSaveable { mutableStateOf(false) }
    // Keep the nested Settings destination in the app-level saveable state so it
    // survives opening Now Playing and configuration changes such as rotation.
    var selectedSetting by rememberSaveable { mutableStateOf<String?>(null) }
    var showStarPrompt by remember { mutableStateOf(false) }
    var miniPlayerDismissed by remember { mutableStateOf(false) }
    var showPlaybackStopped by remember { mutableStateOf(false) }
    val dismissMiniPlayer = {
        // The Activity owns MediaController and pending playback state; this callback
        // stops the active local/Cast session and clears its queue.
        onDismissMiniPlayer()
        miniPlayerDismissed = true
        showPlaybackStopped = true
    }

    val context = LocalContext.current
    val initialLibraryTabs = remember(context) { loadLibraryTabConfiguration(context) }
    var libraryTabOrder by remember { mutableStateOf(initialLibraryTabs.visible) }
    var hiddenLibraryTabs by remember { mutableStateOf(initialLibraryTabs.hidden) }

    LaunchedEffect(currentSong?.id) {
        if ((currentSong?.id ?: 0L) > 0L) statsRevision++
    }

    // The playback service records actual listening time, including background playback.
    // Refresh visible statistics at a low cadence without writing duplicate timing events here.
    LaunchedEffect(currentSong?.id, isPlaying) {
        if (!isPlaying || (currentSong?.id ?: 0L) <= 0L) return@LaunchedEffect
        while (true) {
            delay(30_000L)
            statsRevision++
        }
    }

    val listeningEvents = remember(songs, statsRevision) { ListeningStatsStore.readEvents(context) }
    val listeningDayDurations = remember(statsRevision) { ListeningStatsStore.readDayDurations(context) }
    val listeningHourDurations = remember(statsRevision) { ListeningStatsStore.readHourDurations(context) }
    val dailyMixSongs = remember(songs, listeningEvents, favoriteIds) { createDailyMix(songs, listeningEvents, favoriteIds) }
    val recentPlayedSongs = remember(songs, listeningEvents) {
        val byId = songs.associateBy { it.id }
        listeningEvents.mapNotNull { byId[it.songId] }.distinctBy { it.id }.take(12)
    }
    val today = java.time.LocalDate.now()
    val weekStart = remember(today) { today.minusDays((today.dayOfWeek.value - 1).toLong()) }
    val weekDayDurations = remember(listeningDayDurations, weekStart) {
        (0L..6L).map { offset -> listeningDayDurations[weekStart.plusDays(offset)] ?: 0L }
    }
    val weekListeningMs = weekDayDurations.take(today.dayOfWeek.value).sum()
    val weekEvents = remember(listeningEvents, weekStart) {
        val startMillis = weekStart.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        listeningEvents.filter { it.playedAt >= startMillis }
    }
    val weekTopTrackInfo = remember(weekEvents, songs) {
        val songMap = songs.associateBy { it.id }
        val top = weekEvents.groupingBy { it.songId }.eachCount().maxByOrNull { it.value }
        top?.let { songMap[it.key] to it.value }
    }
    val averageWeekDayMs = if (today.dayOfWeek.value > 0) weekListeningMs / today.dayOfWeek.value else 0L

    fun persistLibraryTabs(visible: List<String>, hidden: List<String>) {
        val safeVisible = visible.filter { it in DefaultLibraryTabOrder }.distinct().ifEmpty { listOf("Songs") }
        val safeHidden = DefaultLibraryTabOrder.filter { it !in safeVisible }
        libraryTabOrder = safeVisible
        hiddenLibraryTabs = safeHidden
        context.getSharedPreferences("clix_player_settings", android.content.Context.MODE_PRIVATE).edit()
            .putString("library_tabs_visible", org.json.JSONArray(safeVisible).toString())
            .putString("library_tabs_hidden", org.json.JSONArray(safeHidden).toString()).apply()
        if (selectedLibrarySection !in safeVisible) selectedLibrarySection = safeVisible.first()
    }

    // Resolve only the active track in the background. The resulting cache entry is
    // shared by the mini-player, full player, external-intent player and active row;
    // library scrolling does not trigger embedded-art extraction for every song.
    LaunchedEffect(currentSong?.id, currentSong?.uri, currentSong?.artworkUri) {
        val activeSong = currentSong ?: return@LaunchedEffect
        val resolvedUri = withContext(Dispatchers.IO) { resolveSongArtworkUri(context, activeSong) }
        if (!resolvedUri.isNullOrBlank() && resolvedUri != activeSong.artworkUri) {
            (context as? MainActivity)?.updateResolvedSongArtwork(activeSong.id, resolvedUri)
        }
    }

    // External ACTION_VIEW playback stays on its dedicated intent-player
    // destination. It must not switch to the regular Now Playing screen.

    LaunchedEffect(currentSong?.id) {
        if (currentSong != null) {
            miniPlayerDismissed = false
            showPlaybackStopped = false
        }
    }

    LaunchedEffect(Unit) {
        val aboutPrefs = context.getSharedPreferences("clix_player_settings", android.content.Context.MODE_PRIVATE)
        if (!aboutPrefs.getBoolean("star_prompt_seen", false)) {
            aboutPrefs.edit().putBoolean("star_prompt_seen", true).apply()
            showStarPrompt = true
        }
    }
    var showEqualizer by rememberSaveable { mutableStateOf(false) }
    var selectedAlbumFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedArtistFilter by rememberSaveable { mutableStateOf<String?>(null) }
    // Keep the currently opened playlist outside PlaylistScreen so it survives
    // while Now Playing is displayed and can be restored when Back is pressed.
    var selectedPlaylistId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedArtistName by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedAlbumName by rememberSaveable { mutableStateOf<String?>(null) }
    var artistArtworkUris by remember(context) { mutableStateOf(readArtistArtworkOverrides(context)) }
    val saveArtistArtwork: (String, String?) -> Unit = { artistName, uri ->
        val key = artistArtworkKey(artistName)
        val updated = artistArtworkUris.toMutableMap()
        if (uri.isNullOrBlank()) updated.remove(key) else updated[key] = uri
        artistArtworkUris = updated
        val json = org.json.JSONObject().apply { updated.forEach { (artistKey, imageUri) -> put(artistKey, imageUri) } }
        context.getSharedPreferences("clix_player_settings", android.content.Context.MODE_PRIVATE)
            .edit().putString("artist_artwork_overrides", json.toString()).apply()
    }
    val activePlaylistName = playlists.firstOrNull { it.id == activePlaylistId }?.name
    val externalDisplaySong = externalSong ?: currentSong?.takeIf { it.id < 0L }
    BackHandler(enabled = externalMode && externalDisplaySong == null) { onExternalExit() }

    // Back first closes transient destinations; Library categories are one destination.
    BackHandler(
        enabled = !externalMode && (showEqualizer || showSettings || showNowPlaying || showDailyMix || showRecentlyPlayed || showListeningStats || showReorderLibrary || selectedPlaylistId != null || selectedArtistName != null || selectedAlbumName != null || selectedTab != "Home")
    ) {
        when {
            showEqualizer -> showEqualizer = false
            // Back always reveals the exact screen that was open before Now Playing.
            showNowPlaying -> { showNowPlaying = false }
            showSettings -> { showSettings = false; selectedSetting = null }
            showDailyMix -> showDailyMix = false
            showRecentlyPlayed -> showRecentlyPlayed = false
            showListeningStats -> showListeningStats = false
            showReorderLibrary -> showReorderLibrary = false
            selectedPlaylistId != null -> { selectedPlaylistId = null }
            selectedArtistName != null -> { selectedArtistName = null }
            selectedAlbumName != null -> { selectedAlbumName = null }
            selectedTab == "Library" && selectedAlbumFilter != null -> {
                selectedAlbumFilter = null
                selectedLibrarySection = "Albums"
            }
            selectedTab == "Library" && selectedArtistFilter != null -> {
                selectedArtistFilter = null
                selectedLibrarySection = "Artists"
            }
            selectedTab == "Library" && selectedFolderPath != null -> {
                selectedFolderPath = null
                selectedLibrarySection = "Folders"
            }
            selectedTab != "Home" -> {
                selectedTab = "Home"
                selectedPlaylistId = null
                selectedArtistName = null
                selectedAlbumName = null
                selectedAlbumFilter = null
                selectedArtistFilter = null
            }
        }
    }

    // The full player is one visual destination regardless of whether it was
    // opened from a song row or the mini-player. Keeping one stable target prevents
    // its entrance transition from replaying when the open-source flag changes.
    val activeScreen = when {
        externalMode -> "externalIntent"
        showEqualizer -> "equalizer"
        showNowPlaying && currentSong != null -> "nowPlaying"
        showSettings -> "settings"
        showDailyMix -> "dailyMix"
        showRecentlyPlayed -> "recentlyPlayed"
        showListeningStats -> "listeningStats"
        showReorderLibrary -> "reorderLibrary"
        selectedTab == "Library" && selectedPlaylistId != null -> "playlistDetail"
        selectedTab == "Library" && selectedArtistName != null -> "artistDetail"
        selectedTab == "Library" && selectedAlbumName != null -> "albumDetail"
        else -> "library"
    }

    fun screenRank(screen: String): Int = when (screen) {
        "library" -> 0
        "playlistDetail", "artistDetail", "albumDetail", "dailyMix", "recentlyPlayed", "listeningStats", "reorderLibrary" -> 1
        "settings" -> 2
        "equalizer" -> 3
        "nowPlaying" -> 4
        else -> 0
    }

    AnimatedContent(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        targetState = activeScreen,
        transitionSpec = {
            val initialIsPlayer = initialState == "nowPlaying"
            val targetIsPlayer = targetState == "nowPlaying"
            if (initialIsPlayer || targetIsPlayer) {
                // The full player is a vertical destination: open from the bottom,
                // return downward. This applies equally to song opens and mini-player opens.
                if (targetIsPlayer) {
                    (slideInVertically(tween(320)) { it } + fadeIn(tween(220))) togetherWith
                        (slideOutVertically(tween(260)) { -it / 12 } + fadeOut(tween(180)))
                } else {
                    (slideInVertically(tween(260)) { -it / 12 } + fadeIn(tween(180))) togetherWith
                        (slideOutVertically(tween(320)) { it } + fadeOut(tween(220)))
                }
            } else if (
                (initialState == "settings" || targetState == "settings") &&
                initialState != "equalizer" && targetState != "equalizer"
            ) {
                // Keep the directional slide used by the rest of Clix Player,
                // but use a shorter, smaller movement for the heavier Settings
                // screen so its list and mini-player do not feel like they lag.
                val movingForward = screenRank(targetState) > screenRank(initialState)
                val enter = fadeIn(tween(210)) + slideInHorizontally(tween(240)) { offset ->
                    if (movingForward) offset / 10 else -offset / 10
                }
                val exit = fadeOut(tween(160)) + slideOutHorizontally(tween(190)) { offset ->
                    if (movingForward) -offset / 14 else offset / 14
                }
                enter togetherWith exit
            } else {
                val movingForward = when {
                    initialState == "settings" && targetState == "equalizer" -> true
                    initialState == "equalizer" && targetState == "settings" -> false
                    else -> screenRank(targetState) > screenRank(initialState)
                }
                val enter = fadeIn(tween(220)) + slideInHorizontally(tween(320)) { offset ->
                    if (movingForward) offset / 3 else -offset / 3
                }
                val exit = fadeOut(tween(180)) + slideOutHorizontally(tween(280)) { offset ->
                    if (movingForward) -offset / 5 else offset / 5
                }
                enter togetherWith exit
            }
        },
        label = "ClixScreenTransition"
    ) { screen ->
        when (screen) {
            "externalIntent" -> {
                val intentSong = externalDisplaySong
                if (intentSong != null) {
                    ExternalMiniPlayer(
                        song = intentSong,
                        isPlaying = isPlaying,
                        player = player,
                        onExit = onExternalExit
                    )
                } else {
                    Box(
                        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Preparing audio…",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            "equalizer" -> Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    EqualizerScreen(
                        audioSessionId = PlaybackService.audioSessionId.intValue,
                        onBack = { showEqualizer = false }
                    )
                }
                MiniPlayerHost(
                    song = currentSong,
                    player = player,
                    isPlaying = isPlaying,
                    visible = !miniPlayerDismissed,
                    sourcePlaylistName = activePlaylistName,
                    onOpen = { showNowPlaying = true },
                    onSwipeUp = { showNowPlaying = true },
                    onPlayPause = { if (player?.isPlaying == true) player.pause() else player?.play() },
                    onNext = { player?.seekToNextMediaItem() },
                    onPrevious = { player?.seekToPreviousMediaItem() },
                    onDismiss = dismissMiniPlayer
                )
            }

            "nowPlaying" -> NowPlayingScreen(
                song = currentSong!!,
                songs = songs,
                isPlaying = isPlaying,
                player = player,
                playbackSpeed = playbackSpeed,
                onSpeedChange = onSpeedChange,
                isFavorite = currentSong.id in favoriteIds,
                onToggleFavorite = { onToggleFavorite(currentSong) },
                onOpenSongActions = openSongActions,
                onBack = { showNowPlaying = false },
                onPlayPause = {
                    if (player?.isPlaying == true) player.pause() else player?.play()
                },
                onNext = { player?.seekToNextMediaItem() },
                onPrevious = { player?.seekToPreviousMediaItem() },
                onSeek = { value -> player?.seekTo(value) }
            )

            "playlistDetail" -> Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    PlaylistScreen(
                        songs = songs,
                        playlists = playlists,
                        currentSong = currentSong,
                        isPlaying = isPlaying,
                        selectedPlaylistId = selectedPlaylistId,
                        onSelectedPlaylistChange = { selectedPlaylistId = it },
                        onSave = { updatedPlaylists ->
                            onSavePlaylists(updatedPlaylists)
                            val openedPlaylistId = selectedPlaylistId
                            if (openedPlaylistId != null && updatedPlaylists.none { it.id == openedPlaylistId }) {
                                selectedPlaylistId = null
                            }
                        },
                        onPlay = { playlist -> miniPlayerDismissed = false; showPlaybackStopped = false; onPlayPlaylist(playlist); showNowPlaying = true },
                        onShuffle = { playlist -> miniPlayerDismissed = false; showPlaybackStopped = false; onShufflePlaylist(playlist); showNowPlaying = true },
                        onPlaySong = { playlist, song -> miniPlayerDismissed = false; showPlaybackStopped = false; onPlayPlaylistSong(playlist, song); showNowPlaying = true },
                        onBack = { selectedPlaylistId = null },
                        backHandlerEnabled = true,
                        onAddToQueue = onAddToQueue,
                        favoriteIds = favoriteIds,
                        onToggleFavorite = onToggleFavorite,
                        onOpenSongActions = { song, removeAction ->
                            selectedSongActionExtraLabel = "Remove from playlist"
                            selectedSongActionExtra = removeAction
                            selectedSongActions = song
                        }
                    )
                }
                MiniPlayerHost(
                    song = currentSong,
                    player = player,
                    isPlaying = isPlaying,
                    visible = !miniPlayerDismissed,
                    sourcePlaylistName = activePlaylistName,
                    onOpen = { showNowPlaying = true },
                    onSwipeUp = { showNowPlaying = true },
                    onPlayPause = { if (player?.isPlaying == true) player.pause() else player?.play() },
                    onNext = { player?.seekToNextMediaItem() },
                    onPrevious = { player?.seekToPreviousMediaItem() },
                    onDismiss = dismissMiniPlayer
                )
            }

            "artistDetail" -> Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    val artistName = selectedArtistName.orEmpty()
                    val artistSongs = remember(songs, artistName) {
                        val normalizedArtist = artistArtworkKey(artistName)
                        songs.filter { song ->
                            artistArtworkKey(song.artist.ifBlank { "Unknown artist" }) == normalizedArtist
                        }.sortedBy { it.title.lowercase(java.util.Locale.ROOT) }
                    }
                    ArtistDetailScreen(
                        artistName = artistName,
                        songs = artistSongs,
                        artworkUri = artistArtworkUris[artistArtworkKey(artistName)],
                        favoriteIds = favoriteIds,
                        onBack = { selectedArtistName = null },
                        onPlaySongs = { collection, selected, sourceName -> miniPlayerDismissed = false; showPlaybackStopped = false; onPlaySongCollection(collection, selected, sourceName); showNowPlaying = true },
                        onShuffleSongs = { collection -> miniPlayerDismissed = false; showPlaybackStopped = false; onShuffleSongs(collection); showNowPlaying = true },
                        onSongClick = { selected, song -> miniPlayerDismissed = false; showPlaybackStopped = false; onPlaySongCollection(selected, song, artistName); showNowPlaying = true },
                        onAddToQueue = onAddToQueue,
                        onSaveSongMetadata = onSaveSongMetadata,
                        onToggleFavorite = onToggleFavorite,
                        onOpenSongActions = openSongActions,
                        onSaveArtistArtwork = saveArtistArtwork
                    )
                }
                MiniPlayerHost(
                    song = currentSong,
                    player = player,
                    isPlaying = isPlaying,
                    visible = !miniPlayerDismissed,
                    sourcePlaylistName = activePlaylistName,
                    onOpen = { showNowPlaying = true },
                    onSwipeUp = { showNowPlaying = true },
                    onPlayPause = { if (player?.isPlaying == true) player.pause() else player?.play() },
                    onNext = { player?.seekToNextMediaItem() },
                    onPrevious = { player?.seekToPreviousMediaItem() },
                    onDismiss = dismissMiniPlayer
                )
            }

            "albumDetail" -> Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    val albumName = selectedAlbumName.orEmpty()
                    val albumSongs = remember(songs, albumName) {
                        songs.filter { it.album.ifBlank { "Unknown album" } == albumName }
                            .sortedBy { it.title.lowercase(java.util.Locale.ROOT) }
                    }
                    AlbumDetailScreen(
                        albumName = albumName,
                        songs = albumSongs,
                        favoriteIds = favoriteIds,
                        onBack = { selectedAlbumName = null },
                        onPlaySongs = { collection, selected, sourceName ->
                            miniPlayerDismissed = false
                            showPlaybackStopped = false
                            onPlaySongCollection(collection, selected, sourceName)
                            showNowPlaying = true
                        },
                        onShuffleSongs = { collection ->
                            miniPlayerDismissed = false
                            showPlaybackStopped = false
                            onShuffleSongs(collection)
                            showNowPlaying = true
                        },
                        onSongClick = { collection, song ->
                            miniPlayerDismissed = false
                            showPlaybackStopped = false
                            onPlaySongCollection(collection, song, albumName)
                            showNowPlaying = true
                        },
                        onAddToQueue = onAddToQueue,
                        onSaveSongMetadata = onSaveSongMetadata,
                        onToggleFavorite = onToggleFavorite,
                        onOpenSongActions = openSongActions
                    )
                }
                MiniPlayerHost(
                    song = currentSong,
                    player = player,
                    isPlaying = isPlaying,
                    visible = !miniPlayerDismissed,
                    sourcePlaylistName = activePlaylistName,
                    onOpen = { showNowPlaying = true },
                    onSwipeUp = { showNowPlaying = true },
                    onPlayPause = { if (player?.isPlaying == true) player.pause() else player?.play() },
                    onNext = { player?.seekToNextMediaItem() },
                    onPrevious = { player?.seekToPreviousMediaItem() },
                    onDismiss = dismissMiniPlayer
                )
            }

            "dailyMix" -> Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    DailyMixScreen(
                        songs = dailyMixSongs,
                        onBack = { showDailyMix = false },
                        onPlaySong = { song -> miniPlayerDismissed = false; showPlaybackStopped = false; onSongClick(song); showNowPlaying = true },
                        onPlayMix = { mix -> if (mix.isNotEmpty()) { miniPlayerDismissed = false; showPlaybackStopped = false; onPlaySongCollection(mix, mix.first(), "Daily Mix"); showNowPlaying = true } },
                        onShuffle = { mix -> if (mix.isNotEmpty()) { miniPlayerDismissed = false; showPlaybackStopped = false; onShuffleSongs(mix); showNowPlaying = true } },
                        onSongActions = openSongActions
                    )
                }
                MiniPlayerHost(song = currentSong, player = player, isPlaying = isPlaying, visible = !miniPlayerDismissed, sourcePlaylistName = activePlaylistName,
                    onOpen = { showNowPlaying = true }, onSwipeUp = { showNowPlaying = true }, onPlayPause = { if (player?.isPlaying == true) player.pause() else player?.play() },
                    onNext = { player?.seekToNextMediaItem() }, onPrevious = { player?.seekToPreviousMediaItem() }, onDismiss = dismissMiniPlayer)
            }

            "recentlyPlayed" -> Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    RecentlyPlayedScreen(
                        songs = songs,
                        events = listeningEvents,
                        onBack = { showRecentlyPlayed = false },
                        onPlay = { song -> miniPlayerDismissed = false; showPlaybackStopped = false; onSongClick(song); showNowPlaying = true },
                        onShuffle = { recent -> if (recent.isNotEmpty()) { miniPlayerDismissed = false; showPlaybackStopped = false; onShuffleSongs(recent); showNowPlaying = true } },
                        onSongActions = openSongActions
                    )
                }
                MiniPlayerHost(song = currentSong, player = player, isPlaying = isPlaying, visible = !miniPlayerDismissed, sourcePlaylistName = activePlaylistName,
                    onOpen = { showNowPlaying = true }, onSwipeUp = { showNowPlaying = true }, onPlayPause = { if (player?.isPlaying == true) player.pause() else player?.play() },
                    onNext = { player?.seekToNextMediaItem() }, onPrevious = { player?.seekToPreviousMediaItem() }, onDismiss = dismissMiniPlayer)
            }

            "listeningStats" -> Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    ListeningStatsScreen(
                        songs = songs, events = listeningEvents, dayDurations = listeningDayDurations, hourDurations = listeningHourDurations,
                        onBack = { showListeningStats = false },
                        onPlay = { song -> miniPlayerDismissed = false; showPlaybackStopped = false; onSongClick(song); showNowPlaying = true },
                        onSongActions = openSongActions
                    )
                }
                MiniPlayerHost(song = currentSong, player = player, isPlaying = isPlaying, visible = !miniPlayerDismissed, sourcePlaylistName = activePlaylistName,
                    onOpen = { showNowPlaying = true }, onSwipeUp = { showNowPlaying = true }, onPlayPause = { if (player?.isPlaying == true) player.pause() else player?.play() },
                    onNext = { player?.seekToNextMediaItem() }, onPrevious = { player?.seekToPreviousMediaItem() }, onDismiss = dismissMiniPlayer)
            }

            "reorderLibrary" -> Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    ReorderLibraryScreen(
                        visibleTabs = libraryTabOrder, hiddenTabs = hiddenLibraryTabs,
                        onClose = { showReorderLibrary = false },
                        onSave = { visible, hidden -> persistLibraryTabs(visible, hidden); showReorderLibrary = false },
                        onReset = { persistLibraryTabs(DefaultLibraryTabOrder, emptyList()) }
                    )
                }
                MiniPlayerHost(song = currentSong, player = player, isPlaying = isPlaying, visible = !miniPlayerDismissed, sourcePlaylistName = activePlaylistName,
                    onOpen = { showNowPlaying = true }, onSwipeUp = { showNowPlaying = true }, onPlayPause = { if (player?.isPlaying == true) player.pause() else player?.play() },
                    onNext = { player?.seekToNextMediaItem() }, onPrevious = { player?.seekToPreviousMediaItem() }, onDismiss = dismissMiniPlayer)
            }

            "settings" -> Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    SettingsScreen(
                        themeMode = themeMode,
                        songs = songs,
                        availableFolders = availableFolders,
                        folderSongCounts = folderSongCounts,
                        excludedFolders = excludedFolders,
                        onExcludedFoldersChange = onExcludedFoldersChange,
                        onRefreshFolders = onRefreshFolders,
                        selectedSetting = selectedSetting,
                        onSelectedSettingChange = { selectedSetting = it },
                        themeColor = themeColor,
                        iconMode = iconMode,
                        onThemeChange = onThemeChange,
                        onThemeColorChange = onThemeColorChange,
                        onIconChange = onIconChange,
                        onEqualizerClick = { showEqualizer = true },
                        onBluetoothClick = {
                            try { context.startActivity(Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS)) } catch (_: Exception) {
                                try { context.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS)) } catch (_: Exception) { }
                            }
                        },
                        onCreateBackup = onCreateBackup,
                        onRestoreBackup = onRestoreBackup,
                        onViewGithub = { context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(GITHUB_PROFILE_URL))) },
                        onStar = { showStarPrompt = true },
                        onHiFiChange = { enabled ->
                            val controller = player
                            if (controller != null) {
                                @Suppress("UNUSED_VARIABLE")
                                val currentParameters = controller.trackSelectionParameters
                                controller.trackSelectionParameters = currentParameters.buildUpon()
                                    .setForceHighestSupportedBitrate(enabled)
                                    .build()
                            }
                            context.getSharedPreferences("clix_player_settings", android.content.Context.MODE_PRIVATE)
                                .edit().putBoolean("hi_fi_mode", enabled).apply()
                        },
                        onPersistentShuffleChange = { enabled ->
                            if (enabled) {
                                val current = player?.shuffleModeEnabled ?: false
                                context.getSharedPreferences("clix_player_settings", android.content.Context.MODE_PRIVATE)
                                    .edit().putBoolean("shuffle_enabled", current).apply()
                            }
                        },
                        onBack = { showSettings = false; selectedSetting = null }
                    )
                }
                MiniPlayerHost(
                    song = currentSong,
                    player = player,
                    isPlaying = isPlaying,
                    visible = !miniPlayerDismissed,
                    sourcePlaylistName = activePlaylistName,
                    onOpen = { showNowPlaying = true },
                    onSwipeUp = { showNowPlaying = true },
                    onPlayPause = { if (player?.isPlaying == true) player.pause() else player?.play() },
                    onNext = { player?.seekToNextMediaItem() },
                    onPrevious = { player?.seekToPreviousMediaItem() },
                    onDismiss = dismissMiniPlayer
                )
            }

            else -> {

        // Use the bottom navigation bar on compact screens and the original
        // left-side navigation rail on landscape/tablet layouts.
        val isTabletLayout = LocalConfiguration.current.screenWidthDp >= 600

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            Row(
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) {
            if (isTabletLayout) {
                // Reuse the exact compact navigation buttons from portrait, simply
                // arranging the same composables vertically in the left-side rail.
                Surface(
                    modifier = Modifier
                        .width(88.dp)
                        .fillMaxHeight(),
                    shape = RoundedCornerShape(topEnd = 32.dp, bottomEnd = 32.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CompactMainNavigationItem(
                            icon = Icons.Default.Home,
                            label = "Home",
                            selected = selectedTab == "Home",
                            onClick = { selectedTab = "Home"; selectedPlaylistId = null; selectedArtistName = null; selectedAlbumName = null }
                        )
                        Spacer(Modifier.height(12.dp))
                        CompactMainNavigationItem(
                            icon = Icons.Default.QueueMusic,
                            label = "Library",
                            selected = selectedTab == "Library",
                            onClick = { selectedTab = "Library" }
                        )
                        Spacer(Modifier.height(12.dp))
                        CompactMainNavigationItem(
                            icon = Icons.Default.Search,
                            label = "Search",
                            selected = selectedTab == "Search",
                            onClick = { selectedTab = "Search"; selectedPlaylistId = null; selectedArtistName = null; selectedAlbumName = null }
                        )
                    }
                }
            }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(if (LocalConfiguration.current.screenHeightDp < 500) 10.dp else 18.dp)
        ) {

            // Keep a fixed header slot for every main tab. Previously Library/Search
            // inserted a tall heading while Home used only a 2dp spacer; the animated
            // content therefore changed both X and Y at once, creating a diagonal slide.
            val compactHeader = LocalConfiguration.current.screenWidthDp < 440 ||
                LocalConfiguration.current.screenHeightDp < 500
            Row(
                modifier = Modifier.fillMaxWidth().height(if (compactHeader) 64.dp else 48.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when (selectedTab) {
                    "Home" -> {
                        Image(
                            painter = painterResource(
                                if (iconMode == "Dark") R.mipmap.ic_launcher_dark else R.mipmap.ic_launcher_light
                            ),
                            contentDescription = "Clix Player app icon",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(38.dp).clip(RoundedCornerShape(13.dp))
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Clix Player",
                            fontSize = 25.sp,
                            lineHeight = 27.sp,
                            maxLines = 2,
                            softWrap = true,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontFamily = androidx.compose.ui.text.font.FontFamily(
                                android.graphics.Typeface.create("Arial Rounded MT Bold", android.graphics.Typeface.BOLD)
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.size(46.dp)) {
                            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                                ClixCastRouteButton(modifier = Modifier.size(46.dp))
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Surface(onClick = { selectedTab = "Library"; selectedLibrarySection = "Favourites" }, shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.size(46.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Favorite, contentDescription = "Favourites", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Surface(onClick = { showSettings = true }, shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.size(46.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Settings, contentDescription = "Settings", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
                            }
                        }
                    }
                    "Library", "Search" -> {
                        Text(
                            selectedTab,
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = if (LocalConfiguration.current.screenHeightDp < 500) 25.sp else 29.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = androidx.compose.ui.text.font.FontFamily(
                                android.graphics.Typeface.create("Arial Rounded MT Bold", android.graphics.Typeface.BOLD)
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { showSettings = true }) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings", tint = MaterialTheme.colorScheme.onBackground)
                        }
                    }
                    else -> Spacer(Modifier.weight(1f))
                }
            }

            AnimatedContent(
                targetState = selectedTab,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                transitionSpec = {
                    val tabOrder = listOf("Home", "Library", "Search")
                    val forward = tabOrder.indexOf(targetState) >= tabOrder.indexOf(initialState)
                    (fadeIn(tween(200)) + slideInHorizontally(tween(300)) { offset ->
                        if (forward) offset / 4 else -offset / 4
                    }) togetherWith
                        (fadeOut(tween(170)) + slideOutHorizontally(tween(260)) { offset ->
                            if (forward) -offset / 6 else offset / 6
                        })
                },
                label = "HomeMenuSelection"
            ) { tab ->
            when (tab) {
                "Search" -> {
                    SearchScreen(
                        songs = songs,
                        favoriteIds = favoriteIds,
                        currentSongId = currentSong?.id,
                        onSongClick = { song ->
                            miniPlayerDismissed = false
                            showPlaybackStopped = false
                            onSongClick(song)
                            showNowPlaying = true
                        },
                        onAddToQueue = onAddToQueue,
                        onSaveSongMetadata = onSaveSongMetadata,
                        onToggleFavorite = onToggleFavorite,
                        onOpenSongActions = openSongActions,
                        onOpenFolder = { path ->
                            selectedTab = "Library"
                            selectedLibrarySection = "Folders"
                            selectedPlaylistId = null
                            selectedArtistName = null
                            selectedFolderPath = path
                            selectedAlbumFilter = null
                            selectedArtistFilter = null
                        },
                        onOpenArtist = { artist ->
                            selectedTab = "Library"
                            selectedLibrarySection = "Artists"
                            selectedArtistName = artist
                            selectedPlaylistId = null
                            selectedArtistFilter = null
                            selectedAlbumFilter = null
                            selectedFolderPath = null
                        },
                        onOpenAlbum = { album ->
                            selectedTab = "Library"
                            selectedLibrarySection = "Albums"
                            selectedPlaylistId = null
                            selectedArtistName = null
                            selectedAlbumName = album
                            selectedAlbumFilter = null
                            selectedArtistFilter = null
                            selectedFolderPath = null
                        }
                    )
                }
                "Library" -> {
                    ClixLibraryContent(
                        songs = songs,
                        playlists = playlists,
                        currentSong = currentSong,
                        isPlaying = isPlaying,
                        selectedSection = selectedLibrarySection,
                        sectionOrder = libraryTabOrder,
                        onOpenReorderLibrary = { showReorderLibrary = true },
                        playlistBackHandlerEnabled = selectedTab == "Library" && !showNowPlaying && !showSettings && !showEqualizer,
                        onSectionChange = { selectedLibrarySection = it },
                        selectedPlaylistId = null,
                        onSelectedPlaylistChange = {
                            selectedPlaylistId = it
                            if (it != null) selectedArtistName = null
                        },
                        selectedAlbumFilter = selectedAlbumFilter,
                        onAlbumFilterChange = { selectedAlbumFilter = it },
                        selectedArtistFilter = selectedArtistFilter,
                        onArtistFilterChange = { selectedArtistFilter = it },
                        selectedFolderPath = selectedFolderPath,
                        onFolderPathChange = { selectedFolderPath = it },
                        onSavePlaylists = onSavePlaylists,
                        onPlayPlaylist = { playlist -> miniPlayerDismissed = false; showPlaybackStopped = false; onPlayPlaylist(playlist); showNowPlaying = true },
                        onShufflePlaylist = { playlist -> miniPlayerDismissed = false; showPlaybackStopped = false; onShufflePlaylist(playlist); showNowPlaying = true },
                        onPlayPlaylistSong = { playlist, song -> miniPlayerDismissed = false; showPlaybackStopped = false; onPlayPlaylistSong(playlist, song); showNowPlaying = true },
                        onLeaveLibrary = { selectedTab = "Home"; selectedPlaylistId = null; selectedArtistName = null; selectedAlbumName = null },
                        onSongClick = { song ->
                            miniPlayerDismissed = false
                            showPlaybackStopped = false
                            onSongClick(song)
                            showNowPlaying = true
                        },
                        onAddToQueue = onAddToQueue,
                        onSaveSongMetadata = onSaveSongMetadata,
                        onToggleFavorite = onToggleFavorite,
                        onOpenSongActions = openSongActions,
                        onOpenPlaylistSongActions = { song, removeAction ->
                            selectedSongActionExtraLabel = "Remove from playlist"
                            selectedSongActionExtra = removeAction
                            selectedSongActions = song
                        },
                        favoriteIds = favoriteIds,
                        onShuffleSongs = { selectedSongs ->
                            miniPlayerDismissed = false
                            showPlaybackStopped = false
                            onShuffleSongs(selectedSongs)
                        },
                        onOpenArtistDetail = {
                            selectedLibrarySection = "Artists"
                            selectedArtistName = it
                            selectedAlbumName = null
                            selectedPlaylistId = null
                        },
                        onOpenAlbumDetail = {
                            selectedLibrarySection = "Albums"
                            selectedAlbumName = it
                            selectedArtistName = null
                            selectedPlaylistId = null
                            selectedAlbumFilter = null
                        },
                        artistArtworkUris = artistArtworkUris,
                        onSaveArtistArtwork = saveArtistArtwork
                    )
                }
                "Home" -> {
                    ClixHomeScreen(
                        dailyMix = dailyMixSongs,
                        recentSongs = recentPlayedSongs,
                        listeningWeekMs = weekListeningMs,
                        weekPlays = weekEvents.size,
                        averagePerDayMs = averageWeekDayMs,
                        weekDayDurations = weekDayDurations,
                        topTrack = weekTopTrackInfo?.first,
                        topTrackPlays = weekTopTrackInfo?.second ?: 0,
                        onOpenDailyMix = { showDailyMix = true },
                        onOpenRecentlyPlayed = { showRecentlyPlayed = true },
                        onOpenListeningStats = { showListeningStats = true },
                        onPlaySong = { song -> miniPlayerDismissed = false; showPlaybackStopped = false; onSongClick(song); showNowPlaying = true },
                        onOpenSongActions = openSongActions
                    )
                }
                else -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Choose a section", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            }

            MiniPlayerHost(
                song = currentSong,
                player = player,
                isPlaying = isPlaying,
                visible = !miniPlayerDismissed,
                sourcePlaylistName = activePlaylistName,
                onOpen = { showNowPlaying = true },
                    onSwipeUp = { showNowPlaying = true },
                onPlayPause = { if (player?.isPlaying == true) player.pause() else player?.play() },
                onNext = { player?.seekToNextMediaItem() },
                onPrevious = { player?.seekToPreviousMediaItem() },
                onDismiss = dismissMiniPlayer
            )
        }

            }

            if (!isTabletLayout) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(68.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CompactMainNavigationItem(
                            icon = Icons.Default.Home,
                            label = "Home",
                            selected = selectedTab == "Home",
                            onClick = { selectedTab = "Home"; selectedPlaylistId = null; selectedArtistName = null; selectedAlbumName = null }
                        )
                        CompactMainNavigationItem(
                            icon = Icons.Default.QueueMusic,
                            label = "Library",
                            selected = selectedTab == "Library",
                            onClick = { selectedTab = "Library" }
                        )
                        CompactMainNavigationItem(
                            icon = Icons.Default.Search,
                            label = "Search",
                            selected = selectedTab == "Search",
                            onClick = { selectedTab = "Search"; selectedPlaylistId = null; selectedArtistName = null; selectedAlbumName = null }
                        )
                    }
                }
            }
        }
    }
        }
    }

    LaunchedEffect(showPlaybackStopped) {
        if (showPlaybackStopped) {
            delay(5000)
            showPlaybackStopped = false
        }
    }

    if (showPlaybackStopped) {
        androidx.compose.ui.window.Popup(
            alignment = Alignment.BottomCenter,
            onDismissRequest = { showPlaybackStopped = false },
            properties = androidx.compose.ui.window.PopupProperties(focusable = false)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 18.dp)
                    .clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(start = 18.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Playback stopped", modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                androidx.compose.material3.TextButton(onClick = {
                    onUndoDismissMiniPlayer()
                    miniPlayerDismissed = false
                    showPlaybackStopped = false
                }) { Text("Undo", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold) }
                IconButton(onClick = { showPlaybackStopped = false }, modifier = Modifier.size(38.dp)) {
                    Text("×", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 25.sp)
                }
            }
        }
    }

    selectedSongActions?.let { actionSong ->
        SongActionsSheet(
            song = actionSong,
            favorite = actionSong.id in favoriteIds,
            playlists = playlists,
            onDismiss = {
                selectedSongActions = null
                selectedSongActionExtraLabel = null
                selectedSongActionExtra = null
            },
            extraActionLabel = selectedSongActionExtraLabel,
            onExtraAction = selectedSongActionExtra,
            onEdit = { song ->
                selectedSongToEdit = song
                editedSongTitle = song.title
                editedSongArtist = song.artist
                editedSongArtwork = song.artworkUri
            },
            onPlay = { song -> miniPlayerDismissed = false; showPlaybackStopped = false; onSongClick(song); showNowPlaying = true },
            onToggleFavorite = onToggleFavorite,
            onShare = { song ->
                try {
                    val mime = context.contentResolver.getType(song.uri) ?: "audio/*"
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = mime
                        putExtra(Intent.EXTRA_STREAM, song.uri)
                        clipData = android.content.ClipData.newUri(context.contentResolver, song.title, song.uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(send, "Share ${song.title}"))
                } catch (error: Exception) {
                    android.widget.Toast.makeText(context, "Couldn't share this audio file: ${error.message ?: "unsupported file"}", android.widget.Toast.LENGTH_LONG).show()
                }
            },
            onSetAsSound = { song ->
                if (android.provider.Settings.System.canWrite(context)) {
                    runCatching {
                        RingtoneManager.setActualDefaultRingtoneUri(context, RingtoneManager.TYPE_RINGTONE, song.uri)
                    }.onSuccess {
                        android.widget.Toast.makeText(context, "Default ringtone updated", android.widget.Toast.LENGTH_SHORT).show()
                    }.onFailure {
                        android.widget.Toast.makeText(context, "Couldn't set this song as your ringtone", android.widget.Toast.LENGTH_LONG).show()
                    }
                } else {
                    context.getSharedPreferences("clix_player_settings", android.content.Context.MODE_PRIVATE)
                        .edit().putString("pending_system_sound_uri", song.uri.toString()).apply()
                    try {
                        context.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                            data = Uri.parse("package:${context.packageName}")
                        })
                    } catch (_: Exception) {
                        context.getSharedPreferences("clix_player_settings", android.content.Context.MODE_PRIVATE)
                            .edit().remove("pending_system_sound_uri").apply()
                        android.widget.Toast.makeText(context, "Open system settings to allow Clix Player to change your ringtone", android.widget.Toast.LENGTH_LONG).show()
                    }
                }
            },
            onAddToQueue = onAddToQueue,
            onPlayNext = { song ->
                val item = MediaItem.Builder().setMediaId(song.id.toString()).setUri(song.uri)
                    .setMediaMetadata(MediaMetadata.Builder().setTitle(song.title).setArtist(song.artist).setAlbumTitle(song.album)
                        .apply { song.artworkUri?.let { setArtworkUri(Uri.parse(it)) } }.build()).build()
                val currentIndex = player?.currentMediaItemIndex ?: -1
                val insertIndex = if (currentIndex >= 0) currentIndex + 1 else (player?.mediaItemCount ?: 0)
                player?.addMediaItem(insertIndex, item)
            },
            onAddToPlaylist = { song, playlist ->
                onSavePlaylists(playlists.map { existing ->
                    if (existing.id == playlist.id) existing.copy(songIds = (existing.songIds + song.id).distinct()) else existing
                })
                android.widget.Toast.makeText(context, "Added to ${playlist.name}", android.widget.Toast.LENGTH_SHORT).show()
            },
            onDelete = { song ->
                val activity = context as? ComponentActivity
                if (activity != null) {
                    try {
                        when {
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                                val request = MediaStore.createDeleteRequest(activity.contentResolver, listOf(song.uri))
                                activity.startIntentSenderForResult(request.intentSender, SONG_DELETE_REQUEST_CODE, null, 0, 0, 0)
                            }
                            Build.VERSION.SDK_INT == Build.VERSION_CODES.Q -> {
                                try {
                                    activity.contentResolver.delete(song.uri, null, null)
                                    (activity as? MainActivity)?.refreshLibraryAfterDirectDelete()
                                } catch (security: android.app.RecoverableSecurityException) {
                                    activity.startIntentSenderForResult(security.userAction.actionIntent.intentSender, SONG_DELETE_REQUEST_CODE, null, 0, 0, 0)
                                }
                            }
                            else -> {
                                activity.contentResolver.delete(song.uri, null, null)
                                (activity as? MainActivity)?.refreshLibraryAfterDirectDelete()
                            }
                        }
                    } catch (error: Exception) {
                        android.widget.Toast.makeText(context, "Could not delete this song: ${error.message ?: "permission denied"}", android.widget.Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
    }

    selectedSongToEdit?.let { editSong ->
        SongEditDialog(
            song = editSong,
            editedTitle = editedSongTitle,
            editedArtist = editedSongArtist,
            selectedArtworkUri = editedSongArtwork,
            onTitleChange = { editedSongTitle = it },
            onArtistChange = { editedSongArtist = it },
            onArtworkChange = { editedSongArtwork = it },
            onSave = {
                onSaveSongMetadata(editSong.copy(
                    title = editedSongTitle.trim().ifBlank { editSong.title },
                    artist = editedSongArtist.trim().ifBlank { editSong.artist },
                    artworkUri = editedSongArtwork
                ))
                selectedSongToEdit = null
            },
            onDismiss = { selectedSongToEdit = null }
        )
    }

    if (showStarPrompt) {
        AlertDialog(
            onDismissRequest = { showStarPrompt = false },
            title = { Text("Enjoying Clix Player?") },
            text = { Text("Consider starring my repository to help me out") },
            confirmButton = {
                Button(
                    onClick = {
                        showStarPrompt = false
                        context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(GITHUB_PROFILE_URL)))
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White
                    )
                ) { Text("Sure") }
            },
            dismissButton = {
                Button(
                    onClick = { showStarPrompt = false },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF202124)
                    )
                ) { Text("No thanks") }
            },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// --------------------------------------------------
// TAB BUTTON
// --------------------------------------------------

@Composable
fun TabButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {

    val pillColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        animationSpec = tween(220),
        label = "LibraryTabPill"
    )
    val labelColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground,
        animationSpec = tween(220),
        label = "LibraryTabText"
    )
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(30.dp))
            .background(pillColor)
            .clickable(onClick = onClick)
            .padding(horizontal = if (leadingIcon == null) 22.dp else 15.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (leadingIcon != null) Icon(leadingIcon, contentDescription = null, tint = labelColor, modifier = Modifier.size(16.dp))
        Text(text, color = labelColor, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun MiniPlayerHost(
    song: Song?,
    player: Player?,
    isPlaying: Boolean,
    visible: Boolean,
    sourcePlaylistName: String?,
    onOpen: () -> Unit,
    onSwipeUp: () -> Unit = onOpen,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onDismiss: () -> Unit
) {
    var progress by remember(song?.id, player) { mutableFloatStateOf(0f) }
    var horizontalDismissDirection by remember(song?.id) { mutableIntStateOf(0) }
    LaunchedEffect(visible) {
        if (visible) horizontalDismissDirection = 0
    }
    LaunchedEffect(song?.id, player, isPlaying, visible) {
        val activeSong = song ?: return@LaunchedEffect
        if (!visible) return@LaunchedEffect
        val duration = activeSong.duration.coerceAtLeast(0L)
        while (true) {
            val current = player?.currentPosition?.coerceAtLeast(0L) ?: 0L
            progress = if (duration > 0L) (current.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f
            delay(if (isPlaying) 350L else 900L)
        }
    }
    androidx.compose.animation.AnimatedVisibility(
        visible = song != null && visible,
        enter = slideInVertically(tween(300)) { it } + fadeIn(tween(210)),
        exit = if (horizontalDismissDirection < 0) {
            slideOutHorizontally(tween(240)) { -it } + fadeOut(tween(180))
        } else if (horizontalDismissDirection > 0) {
            slideOutHorizontally(tween(240)) { it } + fadeOut(tween(180))
        } else {
            slideOutVertically(tween(240)) { it } + fadeOut(tween(180))
        }
    ) {
        song?.let { miniSong ->
            Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                ClixMiniPlayer(
                    song = miniSong,
                    isPlaying = isPlaying,
                    sourcePlaylistName = sourcePlaylistName,
                    progress = progress,
                    onClick = onOpen,
                    onSwipeUp = onSwipeUp,
                    onPlayPause = onPlayPause,
                    onNext = {
                        val canAdvance = player?.hasNextMediaItem() ?: true
                        if (canAdvance) {
                            onNext()
                            if (player != null && !player.isPlaying) player.play()
                        }
                    },
                    onPrevious = {
                        val currentPlayer = player
                        if (currentPlayer == null) {
                            onPrevious()
                        } else if (currentPlayer.currentPosition > 10_000L) {
                            // Preserve the familiar Previous behavior: restart the current track
                            // when it has already played for more than ten seconds.
                            onPrevious()
                        } else if (currentPlayer.hasPreviousMediaItem()) {
                            onPrevious()
                            if (!currentPlayer.isPlaying) currentPlayer.play()
                        }
                    },
                    onHorizontalDismiss = { direction ->
                        horizontalDismissDirection = direction
                        onDismiss()
                    }
                )
            }
        }
    }
}

@Composable
private fun CompactMainNavigationItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(68.dp)
            .height(64.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        MainNavigationIcon(icon, label, selected)
        Text(
            text = label,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun MainNavigationIcon(
    imageVector: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    selected: Boolean
) {
    val accent = MaterialTheme.colorScheme.primary
    val animatedAccent by androidx.compose.animation.animateColorAsState(
        targetValue = if (selected) accent else Color.Transparent,
        animationSpec = tween(220),
        label = "NavigationSelectionAccent"
    )
    val iconColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (selected) accent else MaterialTheme.colorScheme.onBackground,
        animationSpec = tween(220),
        label = "NavigationIconTint"
    )
    Box(
        Modifier
            .width(58.dp)
            .height(34.dp)
            .then(
                if (selected) Modifier.shadow(
                    elevation = 7.dp,
                    shape = RoundedCornerShape(50),
                    clip = false,
                    ambientColor = accent.copy(alpha = 0.42f),
                    spotColor = accent.copy(alpha = 0.50f)
                ) else Modifier
            )
            .clip(RoundedCornerShape(50))
            .background(animatedAccent.copy(alpha = if (selected) 0.18f else 0f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector, contentDescription = description, tint = iconColor, modifier = Modifier.size(23.dp))
    }
}

// --------------------------------------------------
// LIBRARY CARD
// --------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ClixLibraryContent(
    songs: List<Song>,
    playlists: List<MusicPlaylist>,
    currentSong: Song?,
    isPlaying: Boolean,
    selectedSection: String,
    sectionOrder: List<String>,
    onOpenReorderLibrary: () -> Unit,
    playlistBackHandlerEnabled: Boolean,
    onSectionChange: (String) -> Unit,
    selectedPlaylistId: String?,
    onSelectedPlaylistChange: (String?) -> Unit,
    selectedAlbumFilter: String?,
    onAlbumFilterChange: (String?) -> Unit,
    selectedArtistFilter: String?,
    onArtistFilterChange: (String?) -> Unit,
    selectedFolderPath: String?,
    onFolderPathChange: (String?) -> Unit,
    favoriteIds: Set<Long>,
    onSavePlaylists: (List<MusicPlaylist>) -> Unit,
    onPlayPlaylist: (MusicPlaylist) -> Unit,
    onShufflePlaylist: (MusicPlaylist) -> Unit,
    onPlayPlaylistSong: (MusicPlaylist, Song) -> Unit,
    onLeaveLibrary: () -> Unit,
    onSongClick: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onSaveSongMetadata: (Song) -> Unit,
    onToggleFavorite: (Song) -> Unit,
    onShuffleSongs: (List<Song>) -> Unit,
    onOpenArtistDetail: (String) -> Unit,
    onOpenAlbumDetail: (String) -> Unit,
    artistArtworkUris: Map<String, String>,
    onSaveArtistArtwork: (String, String?) -> Unit,
    onOpenSongActions: (Song) -> Unit = {},
    onOpenPlaylistSongActions: (Song, () -> Unit) -> Unit = { song, _ -> onOpenSongActions(song) }
) {
    val sections = sectionOrder.filter { it in DefaultLibraryTabOrder }.ifEmpty { listOf("Songs") }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var sortBy by rememberSaveable { mutableStateOf("Title") }
    var sortDescending by rememberSaveable { mutableStateOf(false) }
    var selectedGenre by rememberSaveable { mutableStateOf<String?>(null) }
    BackHandler(enabled = selectedSection == "Genres" && selectedGenre != null) { selectedGenre = null }

    // Build all Library indexes in one pass per MediaStore snapshot. Switching
    // category pills now reuses these maps instead of rescanning every song list.
    val libraryIndexes = remember(songs) {
        val albums = HashMap<String, Int>()
        val artists = HashMap<String, Int>()
        val genres = HashMap<String, Int>()
        val folders = HashMap<String, Int>()
        val artistDisplayNames = HashMap<String, String>()
        songs.forEach { song ->
            val album = song.album.ifBlank { "Unknown album" }
            val artist = song.artist.ifBlank { "Unknown artist" }
            val artistKey = normalizeArtistIdentity(artist)
            val genre = song.genre.ifBlank { "Unknown genre" }
            val folder = song.folderPath.trimEnd('/')
            albums[album] = (albums[album] ?: 0) + 1
            // Keep one display name per normalized identity. This prevents duplicate
            // artist entries caused by Unicode compatibility forms, invisible spacing
            // markers, case differences, or inconsistent whitespace in metadata.
            val canonicalArtist = artistDisplayNames.getOrPut(artistKey) { artist }
            artists[canonicalArtist] = (artists[canonicalArtist] ?: 0) + 1
            genres[genre] = (genres[genre] ?: 0) + 1
            folders[folder] = (folders[folder] ?: 0) + 1
        }
        LibraryCategoryIndexes(albums, artists, genres, folders)
    }
    // Pager pages can be visible before the settled section state changes, so
    // each page must receive its indexed data during the interactive drag.
    val albumCounts = libraryIndexes.albums
    val artistCounts = libraryIndexes.artists
    val genreCounts = libraryIndexes.genres
    val folderCounts = libraryIndexes.folders
    val firstSongByArtist = remember(songs, artistCounts) {
        val displayNameByIdentity = artistCounts.keys.associateBy { normalizeArtistIdentity(it) }
        buildMap<String, Song> {
            songs.forEach { song ->
                val identity = normalizeArtistIdentity(song.artist.ifBlank { "Unknown artist" })
                val canonicalKey = displayNameByIdentity[identity] ?: song.artist.ifBlank { "Unknown artist" }
                if (!containsKey(canonicalKey)) put(canonicalKey, song)
            }
        }
    }

    // Prepare shuffle candidates from the active song filters, but do not tie the
    // expensive scan to selectedSection. Moving between tabs must not filter the
    // entire MediaStore snapshot just to hide/show the Shuffle All action.
    val filteredSongShuffleCandidates = remember(
        songs, selectedAlbumFilter, selectedArtistFilter, selectedFolderPath, selectedGenre
    ) {
        lazy(LazyThreadSafetyMode.NONE) {
            songs.filter { song ->
                (selectedAlbumFilter == null || song.album.ifBlank { "Unknown album" } == selectedAlbumFilter) &&
                    (selectedArtistFilter == null || normalizeArtistIdentity(song.artist.ifBlank { "Unknown artist" }) == normalizeArtistIdentity(selectedArtistFilter)) &&
                    (selectedFolderPath == null || song.folderPath == selectedFolderPath) &&
                    (selectedGenre == null || song.genre.ifBlank { "Unknown genre" } == selectedGenre)
            }
        }
    }
    val favouriteShuffleCandidates = remember(filteredSongShuffleCandidates, favoriteIds) {
        lazy(LazyThreadSafetyMode.NONE) {
            filteredSongShuffleCandidates.value.filter { it.id in favoriteIds }
        }
    }
    val shuffleableSongs = when (selectedSection) {
        "Songs" -> filteredSongShuffleCandidates.value
        "Favourites" -> favouriteShuffleCandidates.value
        else -> emptyList()
    }

    fun clearCategoryFilters() {
        onAlbumFilterChange(null)
        onArtistFilterChange(null)
        onFolderPathChange(null)
        selectedGenre = null
    }

    fun selectSection(section: String) {
        if (section != "Folders") onFolderPathChange(null)
        if (section != "Genres") selectedGenre = null
        onSectionChange(section)
    }

    // A real pager keeps the page moving with the finger in either direction.
    // Unlike threshold-triggered AnimatedContent swaps, only the active page is
    // required during the gesture; tab taps animate the same pager state.
    val pagerScope = rememberCoroutineScope()
    val libraryPagerState = rememberPagerState(
        initialPage = sections.indexOf(selectedSection).coerceAtLeast(0),
        pageCount = { sections.size }
    )
    // currentPage updates as the finger crosses between pages; settledPage only
    // updates after the gesture ends. Use currentPage so the selected pill and its
    // auto-centering respond during the swipe instead of lagging behind it.
    val currentPagerSection = sections.getOrNull(libraryPagerState.currentPage) ?: selectedSection

    val latestSelectedSection by rememberUpdatedState(selectedSection)
    val latestSections by rememberUpdatedState(sections)
    LaunchedEffect(selectedSection, sections, libraryPagerState) {
        // Tab identity, not the old numeric index, is the source of truth when
        // the user changes the order. Snap only for an order change/programmatic
        // selection; user swipes continue to drive the pager interactively.
        val targetPage = sections.indexOf(selectedSection)
        if (targetPage >= 0 && !libraryPagerState.isScrollInProgress && libraryPagerState.settledPage != targetPage) {
            libraryPagerState.scrollToPage(targetPage)
        }
        snapshotFlow { libraryPagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                val section = latestSections.getOrNull(page) ?: return@collect
                if (section != latestSelectedSection) {
                    clearCategoryFilters()
                    selectSection(section)
                }
            }
    }

    val libraryContext = LocalContext.current
    var isRefreshing by remember { mutableStateOf(false) }
    val pullToRefreshState = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
            if (!isRefreshing) {
                isRefreshing = true
                val refreshStartedAt = System.currentTimeMillis()
                val finishRefresh: () -> Unit = {
                    pagerScope.launch {
                        val remaining = 1_500L - (System.currentTimeMillis() - refreshStartedAt)
                        if (remaining > 0L) delay(remaining)
                        isRefreshing = false
                    }
                }
                val activity = libraryContext as? MainActivity
                if (activity != null) {
                    activity.refreshLibrary(onComplete = finishRefresh)
                } else {
                    finishRefresh()
                }
            }
        },
        state = pullToRefreshState,
        indicator = {
            PullToRefreshDefaults.LoadingIndicator(
                state = pullToRefreshState,
                isRefreshing = isRefreshing,
                modifier = Modifier.align(Alignment.TopCenter),
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                color = MaterialTheme.colorScheme.primary
            )
        },
        modifier = Modifier.fillMaxSize()
    ) {
    Column(Modifier.fillMaxSize()) {
        val categoryScrollState = rememberScrollState()
        val categoryBounds = remember { mutableStateMapOf<String, Pair<Int, Int>>() }
        var categoryViewportLeft by remember { mutableIntStateOf(0) }
        var categoryViewportWidth by remember { mutableIntStateOf(0) }
        LaunchedEffect(currentPagerSection, categoryViewportLeft, categoryViewportWidth, categoryScrollState.maxValue) {
            // Measure both viewport and selected pill in root coordinates. Their
            // difference is the actual on-screen offset, so centering works equally
            // when moving to an earlier or later category.
            val bounds = snapshotFlow { categoryBounds[currentPagerSection] }
                .filterNotNull()
                .first()
            val center = bounds.first + bounds.second / 2
            val viewportCenter = categoryViewportLeft + categoryViewportWidth / 2
            val delta = center - viewportCenter
            categoryScrollState.animateScrollTo(
                (categoryScrollState.value + delta).coerceIn(0, categoryScrollState.maxValue)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth()
                .onGloballyPositioned {
                    categoryViewportLeft = it.positionInRoot().x.toInt()
                    categoryViewportWidth = it.size.width
                }
                .horizontalScroll(categoryScrollState)
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            sections.forEach { section ->
                Box(Modifier.onGloballyPositioned { coordinates ->
                    categoryBounds[section] = coordinates.positionInRoot().x.toInt() to coordinates.size.width
                }) {
                    TabButton(text = section, selected = currentPagerSection == section, onClick = {
                        val targetPage = sections.indexOf(section)
                        if (targetPage >= 0) {
                            pagerScope.launch { libraryPagerState.animateScrollToPage(targetPage) }
                        }
                    })
                }
            }
            // This fixed action is intentionally not part of the reorderable tab list.
            TabButton(
                text = "Edit",
                selected = false,
                leadingIcon = Icons.Default.Edit,
                onClick = onOpenReorderLibrary
            )
        }

        if (selectedSection in listOf("Songs", "Favourites", "Albums", "Artists")) {
            val canShuffle = when (selectedSection) {
                "Songs", "Favourites" -> shuffleableSongs.isNotEmpty()
                "Albums" -> albumCounts.isNotEmpty()
                "Artists" -> artistCounts.isNotEmpty()
                else -> false
            }
            Row(Modifier.fillMaxWidth().padding(start = 2.dp, top = 5.dp, bottom = 1.dp), horizontalArrangement = Arrangement.Start) {
                FilledTonalButton(
                    onClick = {
                        val selectedSongs = when (selectedSection) {
                            "Albums" -> albumCounts.keys.randomOrNull()?.let { name ->
                                songs.filter { it.album.ifBlank { "Unknown album" } == name }.shuffled()
                            }.orEmpty()
                            "Artists" -> artistCounts.keys.randomOrNull()?.let { name ->
                                songs.filter { normalizeArtistIdentity(it.artist.ifBlank { "Unknown artist" }) == normalizeArtistIdentity(name) }.shuffled()
                            }.orEmpty()
                            else -> shuffleableSongs.shuffled()
                        }
                        if (selectedSongs.isNotEmpty()) onShuffleSongs(selectedSongs)
                    },
                    enabled = canShuffle,
                    contentPadding = PaddingValues(horizontal = 13.dp, vertical = 7.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                        contentColor = MaterialTheme.colorScheme.primary,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                    )
                ) {
                    Icon(Icons.Default.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Shuffle all")
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        Box(Modifier.weight(1f).fillMaxWidth()) {
            HorizontalPager(
                state = libraryPagerState,
                modifier = Modifier.fillMaxSize(),
                key = { page -> sections[page] }
            ) { page ->
                val section = sections[page]
            when (section) {
                "Playlists" -> {
                    PlaylistScreen(
                        songs = songs,
                        playlists = playlists,
                        currentSong = currentSong,
                        isPlaying = isPlaying,
                        selectedPlaylistId = selectedPlaylistId,
                        onSelectedPlaylistChange = onSelectedPlaylistChange,
                        onSave = onSavePlaylists,
                        onPlay = onPlayPlaylist,
                        onShuffle = onShufflePlaylist,
                        onPlaySong = onPlayPlaylistSong,
                        onBack = onLeaveLibrary,
                        backHandlerEnabled = playlistBackHandlerEnabled,
                        onAddToQueue = onAddToQueue,
                        favoriteIds = favoriteIds,
                        onToggleFavorite = onToggleFavorite,
                        onOpenSongActions = onOpenPlaylistSongActions
                    )
                }

                "Albums" -> {
                    val albums = remember(songs) { albumCounts.keys.sortedBy { it.lowercase() } }
                    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(top = 4.dp, bottom = 12.dp)) {
                        itemsIndexed(albums, key = { _, album -> album }, contentType = { _, _ -> "album" }) { _, album ->
                            LibraryCard(title = album, subtitle = "${albumCounts[album] ?: 0} songs", icon = { Icon(Icons.Default.Album, null, tint = MaterialTheme.colorScheme.primary) }) {
                                onAlbumFilterChange(null)
                                onArtistFilterChange(null)
                                onFolderPathChange(null)
                                onOpenAlbumDetail(album)
                            }
                        }
                    }
                }

                "Artists" -> {
                    val artists = remember(songs) { artistCounts.keys.sortedBy { it.lowercase() } }
                    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(top = 4.dp, bottom = 12.dp)) {
                        itemsIndexed(artists, key = { _, artist -> artist }, contentType = { _, _ -> "artist" }) { _, artist ->
                            ArtistLibraryCard(
                                artistName = artist,
                                songCount = artistCounts[artist] ?: 0,
                                artworkUri = artistArtworkUris[artistArtworkKey(artist)],
                                fallbackSong = firstSongByArtist[artist],
                                onClick = { onOpenArtistDetail(artist) },
                                onSaveArtwork = { uri -> onSaveArtistArtwork(artist, uri) }
                            )
                        }
                    }
                }

                "Folders" -> {
                    val currentPath = selectedFolderPath
                    val folders = remember(songs, currentPath) {
                        val candidates = folderCounts.keys.filter { it.isNotBlank() }
                        candidates.mapNotNull { fullPath ->
                            val remainder = if (currentPath == null) fullPath else {
                                if (!fullPath.startsWith("$currentPath/")) return@mapNotNull null
                                fullPath.removePrefix("$currentPath/")
                            }
                            val childName = remainder.substringBefore('/')
                            if (childName.isBlank()) null
                            else if (currentPath == null) childName
                            else "$currentPath/$childName"
                        }.distinct().sortedBy { it.lowercase() }
                    }
                    val folderSongs = remember(songs, currentPath) {
                        songs.filter { currentPath != null && it.folderPath.trimEnd('/') == currentPath }
                    }
                    Column(Modifier.fillMaxSize()) {
                        Row(
                            Modifier.fillMaxWidth().height(44.dp).padding(start = 8.dp, end = 12.dp, top = 1.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FolderBreadcrumbs(
                                currentPath = currentPath,
                                onFolderPathChange = onFolderPathChange,
                                modifier = Modifier.weight(1f)
                            )
                            if (folderSongs.isNotEmpty()) {
                                IconButton(
                                    onClick = { onShuffleSongs(folderSongs) },
                                    modifier = Modifier.size(40.dp).border(1.dp, MaterialTheme.colorScheme.outlineVariant, androidx.compose.foundation.shape.CircleShape)
                                ) {
                                    Icon(Icons.Default.Shuffle, contentDescription = "Shuffle folder", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                        LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(top = 4.dp, bottom = 12.dp)) {
                            itemsIndexed(folders, key = { _, folder -> folder }, contentType = { _, _ -> "folder" }) { _, folder ->
                                val name = folder.substringAfterLast('/')
                                LibraryCard(title = name, subtitle = "${songs.count { it.folderPath == folder || it.folderPath.startsWith("$folder/") }} songs", icon = { Icon(Icons.Default.Folder, null, tint = MaterialTheme.colorScheme.primary) }) {
                                    onFolderPathChange(folder)
                                }
                            }
                            itemsIndexed(folderSongs, key = { _, song -> "folder-song-${song.id}" }) { _, song ->
                                SongRow(song, onClick = { onSongClick(song) }, onAddToQueue = { onAddToQueue(song) }, onEdit = onSaveSongMetadata, isFavorite = song.id in favoriteIds, onToggleFavorite = { onToggleFavorite(song) }, onOpenSongActions = onOpenSongActions)
                            }
                        }
                    }
                }

                "Favourites" -> {
                    val favouriteSongs = remember(songs, favoriteIds) { songs.filter { it.id in favoriteIds } }
                    SongListContent(
                        songs = favouriteSongs,
                        title = "Favourites",
                        emptyTitle = "No favourites yet",
                        sortBy = sortBy,
                        sortDescending = sortDescending,
                        sortMenuExpanded = sortMenuExpanded,
                        onSortMenuExpandedChange = { sortMenuExpanded = it },
                        onSortByChange = { sortBy = it },
                        onSortDescendingChange = { sortDescending = it },
                        onSongClick = onSongClick,
                        onAddToQueue = onAddToQueue,
                        onSaveSongMetadata = onSaveSongMetadata,
                        favoriteIds = favoriteIds,
                        onToggleFavorite = onToggleFavorite,
                        currentSongId = currentSong?.id,
                        onOpenSongActions = onOpenSongActions
                    )
                }

                "Genres" -> {
                    if (selectedGenre == null) {
                        val genres = remember(songs) { genreCounts.keys.sortedBy { it.lowercase() } }
                        LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(top = 4.dp, bottom = 12.dp)) {
                            itemsIndexed(genres, key = { _, genre -> genre }, contentType = { _, _ -> "genre" }) { _, genre ->
                                LibraryCard(title = genre, subtitle = "${genreCounts[genre] ?: 0} songs", icon = { Icon(Icons.Default.Category, null, tint = MaterialTheme.colorScheme.primary) }) {
                                    selectedGenre = genre
                                }
                            }
                        }
                    } else {
                        val genreSongs = remember(songs, selectedGenre) { songs.filter { it.genre.ifBlank { "Unknown genre" } == selectedGenre } }
                        Column(Modifier.fillMaxSize()) {
                            Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { selectedGenre = null }) { Icon(Icons.Default.ArrowBack, "Back to genres") }
                                Text(selectedGenre!!, color = MaterialTheme.colorScheme.onBackground, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                            }
                            SongListContent(
                                songs = genreSongs,
                                title = "",
                                emptyTitle = "No songs in this genre",
                                sortBy = sortBy,
                                sortDescending = sortDescending,
                                sortMenuExpanded = sortMenuExpanded,
                                onSortMenuExpandedChange = { sortMenuExpanded = it },
                                onSortByChange = { sortBy = it },
                                onSortDescendingChange = { sortDescending = it },
                                onSongClick = onSongClick,
                                onAddToQueue = onAddToQueue,
                                onSaveSongMetadata = onSaveSongMetadata,
                                favoriteIds = favoriteIds,
                                onToggleFavorite = onToggleFavorite,
                                currentSongId = currentSong?.id,
                                onOpenSongActions = onOpenSongActions
                            )
                        }
                    }
                }

                else -> {
                    val filteredSongs = remember(songs, selectedAlbumFilter, selectedArtistFilter, selectedFolderPath, sortBy, sortDescending) {
                        val filtered = songs.filter { song ->
                            (selectedAlbumFilter == null || song.album.ifBlank { "Unknown album" } == selectedAlbumFilter) &&
                                (selectedArtistFilter == null || normalizeArtistIdentity(song.artist.ifBlank { "Unknown artist" }) == normalizeArtistIdentity(selectedArtistFilter)) &&
                                (selectedFolderPath == null || song.folderPath == selectedFolderPath)
                        }
                        val sorted = when (sortBy) {
                            "Artist" -> filtered.sortedBy { it.artist.lowercase() }
                            "Album" -> filtered.sortedBy { it.album.lowercase() }
                            "Duration" -> filtered.sortedBy { it.duration }
                            else -> filtered.sortedBy { it.title.lowercase() }
                        }
                        if (sortDescending) sorted.reversed() else sorted
                    }
                    SongListContent(
                        songs = filteredSongs,
                        title = selectedAlbumFilter ?: selectedArtistFilter ?: selectedFolderPath ?: "All songs",
                        emptyTitle = "No music found",
                        sortBy = sortBy,
                        sortDescending = sortDescending,
                        sortMenuExpanded = sortMenuExpanded,
                        onSortMenuExpandedChange = { sortMenuExpanded = it },
                        onSortByChange = { sortBy = it },
                        onSortDescendingChange = { sortDescending = it },
                        onSongClick = onSongClick,
                        onAddToQueue = onAddToQueue,
                        onSaveSongMetadata = onSaveSongMetadata,
                        favoriteIds = favoriteIds,
                        onToggleFavorite = onToggleFavorite,
                        currentSongId = currentSong?.id,
                        onOpenSongActions = onOpenSongActions
                    )
                }
            }
            }
        }
    }
    }
}

@Composable
private fun ArtistLibraryCard(
    artistName: String,
    songCount: Int,
    artworkUri: String?,
    fallbackSong: Song?,
    onClick: () -> Unit,
    onSaveArtwork: (String?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var menuExpanded by remember { mutableStateOf(false) }
    var importingArtwork by remember { mutableStateOf(false) }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                importingArtwork = true
                val savedUri = withContext(Dispatchers.IO) {
                    persistArtistArtworkImage(context, uri, artistName)
                }
                if (savedUri != null) onSaveArtwork(savedUri)
                else android.widget.Toast.makeText(context, "Couldn't import that artist photo.", android.widget.Toast.LENGTH_LONG).show()
                importingArtwork = false
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!artworkUri.isNullOrBlank()) {
            SongArtwork(artworkUri, Modifier.size(52.dp), cornerRadius = 14.dp)
        } else if (fallbackSong != null) {
            ResolvedSongArtwork(fallbackSong, Modifier.size(52.dp), iconSize = 25.dp, cornerRadius = 14.dp)
        } else {
            Box(
                Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(artistName, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("$songCount songs", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        }
        Box {
            IconButton(onClick = { menuExpanded = true }, enabled = !importingArtwork) {
                Icon(Icons.Default.MoreVert, contentDescription = "Artist options", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                DropdownMenuItem(
                    text = { Text(if (artworkUri.isNullOrBlank()) "Choose artist photo" else "Change artist photo") },
                    leadingIcon = { Icon(Icons.Default.Image, null) },
                    onClick = { menuExpanded = false; imagePicker.launch(arrayOf("image/*")) }
                )
                if (!artworkUri.isNullOrBlank()) {
                    DropdownMenuItem(
                        text = { Text("Remove artist photo") },
                        leadingIcon = { Icon(Icons.Default.Close, null, tint = MaterialTheme.colorScheme.error) },
                        onClick = { menuExpanded = false; onSaveArtwork(null) }
                    )
                }
            }
        }
    }
}

@Composable
private fun GroupShuffleButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Icon(Icons.Default.Shuffle, contentDescription = null, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(8.dp))
        Text(label)
    }
}

@Composable
private fun SearchScreen(
    songs: List<Song>,
    favoriteIds: Set<Long>,
    currentSongId: Long? = null,
    onSongClick: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onSaveSongMetadata: (Song) -> Unit,
    onToggleFavorite: (Song) -> Unit,
    onOpenFolder: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenSongActions: (Song) -> Unit = {}
) {
    var inputQuery by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var selectedFilter by rememberSaveable { mutableStateOf("All") }

    LaunchedEffect(inputQuery) {
        delay(120)
        query = inputQuery
    }

    val matchingSongs = remember(songs, query) {
        val q = query.trim()
        if (q.isBlank()) emptyList() else songs.filter { song ->
            song.title.contains(q, true) ||
                song.artist.contains(q, true) ||
                song.album.contains(q, true)
        }
    }
    val matchingFolders = remember(songs, query) {
        val q = query.trim()
        if (q.isBlank()) emptyList() else songs.map { it.folderPath.trimEnd('/') }
            .filter { it.isNotBlank() && it.contains(q, true) }
            .distinct()
            .sortedBy { it.lowercase() }
    }
    val matchingArtists = remember(songs, query) {
        val q = query.trim()
        if (q.isBlank()) emptyList() else songs.map { it.artist.ifBlank { "Unknown artist" } }
            .distinctBy { normalizeArtistIdentity(it) }
            .filter { it.contains(q, true) }
            .sortedBy { it.lowercase() }
    }
    val matchingAlbums = remember(songs, query) {
        val q = query.trim()
        if (q.isBlank()) emptyList() else songs.map { it.album.ifBlank { "Unknown album" } }
            .distinct()
            .filter { it.contains(q, true) }
            .sortedBy { it.lowercase() }
    }

    Column(Modifier.fillMaxSize()) {
        SearchField(value = inputQuery, onValueChange = { inputQuery = it })
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("All", "Folders", "Artists", "Albums").forEach { filter ->
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { selectedFilter = filter },
                    label = { Text(filter) },
                    leadingIcon = if (selectedFilter == filter) {
                        {
                            Image(
                                painter = painterResource(R.drawable.clix_tick_mark),
                                contentDescription = null,
                                modifier = Modifier.size(19.dp),
                                colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(MaterialTheme.colorScheme.primary)
                            )
                        }
                    } else null
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        if (query.isBlank()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("Search songs, artists, or albums", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            val resultCount = when (selectedFilter) {
                "Folders" -> matchingFolders.size
                "Artists" -> matchingArtists.size
                "Albums" -> matchingAlbums.size
                else -> matchingSongs.size + matchingFolders.size
            }
            Text("$resultCount result${if (resultCount == 1) "" else "s"}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            when (selectedFilter) {
                "Folders" -> {
                    if (matchingFolders.isEmpty()) {
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text("No matching folders found", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(matchingFolders, key = { _, path -> path }) { _, path ->
                                val count = remember(songs, path) { songs.count { it.folderPath == path || it.folderPath.startsWith("$path/") } }
                                LibraryCard(
                                    title = path.substringAfterLast('/'),
                                    subtitle = "$count songs · $path",
                                    icon = { Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                                ) { onOpenFolder(path) }
                            }
                        }
                    }
                }
                "Artists" -> {
                    if (matchingArtists.isEmpty()) {
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text("No matching artists found", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(matchingArtists, key = { _, name -> name }) { _, name ->
                                val count = remember(songs, name) { songs.count { normalizeArtistIdentity(it.artist.ifBlank { "Unknown artist" }) == normalizeArtistIdentity(name) } }
                                LibraryCard(title = name, subtitle = "$count songs", icon = { Icon(Icons.Default.Person, null, tint = MaterialTheme.colorScheme.primary) }) {
                                    onOpenArtist(name)
                                }
                            }
                        }
                    }
                }
                "Albums" -> {
                    if (matchingAlbums.isEmpty()) {
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text("No matching albums found", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(matchingAlbums, key = { _, name -> name }) { _, name ->
                                val count = remember(songs, name) { songs.count { it.album.ifBlank { "Unknown album" } == name } }
                                LibraryCard(title = name, subtitle = "$count songs", icon = { Icon(Icons.Default.Album, null, tint = MaterialTheme.colorScheme.primary) }) {
                                    onOpenAlbum(name)
                                }
                            }
                        }
                    }
                }
                else -> {
                    if (matchingSongs.isEmpty() && matchingFolders.isEmpty()) {
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.Search, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(52.dp))
                                Spacer(Modifier.height(10.dp))
                                Text("No results found", color = MaterialTheme.colorScheme.onBackground, fontSize = 18.sp)
                            }
                        }
                    } else {
                        LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 8.dp)) {
                            if (matchingFolders.isNotEmpty()) {
                                item(key = "folder-results-heading") {
                                    Text("Folders", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                                itemsIndexed(matchingFolders, key = { _, path -> "folder:$path" }) { _, path ->
                                    val count = remember(songs, path) { songs.count { it.folderPath == path || it.folderPath.startsWith("$path/") } }
                                    LibraryCard(
                                        title = path.substringAfterLast('/'),
                                        subtitle = "$count songs · $path",
                                        icon = { Icon(Icons.Default.Folder, null, tint = MaterialTheme.colorScheme.primary) }
                                    ) { onOpenFolder(path) }
                                }
                            }
                            if (matchingSongs.isNotEmpty()) {
                                item(key = "song-results-heading") {
                                    Text("Songs", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                                itemsIndexed(matchingSongs, key = { _, song -> "song:${song.id}" }, contentType = { _, _ -> "search_song" }) { _, song ->
                                    SongRow(song, onClick = { onSongClick(song) }, onAddToQueue = { onAddToQueue(song) }, onEdit = onSaveSongMetadata, isFavorite = song.id in favoriteIds, onToggleFavorite = { onToggleFavorite(song) }, onOpenSongActions = onOpenSongActions)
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
private fun SongListContent(
    songs: List<Song>,
    title: String,
    emptyTitle: String,
    sortBy: String,
    sortDescending: Boolean,
    sortMenuExpanded: Boolean,
    onSortMenuExpandedChange: (Boolean) -> Unit,
    onSortByChange: (String) -> Unit,
    onSortDescendingChange: (Boolean) -> Unit,
    onSongClick: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onSaveSongMetadata: (Song) -> Unit,
    favoriteIds: Set<Long>,
    onToggleFavorite: (Song) -> Unit,
    currentSongId: Long? = null,
    onOpenSongActions: (Song) -> Unit = {}
) {
    val visibleSongs = remember(songs, sortBy, sortDescending) {
        val sorted = when (sortBy) {
            "Artist" -> songs.sortedBy { it.artist.lowercase() }
            "Album" -> songs.sortedBy { it.album.lowercase() }
            "Duration" -> songs.sortedBy { it.duration }
            else -> songs.sortedBy { it.title.lowercase() }
        }
        if (sortDescending) sorted.reversed() else sorted
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                if (title.isNotBlank()) Text(title, color = MaterialTheme.colorScheme.onBackground, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box {
                IconButton(onClick = { onSortMenuExpandedChange(true) }) { Icon(Icons.Default.Sort, "Sort songs", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                DropdownMenu(expanded = sortMenuExpanded, onDismissRequest = { onSortMenuExpandedChange(false) }) {
                    listOf("Title", "Artist", "Album", "Duration").forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option) },
                            trailingIcon = {
                                if (sortBy == option) {
                                    Image(
                                        painter = painterResource(R.drawable.clix_tick_mark),
                                        contentDescription = "Selected",
                                        modifier = Modifier.size(21.dp),
                                        colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(MaterialTheme.colorScheme.primary)
                                    )
                                }
                            },
                            onClick = { onSortByChange(option); onSortMenuExpandedChange(false) }
                        )
                    }
                    DropdownMenuItem(text = { Text(if (sortDescending) "Ascending" else "Descending") }, onClick = { onSortDescendingChange(!sortDescending); onSortMenuExpandedChange(false) })
                }
            }
        }
        if (visibleSongs.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.MusicNote, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(55.dp))
                    Spacer(Modifier.height(12.dp))
                    Text(emptyTitle, color = MaterialTheme.colorScheme.onBackground, fontSize = 18.sp)
                }
            }
        } else {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 8.dp)) {
                itemsIndexed(visibleSongs, key = { _, song -> song.id }, contentType = { _, _ -> "song" }) { _, song ->
                    SongRow(song, onClick = { onSongClick(song) }, onAddToQueue = { onAddToQueue(song) }, onEdit = onSaveSongMetadata, isFavorite = song.id in favoriteIds, onToggleFavorite = { onToggleFavorite(song) }, onOpenSongActions = onOpenSongActions)
                }
            }
        }
    }
}

@Composable
fun LibraryCard(
    title: String,
    subtitle: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit
) {

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {

        icon()

        Spacer(Modifier.width(16.dp))

        Column {

            Text(
                title,
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                subtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp
            )
        }
    }
}

// --------------------------------------------------
// SONG ROW
// --------------------------------------------------

@Composable
fun SongRow(
    song: Song,
    onClick: () -> Unit,
    onAddToQueue: (() -> Unit)? = null,
    onEdit: (Song) -> Unit = {},
    isFavorite: Boolean = false,
    onToggleFavorite: () -> Unit = {},
    onOpenSongActions: ((Song) -> Unit)? = null
) {
    val context = LocalContext.current
    var menuExpanded by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var editedTitle by remember(song.id, song.title) { mutableStateOf(song.title) }
    var editedArtist by remember(song.id, song.artist) { mutableStateOf(song.artist) }
    var selectedArtworkUri by remember(song.id, song.artworkUri) { mutableStateOf(song.artworkUri) }
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick).padding(13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // LazyColumn only composes visible rows, so resolving here checks artwork
        // for the rows on screen without scanning/decompressing the entire library.
        ResolvedSongArtwork(
            song = song,
            modifier = Modifier.size(48.dp),
            iconSize = 24.dp,
            cornerRadius = 12.dp
        )
        Spacer(Modifier.width(13.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(song.title, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(song.artist, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(formatTime(song.duration), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        IconButton(onClick = onToggleFavorite) {
            Icon(
                if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = if (isFavorite) "Remove from favourites" else "Add to favourites",
                tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Box {
            IconButton(onClick = {
                if (onOpenSongActions != null) onOpenSongActions(song) else menuExpanded = true
            }) {
                Icon(Icons.Default.MoreVert, contentDescription = "Song options", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                DropdownMenuItem(
                    text = { Text("Edit") },
                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                    onClick = { menuExpanded = false; editedTitle = song.title; editedArtist = song.artist; selectedArtworkUri = song.artworkUri; showEditDialog = true }
                )
                if (onAddToQueue != null) DropdownMenuItem(
                    text = { Text("Add to queue") },
                    leadingIcon = { Icon(Icons.Default.QueueMusic, contentDescription = null) },
                    onClick = { menuExpanded = false; onAddToQueue() }
                )
                DropdownMenuItem(
                    text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                    leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                    onClick = { menuExpanded = false; showDeleteConfirmation = true }
                )
            }
        }
    }

    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = { Text("Delete song?") },
            text = { Text("Clix Player will ask Android for permission to delete ${song.title} from your device.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirmation = false
                    val activity = context as? ComponentActivity
                    if (activity != null) {
                        try {
                            when {
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                                    val request = MediaStore.createDeleteRequest(activity.contentResolver, listOf(song.uri))
                                    activity.startIntentSenderForResult(request.intentSender, SONG_DELETE_REQUEST_CODE, null, 0, 0, 0)
                                }
                                Build.VERSION.SDK_INT == Build.VERSION_CODES.Q -> {
                                    try {
                                        activity.contentResolver.delete(song.uri, null, null)
                                        (activity as? MainActivity)?.refreshLibraryAfterDirectDelete()
                                    } catch (security: android.app.RecoverableSecurityException) {
                                        activity.startIntentSenderForResult(security.userAction.actionIntent.intentSender, SONG_DELETE_REQUEST_CODE, null, 0, 0, 0)
                                    }
                                }
                                else -> {
                                    activity.contentResolver.delete(song.uri, null, null)
                                    (activity as? MainActivity)?.refreshLibraryAfterDirectDelete()
                                }
                            }
                        } catch (error: Exception) {
                            android.widget.Toast.makeText(activity, "Could not delete this song: ${error.message ?: "permission denied"}", android.widget.Toast.LENGTH_LONG).show()
                        }
                    }
                }) { Text("Continue", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirmation = false }) { Text("Cancel") } }
        )
    }

    if (showEditDialog) {
        SongEditDialog(
            song = song,
            editedTitle = editedTitle,
            editedArtist = editedArtist,
            selectedArtworkUri = selectedArtworkUri,
            onTitleChange = { editedTitle = it },
            onArtistChange = { editedArtist = it },
            onArtworkChange = { selectedArtworkUri = it },
            onSave = {
                val title = editedTitle.trim().ifBlank { song.title }
                val artist = editedArtist.trim().ifBlank { song.artist }
                onEdit(song.copy(title = title, artist = artist, artworkUri = selectedArtworkUri))
                showEditDialog = false
            },
            onDismiss = { showEditDialog = false }
        )
    }
}

@Composable
private fun SongEditDialog(
    song: Song,
    editedTitle: String,
    editedArtist: String,
    selectedArtworkUri: String?,
    onTitleChange: (String) -> Unit,
    onArtistChange: (String) -> Unit,
    onArtworkChange: (String?) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var importingArtwork by remember(song.id) { mutableStateOf(false) }
    var artworkError by remember(song.id) { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                importingArtwork = true
                artworkError = null
                val copiedUri = withContext(Dispatchers.IO) {
                    persistArtworkImage(context, uri, song.id)
                }
                if (copiedUri != null) {
                    onArtworkChange(copiedUri)
                } else {
                    artworkError = "Couldn't import that picture. Try another image."
                }
                importingArtwork = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!importingArtwork) onDismiss() },
        title = { Text("Edit song details") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = editedTitle,
                    onValueChange = onTitleChange,
                    label = { Text("Song name") },
                    singleLine = true,
                    enabled = !importingArtwork
                )
                OutlinedTextField(
                    value = editedArtist,
                    onValueChange = onArtistChange,
                    label = { Text("Author / artist") },
                    singleLine = true,
                    enabled = !importingArtwork
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SongArtwork(artworkUri = selectedArtworkUri, modifier = Modifier.size(56.dp))
                    TextButton(
                        enabled = !importingArtwork,
                        onClick = { imagePicker.launch(arrayOf("image/*")) }
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (importingArtwork) "Importing…" else "Choose picture")
                    }
                    if (selectedArtworkUri != null && !importingArtwork) {
                        IconButton(
                            onClick = { onArtworkChange(null); artworkError = null },
                            modifier = Modifier.size(40.dp).clip(androidx.compose.foundation.shape.CircleShape).background(Color(0xFFD32F2F))
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Remove picture", tint = Color.White, modifier = Modifier.size(21.dp))
                        }
                    }
                }
                artworkError?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onSave, enabled = !importingArtwork) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !importingArtwork) { Text("Cancel") }
        }
    )
}

@Composable
fun SongArtwork(
    artworkUri: String?,
    modifier: Modifier = Modifier,
    cornerRadius: androidx.compose.ui.unit.Dp = 12.dp,
    showBorder: Boolean = true
) {
    val context = LocalContext.current
    var bitmap by remember(artworkUri) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(artworkUri) {
        bitmap = if (artworkUri.isNullOrBlank()) null else withContext(Dispatchers.IO) {
            decodeArtworkUri(context, artworkUri, maxDimension = 256)
        }
    }

    val artworkShape = RoundedCornerShape(cornerRadius)
    Box(
        modifier.clip(artworkShape)
            .background(MaterialTheme.colorScheme.surface)
            .then(if (showBorder) Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, artworkShape) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null && !bitmap!!.isRecycled) {
            Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = "Song artwork",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Icon(
                Icons.Default.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(34.dp)
            )
        }
    }
}

@Composable
internal fun ResolvedSongArtwork(
    song: Song,
    modifier: Modifier = Modifier,
    iconSize: androidx.compose.ui.unit.Dp = 34.dp,
    cornerRadius: androidx.compose.ui.unit.Dp = 12.dp,
    showBorder: Boolean = true,
    circular: Boolean = false,
    maxDimension: Int = 256
) {
    val context = LocalContext.current
    val artworkIdentity = remember(song.artist, song.album, song.uri) { songArtworkIdentity(song) }
    val sharedArtworkUri = ArtworkResolutionState.get(artworkIdentity)
    var bitmap by remember(song.id, song.uri, song.artworkUri, sharedArtworkUri, maxDimension) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(song.id, song.uri, song.artworkUri, sharedArtworkUri, maxDimension) {
        val preferredUri = song.artworkUri?.takeIf { it.isNotBlank() } ?: sharedArtworkUri
        var resolvedUri = preferredUri
        var resolvedBitmap = preferredUri?.let { uri ->
            withContext(Dispatchers.IO) { decodeArtworkUri(context, uri, maxDimension = maxDimension) }
        }
        // A bounded disk-cache eviction can make a previously persisted file URI
        // stale. Fall back to the source track's embedded artwork instead of leaving
        // the row permanently blank.
        if (resolvedBitmap == null) {
            resolvedUri = withContext(Dispatchers.IO) {
                resolveSongArtworkUri(context, song.copy(artworkUri = null))
            }
            resolvedBitmap = resolvedUri?.let { uri ->
                withContext(Dispatchers.IO) { decodeArtworkUri(context, uri, maxDimension = maxDimension) }
            }
        }
        bitmap = resolvedBitmap
        if (!resolvedUri.isNullOrBlank() && resolvedUri != song.artworkUri) {
            // Publish a per-album URI so already-visible sibling rows can refresh
            // without invalidating the global MediaStore song list.
            (context as? MainActivity)?.updateResolvedSongArtwork(song.id, resolvedUri)
        }
    }

    val artworkShape = if (circular) {
        androidx.compose.foundation.shape.CircleShape
    } else {
        RoundedCornerShape(cornerRadius)
    }
    Box(
        modifier.clip(artworkShape)
            .background(MaterialTheme.colorScheme.surface)
            .then(if (showBorder) Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, artworkShape) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        val image = bitmap
        if (image != null && !image.isRecycled) {
            Image(
                bitmap = image.asImageBitmap(),
                contentDescription = "Artwork for ${song.title}",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Icon(
                Icons.Default.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

// --------------------------------------------------
// MINI PLAYER
// --------------------------------------------------

@Composable
private fun ExternalMiniPlayer(
    song: Song,
    isPlaying: Boolean,
    player: MediaController?,
    onExit: () -> Unit
) {
    BackHandler(onBack = onExit)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(18.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ResolvedSongArtwork(
                song = song,
                modifier = Modifier.size(180.dp),
                iconSize = 54.dp,
                cornerRadius = 20.dp,
                maxDimension = 512
            )
            Spacer(Modifier.height(10.dp))
            Text(
                song.title,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                song.artist,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { if (player?.isPlaying == true) player.pause() else player?.play() }) {
                    Icon(
                        if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    "Clix Player",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
            }
        }
    }
}

// --------------------------------------------------
// TIME FORMATTER
// --------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NowPlayingScreen(
    song: Song,
    songs: List<Song>,
    isPlaying: Boolean,
    player: MediaController?,
    playbackSpeed: Float,
    onSpeedChange: (Float) -> Unit,
    isFavorite: Boolean = false,
    onToggleFavorite: () -> Unit = {},
    onOpenSongActions: (Song) -> Unit = {},
    onBack: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isWideLayout = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE || configuration.screenWidthDp >= 600

    var showQueueSheet by remember(song.id) { mutableStateOf(false) }
    var showRepeatSheet by remember(song.id) { mutableStateOf(false) }
    var repeatMode by remember(player) { mutableIntStateOf(player?.repeatMode ?: Player.REPEAT_MODE_OFF) }
    var shuffleEnabled by remember(player) { mutableStateOf(player?.shuffleModeEnabled ?: false) }
    var audioInfo by remember(song.id) { mutableStateOf("Loading audio details…") }
    val compactHeight = configuration.screenHeightDp < 560
    val artworkSize = when {
        compactHeight && isWideLayout -> 128.dp
        compactHeight -> 120.dp
        configuration.screenHeightDp < 700 -> 150.dp
        else -> 190.dp
    }

    DisposableEffect(player) {
        if (player == null) return@DisposableEffect onDispose { }
        val listener = object : Player.Listener {
            override fun onRepeatModeChanged(mode: Int) { repeatMode = mode }
            override fun onShuffleModeEnabledChanged(enabled: Boolean) { shuffleEnabled = enabled }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    LaunchedEffect(song.id, song.uri) {
        audioInfo = withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, song.uri)
                val mime = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
                    ?: "Unknown format"
                val bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                    ?.toLongOrNull()?.let { "${it / 1000} kbps" } ?: "Bitrate unavailable"
                "$mime · $bitrate"
            } catch (_: Exception) {
                "Audio details unavailable for this file"
            } finally {
                try { retriever.release() } catch (_: Exception) { }
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .pointerInput(song.id) {
                // Keep drag tracking local so a gesture does not recompose the player.
                // Up opens Next Up; down performs the same action as the top-left arrow.
                var accumulatedDrag = 0f
                var handledGesture = false
                detectVerticalDragGestures(
                    onVerticalDrag = { _, dragAmount ->
                        if (!handledGesture) {
                            accumulatedDrag += dragAmount
                            when {
                                accumulatedDrag < -72.dp.toPx() -> {
                                    showQueueSheet = true
                                    handledGesture = true
                                }
                                accumulatedDrag > 72.dp.toPx() -> {
                                    onBack()
                                    handledGesture = true
                                }
                            }
                        }
                    },
                    onDragEnd = {
                        accumulatedDrag = 0f
                        handledGesture = false
                    },
                    onDragCancel = {
                        accumulatedDrag = 0f
                        handledGesture = false
                    }
                )
            }
            .padding(horizontal = if (isWideLayout) 20.dp else 18.dp, vertical = if (compactHeight) 4.dp else 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(if (isWideLayout) 38.dp else 48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(if (isWideLayout) 38.dp else 48.dp)) {
                Icon(Icons.Default.KeyboardArrowDown, "Back", tint = MaterialTheme.colorScheme.onBackground)
            }
            if (!isWideLayout) {
                Text(
                    "NOW PLAYING",
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
            IconButton(onClick = onToggleFavorite, modifier = Modifier.size(if (isWideLayout) 38.dp else 48.dp)) {
                Icon(
                    if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = if (isFavorite) "Remove from favourites" else "Add to favourites",
                    tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(if (isWideLayout) 21.dp else 24.dp)
                )
            }
            // Use the same native Media3 route button as the Home header so the
            // player exposes the exact same Android Cast picker and permission flow.
            ClixCastRouteButton(modifier = Modifier.size(if (isWideLayout) 38.dp else 48.dp))
            IconButton(onClick = { showQueueSheet = true }, modifier = Modifier.size(if (isWideLayout) 38.dp else 48.dp)) {
                Icon(Icons.Default.QueueMusic, contentDescription = "Up Next", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(if (isWideLayout) 23.dp else 26.dp))
            }
        }

        if (isWideLayout) {
            Row(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    ResolvedSongArtwork(
                        song = song,
                        modifier = Modifier.widthIn(max = 360.dp).fillMaxHeight(0.92f).aspectRatio(1f),
                        iconSize = 64.dp,
                        cornerRadius = 25.dp,
                        maxDimension = 512
                    )
                }
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceEvenly
                ) {
                    NowPlayingSongMetadata(song = song, audioInfo = audioInfo)
                    NowPlayingPlaybackControls(
                        song = song,
                        player = player,
                        isPlaying = isPlaying,
                        playbackSpeed = playbackSpeed,
                        onSpeedChange = onSpeedChange,
                        shuffleEnabled = shuffleEnabled,
                        onShuffleToggle = {
                            val next = !shuffleEnabled
                            shuffleEnabled = next
                            player?.shuffleModeEnabled = next
                        },
                        onRepeatClick = { showRepeatSheet = true },
                        repeatMode = repeatMode,
                        onSeek = onSeek,
                        onPrevious = onPrevious,
                        onPlayPause = onPlayPause,
                        onNext = onNext,
                        isLandscape = true
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                NowPlayingSongInfo(song = song, audioInfo = audioInfo, artworkSize = artworkSize)
                Spacer(Modifier.height(if (compactHeight) 6.dp else 12.dp))
                NowPlayingPlaybackControls(
                    song = song,
                    player = player,
                    isPlaying = isPlaying,
                    playbackSpeed = playbackSpeed,
                    onSpeedChange = onSpeedChange,
                    shuffleEnabled = shuffleEnabled,
                    onShuffleToggle = {
                        val next = !shuffleEnabled
                        shuffleEnabled = next
                        player?.shuffleModeEnabled = next
                    },
                    onRepeatClick = { showRepeatSheet = true },
                    repeatMode = repeatMode,
                    onSeek = onSeek,
                    onPrevious = onPrevious,
                    onPlayPause = onPlayPause,
                    onNext = onNext
                )
            }
        }
    }
    }

    if (showQueueSheet) {
        QueueBottomSheet(songs = songs, player = player, onDismiss = { showQueueSheet = false }, onOpenSongActions = onOpenSongActions)
    }
    if (showRepeatSheet) {
        ModalBottomSheet(onDismissRequest = { showRepeatSheet = false }, containerColor = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Repeat", color = MaterialTheme.colorScheme.onSurface, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                val repeatOptions = listOf(
                    Triple(Player.REPEAT_MODE_OFF, "Repeat off", Icons.Default.Repeat),
                    Triple(Player.REPEAT_MODE_ONE, "Repeat current", Icons.Default.RepeatOne),
                    Triple(Player.REPEAT_MODE_ALL, "Repeat all", Icons.Default.QueueMusic)
                )
                repeatOptions.forEach { (mode, label, icon) ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                            .background(if (repeatMode == mode) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color.Transparent)
                            .clickable { repeatMode = mode; player?.repeatMode = mode; showRepeatSheet = false }
                            .padding(horizontal = 18.dp, vertical = 17.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(icon, null, tint = if (repeatMode == mode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.width(18.dp))
                        Text(label, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f), fontSize = 17.sp)
                        if (repeatMode == mode) androidx.compose.foundation.Image(
                            painter = painterResource(R.drawable.clix_tick_mark),
                            contentDescription = "Selected",
                            modifier = Modifier.size(23.dp),
                            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
                Spacer(Modifier.height(22.dp))
            }
        }
    }
}

@Composable
private fun NowPlayingSongInfo(song: Song, audioInfo: String, artworkSize: androidx.compose.ui.unit.Dp) {
    ResolvedSongArtwork(
        song = song,
        modifier = Modifier.size(artworkSize),
        iconSize = 64.dp,
        cornerRadius = 25.dp,
        maxDimension = 512
    )
    Spacer(Modifier.height(12.dp))
    NowPlayingSongMetadata(song = song, audioInfo = audioInfo)
}

@Composable
private fun NowPlayingSongMetadata(song: Song, audioInfo: String) {
    val compactHeight = LocalConfiguration.current.screenHeightDp < 560
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            song.title,
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = if (compactHeight) 18.sp else 23.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(Modifier.height(5.dp))
        Text(
            song.artist,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = if (compactHeight) 12.sp else 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        if (song.album.isNotBlank() && song.album != "Unknown album") {
            Text(
                "Album · ${song.album}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = if (compactHeight) 10.sp else 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
        Text(audioInfo, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = if (compactHeight) 9.sp else 11.sp, maxLines = 1)
    }
}

@Composable
private fun PlaybackProgressSection(
    player: MediaController?,
    song: Song,
    onSeek: (Long) -> Unit
) {
    var position by remember(song.id) { mutableLongStateOf(0L) }
    var duration by remember(song.id) { mutableLongStateOf(player?.duration?.coerceAtLeast(0L) ?: song.duration) }
    var isSeeking by remember(song.id) { mutableStateOf(false) }
    var sliderPosition by remember(song.id) { mutableFloatStateOf(position.toFloat()) }

    // Keep the high-frequency playback clock in this tiny subtree. The song info,
    // artwork, shuffle/repeat and transport controls no longer recompose on ticks.
    LaunchedEffect(player, song.id) {
        while (true) {
            val nextPosition = player?.currentPosition?.coerceAtLeast(0L) ?: 0L
            val nextDuration = player?.duration?.takeIf { it > 0L } ?: song.duration
            if (position != nextPosition) position = nextPosition
            if (duration != nextDuration) duration = nextDuration
            delay(250)
        }
    }
    LaunchedEffect(position, isSeeking, song.id) {
        if (!isSeeking) sliderPosition = position.coerceIn(0L, duration.coerceAtLeast(1L)).toFloat()
    }

    val safeDuration = duration.coerceAtLeast(1L)
    Slider(
        value = sliderPosition.coerceIn(0f, safeDuration.toFloat()),
        onValueChange = {
            isSeeking = true
            sliderPosition = it
            onSeek(it.toLong())
        },
        onValueChangeFinished = { isSeeking = false },
        valueRange = 0f..safeDuration.toFloat(),
        colors = SliderDefaults.colors(
            thumbColor = MaterialTheme.colorScheme.primary,
            activeTrackColor = MaterialTheme.colorScheme.primary,
            inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
        )
    )
    Row(Modifier.fillMaxWidth()) {
        Text(formatTime(position), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        Spacer(Modifier.weight(1f))
        Text(formatTime(duration), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
    }
}

@Composable
private fun NowPlayingPlaybackControls(
    song: Song,
    player: MediaController?,
    isPlaying: Boolean,
    playbackSpeed: Float,
    onSpeedChange: (Float) -> Unit,
    shuffleEnabled: Boolean,
    onShuffleToggle: () -> Unit,
    onRepeatClick: () -> Unit,
    repeatMode: Int,
    onSeek: (Long) -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    isLandscape: Boolean = false
) {
    var speedMenuExpanded by remember(song.id) { mutableStateOf(false) }
    val compactHeight = LocalConfiguration.current.screenHeightDp < 560

    if (isLandscape) {
        // Horizontal utility row saves the height that was pushing transport
        // controls below the visible landscape viewport.
        Row(
            modifier = Modifier.fillMaxWidth().height(40.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.weight(1f)) {
                OutlinedButton(
                    onClick = { speedMenuExpanded = true },
                    modifier = Modifier.fillMaxWidth().height(38.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Text(
                        "Speed ${"%.2f".format(playbackSpeed).trimEnd('0').trimEnd('.')}x",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = 12.sp
                    )
                }
                DropdownMenu(expanded = speedMenuExpanded, onDismissRequest = { speedMenuExpanded = false }) {
                    listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f).forEach { speed ->
                        DropdownMenuItem(text = { Text("${speed}x") }, onClick = { onSpeedChange(speed); speedMenuExpanded = false })
                    }
                }
            }
            IconButton(onClick = onShuffleToggle, modifier = Modifier.size(38.dp)) {
                Icon(
                    Icons.Default.Shuffle,
                    contentDescription = if (shuffleEnabled) "Shuffle on" else "Shuffle off",
                    tint = if (shuffleEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
            IconButton(onClick = onRepeatClick, modifier = Modifier.size(38.dp)) {
                Icon(
                    if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                    contentDescription = "Repeat options",
                    tint = if (repeatMode == Player.REPEAT_MODE_OFF) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    } else {
        Spacer(Modifier.height(if (compactHeight) 2.dp else 8.dp))
        Box {
            OutlinedButton(onClick = { speedMenuExpanded = true }) {
                Text("Speed  ${"%.2f".format(playbackSpeed).trimEnd('0').trimEnd('.') }x")
            }
            DropdownMenu(expanded = speedMenuExpanded, onDismissRequest = { speedMenuExpanded = false }) {
                listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f).forEach { speed ->
                    DropdownMenuItem(text = { Text("${speed}x") }, onClick = { onSpeedChange(speed); speedMenuExpanded = false })
                }
            }
        }

        Spacer(Modifier.height(if (compactHeight) 0.dp else 5.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onShuffleToggle) {
                Icon(
                    Icons.Default.Shuffle,
                    contentDescription = if (shuffleEnabled) "Shuffle on" else "Shuffle off",
                    tint = if (shuffleEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(25.dp)
                )
            }
            Spacer(Modifier.width(34.dp))
            IconButton(onClick = onRepeatClick) {
                Icon(
                    if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                    contentDescription = "Repeat options",
                    tint = if (repeatMode == Player.REPEAT_MODE_OFF) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(25.dp)
                )
            }
        }
    }

    PlaybackProgressSection(player = player, song = song, onSeek = onSeek)

    Spacer(Modifier.height(if (isLandscape || compactHeight) 2.dp else 8.dp))
    Row(
        modifier = Modifier.fillMaxWidth().height(if (isLandscape) 54.dp else if (compactHeight) 58.dp else 70.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrevious, modifier = Modifier.size(if (isLandscape) 46.dp else 60.dp)) {
            Icon(Icons.Default.SkipPrevious, "Previous", tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(if (isLandscape) 30.dp else 42.dp))
        }
        val playButtonCorner by animateDpAsState(
            targetValue = if (isPlaying) 36.dp else 17.dp,
            animationSpec = tween(220),
            label = "PlayButtonShape"
        )
        FilledIconButton(
            onClick = onPlayPause,
            modifier = Modifier.size(if (isLandscape) 52.dp else if (compactHeight) 58.dp else 68.dp),
            shape = RoundedCornerShape(playButtonCorner),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Crossfade(targetState = isPlaying, animationSpec = tween(150), label = "PlayPauseIcon") { playing ->
                Icon(
                    if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                    "Play or pause",
                    modifier = Modifier.size(if (isLandscape) 32.dp else 42.dp)
                )
            }
        }
        IconButton(onClick = onNext, modifier = Modifier.size(if (isLandscape) 46.dp else 60.dp)) {
            Icon(Icons.Default.SkipNext, "Next", tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(if (isLandscape) 30.dp else 42.dp))
        }
    }
}

// --------------------------------------------------
// TIME FORMATTER
// --------------------------------------------------

fun formatTime(milliseconds: Long): String {

    val totalSeconds =
        milliseconds.coerceAtLeast(0L) / 1000

    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60

    return "%d:%02d".format(minutes, seconds)
}
