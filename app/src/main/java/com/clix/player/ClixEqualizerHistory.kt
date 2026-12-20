package com.clix.player

import androidx.compose.runtime.mutableStateListOf

internal data class EqualizerEditSnapshot(
    val levels: List<Int>,
    val currentPreset: String,
    val resetPreset: String,
    val bassEnabled: Boolean,
    val bassLevel: Int,
    val virtualizerEnabled: Boolean,
    val virtualizerLevel: Int,
    val loudnessEnabled: Boolean,
    val loudnessLevel: Int
)

internal class EqualizerUndoHistory(private val capacity: Int = 50) {
    private val entries = mutableStateListOf<EqualizerEditSnapshot>()

    val canUndo: Boolean get() = entries.isNotEmpty()

    fun push(snapshot: EqualizerEditSnapshot) {
        if (entries.size == capacity) entries.removeAt(0)
        entries.add(snapshot)
    }

    fun pop(): EqualizerEditSnapshot? =
        if (entries.isEmpty()) null else entries.removeAt(entries.lastIndex)

    fun removeLastIf(snapshot: EqualizerEditSnapshot) {
        if (entries.lastOrNull() == snapshot) entries.removeAt(entries.lastIndex)
    }
}
