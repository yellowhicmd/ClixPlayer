package com.clix.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ClixFirstLaunchFlow(
    themeMode: String,
    hasMediaPermission: Boolean,
    availableFolders: List<String>,
    initialExcludedFolders: Set<String>,
    backupStatus: String?,
    batteryOptimizationExempt: Boolean,
    folderSongCounts: Map<String, Int> = emptyMap(),
    onRequestMediaPermission: () -> Unit,
    onImportBackup: () -> Unit,
    onOpenRepository: () -> Unit,
    onThemeChange: (String) -> Unit,
    onExcludedFoldersChange: (Set<String>) -> Unit,
    onRefreshFolders: () -> Unit = {},
    onOpenBatterySettings: () -> Unit,
    onComplete: () -> Unit
) {
    var page by rememberSaveable { mutableStateOf(0) }
    var showFolderPicker by rememberSaveable { mutableStateOf(false) }
    var excludedFolders by rememberSaveable { mutableStateOf(initialExcludedFolders) }
    var selectedTheme by rememberSaveable { mutableStateOf(themeMode) }

    LaunchedEffect(initialExcludedFolders) { excludedFolders = initialExcludedFolders }
    LaunchedEffect(themeMode) { selectedTheme = themeMode }
    LaunchedEffect(hasMediaPermission) {
        if (hasMediaPermission && page == 2) page = 3
    }

    BackHandler(enabled = showFolderPicker || page > 0) {
        if (showFolderPicker) showFolderPicker = false else page--
    }

    val animatedPage = if (showFolderPicker) 8 else page
    AnimatedContent(
        targetState = animatedPage,
        modifier = Modifier.fillMaxSize(),
        transitionSpec = {
            if (targetState > initialState) {
                (slideInHorizontally(tween(430)) { it / 3 } + fadeIn(tween(320))) togetherWith
                    (slideOutHorizontally(tween(380)) { -it / 4 } + fadeOut(tween(280)))
            } else {
                (slideInHorizontally(tween(430)) { -it / 3 } + fadeIn(tween(320))) togetherWith
                    (slideOutHorizontally(tween(380)) { it / 4 } + fadeOut(tween(280)))
            }
        },
        label = "clix_first_launch_transition"
    ) { target ->
        when (target) {
            0 -> WelcomePage(onContinue = { page = 1 })
            1 -> StarRepositoryPage(
                onStar = onOpenRepository,
                onBack = { page = 0 },
                onContinue = { page = 2 }
            )
            2 -> SetupStepPage(
                step = 1,
                title = "Media Permission",
                description = "Clix Player needs access to your audio files to build your music library.",
                art = StepArt.Music,
                skipLabel = "Skip / Not now",
                onSkip = { page = 3 },
                primaryLabel = if (hasMediaPermission) "Permission Granted" else "Grant Media Permission",
                primaryEnabled = !hasMediaPermission,
                onPrimary = onRequestMediaPermission,
                onBack = { page = 1 },
                onNext = { page = 3 }
            )
            3 -> SetupStepPage(
                step = 2,
                title = "Do you have a backup?",
                description = "Restore your playlists, preferences and music from an existing .clix backup. You can also do this later in Settings.",
                art = StepArt.Backup,
                skipLabel = "Skip / Not now",
                onSkip = { page = 4 },
                primaryLabel = "Import backup",
                onPrimary = onImportBackup,
                onBack = { page = 2 },
                onNext = { page = 4 },
                status = backupStatus
            )
            4 -> SetupStepPage(
                step = 3,
                title = "Excluded folders",
                description = "All folders are scanned by default. Pick any locations you want to ignore when building your library.",
                art = StepArt.Folders,
                skipLabel = "Skip / Not now",
                onSkip = { onExcludedFoldersChange(excludedFolders); page = 5 },
                primaryLabel = "Choose folders to ignore",
                onPrimary = { showFolderPicker = true },
                onBack = { page = 3 },
                onNext = { onExcludedFoldersChange(excludedFolders); page = 5 }
            )
            5 -> ThemeStepPage(
                selectedTheme = selectedTheme,
                onThemeSelected = { selectedTheme = it; onThemeChange(it) },
                onBack = { page = 4 },
                onNext = { page = 6 }
            )
            6 -> SetupStepPage(
                step = 5,
                title = "Battery Optimization",
                description = "Some Android devices aggressively kill background apps. Disable battery optimization for Clix Player to prevent unexpected playback interruptions.",
                art = StepArt.Battery,
                skipLabel = "Skip / Not now",
                onSkip = { page = 7 },
                primaryLabel = if (batteryOptimizationExempt) "Optimization Disabled" else "Disable Optimization",
                primaryEnabled = !batteryOptimizationExempt,
                onPrimary = onOpenBatterySettings,
                onBack = { page = 5 },
                onNext = { page = 7 }
            )
            7 -> FinishPage(onBack = { page = 6 }, onFinish = onComplete)
            else -> ExcludedFoldersPickerPage(
                folders = availableFolders,
                folderSongCounts = folderSongCounts,
                excludedFolders = excludedFolders,
                onToggle = { folder, checked ->
                    excludedFolders = if (checked) excludedFolders + folder else excludedFolders - folder
                },
                onClose = { showFolderPicker = false },
                onDone = {
                    onExcludedFoldersChange(excludedFolders)
                    showFolderPicker = false
                },
                onRefresh = onRefreshFolders
            )
        }
    }
}

