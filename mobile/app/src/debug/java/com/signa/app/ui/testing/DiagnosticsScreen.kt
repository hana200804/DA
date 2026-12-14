package com.signa.app.ui.testing

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.signa.app.R
import com.signa.app.ui.components.SignaPage
import com.signa.app.ui.testing.components.MeasurementResults
import com.signa.app.domain.model.recognition.CameraStatus

@Composable
internal fun DiagnosticsScreen(
    tab: DiagnosticsTab, state: DiagnosticsUiState, cameraGranted: Boolean, locationGranted: Boolean,
    onBack: () -> Unit, onStart: () -> Unit, onStop: () -> Unit, onRefresh: () -> Unit,
    onPermissions: () -> Unit, onSettings: () -> Unit, onExport: () -> Unit,
    preview: @Composable (Modifier) -> Unit
) {
    val title = when (tab) {
        DiagnosticsTab.Camera -> R.string.testing_camera
        DiagnosticsTab.Gps -> R.string.testing_gps
        DiagnosticsTab.Version -> R.string.testing_version
    }
    SignaPage(stringResource(title), onBack = onBack) {
        if (tab == DiagnosticsTab.Version) {
            SelectionContainer { Text(state.deviceInfo) }
        } else {
            Text(stringResource(R.string.testing_location_notice))
            if (!locationGranted || (tab == DiagnosticsTab.Camera && !cameraGranted)) {
                Text(stringResource(R.string.testing_permissions_denied))
                TextButton(onClick = onPermissions) { Text(stringResource(R.string.testing_request_permissions)) }
                TextButton(onClick = onSettings) { Text(stringResource(R.string.testing_open_settings)) }
            }
            val location = state.location
            if (location == null) Text(stringResource(R.string.testing_location_unavailable))
            else Text(stringResource(R.string.testing_location, location.point.latitude, location.point.longitude,
                location.accuracyMeters, state.locationAgeSeconds, location.isApproximate))
            if (tab == DiagnosticsTab.Gps) {
                TextButton(onClick = onRefresh, enabled = locationGranted) { Text(stringResource(R.string.testing_refresh)) }
            } else {
                Text(stringResource(R.string.testing_camera_notice))
                preview(Modifier.fillMaxWidth().height(280.dp))
                Text(stringResource(R.string.testing_status, stringResource(state.status.messageRes), state.elapsedSeconds))
                if (state.active) Button(onClick = onStop) { Text(stringResource(R.string.testing_stop)) }
                else Button(onClick = onStart, enabled = cameraGranted && !state.finishing) { Text(stringResource(R.string.testing_start)) }
                if (state.finishing) CircularProgressIndicator()
                state.summary?.let { MeasurementResults(it) }
                if (state.report != null) OutlinedButton(onClick = onExport) { Text(stringResource(R.string.testing_export)) }
                if (state.exported) Text(stringResource(R.string.testing_exported))
            }
        }
        if (state.error) Text(stringResource(R.string.testing_error), color = MaterialTheme.colorScheme.error)
    }
}

private val CameraStatus.messageRes: Int get() = when (this) {
    CameraStatus.Opening -> R.string.camera_opening
    CameraStatus.Streaming -> R.string.camera_streaming
    CameraStatus.Paused -> R.string.camera_paused
    CameraStatus.PermissionRequired -> R.string.camera_permission_required
    CameraStatus.NoRearCamera -> R.string.camera_no_rear
    CameraStatus.Busy -> R.string.camera_busy
    CameraStatus.Disabled -> R.string.camera_disabled
    CameraStatus.Unavailable -> R.string.camera_unavailable
    CameraStatus.AnalysisError -> R.string.camera_analysis_error
    CameraStatus.ModelHashError -> R.string.camera_model_integrity_error
}
