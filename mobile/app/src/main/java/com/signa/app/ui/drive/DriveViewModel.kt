package com.signa.app.ui.drive

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.signa.app.di.ApplicationScope
import com.signa.app.domain.model.location.DeviceLocation
import com.signa.app.domain.model.recognition.CaptureSource
import com.signa.app.domain.model.recognition.SignSighting
import com.signa.app.domain.repository.AuthRepository
import com.signa.app.domain.repository.LocationRepository
import com.signa.app.domain.repository.SettingsRepository
import com.signa.app.domain.repository.SubmissionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import java.time.Clock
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
internal class DriveViewModel @Inject constructor(
    private val auth: AuthRepository,
    settings: SettingsRepository,
    private val locations: LocationRepository,
    private val submissions: SubmissionRepository,
    private val clock: Clock,
    @param:ApplicationScope private val appScope: CoroutineScope
) : ViewModel() {
    private val latestFix = AtomicReference<Pair<String, DeviceLocation>?>()
    @OptIn(ExperimentalCoroutinesApi::class)
    val contributingOwner = auth.session.flatMapLatest { session ->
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
}
