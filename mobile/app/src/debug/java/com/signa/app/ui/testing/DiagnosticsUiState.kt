package com.signa.app.ui.testing

import com.signa.app.domain.model.diagnostics.MeasurementSummary
import com.signa.app.domain.model.location.DeviceLocation
import com.signa.app.domain.model.recognition.CameraStatus

enum class DiagnosticsTab { Camera, Gps, Version }

data class DiagnosticsUiState(
    val active: Boolean = false,
    val finishing: Boolean = false,
    val elapsedSeconds: Long = 0,
    val status: CameraStatus = CameraStatus.Paused,
    val summary: MeasurementSummary? = null,
    val location: DeviceLocation? = null,
    val locationAgeSeconds: Double = 0.0,
    val deviceInfo: String = "",
    val report: String? = null,
    val error: Boolean = false,
    val exported: Boolean = false
)
