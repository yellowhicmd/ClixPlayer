package com.clix.player

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.media.audiofx.Equalizer
import androidx.activity.compose.BackHandler
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.roundToInt

private data class LocalEqualizerPreset(val name: String, val levels: List<Int>)

private val clixBuiltInPresets = listOf(
    "Flat", "Rock", "Pop", "Hip Hop", "Jazz", "Classical", "Electronic", "Bass Boost", "Treble Boost", "Vocal"
)

private val clixPresetDescriptions = mapOf(
    "Flat" to "Neutral gain at every frequency",
    "Rock" to "Punchy bass and bright guitars",
    "Pop" to "Clear vocals with a balanced low end",
    "Hip Hop" to "Emphasised bass and solid vocals",
    "Jazz" to "Warm bass and detailed highs",
    "Classical" to "Natural dynamics and open detail",
    "Electronic" to "Deep lows and crisp highs",
    "Bass Boost" to "Lift the low frequencies",
    "Treble Boost" to "Bring out high-frequency detail",
    "Vocal" to "Make the vocal range stand out"
)

private fun loadLocalEqualizerPresets(prefs: android.content.SharedPreferences): List<LocalEqualizerPreset> {
    return runCatching {
        val source = JSONArray(prefs.getString("equalizer_custom_presets", "[]") ?: "[]")
        buildList {
            for (index in 0 until source.length()) {
                val item = source.optJSONObject(index) ?: continue
                val name = item.optString("name").trim()
                val levelsJson = item.optJSONArray("levels") ?: continue
                val levels = (0 until levelsJson.length()).map { levelsJson.optInt(it) }
                if (name.isNotBlank() && levels.isNotEmpty()) add(LocalEqualizerPreset(name, levels))
            }
        }
    }.getOrDefault(emptyList())
}

private fun saveLocalEqualizerPresets(prefs: android.content.SharedPreferences, presets: List<LocalEqualizerPreset>) {
    val array = JSONArray()
    presets.forEach { preset ->
        val item = JSONObject().put("name", preset.name)
        val levels = JSONArray()
        preset.levels.forEach { levels.put(it) }
        item.put("levels", levels)
        array.put(item)
    }
    prefs.edit().putString("equalizer_custom_presets", array.toString()).apply()
}

private fun profileLevel(name: String, frequencyHz: Int): Int {
    val f = frequencyHz.coerceAtLeast(31).toFloat()
    val low = when (name) {
        "Rock" -> 4.5f
        "Pop" -> 1.8f
        "Hip Hop", "Bass Boost" -> 8f
        "Jazz" -> 3.2f
        "Classical" -> 1.4f
        "Electronic" -> 5.5f
        "Treble Boost" -> -1.5f
        "Vocal" -> -1.2f
        else -> 0f
    }
    val mid = when (name) {
        "Rock" -> 1.8f
        "Pop" -> 2.8f
        "Hip Hop" -> 0.8f
        "Jazz" -> 2f
        "Classical" -> 0.5f
        "Electronic" -> -1f
        "Vocal" -> 5.5f
        else -> 0f
    }
    val high = when (name) {
        "Rock" -> 3.2f
        "Pop" -> 2f
        "Hip Hop" -> 2.5f
        "Jazz" -> 3.5f
        "Classical" -> 2.2f
        "Electronic" -> 5f
        "Treble Boost" -> 7f
        "Vocal" -> 2.5f
        else -> 0f
    }
    val logFrequency = kotlin.math.log10(f)
    val bassWeight = (1f - (logFrequency - 1.45f) / 1.45f).coerceIn(0f, 1f)
    val trebleWeight = ((logFrequency - 2.15f) / 1.95f).coerceIn(0f, 1f)
    val midWeight = (1f - abs(logFrequency - 2.65f) / 1.5f).coerceIn(0f, 1f)
    val value = low * bassWeight + mid * midWeight + high * trebleWeight
    return (value * 100f).roundToInt().coerceIn(-1500, 1500)
}

