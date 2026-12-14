package com.signa.app.ui.testing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.signa.app.domain.model.location.LocationResult
import com.signa.app.domain.model.recognition.CameraStatus
import com.signa.app.domain.model.recognition.VisionFrame
import com.signa.app.domain.repository.DiagnosticsRepository
import com.signa.app.domain.repository.LocationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class DiagnosticsViewModel @Inject constructor(
    private val diagnostics: DiagnosticsRepository,
    private val locations: LocationRepository
) : ViewModel() {
    private val mutableState = MutableStateFlow(DiagnosticsUiState())
    val state = mutableState.asStateFlow()
    private var frameCount = 0

    init {
        viewModelScope.launch {
            while (true) {
                delay(1000)
                mutableState.update { current -> current.copy(
                    elapsedSeconds = current.elapsedSeconds + if (current.active) 1 else 0,
                    locationAgeSeconds = current.location?.let(diagnostics::locationAgeSeconds) ?: 0.0) }
            }
        }
        viewModelScope.launch {
            try {
                val info = diagnostics.deviceInformation()
                mutableState.update { it.copy(deviceInfo = info) }
            } catch (cancelled: CancellationException) { throw cancelled
            } catch (_: Exception) { mutableState.update { it.copy(error = true) } }
        }
    }

    suspend fun observeLocation() {
        try {
            locations.observeLocations().collect { fix ->
                mutableState.update { it.copy(location = fix,
                    locationAgeSeconds = diagnostics.locationAgeSeconds(fix)) }
            }
        } catch (cancelled: CancellationException) { throw cancelled
        } catch (_: Exception) { mutableState.update { it.copy(error = true) } }
    }

    fun refreshLocation() {
        viewModelScope.launch {
            try {
                when (val result = locations.currentLocation()) {
                    is LocationResult.Available -> mutableState.update { it.copy(location = result.location,
                        locationAgeSeconds = diagnostics.locationAgeSeconds(result.location), error = false) }
                    is LocationResult.Unavailable -> mutableState.update { it.copy(location = null, error = true) }
                }
            } catch (cancelled: CancellationException) { throw cancelled
            } catch (_: Exception) { mutableState.update { it.copy(error = true) } }
        }
    }

    fun start() {
        if (state.value.active || state.value.finishing) return
        diagnostics.begin(60); frameCount = 0
        mutableState.update { it.copy(active = true, report = null, summary = null,
            elapsedSeconds = 0, error = false, exported = false, status = CameraStatus.Opening) }
    }

    /** Called for every analyzed frame on the camera worker, before UI coalescing. */
    @Synchronized fun record(frame: VisionFrame) {
        if (!state.value.active) return
        diagnostics.record(frame, state.value.location)
        frameCount++
        if (frameCount % 60 == 0) mutableState.update { it.copy(summary = diagnostics.snapshot()) }
    }

    @Synchronized fun stop() {
        if (!state.value.active) return
        mutableState.update { it.copy(active = false, finishing = true) }
        viewModelScope.launch {
            try {
                val result = diagnostics.finish(mapOf("mode" to "camera", "trackerEnabled" to "true",
                    "locationMeaning" to "phone position at analysis; not verified sign position",
                    "rawBoxCoordinates" to "normalized 640x480", "visibleBoxCoordinates" to "oriented camera source"))
                mutableState.update { it.copy(finishing = false, report = result.json, summary = result.summary) }
            } catch (cancelled: CancellationException) { throw cancelled
            } catch (_: Exception) { mutableState.update { it.copy(finishing = false, error = true) } }
        }
    }

    fun status(status: CameraStatus) {
        mutableState.update { it.copy(status = status) }
        if (status == CameraStatus.AnalysisError || status == CameraStatus.ModelHashError ||
            status == CameraStatus.NoRearCamera || status == CameraStatus.Busy ||
            status == CameraStatus.Disabled || status == CameraStatus.Unavailable) stop()
    }

    fun export(uri: String) {
        val report = state.value.report ?: return
        viewModelScope.launch {
            try {
                diagnostics.export(uri, report)
                mutableState.update { it.copy(exported = true, error = false) }
            } catch (cancelled: CancellationException) { throw cancelled
            } catch (_: Exception) { mutableState.update { it.copy(error = true) } }
        }
    }
}
