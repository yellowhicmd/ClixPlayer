package com.clix.player

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import android.os.SystemClock
import android.provider.MediaStore
import android.view.FrameMetrics
import android.view.Window
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class AudioFormatDefinition(val name: String, val mimeType: String)
private data class AudioFormatCapability(
    val name: String,
    val status: String,
    val hasDecoder: Boolean,
    val libraryTrackCount: Int
)
private data class DeviceCapabilitiesSnapshot(
    val musicBytes: Long,
    val totalStorageBytes: Long,
    val availableStorageBytes: Long,
    val totalRamBytes: Long,
    val availableRamBytes: Long,
    val sampleRateHz: Int?,
    val framesPerBuffer: Int?,
    val pcmFloatSupported: Boolean?,
    val lowLatencySupported: Boolean,
    val proAudioSupported: Boolean,
    val offloadReadyFormats: List<String>,
    val detectedOutputs: List<Pair<String, String>>,
    val audioEffects: AudioEffectSupportSnapshot,
    val formats: List<AudioFormatCapability>,
    val hardwareDecoderCount: Int?,
    val exoRendererCount: Int?,
    val libraryTrackCount: Int,
    val capabilityScanMs: Long
)

private val audioFormatDefinitions = listOf(
    AudioFormatDefinition("MP3", "audio/mpeg"),
    AudioFormatDefinition("AAC", "audio/mp4a-latm"),
    AudioFormatDefinition("FLAC", "audio/flac"),
    AudioFormatDefinition("Vorbis", "audio/vorbis"),
    AudioFormatDefinition("WAV", "audio/raw"),
    AudioFormatDefinition("Opus", "audio/opus"),
    AudioFormatDefinition("ALAC", "audio/alac"),
    AudioFormatDefinition("AIFF", "audio/aiff"),
    AudioFormatDefinition("AC3", "audio/ac3"),
    AudioFormatDefinition("E-AC-3", "audio/eac3"),
    AudioFormatDefinition("E-AC-3 JOC", "audio/eac3-joc"),
    AudioFormatDefinition("DTS", "audio/vnd.dts"),
    AudioFormatDefinition("AMR-NB", "audio/3gpp"),
    AudioFormatDefinition("AMR-WB", "audio/amr-wb"),
    AudioFormatDefinition("WMA", "audio/x-ms-wma"),
    AudioFormatDefinition("EVRC", "audio/evrc"),
    AudioFormatDefinition("O-CELP", "audio/qcelp"),
    AudioFormatDefinition("IMA-ADPCM", "audio/adpcm")
)

data class FrameTimingSummary(
    val totalFrames: Long,
    val framesOver32Ms: Long,
    val framesOver50Ms: Long,
    val worstFrameMs: Double
)

/** Lightweight, opt-in frame timing collection; no media metadata is read or recorded. */
object ClixPerformanceDiagnostics {
    private var activeWindow: Window? = null
    private var activeListener: Window.OnFrameMetricsAvailableListener? = null
    private var frameCount = 0L
    private var framesOver32Ms = 0L
    private var framesOver50Ms = 0L
    private var worstFrameNanos = 0L
    private var activeUntilMillis = 0L

