package com.clix.player

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val GOOGLE_DRIVE_HELP = "https://developers.google.com/drive/api/guides/about-sdk"
private const val TELEGRAM_HELP = "https://core.telegram.org/tdlib"

private enum class IntegrationProvider(val rootName: String, val helpUrl: String) {
    GoogleDrive("Google Drive", GOOGLE_DRIVE_HELP),
    Telegram("Telegram", TELEGRAM_HELP)
}

@Composable
fun IntegrationsScreen(
    onBack: () -> Unit,
    showBackButton: Boolean = false,
    showHeader: Boolean = true
) {
    val context = LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences("clix_player_settings", Context.MODE_PRIVATE)
    }
    var selectedProviderName by rememberSaveable {
        mutableStateOf(prefs.getString("integration_last_provider", null))
    }
    var driveFolderPath by rememberSaveable {
        mutableStateOf(prefs.getString("integration_google_drive_last_folder", null))
    }
    var telegramFolderPath by rememberSaveable {
        mutableStateOf(prefs.getString("integration_telegram_last_folder", null))
    }
    val selectedProvider = IntegrationProvider.entries.firstOrNull { it.name == selectedProviderName }

    LaunchedEffect(selectedProviderName, driveFolderPath, telegramFolderPath) {
        prefs.edit()
            .putString("integration_last_provider", selectedProviderName)
            .putString("integration_google_drive_last_folder", driveFolderPath)
            .putString("integration_telegram_last_folder", telegramFolderPath)
            .apply()
    }

    BackHandler(enabled = selectedProvider != null) { selectedProviderName = null }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        if (showHeader) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showBackButton) {
                    IconButton(onClick = {
                        if (selectedProvider != null) selectedProviderName = null else onBack()
                    }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
                    }
                }
                Text(
                    selectedProvider?.rootName ?: "Integrations",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Icon(Icons.Default.Extension, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(8.dp))
        }

        if (selectedProvider == null) {
            Text(
                "Browse separate music sources without mixing them into your local library.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp
            )
            Spacer(Modifier.height(18.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    ProviderCard(
                        title = IntegrationProvider.GoogleDrive.rootName,
                        subtitle = "Account authorization is not configured yet",
                        icon = { Icon(Icons.Default.Cloud, null, tint = MaterialTheme.colorScheme.primary) },
                        onOpen = { selectedProviderName = IntegrationProvider.GoogleDrive.name },
                        onSetup = { openProviderGuide(context, IntegrationProvider.GoogleDrive) }
                    )
                }
                item {
                    ProviderCard(
                        title = IntegrationProvider.Telegram.rootName,
                        subtitle = "Telegram account authorization is not configured yet",
                        icon = { Icon(Icons.Default.Send, null, tint = MaterialTheme.colorScheme.primary) },
                        onOpen = { selectedProviderName = IntegrationProvider.Telegram.name },
                        onSetup = { openProviderGuide(context, IntegrationProvider.Telegram) }
                    )
                }
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.padding(16.dp)) {
                            Text("Separate music sources", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Each provider keeps its own root folder and remembers the last folder you visited. Remote account sign-in and file listing still need provider-specific setup.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        } else {
            val provider = selectedProvider
            val currentPath = when (provider) {
                IntegrationProvider.GoogleDrive -> driveFolderPath
                IntegrationProvider.Telegram -> telegramFolderPath
            }
            val updatePath: (String?) -> Unit = { path ->
                when (provider) {
                    IntegrationProvider.GoogleDrive -> driveFolderPath = path
                    IntegrationProvider.Telegram -> telegramFolderPath = path
                }
            }

            FolderBreadcrumbs(
                currentPath = currentPath,
                onFolderPathChange = updatePath,
                rootLabel = provider.rootName,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(
                    Modifier.fillMaxWidth().padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(42.dp))
                    Text(
                        currentPath?.substringAfterLast('/') ?: provider.rootName,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        if (currentPath == null) "This is the ${provider.rootName} root directory." else "You are inside ${provider.rootName}/$currentPath.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                    Text(
                        "No remote folders are available yet. Connect and authorize this provider before its account contents can be listed.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                    OutlinedButton(onClick = { openProviderGuide(context, provider) }) {
                        Text("Provider setup guide")
                    }
                }
            }
        }
    }
}

@Composable
private fun ProviderCard(
    title: String,
    subtitle: String,
    icon: @Composable () -> Unit,
    onOpen: () -> Unit,
    onSetup: () -> Unit
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(48.dp).clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = .12f)),
                    contentAlignment = Alignment.Center
                ) { icon() }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(3.dp))
                    Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onSetup, modifier = Modifier.weight(1f)) { Text("Setup guide") }
                Button(onClick = onOpen, modifier = Modifier.weight(1f)) { Text("Open folder") }
            }
        }
    }
}

private fun openProviderGuide(context: Context, provider: IntegrationProvider) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(provider.helpUrl)))
    }
}
