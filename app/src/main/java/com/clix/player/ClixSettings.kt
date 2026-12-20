package com.clix.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import android.content.BroadcastReceiver
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import org.json.JSONObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URL
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val ClixPalettes = linkedMapOf(
    "Red" to Color(0xFFF2303A),
    "Blue" to Color(0xFF0866F5),
    "Green" to Color(0xFF119B5B),
    "Purple" to Color(0xFF9226A8),
    "Orange" to Color(0xFFF58A00),
    "Pink" to Color(0xFFE33178),
    "Teal" to Color(0xFF00B89C),
    "Indigo" to Color(0xFF5146E8)
)

@Composable
fun ClixTheme(
    themeMode: String,
    themeColor: String = "Blue",
    content: @Composable () -> Unit
) {
    val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
    val dark = when (themeMode) { "Light" -> false; "Dark" -> true; else -> systemDark }
    val chosen = ClixPalettes[themeColor] ?: ClixPalettes.getValue("Blue")
    // Keep the user's explicit accent choice consistent on Android 12+ too;
    // wallpaper-derived Material You colours remain an optional separate choice.
    val context = LocalContext.current
    val targetScheme = if (themeColor == "Dynamic" && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (if (dark) androidx.compose.material3.dynamicDarkColorScheme(context) else androidx.compose.material3.dynamicLightColorScheme(context)).let { dynamic ->
            dynamic.copy(
                secondary = dynamic.primary,
                secondaryContainer = dynamic.primary.copy(alpha = 0.20f),
                onSecondaryContainer = dynamic.onSurface,
                background = if (dark) Color(0xFF101114) else Color(0xFFEEF3F8),
                surface = if (dark) Color(0xFF1D2028) else Color(0xFFF9FBFE),
                surfaceVariant = if (dark) Color(0xFF292D36) else Color(0xFFE1E8F0)
            )
        }
    } else if (dark) androidx.compose.material3.darkColorScheme(
        primary = chosen.copy(red = (chosen.red * .78f + .22f).coerceAtMost(1f), green = (chosen.green * .78f + .22f).coerceAtMost(1f), blue = (chosen.blue * .78f + .22f).coerceAtMost(1f)), onPrimary = Color.White, secondary = chosen, secondaryContainer = chosen.copy(alpha = 0.20f), onSecondaryContainer = Color.White,
        background = Color(0xFF101114), onBackground = Color(0xFFF4F5F7),
        surface = Color(0xFF1D2028), onSurface = Color(0xFFF4F5F7),
        surfaceVariant = Color(0xFF292D36), onSurfaceVariant = Color(0xFFB8BEC8)
    ) else androidx.compose.material3.lightColorScheme(
        primary = chosen.copy(red = chosen.red * .82f, green = chosen.green * .82f, blue = chosen.blue * .82f), onPrimary = Color.White, secondary = chosen, secondaryContainer = chosen.copy(alpha = 0.20f), onSecondaryContainer = Color(0xFF17191E),
        background = Color(0xFFEEF3F8), onBackground = Color(0xFF171B22),
        surface = Color(0xFFF9FBFE), onSurface = Color(0xFF171B22),
        surfaceVariant = Color(0xFFE1E8F0), onSurfaceVariant = Color(0xFF596575)
    )

    // Animate the actual Material colours instead of covering the app with a
    // bright/dark flash while the theme changes. This keeps the whole UI
    // visually synchronized during Light <-> Dark transitions.
    val primary by animateColorAsState(targetScheme.primary, tween(300), label = "ThemePrimary")
    val onPrimary by animateColorAsState(targetScheme.onPrimary, tween(300), label = "ThemeOnPrimary")
    val secondary by animateColorAsState(targetScheme.secondary, tween(300), label = "ThemeSecondary")
    val secondaryContainer by animateColorAsState(targetScheme.secondaryContainer, tween(300), label = "ThemeSecondaryContainer")
    val onSecondaryContainer by animateColorAsState(targetScheme.onSecondaryContainer, tween(300), label = "ThemeOnSecondaryContainer")
    val background by animateColorAsState(targetScheme.background, tween(300), label = "ThemeBackground")
    val onBackground by animateColorAsState(targetScheme.onBackground, tween(300), label = "ThemeOnBackground")
    val surface by animateColorAsState(targetScheme.surface, tween(300), label = "ThemeSurface")
    val onSurface by animateColorAsState(targetScheme.onSurface, tween(300), label = "ThemeOnSurface")
    val surfaceVariant by animateColorAsState(targetScheme.surfaceVariant, tween(300), label = "ThemeSurfaceVariant")
    val onSurfaceVariant by animateColorAsState(targetScheme.onSurfaceVariant, tween(300), label = "ThemeOnSurfaceVariant")
    val outline by animateColorAsState(targetScheme.outline, tween(300), label = "ThemeOutline")

    val animatedScheme = targetScheme.copy(
        primary = primary,
        onPrimary = onPrimary,
        secondary = secondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        background = background,
        onBackground = onBackground,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        outline = outline
    )

    androidx.compose.material3.MaterialTheme(colorScheme = animatedScheme) {
        androidx.compose.material3.Surface(
            modifier = Modifier.fillMaxSize(),
            color = animatedScheme.background,
            contentColor = animatedScheme.onBackground,
            content = content
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    themeMode: String,
    songs: List<Song>,
    availableFolders: List<String>,
    folderSongCounts: Map<String, Int>,
    excludedFolders: Set<String>,
    onExcludedFoldersChange: (Set<String>) -> Unit,
    onRefreshFolders: () -> Unit,
    selectedSetting: String?,
    onSelectedSettingChange: (String?) -> Unit,
    themeColor: String,
    iconMode: String,
    onThemeChange: (String) -> Unit,
    onThemeColorChange: (String) -> Unit,
    onIconChange: (String) -> Unit,
    onEqualizerClick: () -> Unit,
    onBluetoothClick: () -> Unit,
    onCreateBackup: (Boolean) -> Unit,
    onRestoreBackup: () -> Unit,
    onViewGithub: () -> Unit,
    onStar: () -> Unit,
    onHiFiChange: (Boolean) -> Unit,
    onPersistentShuffleChange: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    val isFdroidBuild = LocalContext.current.packageName.endsWith(".fdroid")
    var query by rememberSaveable { mutableStateOf("") }
    var showUnsupportedWallpaperDialog by rememberSaveable { mutableStateOf(false) }
    var showExcludedFolders by rememberSaveable { mutableStateOf(false) }
    var editedExcludedFolders by rememberSaveable { mutableStateOf(excludedFolders) }
    androidx.compose.runtime.LaunchedEffect(showExcludedFolders, excludedFolders) {
        if (showExcludedFolders) editedExcludedFolders = excludedFolders
    }
    BackHandler(enabled = selectedSetting != null) { onSelectedSettingChange(null) }

    val settings = listOf(
        Triple("Appearance", "Themes, app icon and visual style", "Choose light or dark mode, accent colour and launcher icon."),
        Triple("Playback", "Playback behaviour and audio output", "Configure playback behaviour and audio output."),
        Triple("Audio equalizer", "Sound effects and equalizer", "Adjust audio frequencies and sound output."),
        Triple("Backup & Restore", "Export and recover your personal data", "Back up playlists, preferences and metadata."),
        Triple("App Update", "Check for the latest version", "Check for updates and view release notes."),
        Triple("Device Capabilities", "Playback hardware and format compatibility", "View audio capabilities, local storage and generate a private diagnostic report."),
        Triple("About", "Clix Player information and repository", "Version, GitHub repository and acknowledgements.")
    )
    data class SettingsSearchResult(
        val title: String,
        val subtitle: String,
        val category: String,
        val searchText: String = "",
        val isOption: Boolean = false
    )
    val optionIndex = remember(isFdroidBuild) {
        listOf(
            SettingsSearchResult("Theme mode", "Choose Light, Dark or follow the system", "Appearance", "appearance light dark system theme mode", true),
            SettingsSearchResult("Accent colour", "Choose the app highlight colour", "Appearance", "appearance accent color colour palette primary", true),
            SettingsSearchResult("Use wallpaper system colour", "Use Android Material You wallpaper colours", "Appearance", "dynamic wallpaper material you colour", true),
            SettingsSearchResult("App icon", "Choose the launcher icon style", "Appearance", "launcher icon light dark", true),
            SettingsSearchResult("Excluded folders", "Choose folders and subfolders to leave out of your library", "Appearance", "exclude folders scanning library media store", true),
            SettingsSearchResult("Keep playing after closing", "Choose whether playback continues when the app closes", "Playback", "background notification stop close keep playing", true),
            SettingsSearchResult("Disable battery optimization", "Allow unrestricted background playback", "Playback", "battery background optimization unrestricted", true),
            SettingsSearchResult("Resume when headphones connect", "Resume after wired, USB or Bluetooth audio connects", "Playback", "headphones bluetooth wired usb resume auto play", true),
            SettingsSearchResult("Hi-Fi mode", "Prefer source fidelity and supported audio offload", "Playback", "hifi hi fi fidelity audio offload", true),
            SettingsSearchResult("Persistent shuffle", "Remember shuffle state after reopening the app", "Playback", "shuffle remember persistent", true),
            SettingsSearchResult("Show queue history", "Show recently played songs in Up Next", "Playback", "queue history recently played next up", true),
            SettingsSearchResult("Equalizer presets", "Choose, save and organize sound presets", "Audio equalizer", "preset flat rock pop jazz classical custom", true),
            SettingsSearchResult("Frequency graph", "Adjust frequency bands using the graph", "Audio equalizer", "graph curve frequency bands", true),
            SettingsSearchResult("Band sliders", "Adjust individual frequency bands", "Audio equalizer", "sliders frequency bands", true),
            SettingsSearchResult("Precision controls", "Fine-tune grouped frequency bands", "Audio equalizer", "precision bass low mids high mids treble", true),
            SettingsSearchResult("Original / Adjusted", "Compare original audio with your equalizer settings", "Audio equalizer", "original adjusted bypass comparison", true),
            SettingsSearchResult("Bass Boost", "Enable and adjust bass enhancement", "Audio equalizer", "bass boost low frequency", true),
            SettingsSearchResult("Virtualizer", "Enable supported virtual surround effect", "Audio equalizer", "virtualizer surround spatial", true),
            SettingsSearchResult("Loudness", "Enable and adjust loudness enhancement", "Audio equalizer", "loudness enhancer", true),
            SettingsSearchResult("Volume", "Adjust music stream volume", "Audio equalizer", "music volume system volume", true),
            SettingsSearchResult("Include local audio files", "Include music files in a local backup", "Backup & Restore", "backup music songs audio files", true),
            SettingsSearchResult("Create .clix backup", "Export playlists, preferences and metadata", "Backup & Restore", "export save backup", true),
            SettingsSearchResult("Restore .clix backup", "Recover data from a Clix Player backup", "Backup & Restore", "import restore recover", true),
            SettingsSearchResult("Check for updates", "Check for the latest app version", "App Update", "update latest version release", true),
            SettingsSearchResult("Download APK", "Download the latest app installer", "App Update", "install apk download", true),
            SettingsSearchResult("Audio capabilities", "View supported audio effects and formats", "Device Capabilities", "audio hardware codec format", true),
            SettingsSearchResult("Diagnostic report", "Generate a private device diagnostic report", "Device Capabilities", "diagnostics report device", true),
            SettingsSearchResult("GitHub repository", "Open the Clix Player source repository", "About", "github source code repository", true)
        ).filterNot { isFdroidBuild && it.title == "Download APK" }
    }
    val filtered = remember(query, settings, optionIndex) {
        if (query.isBlank()) settings.map { (title, subtitle, _) ->
            SettingsSearchResult(title, subtitle, title)
        } else {
            val categories = settings.mapNotNull { (title, subtitle, detail) ->
                if (title.contains(query, true) || subtitle.contains(query, true) || detail.contains(query, true)) {
                    SettingsSearchResult(title, subtitle, title)
                } else null
            }
            val options = optionIndex.filter { entry ->
                entry.title.contains(query, true) || entry.subtitle.contains(query, true) || entry.searchText.contains(query, true)
            }
            (categories + options).distinctBy { it.category + "|" + it.title }
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { if (selectedSetting != null) onSelectedSettingChange(null) else onBack() }, modifier = Modifier.size(44.dp)) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
            }
            Text(selectedSetting ?: "Settings", fontSize = 23.sp, color = MaterialTheme.colorScheme.onBackground, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
        }

        AnimatedContent(
            targetState = selectedSetting,
            transitionSpec = {
                if (targetState != null) {
                    (fadeIn(tween(220)) + slideInHorizontally(tween(320)) { it / 3 }) togetherWith
                        (fadeOut(tween(180)) + slideOutHorizontally(tween(280)) { -it / 5 })
                } else {
                    (fadeIn(tween(220)) + slideInHorizontally(tween(320)) { -it / 3 }) togetherWith
                        (fadeOut(tween(180)) + slideOutHorizontally(tween(280)) { it / 5 })
                }
            },
            modifier = Modifier.weight(1f),
            label = "SettingsSubmenuTransition"
        ) { setting ->
            if (setting == null) {
                Column(Modifier.fillMaxSize()) {
            androidx.compose.material3.OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                singleLine = true,
                placeholder = { Text("Search settings") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, contentDescription = "Clear search") } },
                shape = RoundedCornerShape(16.dp)
            )
            Spacer(Modifier.height(12.dp))
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                if (filtered.isEmpty()) {
                    Text("No settings found", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(18.dp))
                } else filtered.forEach { result ->
                    val title = result.title
                    val subtitle = if (result.isOption) "${result.category} · ${result.subtitle}" else result.subtitle
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable {
                            if (result.category == "Audio equalizer") onEqualizerClick()
                            else onSelectedSettingChange(result.category)
                        },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 17.dp), verticalAlignment = Alignment.CenterVertically) {
                            val settingsIconShape = RoundedCornerShape(18.dp)
                            Box(Modifier.size(52.dp).clip(settingsIconShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)), contentAlignment = Alignment.Center) {
                                val iconRes = when (result.category) {
                                    "Appearance" -> R.drawable.appearance_icon
                                    "Playback" -> R.drawable.playback_icon
                                    "Audio equalizer" -> R.drawable.audio_equalizer_icon
                                    "Backup & Restore" -> R.drawable.backup_restore_icon
                                    "App Update" -> R.drawable.app_update_icon
                                    "Device Capabilities" -> R.drawable.device_capabilities_icon
                                    else -> R.drawable.about_icon
                                }
                                androidx.compose.foundation.Image(
                                    painter = painterResource(iconRes),
                                    contentDescription = null,
                                    modifier = Modifier.size(31.dp),
                                    contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                                    colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.primary)
                                )
                            }
                            Spacer(Modifier.width(16.dp))
                            Column(Modifier.weight(1f)) {
                                HighlightedSettingText(title, query, 17.sp, MaterialTheme.colorScheme.onSurface)
                                Spacer(Modifier.height(3.dp))
                                HighlightedSettingText(subtitle, query, 13.sp, MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 25.sp)
                        }
                    }
                }
            }
            }
            } else {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    when (setting) {
                    "Appearance" -> {
                        var showThemeMenu by rememberSaveable { mutableStateOf(false) }
                        var showIconMenu by rememberSaveable { mutableStateOf(false) }
                        Text("Theme", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                        ThemeModeCard(themeMode = themeMode, onClick = { showThemeMenu = true })
                        Spacer(Modifier.height(10.dp))
                        Text("Accent colour", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                        Text("Used for selected controls and highlights throughout Clix Player.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        ThemePalette(selected = themeColor, onSelect = onThemeColorChange)
                        val supportsWallpaperColors = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                        val wallpaperColorsEnabled = supportsWallpaperColors && themeColor == "Dynamic"
                        Row(
                            Modifier.fillMaxWidth()
                                .then(if (supportsWallpaperColors) Modifier else Modifier.clickable { showUnsupportedWallpaperDialog = true })
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "Use wallpaper system colour",
                                    color = if (supportsWallpaperColors) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                    fontSize = 15.sp
                                )
                                Text(
                                    "Follow Android's Material You wallpaper colours.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (supportsWallpaperColors) 1f else 0.65f),
                                    fontSize = 12.sp
                                )
                            }
                            Switch(
                                checked = wallpaperColorsEnabled,
                                enabled = supportsWallpaperColors,
                                onCheckedChange = { enabled -> onThemeColorChange(if (enabled) "Dynamic" else "ManualRestore") }
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("App icon", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { showIconMenu = true },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(if (iconMode == "Dark") "Dark icon" else "Light icon (default)", color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp)
                                    Text("Choose the launcher icon style.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                                }
                                Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 25.sp)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("Library scanning", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { editedExcludedFolders = excludedFolders; showExcludedFolders = true },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Excluded folders", color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp)
                                    Text("Choose folders and subfolders to leave out of your library.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                                    Text("${excludedFolders.size} excluded", color = MaterialTheme.colorScheme.primary, fontSize = 11.sp)
                                }
                                Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 25.sp)
                            }
                        }
                        if (showExcludedFolders) {
                            androidx.compose.ui.window.Dialog(onDismissRequest = { showExcludedFolders = false }) {
                                androidx.compose.material3.Surface(
                                    modifier = Modifier.fillMaxWidth().fillMaxHeight(.92f),
                                    shape = RoundedCornerShape(24.dp),
                                    color = MaterialTheme.colorScheme.background
                                ) {
                                    ExcludedFoldersPickerPage(
                                        folders = availableFolders,
                                        folderSongCounts = folderSongCounts,
                                        excludedFolders = editedExcludedFolders,
                                        onToggle = { folder, checked ->
                                            editedExcludedFolders = if (checked) editedExcludedFolders + folder else editedExcludedFolders - folder
                                        },
                                        onClose = { showExcludedFolders = false },
                                        onDone = {
                                            onExcludedFoldersChange(editedExcludedFolders)
                                            showExcludedFolders = false
                                        },
                                        onRefresh = onRefreshFolders,
                                        title = "Excluded folders"
                                    )
                                }
                            }
                        }
                        if (showThemeMenu) {
                            ModalBottomSheet(onDismissRequest = { showThemeMenu = false }, containerColor = MaterialTheme.colorScheme.surface) {
                                Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Theme", color = MaterialTheme.colorScheme.onSurface, fontSize = 23.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                                    listOf("System" to "System default", "Light" to "Light mode", "Dark" to "Dark mode").forEach { (value, label) ->
                                        Row(
                                            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(if (themeMode == value) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color.Transparent).clickable { onThemeChange(value); showThemeMenu = false }.padding(horizontal = 18.dp, vertical = 16.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(label, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f), fontSize = 17.sp)
                                            if (themeMode == value) androidx.compose.foundation.Image(painterResource(R.drawable.clix_tick_mark), contentDescription = "Selected", modifier = Modifier.size(23.dp), colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(MaterialTheme.colorScheme.primary))
                                        }
                                    }
                                    Spacer(Modifier.height(18.dp))
                                }
                            }
                        }
                        if (showIconMenu) {
                            ModalBottomSheet(onDismissRequest = { showIconMenu = false }, containerColor = MaterialTheme.colorScheme.surface) {
                                Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("App icon", color = MaterialTheme.colorScheme.onSurface, fontSize = 23.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                                    listOf("Light" to "Light icon (default)", "Dark" to "Dark icon").forEach { (value, label) ->
                                        Row(
                                            Modifier.fillMaxWidth()
                                                .clip(RoundedCornerShape(24.dp))
                                                .background(if (iconMode == value) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color.Transparent)
                                                .clickable { onIconChange(value); showIconMenu = false }
                                                .padding(horizontal = 18.dp, vertical = 16.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            val iconPreviewRes = if (value == "Dark") {
                                                R.mipmap.ic_launcher_dark
                                            } else {
                                                R.mipmap.ic_launcher_light
                                            }
                                            androidx.compose.foundation.Image(
                                                painter = painterResource(iconPreviewRes),
                                                contentDescription = "$value app icon preview",
                                                modifier = Modifier.size(42.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp)),
                                                contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                            )
                                            Spacer(Modifier.width(12.dp))
                                            Text(label, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f), fontSize = 17.sp)
                                            if (iconMode == value) androidx.compose.foundation.Image(painterResource(R.drawable.clix_tick_mark), contentDescription = "Selected", modifier = Modifier.size(23.dp), colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(MaterialTheme.colorScheme.primary))
                                        }
                                    }
                                    Spacer(Modifier.height(18.dp))
                                }
                            }
                        }
                    }
                    "Playback" -> {
                        val context = LocalContext.current
                        val prefs = remember { context.getSharedPreferences("clix_player_settings", Context.MODE_PRIVATE) }
                        var keepPlaying by rememberSaveable { mutableStateOf(prefs.getBoolean("keep_playing_after_close", true)) }
                        var persistentShuffle by rememberSaveable { mutableStateOf(prefs.getBoolean("persistent_shuffle", false)) }
                        var resumeHeadphones by rememberSaveable { mutableStateOf(prefs.getBoolean("resume_on_headphones", false)) }
                        var hiFi by rememberSaveable { mutableStateOf(prefs.getBoolean("hi_fi_mode", false)) }
                        var showQueueHistory by rememberSaveable { mutableStateOf(prefs.getBoolean("show_queue_history", false)) }
                        var showKeepPlayingMenu by rememberSaveable { mutableStateOf(false) }
                        val powerManager = remember { context.getSystemService(Context.POWER_SERVICE) as PowerManager }
                        var batteryOptimized by remember { mutableStateOf(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) !powerManager.isIgnoringBatteryOptimizations(context.packageName) else false) }
                        Text("Playback", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                        PlaybackChoiceCard(
                            title = "Keep playing after closing",
                            subtitle = if (keepPlaying) "Playback continues after Clix Player is closed." else "Closing Clix Player stops playback and removes its media session.",
                            selectedLabel = if (keepPlaying) "Keep playing" else "Stop on close",
                            onClick = { showKeepPlayingMenu = true }
                        )
                        Spacer(Modifier.height(2.dp))
                        Card(Modifier.fillMaxWidth().clickable {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                try {
                                    context.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}")))
                                } catch (_: Exception) {
                                    context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                                }
                            }
                        }, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp)) {
                            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                                Text("Disable battery optimization", color = MaterialTheme.colorScheme.onSurface, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
                                Spacer(Modifier.height(3.dp))
                                Text(if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) "Not required on this Android version." else if (batteryOptimized) "Allow unrestricted background playback and media notifications." else "Battery optimization is already disabled for Clix Player.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            }
                        }
                        SwitchSettingCard("Resume when headphones connect", "Resume playback after a wired, USB or Bluetooth audio device is connected.", resumeHeadphones) {
                            resumeHeadphones = it
                            prefs.edit().putBoolean("resume_on_headphones", it).apply()
                        }
                        SwitchSettingCard("Hi-Fi mode", "Prefer source fidelity and device audio offload when supported; it cannot improve a low-quality source file.", hiFi) {
                            hiFi = it
                            prefs.edit().putBoolean("hi_fi_mode", it).apply()
                            onHiFiChange(it)
                        }
                        SwitchSettingCard("Persistent shuffle", "Remember the player's shuffle state after Clix Player is closed and reopened.", persistentShuffle) {
                            persistentShuffle = it
                            prefs.edit().putBoolean("persistent_shuffle", it).apply()
                            onPersistentShuffleChange(it)
                        }
                        SwitchSettingCard("Show queue history", "Keep a short list of recently played songs available from Up Next.", showQueueHistory) {
                            showQueueHistory = it
                            prefs.edit().putBoolean("show_queue_history", it).apply()
                        }
                        if (showKeepPlayingMenu) {
                            ModalBottomSheet(onDismissRequest = { showKeepPlayingMenu = false }, containerColor = MaterialTheme.colorScheme.surface) {
                                Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Keep playing after closing", color = MaterialTheme.colorScheme.onSurface, fontSize = 23.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                                    listOf(true to "Keep playing", false to "Stop when closed").forEach { (value, label) ->
                                        Row(
                                            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(if (keepPlaying == value) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color.Transparent).clickable {
                                                keepPlaying = value
                                                prefs.edit().putBoolean("keep_playing_after_close", value).apply()
                                                showKeepPlayingMenu = false
                                            }.padding(horizontal = 18.dp, vertical = 16.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(label, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f), fontSize = 17.sp)
                                            if (keepPlaying == value) androidx.compose.foundation.Image(painterResource(R.drawable.clix_tick_mark), contentDescription = "Selected", modifier = Modifier.size(23.dp), colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(MaterialTheme.colorScheme.primary))
                                        }
                                    }
                                    Spacer(Modifier.height(18.dp))
                                }
                            }
                        }
                    }
                    "Audio equalizer" -> Unit
                    "Backup & Restore" -> BackupSettings(onCreateBackup = onCreateBackup, onRestoreBackup = onRestoreBackup)
                    "App Update" -> AppUpdateSettings()
                    "Device Capabilities" -> DeviceCapabilitiesContent(songs = songs)
                    "About" -> AboutSettings(onViewGithub = onViewGithub, onStar = onStar)
                }
            }
        }
    }
    }
    if (showUnsupportedWallpaperDialog) {
        AlertDialog(
            onDismissRequest = { showUnsupportedWallpaperDialog = false },
            text = {
                Text("Your current version is unsupported. This is only available for devices running Android 12 or newer")
            },
            confirmButton = {
                Button(
                    onClick = { showUnsupportedWallpaperDialog = false },
                    shape = RoundedCornerShape(50.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White
                    )
                ) {
                    Text("Okay", color = Color.White)
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
            textContentColor = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun HighlightedSettingText(value: String, query: String, size: androidx.compose.ui.unit.TextUnit, color: Color) {
    val highlightColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
    val annotated = remember(value, query, color, highlightColor) {
        buildAnnotatedString {
            if (query.isBlank()) append(value) else {
                var cursor = 0
                val needle = query.trim()
                while (cursor < value.length) {
                    val found = value.indexOf(needle, cursor, ignoreCase = true)
                    if (found < 0) { append(value.substring(cursor)); break }
                    append(value.substring(cursor, found))
                    withStyle(SpanStyle(background = highlightColor, color = color)) {
                        append(value.substring(found, found + needle.length))
                    }
                    cursor = found + needle.length
                }
            }
        }
    }
    Text(annotated, color = color, fontSize = size, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
}

@Composable
private fun AboutSettings(onViewGithub: () -> Unit, onStar: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Clix Player", fontSize = 24.sp, color = MaterialTheme.colorScheme.onSurface, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
        Text("Your music, your way.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Card(Modifier.fillMaxWidth().clickable(onClick = onViewGithub), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("View on GitHub", color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                Text("Open", color = MaterialTheme.colorScheme.primary)
            }
        }
        Card(Modifier.fillMaxWidth().clickable(onClick = onStar), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Text("Consider starring my repository to help me out", color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(16.dp))
        }
        Spacer(Modifier.height(22.dp))
        Text(
            text = "Privacy Policy",
            color = MaterialTheme.colorScheme.primary,
            fontSize = 13.sp,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .clickable {
                    uriHandler.openUri("https://clixplayer.pages.dev/privacy-policy")
                }
                .padding(vertical = 4.dp)
        )
        Text("© yellowhicmd 2026", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
    }
}

@Composable
private fun BackupSettings(
    onCreateBackup: (Boolean) -> Unit,
    onRestoreBackup: () -> Unit
) {
    var includeAudio by remember { mutableStateOf(false) }
    Text("Local backup", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
    Spacer(Modifier.height(6.dp))
    Text(
        "Create a portable Clix Player backup containing playlists, preferences and metadata. Audio files are optional because they can make a backup very large.",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 12.sp
    )
    Spacer(Modifier.height(12.dp))
    Row(Modifier.fillMaxWidth().clickable { includeAudio = !includeAudio }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Include local audio files", color = MaterialTheme.colorScheme.onBackground, fontSize = 15.sp)
            Text(if (includeAudio) "Backup may be large." else "Recommended: keep audio files out of the backup.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        }
        androidx.compose.material3.Switch(checked = includeAudio, onCheckedChange = { includeAudio = it })
    }
    Spacer(Modifier.height(10.dp))
    Button(onClick = { onCreateBackup(includeAudio) }, modifier = Modifier.fillMaxWidth()) { Text("Create .clix backup") }
    Spacer(Modifier.height(8.dp))
    OutlinedButton(onClick = onRestoreBackup, modifier = Modifier.fillMaxWidth()) { Text("Restore .clix backup") }
    Spacer(Modifier.height(14.dp))
    Text(
        "Private account credentials are never written into the backup file. Cloud backup can be added later using the same format.",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 11.sp
    )
}

@Composable
private fun ThemeModeCard(themeMode: String, onClick: () -> Unit) {
    val label = when (themeMode) { "Dark" -> "Dark Mode"; "Light" -> "Light Mode"; else -> "System Default" }
    Card(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp)
    ) {
        Box(Modifier.fillMaxWidth().padding(16.dp)) {
            Column(Modifier.padding(bottom = 26.dp)) {
                Text("Theme mode", color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
                Text("Choose how Clix Player follows light and dark appearance.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
            Box(
                Modifier.align(Alignment.BottomStart)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .padding(horizontal = 11.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(label, color = MaterialTheme.colorScheme.onSecondaryContainer, fontSize = 11.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, lineHeight = 14.sp)
            }
        }
    }
}

@Composable
private fun PlaybackChoiceCard(title: String, subtitle: String, selectedLabel: String, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp)) {
        Box(Modifier.fillMaxWidth().padding(16.dp)) {
            Column(Modifier.padding(bottom = 26.dp)) {
                Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
                Spacer(Modifier.height(3.dp))
                Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
            Box(
                Modifier.align(Alignment.BottomStart)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .padding(horizontal = 11.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(selectedLabel, color = MaterialTheme.colorScheme.onSecondaryContainer, fontSize = 11.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, lineHeight = 14.sp)
            }
        }
    }
}

@Composable
private fun SwitchSettingCard(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
                Spacer(Modifier.height(3.dp))
                Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
            Spacer(Modifier.width(10.dp))
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
private fun ThemePalette(selected: String, onSelect: (String) -> Unit) {
    val names = listOf("Red", "Blue", "Green", "Purple", "Orange", "Pink", "Teal", "Indigo")
    Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
        names.chunked(4).forEach { rowNames ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                rowNames.forEach { name ->
                    val color = ClixPalettes.getValue(name)
                    val isSelected = selected == name
                    val cornerRadius by animateDpAsState(
                        targetValue = if (isSelected) 10.dp else 40.dp,
                        animationSpec = tween(durationMillis = 240),
                        label = "ThemeSwatchShape"
                    )
                    Box(
                        modifier = Modifier.weight(1f).aspectRatio(1f).padding(5.dp)
                            .clip(RoundedCornerShape(cornerRadius))
                            .background(color)
                            .clickable { onSelect(name) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            androidx.compose.foundation.Image(painterResource(R.drawable.clix_tick_mark), contentDescription = "Selected", modifier = Modifier.size(27.dp), colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(Color.White))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppUpdateSettings() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    val isFdroidBuild = remember(context) { context.packageName.endsWith(".fdroid") }
    var status by remember(isFdroidBuild) {
        mutableStateOf(
            if (isFdroidBuild) "Updates are delivered through the F-Droid client."
            else "Check GitHub for the latest Clix Player release."
        )
    }
    var version by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var apkUrl by remember { mutableStateOf("") }
    var downloadedId by remember { mutableStateOf<Long?>(null) }
    val currentVersion = remember {
        try { context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "Unknown" } catch (_: Exception) { "Unknown" }
    }
    DisposableEffect(context, downloadedId) {
        val id = downloadedId
        if (id == null) {
            onDispose { }
        } else {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L) != id) return
                val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                val apkUri = manager.getUriForDownloadedFile(id) ?: run { status = "APK download failed. Please try again."; return }
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
                        status = "Allow Clix Player to install unknown apps. After enabling it, open the downloaded APK from Downloads."
                        context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        return
                    }
                    val install = Intent(Intent.ACTION_VIEW).setDataAndType(apkUri, "application/vnd.android.package-archive")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    context.startActivity(install)
                } catch (_: Exception) {
                    status = "The APK downloaded, but Android could not open the installer. Open it from Downloads."
                }
            }
        }
        val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        if (Build.VERSION.SDK_INT >= 33) context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED) else @Suppress("DEPRECATION") context.registerReceiver(receiver, filter)
        onDispose { try { context.unregisterReceiver(receiver) } catch (_: Exception) { } }
        }
    }
    Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
        Text("Clix Player updates", color = MaterialTheme.colorScheme.onSurface, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, fontSize = 17.sp)
        Text("Installed version: $currentVersion", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        if (version.isNotBlank()) Text("Latest release: $version", color = MaterialTheme.colorScheme.primary, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
        Text(status, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        if (notes.isNotBlank()) Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.padding(12.dp)) {
                Text("What's new", color = MaterialTheme.colorScheme.onSurface, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Text(notes, color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp)
            }
        }
        if (isFdroidBuild) {
            Text(
                "Open F-Droid to check for and install Clix Player updates.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp
            )
        } else Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                checking = true; status = "Checking GitHub Releases…"
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        try {
                            val connection = URL("https://api.github.com/repos/yellowhicmd/ClixPlayer/releases/latest").openConnection() as java.net.HttpURLConnection
                            connection.connectTimeout = 12000; connection.readTimeout = 12000
                            connection.setRequestProperty("Accept", "application/vnd.github+json")
                            connection.setRequestProperty("User-Agent", "ClixPlayer-Android")
                            val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                            val tag = json.optString("tag_name", "").ifBlank { json.optString("name", "Latest") }
                            val body = json.optString("body", "No release notes were provided.")
                            val assets = json.optJSONArray("assets")
                            var url = ""
                            if (assets != null) for (i in 0 until assets.length()) {
                                val asset = assets.getJSONObject(i)
                                if (asset.optString("name").endsWith(".apk", true)) { url = asset.optString("browser_download_url"); break }
                            }
                            Triple(tag, body, url)
                        } catch (e: Exception) { null }
                    }
                    checking = false
                    if (result == null) status = "Couldn't reach GitHub. Check your connection and try again."
                    else {
                        version = result.first; notes = result.second; apkUrl = result.third
                        val normalized = version.removePrefix("v")
                        status = if (normalized == currentVersion.removePrefix("v")) "You're already using the latest release." else if (apkUrl.isBlank()) "Release found, but it has no APK asset attached." else "A release is available. Download the APK to update."
                    }
                }
            }, enabled = !checking) { if (checking) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Text("Check for updates") }
            if (apkUrl.isNotBlank() && version.removePrefix("v") != currentVersion.removePrefix("v")) {
                OutlinedButton(onClick = {
                    try {
                        val request = DownloadManager.Request(Uri.parse(apkUrl))
                            .setTitle("Clix Player $version")
                            .setDescription("Downloading update from GitHub Releases")
                            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "ClixPlayer-${version.replace(Regex("[^A-Za-z0-9._-]"), "_")}.apk")
                        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                        downloadedId = manager.enqueue(request)
                        status = "Download started. The Android installer will open when the APK finishes downloading. Android may ask you to allow installs from this source."
                    } catch (_: Exception) { status = "Couldn't start the APK download." }
                }) { Text("Download APK") }
            }
        }
        if (!isFdroidBuild) {
            Text("Updates are sourced from github.com/yellowhicmd/ClixPlayer/releases. Android controls the final installation permission.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
        }
    }
}

@Composable
private fun SettingsChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onBackground, fontSize = 15.sp)
        RadioButton(selected = selected, onClick = onClick)
    }
}

