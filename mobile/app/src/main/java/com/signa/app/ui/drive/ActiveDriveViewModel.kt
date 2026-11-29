package com.signa.app.ui.drive

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.signa.app.data.local.session.SessionManager
import com.signa.app.data.local.submissions.PhotoSubmissionQueue
import com.signa.app.data.remote.backend.dto.PhotoModel
import com.signa.app.data.remote.backend.dto.SubmissionLocation
import com.signa.app.data.remote.backend.dto.SubmissionMetadata
import com.signa.app.di.ApplicationScope
import com.signa.app.domain.model.DeviceLocation
import com.signa.app.domain.model.VisionModel
import com.signa.app.domain.repository.LocationRepository
import com.signa.app.domain.repository.SettingsRepository
import com.signa.app.vision.analyzer.CaptureContext
import com.signa.app.vision.analyzer.TrackEvidence
import com.signa.app.vision.geo.forObservation
import com.signa.app.vision.tracker.FinishedTrack
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import java.time.Clock
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
internal class ActiveDriveViewModel @Inject constructor(
    private val sessions: SessionManager,
    settings: SettingsRepository,
    private val locations: LocationRepository,
    private val submissions: PhotoSubmissionQueue,
    private val clock: Clock,
    @param:ApplicationScope private val appScope: CoroutineScope
) : ViewModel() {
    private val latestFix = AtomicReference<Pair<String, DeviceLocation>?>()
    @OptIn(ExperimentalCoroutinesApi::class)
    val contributingOwner = sessions.session.flatMapLatest { session ->
        settings.settingsFor(session).map { preferences -> session?.accountKey?.takeIf { preferences.contributionEnabled } }
    }.catch { error ->
        if (error is IOException) emit(null) else throw error
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    suspend fun observeLocation(account: String) {
        try {
            locations.observeLocations().collect { latestFix.set(account to it) }
        } finally {
            latestFix.set(null)
        }
    }

    fun captureContext(frameTimeNanos: Long): CaptureContext? {
        val owner = sessions.current?.takeIf { it.accountKey == contributingOwner.value } ?: return null
        val (account, fix) = latestFix.get() ?: return null
        if (account != owner.accountKey) return null
        val geo = fix.forObservation(frameTimeNanos) ?: return null
        return CaptureContext(owner, geo, clock.instant())
    }

    fun submitTrack(model: VisionModel, track: FinishedTrack<TrackEvidence>) {
        val evidence = track.evidence ?: return
        val (owner, geo, capturedAt) = evidence.context
        val metadata = SubmissionMetadata(
            clientId = UUID.randomUUID().toString(),
            signTypeCode = track.label.code,
            confidence = track.confidence,
            location = SubmissionLocation(geo.point.latitude, geo.point.longitude),
            headingDeg = geo.headingDeg,
            source = "CAMERA",
            flags = if (track.splitVote) listOf("SPLIT_VOTE") else emptyList(),
            model = PhotoModel(model.name, model.version, model.labelMapVersion),
            capturedAt = capturedAt.toString()
        )
        appScope.launch {
            try {
                submissions.enqueue(owner, metadata, evidence.jpeg)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                Log.w("SignaVision", "Không thể lưu đề xuất từ camera", failure)
            }
        }
    }
}