private enum class StepArt { Music, Backup, Folders, Battery }

@Composable
private fun WelcomePage(onContinue: () -> Unit) {
    val infinite = rememberInfiniteTransition(label = "welcome_shapes")
    val circleOne by infinite.animateFloat(0f, 360f, infiniteRepeatable(tween(12500, easing = LinearEasing), RepeatMode.Restart), label = "welcome_circle_one")
    val circleTwo by infinite.animateFloat(360f, 0f, infiniteRepeatable(tween(17000, easing = LinearEasing), RepeatMode.Restart), label = "welcome_circle_two")
    val squareOne by infinite.animateFloat(0f, 360f, infiniteRepeatable(tween(9500, easing = LinearEasing), RepeatMode.Restart), label = "welcome_square_one")
    val squareTwo by infinite.animateFloat(360f, 0f, infiniteRepeatable(tween(14500, easing = LinearEasing), RepeatMode.Restart), label = "welcome_square_two")
    val accent = MaterialTheme.colorScheme.primary
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Canvas(Modifier.fillMaxSize()) {
            val unit = size.minDimension
            val circleOneCenter = Offset(size.width * .14f, size.height * .22f)
            val circleTwoCenter = Offset(size.width * .86f, size.height * .29f)
            val squareOneCenter = Offset(size.width * .18f, size.height * .72f)
            val squareTwoCenter = Offset(size.width * .82f, size.height * .75f)
            rotate(circleOne, pivot = circleOneCenter) {
                drawCircle(accent.copy(alpha = .38f), unit * .075f, circleOneCenter, style = Stroke(3.dp.toPx()))
            }
            rotate(circleTwo, pivot = circleTwoCenter) {
                drawCircle(accent.copy(alpha = .23f), unit * .105f, circleTwoCenter, style = Stroke(2.dp.toPx()))
            }
            rotate(squareOne, pivot = squareOneCenter) {
                drawRoundRect(accent.copy(alpha = .30f), topLeft = squareOneCenter - Offset(12.dp.toPx(), 12.dp.toPx()), size = androidx.compose.ui.geometry.Size(24.dp.toPx(), 24.dp.toPx()), cornerRadius = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx()))
            }
            rotate(squareTwo, pivot = squareTwoCenter) {
                drawRoundRect(accent.copy(alpha = .36f), topLeft = squareTwoCenter - Offset(16.dp.toPx(), 16.dp.toPx()), size = androidx.compose.ui.geometry.Size(32.dp.toPx(), 32.dp.toPx()), cornerRadius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()), style = Stroke(2.dp.toPx()))
            }
        }
        Column(
            Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(1f))
            Surface(color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = .9f), shape = RoundedCornerShape(26.dp), modifier = Modifier.size(82.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.MusicNote, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(42.dp))
                }
            }
            Spacer(Modifier.height(28.dp))
            Text("Clix Player", fontSize = 36.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onBackground)
            Spacer(Modifier.height(10.dp))
            Text("Your music. Your space.", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            Spacer(Modifier.height(12.dp))
            Text("Let's get everything ready for you.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            Spacer(Modifier.weight(1f))
            Button(onClick = onContinue, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(28.dp)) {
                Text("Let's Go!", fontWeight = FontWeight.SemiBold)
                Icon(Icons.Default.ArrowForward, null, modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}

@Composable
private fun StarRepositoryPage(onStar: () -> Unit, onBack: () -> Unit, onContinue: () -> Unit) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
            Spacer(Modifier.weight(1f))
            Text("CLIX PLAYER", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 2.sp)
        }
        Spacer(Modifier.weight(1f))
        StepArtwork(StepArt.Backup)
        Spacer(Modifier.height(28.dp))
        Text("A quick favour", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Text("If you like my projects, consider starring my repository", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))
        OutlinedButton(onClick = onStar, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(28.dp)) {
            Icon(Icons.Default.Star, null, modifier = Modifier.padding(end = 8.dp))
            Text("Star on GitHub")
        }
        Spacer(Modifier.height(12.dp))
        Button(onClick = onContinue, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(28.dp)) { Text("Continue") }
    }
}

