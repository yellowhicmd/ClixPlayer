package com.clix.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun ExcludedFoldersPickerPage(
    folders: List<String>,
    folderSongCounts: Map<String, Int>,
    excludedFolders: Set<String>,
    onToggle: (String, Boolean) -> Unit,
    onClose: () -> Unit,
    onDone: () -> Unit,
    onRefresh: () -> Unit = {},
    title: String = "Excluded folders"
) {
    var currentPath by rememberSaveable { mutableStateOf<String?>(null) }
    val prefix = currentPath?.let { "$it/" }.orEmpty()
    val visibleFolders = remember(folders, currentPath) {
        folders.mapNotNull { folder ->
            if (!folder.startsWith(prefix)) return@mapNotNull null
            val remainder = folder.removePrefix(prefix)
            if (remainder.isBlank()) null else {
                val child = remainder.substringBefore('/')
                if (prefix.isEmpty()) child else "$prefix$child"
            }
        }.distinct().sortedBy { it.substringAfterLast('/').lowercase(java.util.Locale.ROOT) }
    }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(horizontal = 14.dp, vertical = 10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = "Close folder selection") }
            Text(title, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = FontWeight.Medium)
            IconButton(onClick = onRefresh) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh folder list")
            }
        }
        Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .65f), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("ⓘ", color = MaterialTheme.colorScheme.primary, fontSize = 18.sp)
                Text("Everything is allowed by default. Use the checkbox to exclude a folder, or its arrow to browse subfolders.", modifier = Modifier.padding(start = 10.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        FolderBreadcrumbs(currentPath = currentPath, onFolderPathChange = { currentPath = it }, rootLabel = "All folders")
        Spacer(Modifier.height(12.dp))
        if (visibleFolders.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Folder, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(38.dp))
                    Spacer(Modifier.height(8.dp))
                    Text(if (folders.isEmpty()) "No music folders found" else "No subfolders in this folder", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                items(visibleFolders, key = { it }) { folder ->
                    val checked = excludedFolders.any { excluded -> folder == excluded || folder.startsWith("$excluded/") }
                    val inheritedExclusion = excludedFolders.any { excluded -> folder.startsWith("$excluded/") && folder != excluded }
                    val hasChildren = folders.any { it.startsWith("$folder/") }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (checked) .76f else .46f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Folder, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
                            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                                Text(folder.substringAfterLast('/').ifBlank { folder }, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(folder, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${folderSongCounts[folder] ?: 0} songs${if (hasChildren) " · subfolders" else ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Checkbox(checked = checked, enabled = !inheritedExclusion, onCheckedChange = { onToggle(folder, it) })
                            if (hasChildren) {
                                IconButton(onClick = { currentPath = folder }) {
                                    Icon(Icons.Default.ArrowForward, contentDescription = "Open ${folder.substringAfterLast('/')}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
        Button(onClick = onDone, modifier = Modifier.align(Alignment.End).padding(top = 10.dp), shape = RoundedCornerShape(24.dp)) {
            Icon(Icons.Default.CheckCircle, null, modifier = Modifier.padding(end = 6.dp).size(17.dp))
            Text("Done")
        }
    }
}

