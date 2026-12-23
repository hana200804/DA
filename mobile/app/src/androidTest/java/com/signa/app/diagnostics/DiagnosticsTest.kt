package com.signa.app.diagnostics

import android.content.Context
import android.Manifest
import android.graphics.Bitmap
import android.view.WindowManager
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.signa.app.R
import com.signa.app.data.repository.DiagnosticsRepositoryImpl
import com.signa.app.domain.model.location.DeviceLocation
import com.signa.app.domain.model.map.GeoPoint
import com.signa.app.domain.model.recognition.*
import com.signa.app.ui.navigation.developerDestinations
import com.signa.app.ui.theme.SignaTheme
import com.signa.app.ui.testing.components.TestCameraPreview
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import androidx.test.filters.SdkSuppress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DiagnosticsTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Before fun keepScreenAwake() {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        listOf("input keyevent KEYCODE_WAKEUP", "wm dismiss-keyguard").forEach { command ->
            android.os.ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand(command)).use { it.readBytes() }
        }
        compose.activity.runOnUiThread { compose.activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    @Test fun debugHubShowsAllFourTools() {
        compose.setContent {
            SignaTheme {
                val controller = rememberNavController()
                NavHost(controller, startDestination = "debug-tools") { developerDestinations(controller) }
            }
        }
        listOf(R.string.testing_video, R.string.testing_camera, R.string.testing_gps, R.string.testing_version).forEach {
            compose.onNodeWithText(compose.activity.getString(it)).assertIsDisplayed()
        }
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        File(compose.activity.getExternalFilesDir(null), "diagnostics-hub.png").outputStream().use {
            image.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    @SdkSuppress(minSdkVersion = 28)
    fun cameraToolRecordsAnalyzedFramesWithoutContributing() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.CAMERA)
        val repository = DiagnosticsRepositoryImpl(context, Dispatchers.IO)
        repository.begin(0)
        val frames = AtomicInteger()
        var active by mutableStateOf(true)
        compose.setContent {
            SignaTheme { TestCameraPreview(active, { frame -> repository.record(frame, null); frames.incrementAndGet() }, {}, Modifier.fillMaxSize()) }
        }
        compose.waitUntil(60_000) { frames.get() >= 10 }
        compose.runOnIdle { active = false }
        compose.waitForIdle()
        val result = JSONObject(repository.finish().json)
        assertTrue(result.getInt("receivedFrames") >= 10)
        assertTrue(result.getString("runtime").isNotEmpty())
    }

    @Test fun reportsRetainWarmupDetectionsAndDistinguishObservationGps() = runBlocking {
        val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
        val repository = DiagnosticsRepositoryImpl(context, Dispatchers.IO)
        val detection = VisionDetection(VisionBox(10f, 20f, 30f, 40f), VisionLabel(0, "P.130", ""), .9f, 7L)
        val frame = VisionFrame(listOf(detection), 15f, FrameTiming(1, 2, 3, 4), runtime = "TEST")
        val location = DeviceLocation(GeoPoint(10.0, 106.0), 5f, 1, false)
        repository.begin(60); repository.record(frame, location)
        val warmup = JSONObject(repository.finish().json)
        assertEquals(0, warmup.getInt("measuredFrames"))
        assertEquals(1, warmup.getInt("receivedFrames"))
        val row = warmup.getJSONArray("samples").getJSONObject(0)
        assertFalse(row.getBoolean("includedInMetrics"))
        assertEquals(10.0, row.getJSONObject("deviceObservationLocation").getDouble("lat"), 0.0)
        assertEquals("P.130", row.getJSONArray("rawDetections").getJSONObject(0).getString("code"))
        repository.begin(0); repository.record(frame, null)
        val measured = JSONObject(repository.finish().json)
        assertEquals(1, measured.getInt("measuredFrames"))
        assertEquals(1, measured.getInt("confirmedTrackIds"))
        assertTrue(measured.getJSONObject("device").has("commit"))
    }
}
