package com.signa.app.diagnostics

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.signa.app.preview.DiagnosticsGpsPreview
import com.signa.app.ui.drive.replay.VideoReplayScreen
import com.signa.app.ui.drive.replay.VideoReplayUiState
import com.signa.app.ui.theme.SignaTheme
import org.junit.Rule
import org.junit.Test

class DiagnosticsSnapshotTest {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5, theme = "android:Theme.Material.Light.NoActionBar")
    @Test fun gps() = paparazzi.snapshot { DiagnosticsGpsPreview() }
    @Test fun video() = paparazzi.snapshot {
        SignaTheme {
            VideoReplayScreen(VideoReplayUiState(), null, {}, {}, {}, {}, {}, {})
        }
    }
}
