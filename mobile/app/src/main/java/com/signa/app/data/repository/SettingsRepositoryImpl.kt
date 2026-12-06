package com.signa.app.data.repository

import com.signa.app.data.local.datastore.SettingsDataStore
import com.signa.app.data.local.session.SessionManager
import com.signa.app.domain.model.auth.Session
import com.signa.app.domain.model.settings.VehicleType
import com.signa.app.domain.repository.SettingsRepository
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flatMapLatest

class SettingsRepositoryImpl @Inject constructor(
    private val local: SettingsDataStore,
    private val sessions: SessionManager
) : SettingsRepository {
    @OptIn(ExperimentalCoroutinesApi::class)
    override val settings = sessions.session.flatMapLatest(::settingsFor)
    override fun settingsFor(session: Session?) = local.settingsFor(session?.accountKey)
    override suspend fun setVehicleType(value: VehicleType) = local.setVehicleType(value)
    override suspend fun setVoiceEnabled(value: Boolean) = local.setVoiceEnabled(value)
    override suspend fun setContributionEnabled(session: Session, value: Boolean) {
        if (session.id != sessions.current?.id) return
        local.setContributionEnabled(session.accountKey, value)
    }
    override suspend fun setWifiOnly(value: Boolean) = local.setWifiOnly(value)
}
