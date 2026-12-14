package com.signa.app.preview

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.signa.app.domain.model.location.DeviceLocation
import com.signa.app.domain.model.map.GeoPoint
import com.signa.app.ui.testing.DiagnosticsScreen
import com.signa.app.ui.testing.DiagnosticsTab
import com.signa.app.ui.testing.DiagnosticsUiState
import com.signa.app.ui.theme.SignaTheme

internal object DiagnosticsPreviewSample {
    val gps = DiagnosticsUiState(location = DeviceLocation(GeoPoint(10.762622, 106.660172), 8f, 0, false),
        locationAgeSeconds = 1.5)
}

@Preview
@Composable
internal fun DiagnosticsGpsPreview() = SignaTheme {
    DiagnosticsScreen(DiagnosticsTab.Gps, DiagnosticsPreviewSample.gps, true, true,
        onBack = {}, onStart = {}, onStop = {}, onRefresh = {}, onPermissions = {}, onSettings = {},
        onExport = {}, preview = { Text("") })
}
