package com.signa.app.ui.navigation

import android.Manifest
import android.content.pm.PackageManager
import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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

    @Test fun signedOutLaunchShowsLoginAndRegistrationCanReturn() = withSession(null) {
        compose.activityRule.scenario.recreate()
        assertLoginOnly()

        compose.onNodeWithText(compose.activity.getString(R.string.register), substring = true).performClick()
        node(R.string.create_account).assertIsDisplayed()
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.back)).performClick()
        assertLoginOnly()
    }

    @Test fun expiryInCatalogReturnsToLogin() = withSession(testSession()) { session ->
        node(R.string.nav_sign).performClick()

        expireSession(requireNotNull(session))
        assertLoginOnly()
    }

    @Test fun expiryDuringDriveReturnsToLogin() = withSession(testSession()) { session ->
        node(R.string.nav_drive).performClick()
        node(R.string.start_drive).performScrollTo().performClick()
        node(R.string.drive_active_title).assertIsDisplayed()

        expireSession(requireNotNull(session))
        assertLoginOnly()
        node(R.string.drive_active_title).assertDoesNotExist()
    }

    private fun withSession(session: Session?, verify: (Session?) -> Unit) {
        val manager = compose.activity.sessionManager
        val previous = runBlocking { withTimeout(5_000) { manager.session.first() } }
        try {
            runBlocking {
                if (session != null) manager.save(session)
                else if (previous != null) manager.clear(previous.id)
                withTimeout(5_000) { manager.session.first { it == session } }
            }
            verify(session)
        } finally {
            runBlocking {
                session?.let { manager.clear(it.id) }
                previous?.takeIf { it.expiresAtEpochMillis > System.currentTimeMillis() }?.let { manager.save(it) }
            }
        }
    }

    private fun testSession() = Session(
        UUID.randomUUID().toString(),
        User("expiry-test", "Expiry test", "expiry@example.invalid"),
        System.currentTimeMillis() + 60_000
    )

    private fun expireSession(session: Session) {
        val manager = compose.activity.sessionManager
        runBlocking {
            val expiring = session.copy(expiresAtEpochMillis = System.currentTimeMillis() + 3_000)
            manager.save(expiring)
            withTimeout(10_000) {
                manager.session.first { it == expiring }
                manager.session.first { it == null }
            }
        }
    }

    private fun assertLoginOnly() {
        val heading = compose.activity.getString(R.string.welcome_back)
        compose.waitUntil(10_000) { compose.onAllNodesWithText(heading).fetchSemanticsNodes().size == 1 }
        node(R.string.welcome_back).assertIsDisplayed()
        listOf(R.string.nav_map, R.string.nav_drive, R.string.nav_sign, R.string.nav_settings, R.string.nav_account)
            .forEach { node(it).assertDoesNotExist() }
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.back)).assertDoesNotExist()
    }

    private fun node(label: Int) = compose.onNodeWithText(compose.activity.getString(label))

    private fun shell(command: String) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command))
            .use { it.readBytes() }
    }
}
