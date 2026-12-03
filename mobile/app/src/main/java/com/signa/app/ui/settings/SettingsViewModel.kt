package com.signa.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.signa.app.domain.model.settings.VehicleType
import com.signa.app.domain.repository.AuthRepository
import com.signa.app.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SettingsRepository,
    private val auth: AuthRepository
) : ViewModel() {
    private val mutableState = MutableStateFlow(SettingsUiState(isLoading = true))
    val state = mutableState.asStateFlow()
    private var observation: Job? = null

    init { retry() }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun retry() {
        observation?.cancel()
        observation = viewModelScope.launch {
            mutableState.update { it.copy(isLoading = true, error = null) }
            try {
                auth.session.flatMapLatest { session ->
                    repository.settingsFor(session).map { (session != null) to it }
                }.collect { (signedIn, settings) ->
                    mutableState.value = SettingsUiState(
                        vehicleType = settings.vehicleType,
                        voiceEnabled = settings.voiceEnabled,
                        contributionEnabled = settings.contributionEnabled,
                        wifiOnly = settings.wifiOnly,
                        signedIn = signedIn
                    )
                }
            } catch (_: IOException) {
                mutableState.update { it.copy(isLoading = false, error = SettingsError.Read) }
            }
        }
    }

    fun setVehicleType(value: VehicleType) = save { repository.setVehicleType(value) }
    fun setVoiceEnabled(value: Boolean) = save { repository.setVoiceEnabled(value) }
    fun setContributionEnabled(value: Boolean) {
        val session = auth.currentSession ?: return
        save { repository.setContributionEnabled(session, value) }
    }
    fun setWifiOnly(value: Boolean) = save { repository.setWifiOnly(value) }

    private fun save(write: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                write()
                mutableState.update { it.copy(error = null) }
            } catch (_: IOException) {
                mutableState.update { it.copy(error = SettingsError.Write) }
            }
        }
    }
}
