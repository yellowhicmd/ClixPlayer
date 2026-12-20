package com.clix.player

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.BufferedReader
import java.io.Closeable
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.util.Collections
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/** Serves only media explicitly registered for the current Cast session. */
internal class ClixCastMediaServer(context: Context) : Closeable {
    private data class MediaSource(val uri: Uri, val mimeType: String)
    private data class ByteRange(val start: Long, val end: Long) {
        val length: Long get() = end - start + 1L
    }

    private val resolver: ContentResolver = context.applicationContext.contentResolver
    private val accessToken = UUID.randomUUID().toString().replace("-", "")
    private val mediaSources = ConcurrentHashMap<String, MediaSource>()
    private val startLock = Any()
    private val acceptExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "ClixCastHttpAccept").apply { isDaemon = true }
    }
    private val clientExecutor: ExecutorService = Executors.newFixedThreadPool(4) { runnable ->
        Thread(runnable, "ClixCastHttpClient").apply { isDaemon = true }
    }

    @Volatile private var serverSocket: ServerSocket? = null
    @Volatile private var advertisedHost: String? = null

    fun urlFor(uri: Uri, mimeType: String): Uri {
        ensureStarted()
        val key = UUID.randomUUID().toString().replace("-", "")
        mediaSources[key] = MediaSource(uri, mimeType)
        val socket = checkNotNull(serverSocket)
        val host = checkNotNull(advertisedHost)
        return Uri.parse("http://$host:${socket.localPort}/media/$accessToken/$key")
    }

    private fun ensureStarted() {
        if (serverSocket?.isClosed == false) return
        synchronized(startLock) {
            if (serverSocket?.isClosed == false) return
            val host = findLanIpv4Address()
                ?: throw IllegalStateException("No local Wi-Fi/LAN address is available for Cast.")
            val socket = ServerSocket().apply {
                reuseAddress = true
                bind(InetSocketAddress(InetAddress.getByName("0.0.0.0"), 0), 16)
            }
            advertisedHost = host.hostAddress
            serverSocket = socket
            acceptExecutor.execute { acceptConnections(socket) }
        }
    }

    private fun acceptConnections(socket: ServerSocket) {
        while (!socket.isClosed) {
            try {
                val client = socket.accept()
                client.soTimeout = 30_000
                client.tcpNoDelay = true
                clientExecutor.execute { handleClient(client) }
            } catch (_: Exception) {
                if (!socket.isClosed) continue
            }
        }
    }

    private fun handleClient(socket: Socket) {
        socket.use { client ->
            try {
                val reader = BufferedReader(InputStreamReader(client.getInputStream(), StandardCharsets.ISO_8859_1))
                val requestLine = reader.readLine() ?: return
                val requestParts = requestLine.split(' ', limit = 3)
                if (requestParts.size < 2) {
                    writeEmptyResponse(client.getOutputStream(), 400, "Bad Request")
                    return
                }
                val method = requestParts[0]
                val rawPath = requestParts[1].substringBefore('?')
                val headers = HashMap<String, String>()
                var headerBytes = 0
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.isEmpty()) break
                    headerBytes += line.length
                    if (headerBytes > 32_768) {
                        writeEmptyResponse(client.getOutputStream(), 431, "Request Header Fields Too Large")
                        return
                    }
                    val separator = line.indexOf(':')
                    if (separator > 0) {
                        headers[line.substring(0, separator).trim().lowercase()] =
                            line.substring(separator + 1).trim()
                    }
                }

                if (method != "GET" && method != "HEAD" && method != "OPTIONS") {
                    writeEmptyResponse(client.getOutputStream(), 405, "Method Not Allowed")
                    return
                }

                val pathParts = rawPath.split('/')
                if (pathParts.size != 4 || pathParts[1] != "media") {
                    writeEmptyResponse(client.getOutputStream(), 404, "Not Found")
                    return
                }
                if (!constantTimeEquals(pathParts[2], accessToken)) {
                    writeEmptyResponse(client.getOutputStream(), 403, "Forbidden")
                    return
                }
                if (method == "OPTIONS") {
                    writeEmptyResponse(client.getOutputStream(), 204, "No Content")
                    return
                }
                val source = mediaSources[pathParts[3]]
                if (source == null) {
                    writeEmptyResponse(client.getOutputStream(), 404, "Not Found")
                    return
                }
                serveMedia(client.getOutputStream(), source, headers["range"], method == "HEAD")
            } catch (_: Exception) {
                // Receiver disconnects during a stream are normal; close only this request.
            }
        }
    }

    private fun serveMedia(output: OutputStream, source: MediaSource, rangeHeader: String?, headOnly: Boolean) {
        val descriptor = resolver.openAssetFileDescriptor(source.uri, "r")
        if (descriptor == null) {
            writeEmptyResponse(output, 404, "Media Not Found")
            return
        }
        descriptor.use { afd ->
            val size = afd.length.takeIf { it >= 0L } ?: querySize(source.uri)
            // A range can only be validated when the provider reports a known length.
            // If it does not, ignore the Range header and stream the complete resource
            // instead of incorrectly returning 416 for an otherwise playable item.
            val range = if (rangeHeader != null && size != null) parseRange(rangeHeader, size) else null
            if (rangeHeader != null && size != null && range == null) {
                writeEmptyResponse(
                    output,
                    416,
                    "Range Not Satisfiable",
                    mapOf("Content-Range" to "bytes */$size")
                )
                return
            }

            val start = range?.start ?: 0L
            val length = when {
                range != null -> range.length
                size != null -> size
                else -> null
            }
            val status = if (range != null) 206 else 200
            val reason = if (range != null) "Partial Content" else "OK"
            val response = buildString {
                append("HTTP/1.1 $status $reason\r\n")
                append("Content-Type: ${source.mimeType}\r\n")
                append("Accept-Ranges: bytes\r\n")
                length?.let { append("Content-Length: $it\r\n") }
                if (range != null && size != null) append("Content-Range: bytes ${range.start}-${range.end}/$size\r\n")
                append("Access-Control-Allow-Origin: *\r\n")
                append("Access-Control-Allow-Methods: GET, HEAD, OPTIONS\r\n")
                append("Access-Control-Allow-Headers: Range, Content-Type, Accept\r\n")
                append("Access-Control-Expose-Headers: Accept-Ranges, Content-Length, Content-Range\r\n")
                append("Cache-Control: no-store\r\n")
                append("Connection: close\r\n\r\n")
            }
            output.write(response.toByteArray(StandardCharsets.ISO_8859_1))
            output.flush()
            if (headOnly) return

            afd.createInputStream().use { input ->
                skipFully(input, start)
                if (length == null) {
                    input.copyTo(output, DEFAULT_BUFFER_SIZE)
                } else {
                    copyExactly(input, output, length)
                }
            }
            output.flush()
        }
    }

    private fun querySize(uri: Uri): Long? {
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) return null
        return try {
            resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null).use { cursor ->
                if (cursor == null || !cursor.moveToFirst()) {
                    null
                } else {
                    val index = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (index >= 0 && !cursor.isNull(index)) cursor.getLong(index).takeIf { it >= 0L } else null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    /** Releases the per-session URI allowlist while keeping the listener socket reusable. */
    fun clearRegisteredMedia() {
        mediaSources.clear()
    }

    private fun parseRange(header: String, size: Long?): ByteRange? {
        if (size == null || size <= 0L) return null
        val value = header.trim().lowercase().takeIf { it.startsWith("bytes=") }?.substringAfter('=') ?: return null
        if (value.contains(',')) return null
        val parts = value.split('-', limit = 2)
        if (parts.size != 2) return null
        return try {
            val start: Long
            val end: Long
            if (parts[0].isBlank()) {
                val suffixLength = parts[1].toLong()
                if (suffixLength <= 0L) return null
                start = (size - suffixLength).coerceAtLeast(0L)
                end = size - 1L
            } else {
                start = parts[0].toLong()
                end = if (parts[1].isBlank()) size - 1L else parts[1].toLong()
            }
            if (start < 0L || start >= size || end < start) null
            else ByteRange(start, end.coerceAtMost(size - 1L))
        } catch (_: NumberFormatException) {
            null
        }
    }

    private fun skipFully(input: InputStream, requestedBytes: Long) {
        var remaining = requestedBytes
        while (remaining > 0L) {
            val skipped = input.skip(remaining)
            if (skipped > 0L) {
                remaining -= skipped
            } else {
                if (input.read() == -1) throw java.io.EOFException("Unable to seek to requested byte range")
                remaining -= 1L
            }
        }
    }

    private fun copyExactly(input: InputStream, output: OutputStream, byteCount: Long) {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var remaining = byteCount
        while (remaining > 0L) {
            val read = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
            if (read < 0) throw java.io.EOFException("Media source ended before the requested range was complete")
            output.write(buffer, 0, read)
            remaining -= read
        }
    }

    private fun writeEmptyResponse(
        output: OutputStream,
        status: Int,
        reason: String,
        extraHeaders: Map<String, String> = emptyMap()
    ) {
        val response = buildString {
            append("HTTP/1.1 $status $reason\r\nContent-Length: 0\r\n")
            append("Access-Control-Allow-Origin: *\r\n")
            append("Access-Control-Allow-Methods: GET, HEAD, OPTIONS\r\n")
            append("Access-Control-Allow-Headers: Range, Content-Type, Accept\r\n")
            append("Access-Control-Expose-Headers: Accept-Ranges, Content-Length, Content-Range\r\n")
            append("Connection: close\r\n")
            extraHeaders.forEach { (key, value) -> append("$key: $value\r\n") }
            append("\r\n")
        }
        output.write(response.toByteArray(StandardCharsets.ISO_8859_1))
        output.flush()
    }

    private fun constantTimeEquals(left: String, right: String): Boolean {
        if (left.length != right.length) return false
        var difference = 0
        for (index in left.indices) difference = difference or (left[index].code xor right[index].code)
        return difference == 0
    }

    private fun findLanIpv4Address(): Inet4Address? {
        val interfaces = Collections.list(NetworkInterface.getNetworkInterfaces())
            .filter { network -> runCatching { network.isUp && !network.isLoopback }.getOrDefault(false) }
            .sortedBy { network ->
                val name = network.name.lowercase()
                when {
                    name.startsWith("wlan") || name.startsWith("wifi") -> 0
                    name.startsWith("eth") -> 1
                    name.startsWith("ap") -> 2
                    name.startsWith("rmnet") || name.startsWith("tun") || name.startsWith("ppp") -> 4
                    else -> 3
                }
            }
        return interfaces.asSequence()
            .flatMap { Collections.list(it.inetAddresses).asSequence() }
            .filterIsInstance<Inet4Address>()
            .firstOrNull { address ->
                !address.isLoopbackAddress && !address.isLinkLocalAddress && address.isSiteLocalAddress
            }
    }

    override fun close() {
        synchronized(startLock) {
            runCatching { serverSocket?.close() }
            serverSocket = null
            advertisedHost = null
        }
        mediaSources.clear()
        acceptExecutor.shutdownNow()
        clientExecutor.shutdownNow()
    }
}