@Composable
private fun SetupStepPage(
    step: Int,
    title: String,
    description: String,
    art: StepArt,
    skipLabel: String,
    onSkip: () -> Unit,
    primaryLabel: String,
    primaryEnabled: Boolean = true,
    onPrimary: () -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit,
    status: String? = null
) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 18.dp, vertical = 20.dp)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
            Spacer(Modifier.height(8.dp))
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            if (!status.isNullOrBlank()) {
                Text(status, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(4.dp))
            }
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                StepArtwork(art)
            }
            TextButton(onClick = onSkip, modifier = Modifier.align(Alignment.Start).height(34.dp)) {
                Text(skipLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Button(
                onClick = onPrimary,
                enabled = primaryEnabled,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(28.dp)
            ) { Text(primaryLabel, fontWeight = FontWeight.SemiBold) }
        }
        SetupFooter(step = step, onBack = onBack, onNext = onNext)
    }
}

@Composable
private fun ThemeStepPage(
    selectedTheme: String,
    onThemeSelected: (String) -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit
) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 18.dp, vertical = 20.dp)) {
            Text("App Theme", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text("Pick the look you want before you start exploring your music library.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(22.dp))
            ThemeOption(
                title = "Dark",
                description = "The default Clix Player dark look.",
                symbol = "◐",
                selected = selectedTheme == "Dark",
                recommended = true,
                onClick = { onThemeSelected("Dark") }
            )
            Spacer(Modifier.height(10.dp))
            ThemeOption(
                title = "Light",
                description = "A brighter look across the app.",
                symbol = "☼",
                selected = selectedTheme == "Light",
                onClick = { onThemeSelected("Light") }
            )
            Spacer(Modifier.height(10.dp))
            ThemeOption(
                title = "Follow system",
                description = "Match your phone's current appearance setting.",
                symbol = "▣",
                selected = selectedTheme == "System" || selectedTheme == "Follow system",
                onClick = { onThemeSelected("System") }
            )
            Spacer(Modifier.height(10.dp))
            Text("You can change this later in Settings > Appearance > App Theme.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        SetupFooter(step = 4, onBack = onBack, onNext = onNext)
    }
}

@Composable
private fun ThemeOption(
    title: String,
    description: String,
    symbol: String,
    selected: Boolean,
    recommended: Boolean = false,
    onClick: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    Surface(
        color = if (selected) primary.copy(alpha = .20f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .52f),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(color = if (selected) primary else MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(12.dp), modifier = Modifier.size(38.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Text(symbol, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, fontWeight = FontWeight.SemiBold)
                    if (recommended) {
                        Spacer(Modifier.size(7.dp))
                        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(10.dp)) {
                            Text("Recommended", modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(description, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (selected) Icon(Icons.Default.CheckCircle, null, tint = primary, modifier = Modifier.size(20.dp))
            else RadioButton(selected = false, onClick = onClick)
        }
    }
}

@Composable
private fun SetupFooter(step: Int, onBack: () -> Unit, onNext: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(58.dp).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .55f)).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) {
            Icon(Icons.Default.ArrowBack, contentDescription = "Previous step", tint = MaterialTheme.colorScheme.onSurface)
        }
        Spacer(Modifier.weight(1f))
        Text("Step $step of 6", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
        Spacer(Modifier.weight(1f))
        Surface(color = MaterialTheme.colorScheme.primary, shape = CircleShape, modifier = Modifier.size(40.dp).clickable(onClick = onNext)) {
            Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.ArrowForward, contentDescription = "Next step", tint = MaterialTheme.colorScheme.onPrimary) }
        }
    }
}

@Composable
private fun FinishPage(onBack: () -> Unit, onFinish: () -> Unit) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            FinishArtwork()
            Column(Modifier.align(Alignment.Center).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("All Set!", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(8.dp))
                Text("You're ready to enjoy your music.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        }
        Row(Modifier.fillMaxWidth().height(64.dp).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .5f)).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Previous step") }
            Spacer(Modifier.weight(1f))
            Text("Step 6 of 6", style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.weight(1f))
            Button(onClick = onFinish, shape = RoundedCornerShape(24.dp)) {
                Text("Finish")
                Icon(Icons.Default.CheckCircle, null, modifier = Modifier.padding(start = 6.dp).size(18.dp))
            }
        }
    }
}


