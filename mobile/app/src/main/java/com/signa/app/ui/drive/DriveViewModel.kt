package com.signa.app.ui.drive

import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.signa.app.di.ApplicationScope
import com.signa.app.domain.model.drive.DriveSpeed
import com.signa.app.domain.model.drive.SpeedWarning
import com.signa.app.domain.model.location.DeviceLocation
import com.signa.app.domain.model.recognition.CaptureSource
import com.signa.app.domain.model.recognition.SignSighting
import com.signa.app.domain.model.recognition.VisionFrame
import com.signa.app.domain.model.settings.AppSettings
import com.signa.app.domain.repository.AuthRepository
import com.signa.app.domain.repository.LocationRepository
import com.signa.app.domain.repository.SettingsRepository
import com.signa.app.domain.repository.SignCatalogRepository
import com.signa.app.domain.repository.SubmissionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import java.time.Clock
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
internal class DriveViewModel @Inject constructor(
    private val auth: AuthRepository,
    settings: SettingsRepository,
    catalog: SignCatalogRepository,
    private val locations: LocationRepository,
    private val submissions: SubmissionRepository,
    private val clock: Clock,
    @param:ApplicationScope private val appScope: CoroutineScope
) : ViewModel() {
    private val latestFix = AtomicReference<Pair<String?, DeviceLocation>?>()
    private val speedWarning = SpeedWarning()
    private val seenTracks = mutableMapOf<Long, Long>()
    private val mutableSpeed = MutableStateFlow(DriveSpeed())
    val speed = mutableSpeed.asStateFlow()
    private val mutableSpeech = MutableSharedFlow<DriveAnnouncement>(extraBufferCapacity = 12)
    val speech = mutableSpeech.asSharedFlow()
    private val types = catalog.catalog.map { snapshot -> snapshot.types.associateBy { it.code } }
        .catch { emit(emptyMap()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    @OptIn(ExperimentalCoroutinesApi::class)
    private val preferences = auth.session.flatMapLatest { session ->
        settings.settingsFor(session).map { session?.accountKey to it }
    }.catch { error ->
        if (error is IOException) emit(null to AppSettings(voiceEnabled = false)) else throw error
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null to AppSettings(voiceEnabled = false))
    val contributingOwner = preferences.map { (owner, settings) -> owner.takeIf { settings.contributionEnabled } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val voiceEnabled = preferences.map { it.second.voiceEnabled }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    fun observeFrame(frame: VisionFrame) {
        val now = SystemClock.elapsedRealtime()
        seenTracks.entries.removeAll { now - it.value > 15_000L }
        for (detection in frame.detections) {
            val track = detection.trackId ?: continue
            if (seenTracks.put(track, now) != null) continue
            val label = detection.label
            val type = types.value[label.code]
            when {
                label.code in END_LIMIT_CODES -> speedWarning.changeLimit(null)
                label.code.startsWith("P.127_") -> {
                    val limit = type?.speedKmh ?: label.code.substringAfter('_').toIntOrNull()
                    limit?.let(speedWarning::changeLimit)
                }
            }
            if (voiceEnabled.value) mutableSpeech.tryEmit(DriveAnnouncement.Sign(type?.name ?: label.name))
        }
        mutableSpeed.value = speedWarning.status()
    }

    fun resetCamera() {
        seenTracks.clear()
        speedWarning.changeLimit(null)
        speedWarning.clearSpeed()
        mutableSpeed.value = speedWarning.status()
    }

    suspend fun observeLocation(account: String?) = coroutineScope {
        val expiration = launch {
            while (true) {
                delay(1_000L)
                speedWarning.expire(SystemClock.elapsedRealtime())
                mutableSpeed.value = speedWarning.status()
            }
        }
        try {
            locations.observeLocations().catch { error ->
                if (error is CancellationException) throw error
                Log.w("SignaDrive", "Không lấy được tốc độ GPS", error)
            }.collect { fix ->
                latestFix.set(account to fix)
                val now = SystemClock.elapsedRealtime()
                val captured = fix.elapsedRealtimeNanos?.div(1_000_000L)
                    ?: (now - (clock.millis() - fix.capturedAtEpochMillis))
                val warning = speedWarning.measure(fix.speedMetersPerSecond, captured, now)
                mutableSpeed.value = speedWarning.status()
                if (warning != null && voiceEnabled.value) mutableSpeech.tryEmit(DriveAnnouncement.Overspeed(warning))
            }
        } finally {
            expiration.cancel()
            latestFix.set(null)
            speedWarning.clearSpeed()
            mutableSpeed.value = speedWarning.status()
        }
    }

    /** Chỉ có khi người dùng đăng nhập, bật đóng góp và đã có vị trí của chính tài khoản đó. */
    fun captureSource(): CaptureSource? {
        val owner = auth.currentSession?.takeIf { it.accountKey == contributingOwner.value } ?: return null
        val (account, fix) = latestFix.get() ?: return null
        if (account != owner.accountKey) return null
        return CaptureSource(owner, fix, clock.instant())
    }

    fun submitSighting(sighting: SignSighting) {
        appScope.launch {
            try {
                submissions.enqueueSighting(sighting)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                Log.w("SignaVision", "Không thể lưu đề xuất từ camera", failure)
            }
        }
    }

    private companion object {
        val END_LIMIT_CODES = setOf("P.134", "DP.134", "P.135", "DP.135")
    }
}
