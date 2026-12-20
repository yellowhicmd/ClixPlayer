package com.clix.player

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.os.ParcelFileDescriptor
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import org.jaudiotagger.tag.images.AndroidArtwork
import org.jaudiotagger.tag.reference.PictureTypes
import java.io.File

internal object SongMetadataWriter {
    fun write(context: Context, uri: Uri, title: String, artist: String, album: String, artworkUri: String?) {
        val displayName = context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
        val extension = displayName?.substringAfterLast('.', "")
            ?.takeIf { it.matches(Regex("[A-Za-z0-9]{1,8}")) }
            ?: when (context.contentResolver.getType(uri)) {
                "audio/mpeg" -> "mp3"
                "audio/mp4", "audio/x-m4a" -> "m4a"
                "audio/flac", "audio/x-flac" -> "flac"
                "audio/ogg", "application/ogg" -> "ogg"
                "audio/wav", "audio/x-wav", "audio/vnd.wave" -> "wav"
                "audio/opus" -> "opus"
                "audio/aac", "audio/aacp" -> "aac"
                else -> error("Unsupported audio file type")
            }
        val temporaryFile = File.createTempFile("clix-metadata-", ".$extension", context.cacheDir)
        var originalBackup: File? = null

        try {
            val backup = File.createTempFile("clix-metadata-original-", ".$extension", context.cacheDir)
            originalBackup = backup
            val input = context.contentResolver.openInputStream(uri)
                ?: error("Unable to read the selected audio file")
            input.use { source -> temporaryFile.outputStream().use(source::copyTo) }
            temporaryFile.copyTo(backup, overwrite = true)

            val audioFile = AudioFileIO.read(temporaryFile)
            val tag = audioFile.tagOrCreateAndSetDefault
            val titleChanged = tag.getFirst(FieldKey.TITLE).orEmpty().trim() != title.trim()
            tag.setField(FieldKey.TITLE, title)
            tag.setField(FieldKey.ARTIST, artist)
            if (album.isNotBlank() && album != "Unknown album") {
                tag.setField(FieldKey.ALBUM, album)
            }
            if (!artworkUri.isNullOrBlank()) {
                val coverUri = Uri.parse(artworkUri)
                val coverBytes = context.contentResolver.openInputStream(coverUri)?.use { it.readBytes() }
                    ?: error("Unable to read the selected cover image")
                val coverMimeType = context.contentResolver.getType(coverUri)
                    ?: when (coverUri.lastPathSegment?.substringAfterLast('.', "")?.lowercase()) {
                        "png" -> "image/png"
                        "webp" -> "image/webp"
                        else -> "image/jpeg"
                    }
                val artwork = AndroidArtwork().apply {
                    binaryData = coverBytes
                    mimeType = coverMimeType
                    description = ""
                    pictureType = PictureTypes.DEFAULT_ID
                }
                tag.deleteArtworkField()
                tag.setField(artwork)
            }
            try {
                audioFile.commit()
            } catch (error: Exception) {
                throw java.io.IOException("Unable to update the audio tags: ${error.message ?: error.javaClass.simpleName}", error)
            }

            try {
                // Replace the embedded tags through the granted MediaStore item.
                // Rename the actual file only when the embedded title changed.
                try {
                    overwriteMediaStoreItem(context, uri, temporaryFile)
                } catch (error: Exception) {
                    throw java.io.IOException("Unable to write the updated audio file: ${error.message ?: error.javaClass.simpleName}", error)
                }
                if (titleChanged) {
                    try {
                        renameMediaStoreItem(context, uri, title, extension)
                    } catch (error: Exception) {
                        throw java.io.IOException("Audio tags were written, but the filename could not be updated: ${error.message ?: error.javaClass.simpleName}", error)
                    }
                }
            } catch (writeError: Exception) {
                try {
                    overwriteMediaStoreItem(context, uri, backup)
                } catch (restoreError: Exception) {
                    writeError.addSuppressed(restoreError)
                }
                throw writeError
            }

            val path = context.contentResolver.query(
                uri,
                arrayOf(MediaStore.MediaColumns.DATA),
                null,
                null,
                null
            )?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
            if (!path.isNullOrBlank()) MediaScannerConnection.scanFile(context, arrayOf(path), null, null)
        } finally {
            temporaryFile.delete()
            originalBackup?.delete()
        }
    }

    /**
     * Rename the real MediaStore file, not just the title stored in the audio tag.
     * MediaStore performs the filesystem rename when DISPLAY_NAME is updated.
     */
    private fun renameMediaStoreItem(
        context: Context,
        uri: Uri,
        title: String,
        extension: String
    ) {
        val safeTitle = title.trim()
            .replace(Regex("[\\\\/:*?\\\"<>|\\u0000-\\u001F]"), "_")
            .trim()
            .trimEnd('.', ' ')
            .ifBlank { "Unknown title" }
        val newDisplayName = "$safeTitle.$extension"

        val currentName = context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        } ?: error("Unable to read the current audio filename")

        if (currentName == newDisplayName) return

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, newDisplayName)
        }
        val updatedRows = context.contentResolver.update(uri, values, null, null)

        // MediaStore may return zero for providers that report an unchanged row,
        // so verify the actual item name rather than trusting the update count alone.
        val renamed = context.contentResolver.query(
            uri,
            arrayOf(MediaStore.MediaColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
        if (renamed != newDisplayName) {
            error(
                "MediaStore did not rename the audio file " +
                    "(updated rows: $updatedRows; current name: ${renamed ?: "unavailable"})"
            )
        }
    }

    /**
     * Replaces the bytes of the exact MediaStore item for which the user granted write access.
     * The "rwt" mode asks the provider itself to open the item for writing and truncate it.
     * This is the ContentResolver write-back path used by PixelPlayerOSS; do not emulate the
     * provider's truncation with Os.ftruncate/Os.lseek on its descriptor.
     *
     * The caller keeps a complete original backup and restores it if this write or the later
     * filename update fails.
     */
    private fun overwriteMediaStoreItem(context: Context, uri: Uri, source: File) {
        // On Android 10+ the DATA path is not a reliable write interface for files
        // owned by another app. Even when File.canWrite() returns true, scoped-storage
        // enforcement can reject or partially perform a direct FileOutputStream write.
        // The user has already approved this exact MediaStore item, so write through
        // MediaStore itself and let its provider handle truncation.
        overwriteThroughMediaStore(context, uri, source)
    }

    /** Uses the provider's own truncate-and-write mode after MediaStore write consent. */
    private fun overwriteThroughMediaStore(context: Context, uri: Uri, source: File) {
        val descriptor = context.contentResolver.openFileDescriptor(uri, "rwt")
            ?: error("Unable to open the selected audio file for writing")

        ParcelFileDescriptor.AutoCloseOutputStream(descriptor).use { destination ->
            source.inputStream().use { input -> input.copyTo(destination) }
            destination.flush()
            destination.fd.sync()
        }
    }
}
