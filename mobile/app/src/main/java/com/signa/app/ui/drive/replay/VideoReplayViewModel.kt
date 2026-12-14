package com.signa.app.ui.drive.replay

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Phát lại video qua pipeline nhận diện; chạy trong viewModelScope nên xoay màn hình không chạy lại. */
@HiltViewModel
class VideoReplayViewModel @Inject constructor(private val runner: VideoReplayRunner) : ViewModel() {
    private val mutableState = MutableStateFlow(VideoReplayUiState())
    val state: StateFlow<VideoReplayUiState> = mutableState.asStateFlow()

    private val mutablePreview = MutableStateFlow<VideoReplayPreview?>(null)
    val preview: StateFlow<VideoReplayPreview?> = mutablePreview.asStateFlow()

    private var job: Job? = null

    fun replay(uri: String) {
        job?.cancel()
        mutablePreview.value = null
        mutableState.value = VideoReplayUiState(selected = true, processing = true)
        job = viewModelScope.launch {
            try {
                val count = runner.run(uri) { bitmap, frame -> mutablePreview.value = VideoReplayPreview(bitmap, frame) }
                mutableState.update { it.copy(processing = false, completedFrames = count) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: VideoReplayException) {
                Log.e("SignaReplay", "Phát lại video thất bại: ${failure.error}", failure)
                mutableState.update { it.copy(processing = false, error = failure.error) }
            }
        }
    }
}