    @Synchronized
    fun refresh(context: Context) {
        val activity = context.findActivity() ?: return
        val prefs = context.getSharedPreferences("clix_player_settings", Context.MODE_PRIVATE)
        val enabledUntil = prefs.getLong("performance_diagnostics_until", 0L)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && enabledUntil > System.currentTimeMillis()) {
            start(activity, enabledUntil)
        } else {
            stop(activity)
        }
    }

    @Synchronized
    fun pause(context: Context) {
        val activity = context.findActivity() ?: return
        stop(activity)
    }

    @Synchronized
    private fun start(activity: Activity, enabledUntil: Long) {
        val window = activity.window
        if (activeWindow === window && activeListener != null) {
            activeUntilMillis = enabledUntil
            return
        }
        stop(activity)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return
        activeUntilMillis = enabledUntil
        val listener = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
            if (System.currentTimeMillis() >= activeUntilMillis) {
                synchronized(this) { if (activeWindow === window) stop(activity) }
            } else {
                val duration = runCatching { metrics.getMetric(FrameMetrics.TOTAL_DURATION) }.getOrDefault(0L)
                if (duration > 0L) synchronized(this) {
                    frameCount++
                    if (duration > 32_000_000L) framesOver32Ms++
                    if (duration > 50_000_000L) framesOver50Ms++
                    if (duration > worstFrameNanos) worstFrameNanos = duration
                }
            }
        }
        window.addOnFrameMetricsAvailableListener(listener, Handler(Looper.getMainLooper()))
        activeWindow = window
        activeListener = listener
    }

    @Synchronized
    private fun stop(activity: Activity) {
        val window = activeWindow
        val listener = activeListener
        if (window != null && listener != null) {
            runCatching { window.removeOnFrameMetricsAvailableListener(listener) }
            val prefs = activity.getSharedPreferences("clix_player_settings", Context.MODE_PRIVATE)
            prefs.edit()
                .putLong("performance_frames_total", prefs.getLong("performance_frames_total", 0L) + frameCount)
                .putLong("performance_frames_over_32", prefs.getLong("performance_frames_over_32", 0L) + framesOver32Ms)
                .putLong("performance_frames_over_50", prefs.getLong("performance_frames_over_50", 0L) + framesOver50Ms)
                .putLong("performance_worst_frame_ns", maxOf(prefs.getLong("performance_worst_frame_ns", 0L), worstFrameNanos))
                .apply()
        }
        activeWindow = null
        activeListener = null
        activeUntilMillis = 0L
        frameCount = 0L
        framesOver32Ms = 0L
        framesOver50Ms = 0L
        worstFrameNanos = 0L
    }

    @Synchronized
    fun snapshot(context: Context): FrameTimingSummary {
        val prefs = context.getSharedPreferences("clix_player_settings", Context.MODE_PRIVATE)
        return FrameTimingSummary(
            totalFrames = prefs.getLong("performance_frames_total", 0L) + frameCount,
            framesOver32Ms = prefs.getLong("performance_frames_over_32", 0L) + framesOver32Ms,
            framesOver50Ms = prefs.getLong("performance_frames_over_50", 0L) + framesOver50Ms,
            worstFrameMs = maxOf(prefs.getLong("performance_worst_frame_ns", 0L), worstFrameNanos) / 1_000_000.0
        )
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}

private fun audioFormatNameForMime(mimeType: String?): String? = when (mimeType?.lowercase(Locale.ROOT)) {
    "audio/mpeg", "audio/mp3" -> "MP3"
    "audio/mp4a-latm", "audio/aac", "audio/mp4" -> "AAC"
    "audio/flac" -> "FLAC"
    "audio/vorbis" -> "Vorbis"
    "audio/wav", "audio/x-wav", "audio/wave", "audio/vnd.wave", "audio/raw" -> "WAV"
    "audio/opus" -> "Opus"
    "audio/alac" -> "ALAC"
    "audio/aiff", "audio/x-aiff" -> "AIFF"
    "audio/ac3" -> "AC3"
    "audio/eac3" -> "E-AC-3"
    "audio/eac3-joc" -> "E-AC-3 JOC"
    "audio/vnd.dts", "audio/dts" -> "DTS"
    "audio/3gpp" -> "AMR-NB"
    "audio/amr-wb" -> "AMR-WB"
    "audio/x-ms-wma", "audio/wma" -> "WMA"
    "audio/evrc" -> "EVRC"
    "audio/qcelp" -> "O-CELP"
    "audio/adpcm", "audio/ima-adpcm", "audio/x-ima-adpcm" -> "IMA-ADPCM"
    else -> null
}