@Composable
private fun StepArtwork(art: StepArt) {
    val infinite = rememberInfiniteTransition(label = "step_art_${art.name}")
    val rotation by infinite.animateFloat(0f, 360f, infiniteRepeatable(tween(17000, easing = LinearEasing), RepeatMode.Restart), label = "step_art_rotation")
    val pulse by infinite.animateFloat(.92f, 1.07f, infiniteRepeatable(tween(2200), RepeatMode.Reverse), label = "step_art_pulse")
    val accent = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val secondary = MaterialTheme.colorScheme.secondary
    val icon = when (art) {
        StepArt.Music -> Icons.Default.MusicNote
        StepArt.Backup -> Icons.Default.Refresh
        StepArt.Folders -> Icons.Default.Folder
        StepArt.Battery -> Icons.Default.BatteryChargingFull
    }
    Box(Modifier.fillMaxWidth().height(250.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width * .5f, size.height * .49f)
            val radius = size.minDimension * .31f * pulse
            rotate(rotation, pivot = center) {
                val path = Path()
                val points = 80
                for (i in 0..points) {
                    val angle = 2f * PI.toFloat() * i / points
                    val lobe = when (art) {
                        StepArt.Backup -> 9f
                        StepArt.Folders -> 7f
                        StepArt.Battery -> 6f
                        StepArt.Music -> 10f
                    }
                    val modulation = .89f + .11f * cos(angle * lobe)
                    val x = center.x + cos(angle) * radius * modulation
                    val y = center.y + sin(angle) * radius * modulation
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                drawPath(path, accent.copy(alpha = .38f))
            }
            drawCircle(tertiary.copy(alpha = .3f), size.minDimension * .075f, Offset(center.x + radius * 1.13f, center.y - radius * .54f))
            drawCircle(accent.copy(alpha = .25f), size.minDimension * .055f, Offset(center.x - radius * 1.18f, center.y + radius * .73f))
            drawRoundRect(secondary.copy(alpha = .35f), topLeft = Offset(center.x + radius * .8f, center.y + radius * .55f), size = androidx.compose.ui.geometry.Size(26.dp.toPx(), 26.dp.toPx()), cornerRadius = androidx.compose.ui.geometry.CornerRadius(7.dp.toPx()))
            drawRoundRect(accent.copy(alpha = .3f), topLeft = Offset(center.x - radius * 1.15f, center.y - radius * .82f), size = androidx.compose.ui.geometry.Size(34.dp.toPx(), 20.dp.toPx()), cornerRadius = androidx.compose.ui.geometry.CornerRadius(14.dp.toPx()))
        }
        Surface(color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = .95f), shape = RoundedCornerShape(20.dp), modifier = Modifier.size(76.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(37.dp))
            }
        }
    }
}

@Composable
private fun FinishArtwork() {
    val infinite = rememberInfiniteTransition(label = "finish_art")
    val rotation by infinite.animateFloat(0f, 360f, infiniteRepeatable(tween(25000, easing = LinearEasing), RepeatMode.Restart), label = "finish_rotation")
    val accent = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    Canvas(Modifier.fillMaxSize()) {
        rotate(rotation, pivot = Offset(size.width * .5f, size.height * .55f)) {
            drawCircle(accent.copy(alpha = .08f), size.minDimension * .43f, Offset(size.width * .12f, size.height * .12f))
            drawRoundRect(accent.copy(alpha = .12f), topLeft = Offset(size.width * .68f, size.height * .64f), size = androidx.compose.ui.geometry.Size(size.minDimension * .42f, size.minDimension * .42f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(38.dp.toPx()))
            drawCircle(tertiary.copy(alpha = .10f), size.minDimension * .28f, Offset(size.width * .90f, size.height * .08f))
        }
    }
}
