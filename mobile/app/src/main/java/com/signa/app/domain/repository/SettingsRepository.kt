package com.signa.app.domain.repository

import com.signa.app.domain.model.AppSettings
import com.signa.app.domain.model.Session
import com.signa.app.domain.model.VehicleType
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settings: Flow<AppSettings>
    fun settingsFor(session: Session?): Flow<AppSettings>
    suspend fun setVehicleType(value: VehicleType)
    suspend fun setVoiceEnabled(value: Boolean)
    suspend fun setContributionEnabled(session: Session, value: Boolean)
    suspend fun setWifiOnly(value: Boolean)
}
