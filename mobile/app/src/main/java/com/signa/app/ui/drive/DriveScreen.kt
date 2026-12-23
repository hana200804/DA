package com.signa.app.ui.drive

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.signa.app.R
import com.signa.app.domain.model.recognition.CameraStatus
import com.signa.app.ui.components.SignaPrimaryButton
import com.signa.app.ui.components.SignaWordmark
import com.signa.app.ui.components.SpeedLimitBadge
import com.signa.app.ui.drive.components.CameraIllustration
import kotlin.math.roundToInt

/** Display only. Permission actions and camera ownership live outside this screen. */
@Composable
fun DriveScreen(
    state: DriveUiState,
    onEnd: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onRequestLocation: (() -> Unit)? = null,
    locationPermissionBlocked: Boolean = false,
    @StringRes locationPermissionLabel: Int = R.string.camera_contribution_location,
    preview: @Composable (Modifier) -> Unit
) {
    val status = state.status
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cameraHeight = (maxHeight * .55f).coerceIn(200.dp, 440.dp)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(stringResource(R.string.drive_active_title), style = MaterialTheme.typography.headlineSmall)
            Box(Modifier.fillMaxWidth().height(cameraHeight).clip(RoundedCornerShape(20.dp)).background(Color(0xFF101820))) {
                preview(Modifier.fillMaxSize())
                if (status != CameraStatus.Streaming) {
                    Column(
                        Modifier.fillMaxSize().background(Color(0xFF101820)).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
                    ) {
                        if (status == CameraStatus.Opening) CircularProgressIndicator(color = Color.White)
                        else Icon(painterResource(R.drawable.ic_camera), null, Modifier.size(48.dp), tint = Color.White)
                        Text(stringResource(cameraStatusText(status)), color = Color.White,
                            style = MaterialTheme.typography.bodyLarge, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
            }
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = .45f)) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(state.speed.kmh?.roundToInt()?.toString() ?: "—", style = MaterialTheme.typography.displayMedium)
                            Text(stringResource(R.string.speed_unit), Modifier.padding(start = 8.dp, bottom = 6.dp))
                        }
                        val speedLabel = when {
                            state.speed.exceeding -> R.string.drive_overspeed
                            state.speed.kmh == null -> R.string.drive_speed_not_connected
                            else -> R.string.drive_speed_gps
                        }
                        Text(
                            stringResource(speedLabel),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (state.speed.exceeding) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    SpeedLimitBadge(state.speed.limit, Modifier.size(64.dp))
                }
            }
            if (state.voiceUnavailable) {
                Text(
                    stringResource(R.string.drive_voice_unavailable),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (onRequestLocation != null) {
                TextButton(onClick = if (locationPermissionBlocked) onOpenSettings else onRequestLocation) {
                    Text(stringResource(if (locationPermissionBlocked) R.string.camera_open_settings else locationPermissionLabel))
                }
            }
            when (status) {
                CameraStatus.PermissionRequired -> {
                    SignaPrimaryButton(
                        stringResource(if (state.permissionBlocked) R.string.camera_open_settings else R.string.camera_grant_permission),
                        if (state.permissionBlocked) onOpenSettings else onRequestPermission, Modifier.fillMaxWidth()
                    )
                    if (!state.permissionBlocked) TextButton(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.camera_open_settings))
                    }
                }
                CameraStatus.Opening, CameraStatus.Streaming ->
                    SignaPrimaryButton(stringResource(R.string.camera_pause), onPause, Modifier.fillMaxWidth())
                else -> SignaPrimaryButton(
                    stringResource(if (status == CameraStatus.Paused) R.string.camera_resume else R.string.retry),
                    onResume, Modifier.fillMaxWidth()
                )
            }
            OutlinedButton(onClick = onEnd, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(10.dp)) {
                Text(stringResource(R.string.end_drive))
            }
        }
    }
}

private fun cameraStatusText(status: CameraStatus) = when (status) {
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

/** Trang chuẩn bị lái xe: giới thiệu và hướng dẫn trước khi mở camera. */
@Composable
fun DriveIntroScreen(modifier: Modifier = Modifier, onStart: () -> Unit = {}) {
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(modifier.fillMaxSize().background(colors.background)) {
        val wide = maxWidth >= 840.dp
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(Modifier.widthIn(max = if (wide) 1080.dp else 640.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    SignaWordmark()
                    Spacer(Modifier.weight(1f))
                    IntroPill(stringResource(R.string.drive_intro_offline))
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.drive_intro_title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.drive_intro_subtitle), style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
                }
                CameraIllustration(Modifier.fillMaxWidth().aspectRatio(if (wide) 21f / 9f else 16f / 10f))
                // Nút nằm ngay dưới khung ảnh, cách một khoảng thay vì ghim ở đáy màn hình.
                Column(
                    Modifier.fillMaxWidth().padding(top = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(onClick = onStart, Modifier.widthIn(max = 640.dp).fillMaxWidth().height(56.dp), shape = RoundedCornerShape(18.dp)) {
                        Icon(painterResource(R.drawable.ic_drive), null, Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(R.string.start_drive), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun IntroPill(text: String) {
    Surface(shape = CircleShape, color = ReadyGreen.copy(alpha = .12f)) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(ReadyGreen, CircleShape))
            Spacer(Modifier.width(6.dp))
            Text(text, color = ReadyGreen, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

private val ReadyGreen = Color(0xFF15803D)
