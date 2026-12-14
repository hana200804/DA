package com.signa.app.ui.navigation

import android.Manifest
import android.content.pm.PackageManager
import android.os.ParcelFileDescriptor
import android.provider.Settings
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.signa.app.MainActivity
import com.signa.app.R
import com.signa.app.domain.model.auth.Session
import com.signa.app.domain.model.auth.User
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SessionExpiryUiTest {
    @get:Rule(order = 0)
    val permissions: ExternalResource = object : ExternalResource() {
        override fun before() {
            val app = InstrumentationRegistry.getInstrumentation().targetContext
            listOf(
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.CAMERA
            ).forEach { permission ->
                shell("pm grant ${app.packageName} $permission")
                assertEquals(PackageManager.PERMISSION_GRANTED, app.checkSelfPermission(permission))
            }
        }
    }

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @Test fun catalogKeepsQueryAndOpensSignAfterExpiryOffline() {
        node(R.string.nav_sign).performClick()
        val searchLabel = compose.activity.getString(R.string.sign_catalog_search)
        val list = compose.onNode(hasScrollToIndexAction())
        list.performScrollToNode(hasText(searchLabel))
        compose.onNodeWithText(searchLabel).performTextInput("P.102")

        expireSessionOffline {
            compose.onNode(hasSetTextAction() and hasText("P.102")).assertExists()
            val result = hasText("P.102") and !hasSetTextAction()
            list.performScrollToNode(result)
            compose.onNode(result).assertIsDisplayed().performClick()
            node(R.string.sign_detail_description).assertIsDisplayed()
            capture("danh-muc-het-phien")
        }
    }

    @Test fun driveKeepsCameraControlsAfterExpiryOffline() {
        node(R.string.nav_drive).performClick()
        node(R.string.start_drive).performScrollTo().performClick()
        node(R.string.drive_active_title).assertIsDisplayed()

        expireSessionOffline {
            node(R.string.drive_active_title).assertIsDisplayed()
            capture("camera-het-phien")
            node(R.string.camera_pause).performScrollTo().performClick()
            node(R.string.camera_resume).performScrollTo().assertIsDisplayed()
        }
    }

    private fun expireSessionOffline(verify: () -> Unit) {
        val manager = compose.activity.sessionManager
        val resolver = compose.activity.contentResolver
        val wasAirplane = Settings.Global.getInt(resolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1
        val wasWifi = Settings.Global.getInt(resolver, Settings.Global.WIFI_ON, 0) != 0
        val previous = manager.current
        val session = Session(
            UUID.randomUUID().toString(), User("expiry-test", "Expiry test", "expiry@example.invalid"),
            System.currentTimeMillis() + 60_000
        )
        try {
            runBlocking {
                manager.save(session)
                withTimeout(5_000) { manager.session.first { it?.id == session.id } }
            }
            shell("cmd connectivity airplane-mode enable")
            shell("svc wifi disable")
            assertEquals(1, Settings.Global.getInt(resolver, Settings.Global.AIRPLANE_MODE_ON))
            runBlocking {
                val expiring = session.copy(expiresAtEpochMillis = System.currentTimeMillis() + 3_000)
                manager.save(expiring)
                withTimeout(10_000) {
                    manager.session.first { it == expiring }
                    manager.session.first { it == null }
                }
            }
            verify()
            node(R.string.welcome_back).assertDoesNotExist()
        } finally {
            runBlocking {
                manager.clear(session.id)
                previous?.takeIf { it.expiresAtEpochMillis > System.currentTimeMillis() }?.let { manager.save(it) }
            }
            shell("cmd connectivity airplane-mode ${if (wasAirplane) "enable" else "disable"}")
            shell("svc wifi ${if (wasWifi) "enable" else "disable"}")
        }
    }

    private fun node(label: Int) = compose.onNodeWithText(compose.activity.getString(label))

    private fun capture(name: String) {
        if (InstrumentationRegistry.getArguments().getString("signaExpiryScreenshots") == "true") {
            shell("screencap -p /sdcard/Download/$name.png")
        }
    }

    private fun shell(command: String) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command))
            .use { it.readBytes() }
    }
}
