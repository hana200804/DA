package com.signa.app.ui.sign

import android.graphics.BitmapFactory
import android.os.ParcelFileDescriptor
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.signa.app.R
import com.signa.app.data.mapper.toDomain
import com.signa.app.data.remote.signa.dto.SignCatalogSnapshot
import com.signa.app.ui.components.SignTypeIcon
import com.signa.app.ui.sign.catalog.SignTypeDescription
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OfflineSignCatalogTest {
    @get:Rule val compose = createComposeRule()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    @Test
    fun showsBundledIconsAndMeaningInAirplaneMode() {
        val catalog = context.assets.open("sign-catalog-v1.json").bufferedReader().use {
            Json.decodeFromString<SignCatalogSnapshot>(it.readText())
        }
        assertEquals(46, catalog.types.items.size)
        catalog.types.items.forEach { type ->
            assertTrue("Thiếu mô tả: ${type.code}", !type.description.isNullOrBlank())
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.assets.open("sign-icons/${type.code}.png").use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            assertTrue(type.code, bounds.outWidth in 1..128 && bounds.outHeight in 1..128)
            assertEquals(type.code, 128, maxOf(bounds.outWidth, bounds.outHeight))
        }
        val resolver = context.contentResolver
        val wasAirplane = Settings.Global.getInt(resolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1
        val wasWifi = Settings.Global.getInt(resolver, Settings.Global.WIFI_ON, 0) != 0
        try {
            shell("cmd connectivity airplane-mode enable")
            shell("svc wifi disable")
            assertEquals(1, Settings.Global.getInt(resolver, Settings.Global.AIRPLANE_MODE_ON))

            val item = catalog.types.items.first { it.code == "P.102" }
            val offlineItem = catalog.types.items.first { it.code == "W.224" }
            val description = context.getString(R.string.sign_catalog_illustration)
            compose.setContent {
                Column {
                    SignTypeIcon(item.code, item.iconUrl, item.speedKmh, 40.dp, description = description)
                    SignTypeDescription(offlineItem.copy(iconUrl = "http://127.0.0.1:1/offline.png").toDomain(), null)
                }
            }
            compose.waitUntil(10_000) {
                compose.onAllNodes(hasContentDescription(description)).fetchSemanticsNodes().size == 2
            }
            compose.onNodeWithText(checkNotNull(offlineItem.description)).assertIsDisplayed()
        } finally {
            shell("cmd connectivity airplane-mode ${if (wasAirplane) "enable" else "disable"}")
            shell("svc wifi ${if (wasWifi) "enable" else "disable"}")
        }
    }

    private fun shell(command: String) {
        ParcelFileDescriptor.AutoCloseInputStream(
            instrumentation.uiAutomation.executeShellCommand(command)
        ).use { it.readBytes() }
    }
}