private fun collectDeviceCapabilities(context: Context, songs: List<Song>): DeviceCapabilitiesSnapshot {
    val startedAt = SystemClock.elapsedRealtime()
    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    val codecInfos = runCatching {
        MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos.filter { info ->
            !info.isEncoder && info.supportedTypes.any { it.startsWith("audio/", ignoreCase = true) }
        }
    }.getOrDefault(emptyList())

    fun isHardware(info: MediaCodecInfo): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && runCatching { info.isHardwareAccelerated }.getOrDefault(false)

    val stat = runCatching { StatFs(Environment.getDataDirectory().absolutePath) }.getOrNull()
    val totalStorage = stat?.totalBytes ?: 0L
    val availableStorage = stat?.availableBytes ?: 0L
    val libraryFormatCounts = mutableMapOf<String, Int>()
    val musicBytes = runCatching {
        var total = 0L
        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Audio.Media.SIZE, MediaStore.MediaColumns.MIME_TYPE),
            "${MediaStore.Audio.Media.IS_MUSIC} != 0",
            null,
            null
        )?.use { cursor ->
            val sizeColumn = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
            val mimeColumn = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
            while (cursor.moveToNext()) {
                if (sizeColumn >= 0) total += cursor.getLong(sizeColumn).coerceAtLeast(0L)
                if (mimeColumn >= 0) {
                    audioFormatNameForMime(cursor.getString(mimeColumn))?.let { name ->
                        libraryFormatCounts[name] = (libraryFormatCounts[name] ?: 0) + 1
                    }
                }
            }
        }
        total
    }.getOrDefault(0L)

    val formats = audioFormatDefinitions.map { definition ->
        val decoders = codecInfos.filter { info ->
            info.supportedTypes.any { it.equals(definition.mimeType, ignoreCase = true) }
        }
        val hardware = decoders.any(::isHardware)
        val software = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && decoders.any { !isHardware(it) }
        val status = when {
            hardware && software -> "Hardware + software decoder"
            hardware -> "Hardware decoder"
            software -> "Software decoder"
            decoders.isNotEmpty() -> "Decoder reported"
            else -> "No decoder reported"
        }
        AudioFormatCapability(definition.name, status, decoders.isNotEmpty(), libraryFormatCounts[definition.name] ?: 0)
    }
    val hardwareDecoderCount = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) codecInfos.filter(::isHardware).distinctBy { it.name }.size else null
    val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val memoryInfo = ActivityManager.MemoryInfo().also { activityManager.getMemoryInfo(it) }
    val exoRendererCount = context.getSharedPreferences("clix_player_settings", Context.MODE_PRIVATE)
        .getInt("exoplayer_renderer_count", -1).takeIf { it > 0 }

    val sampleRate = audioManager.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull()?.takeIf { it > 0 }
    val framesPerBuffer = audioManager.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)?.toIntOrNull()?.takeIf { it > 0 }
    val mediaAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()
    val pcmFloat = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) runCatching {
        AudioTrack.isDirectPlaybackSupported(
            AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                .setSampleRate(sampleRate ?: 48_000)
                .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                .build(),
            mediaAttributes
        )
    }.getOrNull() else null

    val offloadFormats: List<String> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        buildList<String> {
            val tests = listOf(
                "AAC" to AudioFormat.ENCODING_AAC_LC,
                "MP3" to AudioFormat.ENCODING_MP3,
                "AC3" to AudioFormat.ENCODING_AC3,
                "E-AC-3" to AudioFormat.ENCODING_E_AC3
            )
            tests.forEach { (name, encoding) ->
                val supported = runCatching {
                    AudioManager.isOffloadedPlaybackSupported(
                        AudioFormat.Builder()
                            .setEncoding(encoding)
                            .setSampleRate(sampleRate ?: 48_000)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build(),
                        mediaAttributes
                    )
                }.getOrDefault(false)
                if (supported) add(name)
            }
        }
    } else emptyList()

    val outputs = runCatching {
        audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).map { device ->
            val category = when (device.type) {
                AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "Built-in output"
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth output"
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired output"
                AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET -> "USB output"
                else -> "Other output"
            }
            val deviceName = device.productName?.toString()?.takeIf { it.isNotBlank() }
            (deviceName ?: category) to category
        }.distinct()
    }.getOrDefault(emptyList()).ifEmpty { listOf("No output reported" to "Audio output") }

    return DeviceCapabilitiesSnapshot(
        musicBytes = musicBytes,
        totalStorageBytes = totalStorage,
        availableStorageBytes = availableStorage,
        totalRamBytes = memoryInfo.totalMem,
        availableRamBytes = memoryInfo.availMem,
        sampleRateHz = sampleRate,
        framesPerBuffer = framesPerBuffer,
        pcmFloatSupported = pcmFloat,
        lowLatencySupported = context.packageManager.hasSystemFeature("android.hardware.audio.low_latency"),
        proAudioSupported = context.packageManager.hasSystemFeature("android.hardware.audio.pro"),
        offloadReadyFormats = offloadFormats,
        detectedOutputs = outputs,
        audioEffects = AudioEffectSupport.detect(),
        formats = formats,
        hardwareDecoderCount = hardwareDecoderCount,
        exoRendererCount = exoRendererCount,
        libraryTrackCount = songs.size,
        capabilityScanMs = (SystemClock.elapsedRealtime() - startedAt).coerceAtLeast(0L)
    )
}

