package com.signa.app.diagnostics

import androidx.lifecycle.viewModelScope
import com.signa.app.domain.model.diagnostics.Measurement
import com.signa.app.domain.model.location.DeviceLocation
import com.signa.app.domain.model.recognition.VisionFrame
import com.signa.app.domain.repository.DiagnosticResult
import com.signa.app.domain.repository.DiagnosticsRepository
import com.signa.app.ui.drive.replay.VideoReplayRunner
import com.signa.app.ui.drive.replay.VideoReplayViewModel
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VideoReplayViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeDiagnostics()
    private lateinit var model: VideoReplayViewModel

    @Before fun setup() { Dispatchers.setMain(dispatcher) }
    @After fun teardown() { if (::model.isInitialized) model.viewModelScope.cancel(); Dispatchers.resetMain() }

    @Test fun optionsAreLockedDuringRunAndExportContainsCompletedRun() = runTest(dispatcher) {
        var receivedTracker: Boolean? = null
        model = VideoReplayViewModel(VideoReplayRunner { _, tracker, _ -> receivedTracker = tracker; delay(100); 48 }, repository)
        model.setTracker(false); model.setWarmup(false)
        model.replay("content://video/1"); runCurrent()
        model.setTracker(true); model.replay("content://video/2")
        assertFalse(model.state.value.trackerEnabled)
        advanceUntilIdle()
        assertEquals(false, receivedTracker)
        assertEquals(0, repository.warmup)
        assertEquals(48, model.state.value.completedFrames)
        assertEquals("true", repository.metadata["completed"])
        model.export("content://report/1"); advanceUntilIdle()
        assertEquals("report", repository.exported)
        assertTrue(model.state.value.exported)
    }

    @Test fun stoppingProducesPartialReportWithoutClaimingCompletion() = runTest(dispatcher) {
        model = VideoReplayViewModel(VideoReplayRunner { _, _, _ -> awaitCancellation() }, repository)
        model.replay("content://video/1"); runCurrent(); model.stop(); advanceUntilIdle()
        assertFalse(model.state.value.processing)
        assertEquals(60, repository.warmup)
        assertEquals("false", repository.metadata["completed"])
        assertEquals("report", model.state.value.report)
    }
}

private class FakeDiagnostics : DiagnosticsRepository {
    var warmup = -1
    var metadata = emptyMap<String, String>()
    var exported = ""
    override suspend fun deviceInformation() = "device"
    override fun begin(warmupSeconds: Int) { warmup = warmupSeconds }
    override fun record(frame: VisionFrame, location: DeviceLocation?) = Unit
    override fun snapshot() = Measurement().summary()
    override suspend fun finish(metadata: Map<String, String>): DiagnosticResult {
        this.metadata = metadata
        return DiagnosticResult(snapshot(), "report")
    }
    override fun locationAgeSeconds(location: DeviceLocation) = 0.0
    override suspend fun export(document: String, content: String) { exported = content }
}
