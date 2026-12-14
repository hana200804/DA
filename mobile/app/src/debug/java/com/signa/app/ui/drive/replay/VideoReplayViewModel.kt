package com.signa.app.ui.drive.replay

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import com.signa.app.domain.repository.DiagnosticsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Phát lại video qua pipeline nhận diện; chạy trong viewModelScope nên xoay màn hình không chạy lại. */
@HiltViewModel
class VideoReplayViewModel @Inject constructor(
    private val runner: VideoReplayRunner,
    private val diagnostics: DiagnosticsRepository
) : ViewModel() {
    private val mutableState = MutableStateFlow(VideoReplayUiState())
    val state: StateFlow<VideoReplayUiState> = mutableState.asStateFlow()

    private val mutablePreview = MutableStateFlow<VideoReplayPreview?>(null)
    val preview: StateFlow<VideoReplayPreview?> = mutablePreview.asStateFlow()

    private var job: Job? = null

    fun setTracker(enabled: Boolean) {
        if (!state.value.processing) mutableState.update { it.copy(trackerEnabled = enabled) }
    }

    fun setWarmup(enabled: Boolean) {
        if (!state.value.processing) mutableState.update { it.copy(warmup = enabled) }
    }

    fun stop() { job?.cancel() }

    fun export(document: String) {
        val content = state.value.report ?: return
        viewModelScope.launch {
            try {
                diagnostics.export(document, content)
                mutableState.update { it.copy(exported = true, exportFailed = false) }
            } catch (cancelled: CancellationException) { throw cancelled
            } catch (_: Exception) { mutableState.update { it.copy(exportFailed = true) } }
        }
    }

    fun replay(uri: String) {
        if (state.value.processing) return
        mutablePreview.value = null
        val options = state.value
        mutableState.value = VideoReplayUiState(selected = true, processing = true,
            trackerEnabled = options.trackerEnabled, warmup = options.warmup)
        job = viewModelScope.launch {
            try {
                diagnostics.begin(if (options.warmup) 60 else 0)
                var processed = 0
                val count = runner.run(uri, options.trackerEnabled) { bitmap, frame ->
                    diagnostics.record(frame, null)
                    mutablePreview.value = VideoReplayPreview(bitmap, frame)
                    processed++
                    mutableState.update { it.copy(completedFrames = processed) }
                }
                val result = diagnostics.finish(mapOf("mode" to "video", "videoUri" to uri,
                    "trackerEnabled" to options.trackerEnabled.toString(), "frameCoordinates" to "normalized 640x480",
                    "frameIndexBase" to "1", "completed" to "true"))
                mutableState.update { it.copy(processing = false, completedFrames = count, summary = result.summary, report = result.json) }
            } catch (cancelled: CancellationException) {
                withContext(NonCancellable) {
                    try {
                        val result = diagnostics.finish(mapOf("mode" to "video", "videoUri" to uri,
                            "trackerEnabled" to options.trackerEnabled.toString(), "completed" to "false"))
                        mutableState.update { it.copy(processing = false, summary = result.summary, report = result.json) }
                    } catch (_: Exception) { mutableState.update { it.copy(processing = false, error = VideoReplayError.Analysis) } }
                }
                throw cancelled
            } catch (failure: VideoReplayException) {
                Log.e("SignaReplay", "Phát lại video thất bại: ${failure.error}", failure)
                mutableState.update { it.copy(processing = false, error = failure.error) }
            } catch (_: Exception) {
                mutableState.update { it.copy(processing = false, error = VideoReplayError.Analysis) }
            }
        }
    }
}
