package com.clix.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun FolderBreadcrumbs(
    currentPath: String?,
    onFolderPathChange: (String?) -> Unit,
    modifier: Modifier = Modifier,
    rootLabel: String = "Internal storage"
) {
    val scrollState = rememberScrollState()
    val pathSegments = remember(currentPath, rootLabel) {
        buildList {
            add(rootLabel to null)
            var accumulatedPath = ""
            currentPath.orEmpty().split('/').filter { it.isNotBlank() }.forEach { segment ->
                accumulatedPath = if (accumulatedPath.isEmpty()) segment else "$accumulatedPath/$segment"
                add(segment to accumulatedPath)
            }
        }
    }

    // Keep the active (right-most) folder in view when navigating deeper.
    LaunchedEffect(currentPath, scrollState.maxValue) {
        if (scrollState.maxValue > 0) scrollState.animateScrollTo(scrollState.maxValue)
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilledTonalIconButton(
            onClick = {
                val parent = currentPath?.substringBeforeLast('/', "")?.ifBlank { null }
                onFolderPathChange(parent)
            },
            enabled = currentPath != null,
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                imageVector = if (currentPath == null) Icons.Default.Home else Icons.Default.ArrowBack,
                contentDescription = if (currentPath == null) "$rootLabel root" else "Back to parent folder",
                tint = MaterialTheme.colorScheme.onBackground
            )
        }
        Spacer(Modifier.width(5.dp))
        Row(
            modifier = Modifier.weight(1f).horizontalScroll(scrollState),
            verticalAlignment = Alignment.CenterVertically
        ) {
            pathSegments.forEachIndexed { index, (label, path) ->
                if (index > 0) {
                    Text(
                        text = "›",
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        fontSize = 18.sp
                    )
                }
                val isCurrent = index == pathSegments.lastIndex
                Text(
                    text = label,
                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = !isCurrent) { onFolderPathChange(path) }
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                )
            }
        }
    }
}

