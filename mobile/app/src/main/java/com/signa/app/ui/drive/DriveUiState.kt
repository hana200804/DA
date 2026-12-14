package com.signa.app.ui.drive

import com.signa.app.domain.model.drive.DriveSpeed
import com.signa.app.domain.model.recognition.CameraStatus

data class DriveUiState(
    val status: CameraStatus = CameraStatus.Opening,
    val permissionBlocked: Boolean = false,
    val speed: DriveSpeed = DriveSpeed(),
    val voiceUnavailable: Boolean = false
)
