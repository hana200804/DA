package com.signa.app.ui.drive.replay

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.Switch
import com.signa.app.ui.testing.components.MeasurementResults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.signa.app.R
import com.signa.app.ui.components.SignaPrimaryButton
import com.signa.app.ui.drive.components.DetectionOverlay

@Composable
internal fun VideoReplayScreen(
    state: VideoReplayUiState,
    preview: VideoReplayPreview?,
    onPickVideo: () -> Unit,
    onBack: () -> Unit,
    onTracker: (Boolean) -> Unit,
    onWarmup: (Boolean) -> Unit,
    onStop: () -> Unit,
    onExport: () -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val previewHeight = (maxHeight * .4f).coerceIn(160.dp, 280.dp)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(stringResource(R.string.video_replay), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.testing_video_notice))
            Text(stringResource(R.string.testing_tracker))
            Switch(checked = state.trackerEnabled, onCheckedChange = onTracker, enabled = !state.processing)
            Text(stringResource(R.string.testing_warmup))
            Switch(checked = state.warmup, onCheckedChange = onWarmup, enabled = !state.processing)
            if (state.selected) {
            Box(Modifier.fillMaxWidth().height(previewHeight).testTag("video-replay-preview").clip(RoundedCornerShape(20.dp)).background(Color(0xFF101820)),
                contentAlignment = Alignment.Center) {
                val result = preview
                when {
                    result != null -> {
                        val bitmap = result.bitmap
                        val frame = result.frame
                        Image(bitmap.asImageBitmap(), contentDescription = null, Modifier.matchParentSize(), contentScale = ContentScale.Fit)
                        DetectionOverlay(frame, { box, size ->
                            val scale = minOf(size.width / bitmap.width, size.height / bitmap.height)
                            val x = (size.width - bitmap.width * scale) / 2
                            val y = (size.height - bitmap.height * scale) / 2
                            box.set(box.left * scale + x, box.top * scale + y, box.right * scale + x, box.bottom * scale + y)
                        }, Modifier.matchParentSize())
                    }
                    state.processing -> CircularProgressIndicator(color = Color.White)
                }
            }
            }
            when {
                state.error != null -> Text(stringResource(state.error.messageRes), color = MaterialTheme.colorScheme.error)
                state.completedFrames > 0 -> Text(stringResource(R.string.video_frame_count, state.completedFrames))
                state.selected -> Text(stringResource(R.string.video_processing))
            }
            if (state.processing) {
                OutlinedButton(onClick = onStop) { Text(stringResource(R.string.testing_stop)) }
            } else {
                SignaPrimaryButton(stringResource(R.string.video_pick), onPickVideo, Modifier.fillMaxWidth())
            }
            state.summary?.let { MeasurementResults(it) }
            if (state.report != null) OutlinedButton(onClick = onExport) { Text(stringResource(R.string.testing_export)) }
            if (state.exportFailed) Text(stringResource(R.string.testing_export_failed))
            if (state.exported) Text(stringResource(R.string.testing_exported))
            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.back)) }
        }
    }
}

private val VideoReplayError.messageRes: Int
    get() = when (this) {
        VideoReplayError.ModelIntegrity -> R.string.camera_model_integrity_error
        VideoReplayError.OpenFailed -> R.string.video_open_failed
        VideoReplayError.Analysis -> R.string.camera_analysis_error
    }
