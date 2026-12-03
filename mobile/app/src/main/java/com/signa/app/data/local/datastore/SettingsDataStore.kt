package com.signa.app.data.local.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.signa.app.domain.model.settings.AppSettings
import com.signa.app.domain.model.settings.VehicleType
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SettingsDataStore @Inject constructor(private val store: DataStore<Preferences>) {
    fun settingsFor(account: String?): Flow<AppSettings> = store.data.map { preferences ->
        val vehicle = VehicleType.entries.firstOrNull { it.name == preferences[VEHICLE] }
        AppSettings(
            vehicleType = vehicle ?: VehicleType.CAR,
            voiceEnabled = preferences[VOICE] ?: true,
            contributionEnabled = account != null && account in preferences[CONTRIBUTION_ACCOUNTS].orEmpty(),
            wifiOnly = preferences[WIFI_ONLY] ?: true
        )
    }

    suspend fun setVehicleType(value: VehicleType) {
        store.edit { it[VEHICLE] = value.name }
    }

    suspend fun setVoiceEnabled(value: Boolean) {
        store.edit { it[VOICE] = value }
    }

    suspend fun setContributionEnabled(account: String, value: Boolean) {
        store.edit {
            val accounts = it[CONTRIBUTION_ACCOUNTS].orEmpty()
            it[CONTRIBUTION_ACCOUNTS] = if (value) accounts + account else accounts - account
        }
    }

    suspend fun setWifiOnly(value: Boolean) {
        store.edit { it[WIFI_ONLY] = value }
    }

    private companion object {
        val VEHICLE = stringPreferencesKey("vehicle_type")
        val VOICE = booleanPreferencesKey("voice_enabled")
        val CONTRIBUTION_ACCOUNTS = stringSetPreferencesKey("contribution_accounts")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only")
    }
}
