package com.clix.player

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

internal val DefaultLibraryTabOrder = listOf("Songs", "Albums", "Artists", "Playlists", "Folders", "Favourites", "Genres")

internal data class LibraryTabConfiguration(val visible: List<String>, val hidden: List<String>)

internal fun loadLibraryTabConfiguration(context: Context): LibraryTabConfiguration {
    val prefs = context.getSharedPreferences("clix_player_settings", Context.MODE_PRIVATE)
    fun decode(key: String): List<String>? = runCatching {
        val raw = prefs.getString(key, null) ?: return null
        val array = JSONArray(raw)
        buildList { for (i in 0 until array.length()) array.optString(i).takeIf { it in DefaultLibraryTabOrder }?.let(::add) }
    }.getOrNull()
    val savedVisible = decode("library_tabs_visible")
    val savedHidden = decode("library_tabs_hidden")
    if (savedVisible == null && savedHidden == null) return LibraryTabConfiguration(DefaultLibraryTabOrder, emptyList())
    val hidden = (savedHidden ?: emptyList()).distinct()
    val visible = ((savedVisible ?: DefaultLibraryTabOrder).filterNot { it in hidden } + DefaultLibraryTabOrder.filter { it !in hidden && it !in (savedVisible ?: DefaultLibraryTabOrder) }).distinct()
    val safeVisible = if (visible.isEmpty()) listOf("Songs") else visible
    val safeHidden = DefaultLibraryTabOrder.filter { it !in safeVisible }
    return LibraryTabConfiguration(safeVisible, safeHidden)
}

@Composable
internal fun ReorderLibraryScreen(
    visibleTabs: List<String>,
    hiddenTabs: List<String>,
    onClose: () -> Unit,
    onSave: (List<String>, List<String>) -> Unit,
    onReset: () -> Unit,
    screenTitle: String = "Reorder library tabs",
    descriptionText: String = "Drag to change the order. Hide tabs you don't use.",
    defaultVisibleItems: List<String> = DefaultLibraryTabOrder
) {
    var visible by remember(visibleTabs) { mutableStateOf(visibleTabs) }
    var hidden by remember(hiddenTabs) { mutableStateOf(hiddenTabs) }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val reorderableState = rememberReorderableLazyListState(listState) { from, to ->
        visible = visible.toMutableList().apply { add(to.index, removeAt(from.index)) }
    }
    fun displayName(value: String) = if (value == "Favourites") "Liked" else value
    fun tabIcon(value: String) = when (value) {
        "Albums" -> Icons.Default.Album
        "Playlists" -> Icons.Default.QueueMusic
        "Folders" -> Icons.Default.Folder
        "Favourites" -> Icons.Default.Favorite
        "Artists" -> Icons.Default.Person
        "Genres" -> Icons.Default.LibraryMusic
        else -> Icons.Default.MusicNote
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Default.Close, "Close") }
            Text(screenTitle, color = MaterialTheme.colorScheme.onBackground, fontSize = 21.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            IconButton(onClick = { onReset(); visible = defaultVisibleItems; hidden = emptyList() }) { Icon(Icons.Default.Refresh, "Reset") }
        }
        Text(descriptionText, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp, bottom = 12.dp))
        LazyColumn(state = listState, modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 10.dp)) {
            items(visible, key = { it }) { tab ->
                ReorderableItem(reorderableState, key = tab) { dragging ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface, modifier = Modifier.size(48.dp)) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.longPressDraggableHandle()) {
                                Icon(Icons.Default.DragIndicator, "Drag ${displayName(tab)}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Box(Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                            Icon(tabIcon(tab), null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(displayName(tab), color = MaterialTheme.colorScheme.onSurface, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        IconButton(onClick = { visible = visible - tab; hidden = hidden + tab }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Close, "Hide ${displayName(tab)}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            item(key = "hidden-heading") {
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Hidden tabs", color = MaterialTheme.colorScheme.onBackground, fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                        Text(hidden.size.toString(), color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp), fontWeight = FontWeight.Bold)
                    }
                }
            }
            items(hidden, key = { "hidden-$it" }) { tab ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(MaterialTheme.colorScheme.surface).padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) { Icon(tabIcon(tab), null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                    Spacer(Modifier.width(13.dp))
                    Text(displayName(tab), color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp, modifier = Modifier.weight(1f))
                    IconButton(onClick = { hidden = hidden - tab; visible = visible + tab }) {
                        Icon(Icons.Default.Add, "Show ${displayName(tab)}", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Button(onClick = { onSave(visible, hidden) }, enabled = visible.isNotEmpty(), shape = RoundedCornerShape(28.dp), contentPadding = PaddingValues(horizontal = 28.dp, vertical = 14.dp)) {
                Icon(painter = painterResource(R.drawable.clix_tick_mark), contentDescription = null, modifier = Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onPrimary)
                Spacer(Modifier.width(8.dp)); Text("Done")
            }
        }
    }
}
