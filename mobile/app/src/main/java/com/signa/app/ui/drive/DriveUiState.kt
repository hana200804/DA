package com.signa.app.ui.drive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import com.signa.app.domain.model.recognition.CameraStatus

data class DriveUiState(
    val status: CameraStatus = CameraStatus.Opening,
    val permissionBlocked: Boolean = false
)
