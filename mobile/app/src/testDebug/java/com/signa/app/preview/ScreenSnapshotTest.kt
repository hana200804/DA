package com.signa.app.preview

import androidx.compose.runtime.Composable
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.NightMode
import org.junit.Rule
import org.junit.Test

/**
 * Xuất các preview trong ScreenPreviews.kt ra PNG để đưa lên Figma.
 * Bỏ SignaAppPreview vì AuthNavHost cần Hilt; màn hình đó trùng với ảnh login.
 * Chạy `./gradlew :app:recordPaparazziDebug`; ảnh nằm ở `app/src/test/snapshots/images/`.
 */
class ScreenSnapshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = PHONE)

    @Test fun map() = snap("map") { MapPreview() }
    @Test fun mapDark() = snap("map-dark", PHONE_DARK) { MapPreview() }
    @Test fun settings() = snap("settings") { SettingsPreview() }
    @Test fun settingsLargeText() = snap("settings-large-text", PHONE.copy(fontScale = 1.5f)) { SettingsPreview() }
    @Test fun login() = snap("login") { LoginPreview() }
    @Test fun register() = snap("register") { RegisterPreview() }
    @Test fun forgotPassword() = snap("forgot-password") { ForgotPreview() }
    @Test fun resetPassword() = snap("reset-password") { ResetPreview() }
    @Test fun changePassword() = snap("change-password") { ChangePreview() }
    @Test fun account() = snap("account") { AccountPreview() }
    @Test fun accountDark() = snap("account-dark", PHONE_DARK) { AccountPreview() }

    private fun snap(name: String, config: DeviceConfig = PHONE, content: @Composable () -> Unit) {
        if (config != PHONE) paparazzi.unsafeUpdateConfig(deviceConfig = config)
        paparazzi.snapshot(name) { content() }
    }

    private companion object {
        val PHONE = DeviceConfig.PIXEL_5
        val PHONE_DARK = PHONE.copy(nightMode = NightMode.NIGHT)
    }
}