@Composable
fun DeviceCapabilitiesContent(songs: List<Song>) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("clix_player_settings", Context.MODE_PRIVATE) }
    var snapshot by remember(songs) { mutableStateOf<DeviceCapabilitiesSnapshot?>(null) }
    var diagnosticsUntil by remember { mutableLongStateOf(prefs.getLong("performance_diagnostics_until", 0L)) }
    var lagMarkCount by remember { mutableIntStateOf(prefs.getInt("performance_lag_mark_count", 0)) }
    var lastLagMarkAt by remember { mutableLongStateOf(prefs.getLong("performance_last_lag_mark_at", 0L)) }
    val diagnosticsActive = diagnosticsUntil > System.currentTimeMillis()

    LaunchedEffect(songs) {
        snapshot = withContext(Dispatchers.IO) { collectDeviceCapabilities(context, songs) }
    }
    LaunchedEffect(diagnosticsUntil) {
        val remaining = diagnosticsUntil - System.currentTimeMillis()
        if (remaining > 0L) {
            delay(remaining)
            diagnosticsUntil = 0L
            prefs.edit().putLong("performance_diagnostics_until", 0L).apply()
            ClixPerformanceDiagnostics.refresh(context)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val data = snapshot
        if (data == null) {
            DeviceInfoCard("Device Capabilities", marker = "◉") {
                Text("Checking this device's audio and storage capabilities…", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            }
        } else {
            val supportedFormats = data.formats.count { it.hasDecoder }
            val musicPercent = if (data.totalStorageBytes > 0L) (data.musicBytes.toDouble() / data.totalStorageBytes * 100.0).coerceIn(0.0, 100.0) else 0.0
            val usedPercent = if (data.totalStorageBytes > 0L) ((data.totalStorageBytes - data.availableStorageBytes).toDouble() / data.totalStorageBytes * 100.0).coerceIn(0.0, 100.0) else 0.0

            DeviceInfoCard("Ready for playback", marker = "✓") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DeviceMetric("Formats", supportedFormats.toString(), "decoder-reported", Modifier.weight(1f))
                    DeviceMetric("HW decoders", data.hardwareDecoderCount?.toString() ?: "Not reported", "audio codecs", Modifier.weight(1f))
                    DeviceMetric("Local songs", songs.size.toString(), "on this device", Modifier.weight(1f))
                }
            }

            DeviceInfoCard("Local Music Storage", marker = "▤") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DeviceMetric("Music size", formatDataSize(data.musicBytes), "${songs.size} local songs", Modifier.weight(1f))
                    DeviceMetric("Available", formatDataSize(data.availableStorageBytes), "of ${formatDataSize(data.totalStorageBytes)} total", Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                DeviceProgressRow("Music footprint", "${formatPercent(musicPercent)}", musicPercent / 100.0)
                DeviceProgressRow("Device used", "${formatPercent(usedPercent)}", usedPercent / 100.0)
                Text("Storage figures are read from Android's shared audio library and internal data storage.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
            }

            DeviceInfoCard("Playback Path", marker = "◉") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DeviceMetric("Sample rate", data.sampleRateHz?.let { "${it} Hz" } ?: "Not reported", "system output", Modifier.weight(1f))
                    DeviceMetric("Buffer", data.framesPerBuffer?.let { "$it frames" } ?: "Not reported", "per audio buffer", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DeviceMetric("Hi-Fi PCM Float", if (data.pcmFloatSupported == true) "Yes" else if (data.pcmFloatSupported == false) "No" else "Not reported", "32-bit float direct output", Modifier.weight(1f))
                    DeviceMetric("Low latency", if (data.lowLatencySupported) "Yes" else "No", "Android feature flag", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DeviceMetric("Memory", formatDataSize(data.availableRamBytes), "available of ${formatDataSize(data.totalRamBytes)}", Modifier.weight(1f))
                    DeviceMetric("Pro Audio", if (data.proAudioSupported) "Yes" else "No", "Android feature flag", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DeviceMetric("Offload-ready formats", if (data.offloadReadyFormats.isEmpty()) "None reported" else data.offloadReadyFormats.joinToString(), "hardware-reported", Modifier.weight(1f))
                    Spacer(Modifier.weight(1f))
                }
                Text("Detected outputs", color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                data.detectedOutputs.forEach { (deviceName, category) -> DeviceInfoTile(deviceName, category) }
                DeviceInfoTile("ExoPlayer Engine 1.9.1", data.exoRendererCount?.let { "$it renderers" } ?: "Media3 playback engine")
            }

            DeviceInfoCard("Audio Effects", marker = "♫") {
                val effectRows = listOf(
                    "Equalizer" to data.audioEffects.equalizer,
                    "Bass Boost" to data.audioEffects.bassBoost,
                    "Virtualizer" to data.audioEffects.virtualizer,
                    "Loudness enhancement" to data.audioEffects.loudnessEnhancer
                )
                effectRows.forEach { (effectName, supported) ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(effectName, color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp)
                        Text(
                            if (supported) "Supported" else "Not supported",
                            color = if (supported) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Text(
                    "These are the effects Android reports for this device. Clix Player also checks whether each effect can attach to the active playback session before showing its control.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 10.sp
                )
            }

            DeviceInfoCard("Format Compatibility", marker = "♫") {
                data.formats.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { format ->
                            DeviceFormatTile(format, Modifier.weight(1f))
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                Text("${supportedFormats} of ${data.formats.size} listed audio MIME types have a decoder reported by Android.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                Box(
                    Modifier.clip(RoundedCornerShape(50.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 11.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(R.drawable.clix_tick_mark),
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.primary)
                        )
                        Spacer(Modifier.size(5.dp))
                        Text("${data.libraryTrackCount} local tracks found", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            val formatsUsedWithoutDecoder = data.formats.filter { !it.hasDecoder && it.libraryTrackCount > 0 }
            DeviceInfoCard("Compatibility Findings", marker = "✓") {
                val findingTitle = if (songs.isEmpty()) "No local songs found" else if (formatsUsedWithoutDecoder.isEmpty()) "No major incompatibilities reported" else "Potential gaps: ${formatsUsedWithoutDecoder.sumOf { it.libraryTrackCount }} tracks"
                Text(findingTitle, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(
                    if (songs.isEmpty()) "Grant audio access and add local music to inspect this device's playback compatibility."
                    else if (formatsUsedWithoutDecoder.isNotEmpty()) "No decoder was reported for: ${formatsUsedWithoutDecoder.joinToString { it.name }}. Actual playback may still be available through the app's extractors or other software paths."
                    else "Android's codec list is a device-level report. Actual playback also depends on the file container and the codec profile.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp
                )
            }

            DeviceInfoCard("Device Info", marker = "●") {
                val info = listOf(
                    "Manufacturer" to Build.MANUFACTURER,
                    "Model" to Build.MODEL,
                    "Brand" to Build.BRAND,
                    "Device" to Build.DEVICE,
                    "Android Version" to Build.VERSION.RELEASE,
                    "SDK Version" to Build.VERSION.SDK_INT.toString(),
                    "Hardware" to Build.HARDWARE
                )
                info.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { (label, value) -> DeviceMetric(label, value.ifBlank { "Unknown" }, "", Modifier.weight(1f)) }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }

            val untilLabel = if (diagnosticsActive) formatReportDate(diagnosticsUntil) else "Off by default. Enables opt-in frame timing collection for 24 hours."
            DeviceInfoCard("Performance report", marker = "▥") {
                Text(
                    "Generate a shareable diagnostic report to help classify playback or scan lag. It contains only device, library and timing data — no file paths, titles or artists.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
                Row(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Advanced performance diagnostics", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(if (diagnosticsActive) "Active until $untilLabel" else untilLabel, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                    }
                    Switch(
                        checked = diagnosticsActive,
                        onCheckedChange = { enabled ->
                            diagnosticsUntil = if (enabled) System.currentTimeMillis() + 24L * 60L * 60L * 1000L else 0L
                            prefs.edit().putLong("performance_diagnostics_until", diagnosticsUntil).apply()
                            ClixPerformanceDiagnostics.refresh(context)
                        }
                    )
                }
                OutlinedButton(
                    onClick = {
                        lagMarkCount += 1
                        lastLagMarkAt = System.currentTimeMillis()
                        prefs.edit()
                            .putInt("performance_lag_mark_count", lagMarkCount)
                            .putLong("performance_last_lag_mark_at", lastLagMarkAt)
                            .putLong("performance_last_lag_mark_elapsed", SystemClock.elapsedRealtime())
                            .apply()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(50.dp)
                ) {
                    Text("Mark lag now", color = MaterialTheme.colorScheme.onSurface)
                }
                Button(
                    onClick = {
                        val frameStats = ClixPerformanceDiagnostics.snapshot(context)
                        val appVersion = runCatching {
                            @Suppress("DEPRECATION")
                            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "Unknown"
                        }.getOrDefault("Unknown")
                        val report = buildString {
                            appendLine("Clix Player diagnostic report")
                            appendLine("Generated: ${formatReportDate(System.currentTimeMillis())}")
                            appendLine("App version: $appVersion")
                            appendLine("Manufacturer: ${Build.MANUFACTURER}")
                            appendLine("Model: ${Build.MODEL}")
                            appendLine("Brand: ${Build.BRAND}")
                            appendLine("Device: ${Build.DEVICE}")
                            appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
                            appendLine("Hardware: ${Build.HARDWARE}")
                            appendLine("Local song count: ${songs.size}")
                            appendLine("Audio library size: ${formatDataSize(data.musicBytes)}")
                            appendLine("Available storage: ${formatDataSize(data.availableStorageBytes)}")
                            appendLine("Total internal storage: ${formatDataSize(data.totalStorageBytes)}")
                            appendLine("Available RAM: ${formatDataSize(data.availableRamBytes)}")
                            appendLine("Total RAM: ${formatDataSize(data.totalRamBytes)}")
                            appendLine("Decoder-reported formats: $supportedFormats/${data.formats.size}")
                            appendLine("Local tracks in app library: ${data.libraryTrackCount}")
                            appendLine("ExoPlayer renderers: ${data.exoRendererCount?.toString() ?: "Not reported yet"}")
                            appendLine("Hardware audio decoders: ${data.hardwareDecoderCount?.toString() ?: "Not reported on this Android version"}")
                            appendLine("Output sample rate: ${data.sampleRateHz?.let { "$it Hz" } ?: "Not reported"}")
                            appendLine("Frames per buffer: ${data.framesPerBuffer?.toString() ?: "Not reported"}")
                            appendLine("PCM float direct output: ${data.pcmFloatSupported?.toString() ?: "Not reported"}")
                            appendLine("Low latency feature: ${data.lowLatencySupported}")
                            appendLine("Pro audio feature: ${data.proAudioSupported}")
                            appendLine("Offload-ready formats: ${data.offloadReadyFormats.joinToString().ifBlank { "None reported" }}")
                            appendLine("Detected output devices: ${data.detectedOutputs.joinToString { (name, category) -> "$name ($category)" }}")
                            appendLine("Android audio effects: Equalizer=${data.audioEffects.equalizer}, Bass Boost=${data.audioEffects.bassBoost}, Virtualizer=${data.audioEffects.virtualizer}, Loudness=${data.audioEffects.loudnessEnhancer}")
                            appendLine("Capability collection time: ${data.capabilityScanMs} ms")
                            appendLine("Device uptime at report: ${formatDuration(SystemClock.elapsedRealtime())}")
                            appendLine("User-marked lag events: $lagMarkCount")
                            appendLine("Last lag mark: ${if (lastLagMarkAt > 0L) formatReportDate(lastLagMarkAt) else "None"}")
                            appendLine("Advanced diagnostics enabled: $diagnosticsActive")
                            if (diagnosticsActive) appendLine("Advanced diagnostics active until: $untilLabel")
                            appendLine("Frames measured: ${frameStats.totalFrames}")
                            appendLine("Frames over 32 ms: ${frameStats.framesOver32Ms}")
                            appendLine("Frames over 50 ms: ${frameStats.framesOver50Ms}")
                            appendLine("Worst measured frame: ${"%.2f".format(Locale.US, frameStats.worstFrameMs)} ms")
                            appendLine()
                            appendLine("Privacy: This report contains no file paths, song titles, album names or artist names.")
                        }
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Clix Player performance report")
                            putExtra(Intent.EXTRA_TEXT, report)
                        }
                        runCatching { context.startActivity(Intent.createChooser(sendIntent, "Share performance report")) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(50.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text("Generate report", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun DeviceInfoCard(title: String, marker: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(34.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (marker == "✓") {
                        Image(
                            painter = painterResource(R.drawable.clix_tick_mark),
                            contentDescription = "Available",
                            modifier = Modifier.size(21.dp),
                            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.primary)
                        )
                    } else {
                        Text(marker, color = MaterialTheme.colorScheme.primary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.size(9.dp))
                Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            content()
        }
    }
}

@Composable
private fun DeviceMetric(label: String, value: String, detail: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.clip(RoundedCornerShape(15.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (detail.isNotBlank()) Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun DeviceInfoTile(title: String, subtitle: String) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 11.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("•", color = MaterialTheme.colorScheme.primary, fontSize = 19.sp, modifier = Modifier.padding(end = 8.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
        }
    }
}

@Composable
private fun DeviceFormatTile(format: AudioFormatCapability, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(format.name, color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            if (format.hasDecoder) {
                Image(
                    painter = painterResource(R.drawable.clix_tick_mark),
                    contentDescription = "Decoder available",
                    modifier = Modifier.size(18.dp),
                    colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.primary)
                )
            } else {
                Text("ⓘ", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            }
        }
        Text(format.status, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text("${format.libraryTrackCount} in library", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.sp)
    }
}

@Composable
private fun DeviceProgressRow(label: String, value: String, progress: Double) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = MaterialTheme.colorScheme.onSurface, fontSize = 11.sp, modifier = Modifier.weight(1f))
            Text(value, color = MaterialTheme.colorScheme.onSurface, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
        Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
            Box(Modifier.fillMaxWidth(progress.toFloat().coerceIn(0f, 1f)).height(5.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
        }
    }
}

private fun formatDataSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = listOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var index = 0
    while (value >= 1024.0 && index < units.lastIndex) {
        value /= 1024.0
        index++
    }
    return if (index == 0) "${value.toLong()} ${units[index]}" else String.format(Locale.getDefault(), "%.1f %s", value, units[index])
}

private fun formatPercent(value: Double): String = if (value < 1.0 && value > 0.0) "<1%" else "${value.toInt()}%"

private fun formatReportDate(timeMillis: Long): String =
    SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(timeMillis))

private fun formatDuration(milliseconds: Long): String {
    val seconds = milliseconds / 1000L
    val hours = seconds / 3600L
    val minutes = (seconds % 3600L) / 60L
    val remainingSeconds = seconds % 60L
    return if (hours > 0L) "${hours}h ${minutes}m ${remainingSeconds}s" else "${minutes}m ${remainingSeconds}s"
}
