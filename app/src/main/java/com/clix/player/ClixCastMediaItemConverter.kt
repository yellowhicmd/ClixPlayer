package com.clix.player

import android.content.ContentResolver
import android.net.Uri
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.media3.cast.DefaultMediaItemConverter
import androidx.media3.cast.MediaItemConverter
import androidx.media3.common.MediaItem
import com.google.android.gms.cast.MediaQueueItem
import java.util.concurrent.ConcurrentHashMap

/** Rewrites app-private local media URIs into token-protected URLs the Cast receiver can read. */
internal class ClixCastMediaItemConverter(
    private val contentResolver: ContentResolver,
    private val mediaServer: ClixCastMediaServer
) : MediaItemConverter {
    private data class OriginalSources(val audio: Uri, val artwork: Uri?)

    private val delegate = DefaultMediaItemConverter()
    private val originalSources = ConcurrentHashMap<String, OriginalSources>()

    override fun toMediaQueueItem(mediaItem: MediaItem): MediaQueueItem {
        val localConfiguration = mediaItem.localConfiguration ?: return delegate.toMediaQueueItem(mediaItem)
        val originalAudioUri = localConfiguration.uri
        if (!isLocalUri(originalAudioUri)) return delegate.toMediaQueueItem(mediaItem)

        val audioMimeType = localConfiguration.mimeType
            ?: resolveAudioMimeType(originalAudioUri)
            ?: guessMimeType(originalAudioUri)
        val remoteAudioUri = runCatching { mediaServer.urlFor(originalAudioUri, audioMimeType) }
            .getOrElse { return delegate.toMediaQueueItem(mediaItem) }

        val originalArtworkUri = mediaItem.mediaMetadata.artworkUri
        val remoteArtworkUri = originalArtworkUri
            ?.takeIf(::isLocalUri)
            ?.let { artworkUri ->
                runCatching { mediaServer.urlFor(artworkUri, resolveImageMimeType(artworkUri)) }
                    .getOrNull()
            }

        val remoteMetadata = if (remoteArtworkUri != null) {
            mediaItem.mediaMetadata.buildUpon().setArtworkUri(remoteArtworkUri).build()
        } else {
            mediaItem.mediaMetadata
        }
        val remoteItem = mediaItem.buildUpon()
            .setUri(remoteAudioUri)
            .setMimeType(audioMimeType)
            .setMediaMetadata(remoteMetadata)
            .build()

        originalSources[mediaItem.mediaId] = OriginalSources(originalAudioUri, originalArtworkUri)
        return delegate.toMediaQueueItem(remoteItem)
    }

    override fun toMediaItem(mediaQueueItem: MediaQueueItem): MediaItem {
        val remoteItem = delegate.toMediaItem(mediaQueueItem)
        val original = originalSources[remoteItem.mediaId] ?: return remoteItem
        val restoredMetadata = if (original.artwork != null) {
            remoteItem.mediaMetadata.buildUpon().setArtworkUri(original.artwork).build()
        } else {
            remoteItem.mediaMetadata
        }
        return remoteItem.buildUpon()
            .setUri(original.audio)
            .setMediaMetadata(restoredMetadata)
            .build()
    }

    /** Clears cached original URIs after playback has transferred back to the local player. */
    fun clearSessionMappings() {
        originalSources.clear()
    }

    private fun resolveAudioMimeType(uri: Uri): String? {
        contentResolver.getType(uri)
            ?.takeIf { it.startsWith("audio/", ignoreCase = true) }
            ?.let { return it }
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) return null
        return runCatching {
            contentResolver.query(
                uri,
                arrayOf(MediaStore.MediaColumns.MIME_TYPE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor == null || !cursor.moveToFirst()) null
                else cursor.getString(0)?.takeIf { it.startsWith("audio/", ignoreCase = true) }
            }
        }.getOrNull()
    }

    private fun resolveImageMimeType(uri: Uri): String {
        contentResolver.getType(uri)
            ?.takeIf { it.startsWith("image/", ignoreCase = true) }
            ?.let { return it }
        if (uri.scheme == ContentResolver.SCHEME_CONTENT) {
            val providerMime = runCatching {
                contentResolver.query(
                    uri,
                    arrayOf(MediaStore.MediaColumns.MIME_TYPE),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor == null || !cursor.moveToFirst()) null else cursor.getString(0)
                }
            }.getOrNull()
            if (providerMime?.startsWith("image/", ignoreCase = true) == true) return providerMime
        }
        return guessMimeType(uri).takeIf { it.startsWith("image/", ignoreCase = true) } ?: "image/jpeg"
    }

    private fun isLocalUri(uri: Uri): Boolean =
        uri.scheme.equals(ContentResolver.SCHEME_CONTENT, ignoreCase = true) ||
            uri.scheme.equals(ContentResolver.SCHEME_FILE, ignoreCase = true)

    private fun guessMimeType(uri: Uri): String {
        val extension = MimeTypeMap.getFileExtensionFromUrl(uri.lastPathSegment.orEmpty())
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension.lowercase()) ?: "audio/mpeg"
    }
}
