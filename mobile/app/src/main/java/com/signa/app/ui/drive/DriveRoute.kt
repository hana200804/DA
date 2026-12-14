package com.signa.app.ui.drive

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.signa.app.domain.model.recognition.CameraStatus
import com.signa.app.ui.drive.components.CameraPreview

@Composable
internal fun DriveRoute(
    onEnd: () -> Unit,
    viewModel: DriveViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    fun hasPermission() = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    fun hasPreciseLocation() =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val contributingOwner by viewModel.contributingOwner.collectAsStateWithLifecycle()
    var preciseLocation by remember { mutableStateOf(hasPreciseLocation()) }
    var locationBlocked by rememberSaveable { mutableStateOf(false) }
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        preciseLocation = hasPreciseLocation()
        locationBlocked = !preciseLocation && context.activityOrNull()?.let {
            !ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.ACCESS_FINE_LOCATION)
        } == true
    }
    var granted by remember { mutableStateOf(hasPermission()) }
    var requested by rememberSaveable { mutableStateOf(false) }
    var blocked by rememberSaveable { mutableStateOf(false) }
    var enabled by rememberSaveable { mutableStateOf(true) }
    var attempt by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf(CameraStatus.Opening) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        granted = allowed || hasPermission()
        blocked = !granted && context.activityOrNull()?.let {
            !ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.CAMERA)
        } == true
        status = if (granted) CameraStatus.Opening else CameraStatus.PermissionRequired
    }
    val cameraStreaming = status == CameraStatus.Streaming
    LaunchedEffect(lifecycle, granted, enabled, contributingOwner, preciseLocation, cameraStreaming) {
        val owner = contributingOwner
        if (granted && enabled && owner != null && preciseLocation && cameraStreaming) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { viewModel.observeLocation(owner) }
        }
    }
    // Entry follows Start driving; opening the landing tab never requests camera access.
    LaunchedEffect(Unit) {
        if (!granted && !requested) {
            requested = true
            permission.launch(Manifest.permission.CAMERA)
        }
    }
    DisposableEffect(lifecycle, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                granted = hasPermission()
                preciseLocation = hasPreciseLocation()
                if (granted) blocked = false
                if (preciseLocation) locationBlocked = false
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val displayedStatus = when {
        !granted -> CameraStatus.PermissionRequired
        !enabled -> CameraStatus.Paused
        else -> status
    }
    DriveScreen(
        state = DriveUiState(displayedStatus, blocked),
        onEnd = onEnd,
        onPause = { enabled = false },
        onResume = { status = CameraStatus.Opening; enabled = true; attempt++ },
        onRequestPermission = {
            requested = true
            permission.launch(Manifest.permission.CAMERA)
        },
        onOpenSettings = {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri()))
        },
        onRequestLocation = if (granted && contributingOwner != null && !preciseLocation) {
            {
                locationPermission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            }
        } else null,
        locationPermissionBlocked = locationBlocked,
        preview = { modifier ->
            CameraPreview(
                enabled = granted && enabled,
                attempt = attempt,
                onStatus = { status = it },
                captureSource = viewModel::captureSource,
                onSighting = viewModel::submitSighting,
                modifier = modifier
            )
        }
    )
}

private tailrec fun Context.activityOrNull(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activityOrNull()
    else -> null
}
