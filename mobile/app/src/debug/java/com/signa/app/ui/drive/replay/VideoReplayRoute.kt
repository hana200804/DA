package com.signa.app.ui.drive.replay

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@RequiresApi(28)
@Composable
internal fun VideoReplayRoute(
    onBack: () -> Unit,
    viewModel: VideoReplayViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val preview by viewModel.preview.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { selected ->
        if (selected != null) viewModel.replay(selected.toString())
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) {
        if (it != null) viewModel.export(it.toString())
    }
    VideoReplayScreen(state, preview, onPickVideo = { picker.launch("video/*") }, onBack = onBack,
        onTracker = viewModel::setTracker, onWarmup = viewModel::setWarmup, onStop = viewModel::stop,
        onExport = { exporter.launch("signa-video-${System.currentTimeMillis()}.json") })
}
