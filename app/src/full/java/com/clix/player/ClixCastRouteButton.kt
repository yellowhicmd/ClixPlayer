package com.clix.player

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.platform.LocalContext
import androidx.media3.cast.MediaRouteButton
import androidx.media3.common.util.UnstableApi

/** Cast route button that requests the Wi-Fi discovery permission before opening the picker. */
@OptIn(UnstableApi::class)
@Composable
internal fun ClixCastRouteButton(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val requiredPermission = remember {
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> Manifest.permission.NEARBY_WIFI_DEVICES
            Build.VERSION.SDK_INT <= Build.VERSION_CODES.R -> Manifest.permission.ACCESS_FINE_LOCATION
            else -> null
        }
    }
    var permissionGranted by remember(requiredPermission) {
        mutableStateOf(requiredPermission == null || context.hasPermission(requiredPermission))
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionGranted = granted
    }

    if (permissionGranted) {
        MediaRouteButton(modifier = modifier)
    } else {
        IconButton(
            onClick = { requiredPermission?.let(permissionLauncher::launch) },
            modifier = modifier
        ) {
            Icon(
                imageVector = Icons.Default.Cast,
                contentDescription = "Cast to a device"
            )
        }
    }
}

private fun Context.hasPermission(permission: String): Boolean =
    checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED


/** Home-header presentation for the native Cast route button. */
@Composable
internal fun ClixHeaderDistributionAction(modifier: Modifier = Modifier) {
    androidx.compose.material3.Surface(
        shape = androidx.compose.foundation.shape.CircleShape,
        color = androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides
                androidx.compose.material3.MaterialTheme.colorScheme.onSurface
        ) {
            ClixCastRouteButton(modifier = Modifier.fillMaxSize())
        }
    }
}


@Composable
internal fun ClixPlayerDistributionAction(modifier: Modifier = Modifier) {
    ClixCastRouteButton(modifier = modifier)
}