internal fun formatBandFrequency(hz: Int): String = when {
    hz >= 1000 -> {
        val khz = hz / 1000f
        if (khz == khz.roundToInt().toFloat()) "${khz.roundToInt()} kHz" else "${"%.1f".format(khz)} kHz"
    }
    else -> "$hz Hz"
}

@Composable
fun EqualizerScreen(audioSessionId: Int, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences("clix_player_settings", Context.MODE_PRIVATE)
    }
    val equalizer = remember(audioSessionId) { ClixEqualizerEffect.attach(audioSessionId) }
    val auxiliaryEffects = remember(audioSessionId) { ClixAuxiliaryAudioEffects.attach(audioSessionId) }
    val effectSupport = remember(audioSessionId) { AudioEffectSupport.detect() }
    val initialBandCount = (equalizer?.numberOfBands?.toInt() ?: 10).coerceIn(1, 16)
    val levels = remember(audioSessionId) { mutableStateListOf<Int>().apply { repeat(initialBandCount) { add(0) } } }
    val frequencies = remember(audioSessionId, equalizer) {
        if (equalizer != null) {
            runCatching {
                (0 until equalizer.numberOfBands.toInt()).map { (equalizer.getCenterFreq(it.toShort()) / 1000).coerceAtLeast(1) }
            }.getOrDefault(emptyList()).ifEmpty { listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000) }
        } else listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)
    }
    var minLevel by remember(audioSessionId, equalizer) { mutableIntStateOf(runCatching { equalizer?.bandLevelRange?.get(0)?.toInt() ?: -1500 }.getOrDefault(-1500)) }
    var maxLevel by remember(audioSessionId, equalizer) { mutableIntStateOf(runCatching { equalizer?.bandLevelRange?.get(1)?.toInt() ?: 1500 }.getOrDefault(1500)) }
    val initialPreset = prefs.getString("equalizer_preset", "Flat") ?: "Flat"
    var currentPreset by remember(audioSessionId) { mutableStateOf(initialPreset) }
    var resetPreset by remember(audioSessionId) {
        mutableStateOf(prefs.getString("equalizer_last_selected_preset", initialPreset)
            ?.takeIf { it in clixBuiltInPresets || it in loadLocalEqualizerPresets(prefs).map(LocalEqualizerPreset::name) }
            ?: initialPreset.takeUnless { it == "Custom" } ?: "Flat")
    }
    var powered by remember(audioSessionId) { mutableStateOf(prefs.getBoolean("equalizer_powered", true)) }
    var original by remember { mutableStateOf(false) }
    var editingMode by remember { mutableStateOf("Graph") }
    var selectedGraphBand by remember(audioSessionId) { mutableIntStateOf(-1) }
    var precisionGroup by remember { mutableStateOf("Bass") }
    var page by remember { mutableStateOf("main") }
    var showSaveDialog by remember { mutableStateOf(false) }
    var customPresetName by remember { mutableStateOf("") }
    var customPresets by remember { mutableStateOf(loadLocalEqualizerPresets(prefs)) }
    var favorites by remember {
        mutableStateOf(prefs.getStringSet("equalizer_favorite_presets", emptySet())?.toSet() ?: emptySet())
    }
    var visiblePresets by remember {
        mutableStateOf(prefs.getStringSet("equalizer_visible_presets", clixBuiltInPresets.toSet())?.toSet() ?: clixBuiltInPresets.toSet())
    }
    var presetOrder by remember {
        mutableStateOf(prefs.getString("equalizer_preset_order", clixBuiltInPresets.joinToString("|"))
            ?.split("|")?.filter { it in (clixBuiltInPresets + customPresets.map { preset -> preset.name }) }.orEmpty().let { stored ->
                val allNames = clixBuiltInPresets + customPresets.map { preset -> preset.name }
                (stored + allNames.filterNot { it in stored }).distinct()
            })
    }
    val undoHistory = remember(audioSessionId) { EqualizerUndoHistory() }
    var adjustmentInProgress by remember(audioSessionId) { mutableStateOf(false) }
    var activeAdjustmentSnapshot by remember(audioSessionId) { mutableStateOf<EqualizerEditSnapshot?>(null) }
    var bassEnabled by remember { mutableStateOf(prefs.getBoolean("bass_boost_enabled", false)) }
    var bassLevel by remember { mutableIntStateOf(prefs.getInt("bass_boost_level", 50).coerceIn(0, 100)) }
    var virtualizerEnabled by remember { mutableStateOf(prefs.getBoolean("virtualizer_enabled", false)) }
    var virtualizerLevel by remember { mutableIntStateOf(prefs.getInt("virtualizer_level", 35).coerceIn(0, 100)) }
    var loudnessEnabled by remember { mutableStateOf(prefs.getBoolean("loudness_enabled", false)) }
    var loudnessLevel by remember { mutableIntStateOf(prefs.getInt("loudness_level", 35).coerceIn(0, 100)) }

    fun captureEditSnapshot() = EqualizerEditSnapshot(
        levels = levels.toList(),
        currentPreset = currentPreset,
        resetPreset = resetPreset,
        bassEnabled = bassEnabled,
        bassLevel = bassLevel,
        virtualizerEnabled = virtualizerEnabled,
        virtualizerLevel = virtualizerLevel,
        loudnessEnabled = loudnessEnabled,
        loudnessLevel = loudnessLevel
    )

    fun finishContinuousAdjustment() {
        if (!adjustmentInProgress) return
        activeAdjustmentSnapshot?.let { before ->
            if (captureEditSnapshot() == before) undoHistory.removeLastIf(before)
        }
        activeAdjustmentSnapshot = null
        adjustmentInProgress = false
    }

    fun beginContinuousAdjustment() {
        if (adjustmentInProgress) return
        val before = captureEditSnapshot()
        undoHistory.push(before)
        activeAdjustmentSnapshot = before
        adjustmentInProgress = true
    }

    fun performUndoableAction(action: () -> Unit) {
        finishContinuousAdjustment()
        val before = captureEditSnapshot()
        action()
        if (captureEditSnapshot() != before) undoHistory.push(before)
    }

    fun undoLastAdjustment() {
        finishContinuousAdjustment()
        val previous = undoHistory.pop() ?: return
        levels.indices.forEach { index -> levels[index] = previous.levels.getOrElse(index) { 0 } }
        currentPreset = previous.currentPreset
        resetPreset = previous.resetPreset
        bassEnabled = previous.bassEnabled
        bassLevel = previous.bassLevel
        virtualizerEnabled = previous.virtualizerEnabled
        virtualizerLevel = previous.virtualizerLevel
        loudnessEnabled = previous.loudnessEnabled
        loudnessLevel = previous.loudnessLevel
        original = false
    }
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    var musicVolume by remember { mutableIntStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)) }
    val maxMusicVolume = remember(audioManager) { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    val musicVolumeReceiver = remember(context, audioManager) {
        object : BroadcastReceiver() {
            override fun onReceive(receiverContext: Context?, intent: Intent?) {
                val changedStream = intent?.getIntExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", -1) ?: -1
                if (changedStream == AudioManager.STREAM_MUSIC) {
                    musicVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, maxMusicVolume)
                }
            }
        }
    }
    DisposableEffect(context, musicVolumeReceiver) {
        val filter = IntentFilter("android.media.VOLUME_CHANGED_ACTION")
        ContextCompat.registerReceiver(context, musicVolumeReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
        onDispose { runCatching { context.unregisterReceiver(musicVolumeReceiver) } }
    }

    LaunchedEffect(audioSessionId, equalizer) {
        val saved = prefs.getString("equalizer_levels", null)
            ?.split(",")?.mapNotNull { it.toIntOrNull() }
        levels.clear()
        repeat(initialBandCount) { index ->
            val value = (saved?.getOrNull(index) ?: 0).coerceIn(minLevel, maxLevel)
            levels.add(value)
            runCatching { equalizer?.setBandLevel(index.toShort(), value.toShort()) }
        }
        if (saved == null && equalizer != null) {
            runCatching {
                for (index in levels.indices) levels[index] = equalizer.getBandLevel(index.toShort()).toInt().coerceIn(minLevel, maxLevel)
            }
        }
    }

    LaunchedEffect(
        levels.toList(), currentPreset, resetPreset, powered, bassEnabled, bassLevel,
        virtualizerEnabled, virtualizerLevel, loudnessEnabled, loudnessLevel,
        favorites, visiblePresets, presetOrder, customPresets
    ) {
        delay(260L)
        prefs.edit()
            .putString("equalizer_levels", levels.joinToString(","))
            .putString("equalizer_preset", currentPreset)
            .putString("equalizer_last_selected_preset", resetPreset)
            .putBoolean("equalizer_powered", powered)
            .putBoolean("bass_boost_enabled", bassEnabled)
            .putInt("bass_boost_level", bassLevel)
            .putBoolean("virtualizer_enabled", virtualizerEnabled)
            .putInt("virtualizer_level", virtualizerLevel)
            .putBoolean("loudness_enabled", loudnessEnabled)
            .putInt("loudness_level", loudnessLevel)
            .putStringSet("equalizer_favorite_presets", favorites)
            .putStringSet("equalizer_visible_presets", visiblePresets)
            .putString("equalizer_preset_order", presetOrder.joinToString("|"))
            .apply()
        saveLocalEqualizerPresets(prefs, customPresets)
    }

    LaunchedEffect(
        audioSessionId, powered, original, levels.toList(),
        bassEnabled, bassLevel, virtualizerEnabled, virtualizerLevel, loudnessEnabled, loudnessLevel
    ) {
        val active = powered && !original
        runCatching {
            equalizer?.let { eq ->
                levels.forEachIndexed { index, value -> if (index < eq.numberOfBands.toInt()) eq.setBandLevel(index.toShort(), value.toShort()) }
                eq.enabled = active
            }
        }
        runCatching {
            auxiliaryEffects?.bassBoost?.let { effect ->
                if (effect.strengthSupported) effect.setStrength((bassLevel * 10).toShort())
                effect.enabled = active && bassEnabled
            }
        }
        runCatching {
            auxiliaryEffects?.virtualizer?.let { effect ->
                if (effect.strengthSupported) effect.setStrength((virtualizerLevel * 10).toShort())
                effect.enabled = active && virtualizerEnabled
            }
        }
        runCatching {
            auxiliaryEffects?.loudnessEnhancer?.let { effect ->
                effect.setTargetGain(loudnessLevel * 12)
                effect.enabled = active && loudnessEnabled
            }
        }
    }

    val showBass = effectSupport.bassBoost && (audioSessionId <= 0 || runCatching { auxiliaryEffects?.bassBoost?.hasControl() == true }.getOrDefault(false))
    val showVirtualizer = effectSupport.virtualizer && (audioSessionId <= 0 || runCatching { auxiliaryEffects?.virtualizer?.hasControl() == true }.getOrDefault(false))
    val showLoudness = effectSupport.loudnessEnhancer && (audioSessionId <= 0 || runCatching { auxiliaryEffects?.loudnessEnhancer?.hasControl() == true }.getOrDefault(false))
    val bassStrengthAdjustable = audioSessionId <= 0 || runCatching { auxiliaryEffects?.bassBoost?.strengthSupported == true }.getOrDefault(false)
    val virtualizerStrengthAdjustable = audioSessionId <= 0 || runCatching { auxiliaryEffects?.virtualizer?.strengthSupported == true }.getOrDefault(false)
    val showAnyEffects = showBass || showVirtualizer || showLoudness
    val allPresetNames = clixBuiltInPresets + customPresets.map { it.name }

    fun updateBand(index: Int, value: Int) {
        if (index !in levels.indices) return
        val adjusted = value.coerceIn(minLevel, maxLevel)
        if (levels[index] == adjusted) return
        beginContinuousAdjustment()
        levels[index] = adjusted
        currentPreset = "Custom"
    }

    fun applyPreset(name: String) {
        val custom = customPresets.firstOrNull { it.name == name }
        val next = custom?.levels?.map { it.coerceIn(minLevel, maxLevel) } ?:
            frequencies.map { frequency -> profileLevel(name, frequency).coerceIn(minLevel, maxLevel) }
        performUndoableAction {
            levels.indices.forEach { index -> levels[index] = next.getOrElse(index) { 0 }.coerceIn(minLevel, maxLevel) }
            currentPreset = name
            resetPreset = name
            original = false
        }
    }

    fun toggleFavorite(name: String) {
        favorites = if (name in favorites) favorites - name else favorites + name
    }

    fun exitPage() {
        if (page != "main") page = "main" else onBack()
    }
    BackHandler(enabled = page != "main") { page = "main" }

    if (page == "manage") {
        ReorderLibraryScreen(
            visibleTabs = presetOrder.filter { it in visiblePresets },
            hiddenTabs = presetOrder.filterNot { it in visiblePresets },
            onClose = { page = "main" },
            onSave = { visible, hidden ->
                presetOrder = (visible + hidden).distinct()
                visiblePresets = visible.toSet()
                page = "main"
            },
            onReset = {
                presetOrder = allPresetNames
                visiblePresets = allPresetNames.toSet()
            },
            screenTitle = "Reorder equalizer presets",
            descriptionText = "Drag to reorder presets. Hide presets you don't use in the quick row.",
            defaultVisibleItems = allPresetNames
        )
        return
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save custom preset") },
            text = {
                OutlinedTextField(
                    value = customPresetName,
                    onValueChange = { customPresetName = it.take(28) },
                    label = { Text("Preset name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = customPresetName.trim()
                    if (name.isNotBlank() && name !in allPresetNames) {
                        customPresets = customPresets + LocalEqualizerPreset(name, levels.toList())
                        currentPreset = name
                        resetPreset = name
                        favorites = favorites + name
                        visiblePresets = visiblePresets + name
                        presetOrder = presetOrder + name
                        customPresetName = ""
                        showSaveDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") } }
        )
    }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { exitPage() }) {
                Icon(if (page == "main") Icons.Default.ArrowBack else Icons.Default.Close, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
            }
            Text(
                when (page) { "presets" -> "Presets"; "manage" -> "Manage presets"; else -> "Equalizer" },
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 21.sp,
                fontWeight = FontWeight.SemiBold
            )
            if (page == "main") {
                Surface(
                    onClick = { powered = !powered; original = false },
                    shape = CircleShape,
                    color = if (powered) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.PowerSettingsNew, contentDescription = if (powered) "Turn equalizer off" else "Turn equalizer on", tint = if (powered) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        when (page) {
            "presets" -> {
                if (favorites.isNotEmpty()) {
                    Text("Favourites", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        favorites.sorted().forEach { name ->
                            PresetListItem(name, clixPresetDescriptions[name] ?: "Your saved sound profile", selected = currentPreset == name,
                                favorite = true, onSelect = { applyPreset(name); page = "main" }, onFavorite = { toggleFavorite(name) })
                        }
                    }
                }
                Text("Built-in", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    clixBuiltInPresets.forEach { name ->
                        PresetListItem(name, clixPresetDescriptions[name] ?: "Built-in sound profile", selected = currentPreset == name,
                            favorite = name in favorites, onSelect = { applyPreset(name); page = "main" }, onFavorite = { toggleFavorite(name) })
                    }
                }
                Text("Saved presets · ${customPresets.size}", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                if (customPresets.isEmpty()) {
                    Text("No custom presets saved yet. Adjust the bands and use Save to create one.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        customPresets.forEach { custom ->
                            PresetListItem(custom.name, "Custom equalizer settings", selected = currentPreset == custom.name,
                                favorite = custom.name in favorites, onSelect = { applyPreset(custom.name); page = "main" }, onFavorite = { toggleFavorite(custom.name) })
                        }
                    }
                }
            }
            else -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(currentPreset.uppercase(), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(if (currentPreset == "Custom") "Your current sound profile" else clixPresetDescriptions[currentPreset] ?: "Saved sound profile", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                    }
                    IconButton(onClick = { page = "presets" }) { Icon(Icons.Default.Tune, "Browse presets", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    presetOrder.filter { it in visiblePresets }.forEach { name ->
                        TabButton(text = name, selected = currentPreset == name, onClick = { applyPreset(name) })
                    }
                    TabButton(
                        text = "Edit",
                        selected = false,
                        leadingIcon = Icons.Default.Edit,
                        onClick = { page = "manage" }
                    )
                }

                if (!powered) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Equalizer is off", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                Text("Turn it on to apply your saved frequency curve.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                            }
                            TextButton(onClick = { powered = true }) { Text("Turn on") }
                        }
                    }
                } else if (audioSessionId <= 0 || equalizer == null) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Text(
                            "Waiting for playback · Your curve and presets can still be edited. Effects will attach when a song starts.",
                            Modifier.padding(13.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { showSaveDialog = true }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Save, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(5.dp)); Text("Save")
                    }
                    IconButton(onClick = { undoLastAdjustment() }, enabled = undoHistory.canUndo) {
                        Icon(Icons.Default.Undo, "Undo last adjustment")
                    }
                    IconButton(onClick = { applyPreset(resetPreset) }) {
                        Icon(Icons.Default.Refresh, "Reset to $resetPreset")
                    }
                }

                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("Graph", "Sliders", "Precision").forEach { mode ->
                        TabButton(text = mode, selected = editingMode == mode, onClick = { editingMode = mode })
                    }
                }
                Text("Supported gain: ${minLevel / 100f} dB to +${maxLevel / 100f} dB", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)

                when (editingMode) {
                    "Graph" -> {
                        Text("Frequency response", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        FrequencyResponseGraph(
                            values = levels.toList(), min = minLevel, max = maxLevel,
                            onEdit = ::updateBand,
                            selectedIndex = selectedGraphBand,
                            onSelect = { selectedGraphBand = it },
                            onEditFinished = ::finishContinuousAdjustment,
                            enabled = !original
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            frequencies.forEach { frequency ->
                                Text(formatBandFrequency(frequency).replace(" Hz", "").replace(" kHz", "k"), fontSize = 8.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    "Sliders" -> {
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            levels.forEachIndexed { index, value ->
                                VerticalBandSlider(
                                    frequency = frequencies.getOrElse(index) { 0 },
                                    value = value,
                                    min = minLevel,
                                    max = maxLevel,
                                    enabled = !original,
                                    modifier = Modifier.width(48.dp),
                                    onValueChange = { updateBand(index, it) },
                                    onValueChangeFinished = ::finishContinuousAdjustment
                                )
                            }
                        }
                    }
                    else -> {
                        Text("Frequency response", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        FrequencyResponseGraph(
                            values = levels.toList(), min = minLevel, max = maxLevel,
                            onEdit = ::updateBand, interactive = false, enabled = !original,
                            selectedIndex = selectedGraphBand, onSelect = { selectedGraphBand = it }
                        )
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("Bass", "Low Mids", "High Mids", "Treble").forEach { group ->
                                TabButton(text = group, selected = precisionGroup == group, onClick = { precisionGroup = group })
                            }
                        }
                        val groupBands = levels.indices.filter { index ->
                            val hz = frequencies.getOrElse(index) { 0 }
                            when (precisionGroup) {
                                "Bass" -> hz < 250
                                "Low Mids" -> hz in 250..1000
                                "High Mids" -> hz in 1001..8000
                                else -> hz > 8000
                            }
                        }
                        if (groupBands.isEmpty()) {
                            Text("No bands in this range on this device.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        } else {
                            groupBands.forEach { index ->
                                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Text(formatBandFrequency(frequencies[index]), modifier = Modifier.weight(1f), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                                        Text("${if (levels[index] >= 0) "+" else ""}${"%.1f".format(levels[index] / 100f)} dB", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Slider(
                                        value = levels[index].toFloat(),
                                        onValueChange = { updateBand(index, it.roundToInt()) },
                                        onValueChangeFinished = ::finishContinuousAdjustment,
                                        valueRange = minLevel.toFloat()..maxLevel.toFloat(),
                                        enabled = !original
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TabButton(text = "Original", selected = original, onClick = { original = true })
                    TabButton(text = "Adjusted", selected = !original, onClick = { original = false })
                }
                Text(
                    if (original) "Original bypasses the equalizer and supported audio effects. Your adjustments remain saved." else "Adjusted applies your equalizer curve and any enabled supported audio effects. Volume is unchanged by this comparison.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp
                )

                if (showAnyEffects) {
                    Text("Audio effects", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        if (showBass) EffectDialCard(
                            "Bass Boost", bassLevel, bassEnabled, Modifier.weight(1f), bassStrengthAdjustable,
                            controlsEnabled = !original,
                            onEnabled = { value -> performUndoableAction { bassEnabled = value } },
                            onLevel = { value -> if (bassLevel != value) { beginContinuousAdjustment(); bassLevel = value } },
                            onLevelFinished = ::finishContinuousAdjustment
                        )
                        if (showVirtualizer) EffectDialCard(
                            "Virtualizer", virtualizerLevel, virtualizerEnabled, Modifier.weight(1f), virtualizerStrengthAdjustable,
                            controlsEnabled = !original,
                            onEnabled = { value -> performUndoableAction { virtualizerEnabled = value } },
                            onLevel = { value -> if (virtualizerLevel != value) { beginContinuousAdjustment(); virtualizerLevel = value } },
                            onLevelFinished = ::finishContinuousAdjustment
                        )
                        if (showLoudness) EffectDialCard(
                            "Loudness", loudnessLevel, loudnessEnabled, Modifier.weight(1f),
                            controlsEnabled = !original,
                            onEnabled = { value -> performUndoableAction { loudnessEnabled = value } },
                            onLevel = { value -> if (loudnessLevel != value) { beginContinuousAdjustment(); loudnessLevel = value } },
                            onLevelFinished = ::finishContinuousAdjustment
                        )
                    }
                }

                Text("Advanced audio information", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                val sampleRate = audioManager.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE) ?: "Not reported"
                val buffer = audioManager.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER) ?: "Not reported"
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        InfoLine("Output sample rate", "$sampleRate Hz")
                        InfoLine("Frames per buffer", buffer)
                        InfoLine("Audio session", if (audioSessionId > 0) audioSessionId.toString() else "Waiting for playback")
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.VolumeDown, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Volume", modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                            Text("${(musicVolume * 100f / maxMusicVolume).roundToInt()}%", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                        }
                        Slider(
                            value = musicVolume.toFloat(), onValueChange = { value ->
                                musicVolume = value.roundToInt().coerceIn(0, maxMusicVolume)
                                runCatching { audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, musicVolume, 0) }
                            }, valueRange = 0f..maxMusicVolume.toFloat()
                        )
                    }
                }
                Text("Only effects reported by Android and successfully attached to this playback session are shown. Effect controls may vary by device and audio route.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun PresetListItem(
    name: String,
    description: String,
    selected: Boolean,
    favorite: Boolean,
    onSelect: () -> Unit,
    onFavorite: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onSelect),
        colors = CardDefaults.cardColors(containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 11.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surface), contentAlignment = Alignment.Center) {
                Text(name.take(1).uppercase(), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.weight(1f).padding(horizontal = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(name, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onFavorite, modifier = Modifier.size(34.dp)) {
                Icon(if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, "Favourite $name", tint = if (favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
            }
            if (selected) Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        }
    }
}

