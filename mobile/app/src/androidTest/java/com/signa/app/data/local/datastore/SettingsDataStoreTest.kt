package com.signa.app.data.local.datastore

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.signa.app.domain.model.settings.AppSettings
import com.signa.app.domain.model.settings.VehicleType
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsDataStoreTest {
    @get:Rule val temporaryFolder = TemporaryFolder()

    @Test
    fun settingsSurviveStoreRecreationAndIndependentWrites() = runTest {
        val file = File(temporaryFolder.root, "settings.preferences_pb")
        val firstJob = SupervisorJob()
        val store = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(firstJob + StandardTestDispatcher(testScheduler)),
            produceFile = { file }
        )
        try {
            val source = SettingsDataStore(store)
            assertEquals(AppSettings(), source.settingsFor("REMOTE:one").first())
            store.edit { it[booleanPreferencesKey("contribution_enabled")] = true }
            assertEquals(false, source.settingsFor("REMOTE:one").first().contributionEnabled)
            source.setVehicleType(VehicleType.TRUCK)
            source.setVoiceEnabled(false)
            source.setContributionEnabled("REMOTE:one", true)
            source.setWifiOnly(false)
            assertEquals(AppSettings(VehicleType.TRUCK, false, true, false), source.settingsFor("REMOTE:one").first())
        } finally {
            firstJob.cancelAndJoin()
        }

        val secondJob = SupervisorJob()
        val reopened = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(secondJob + StandardTestDispatcher(testScheduler)),
            produceFile = { file }
        )
        try {
            val source = SettingsDataStore(reopened)
            assertEquals(AppSettings(VehicleType.TRUCK, false, true, false), source.settingsFor("REMOTE:one").first())
            assertEquals(false, source.settingsFor("REMOTE:two").first().contributionEnabled)
            assertEquals(false, source.settingsFor("FAKE:one").first().contributionEnabled)
            assertEquals(false, source.settingsFor(null).first().contributionEnabled)
            source.setContributionEnabled("REMOTE:one", false)
            assertEquals(false, source.settingsFor("REMOTE:one").first().contributionEnabled)
            reopened.edit { it[stringPreferencesKey("vehicle_type")] = "FUTURE_VEHICLE" }
            assertEquals(VehicleType.CAR, source.settingsFor("REMOTE:one").first().vehicleType)
        } finally {
            secondJob.cancelAndJoin()
        }
    }
}
