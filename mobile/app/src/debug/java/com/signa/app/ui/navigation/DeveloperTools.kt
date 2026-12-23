package com.signa.app.ui.navigation

import android.os.Build
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.signa.app.R
import com.signa.app.ui.components.SignaPage
import com.signa.app.ui.drive.replay.VideoReplayRoute
import com.signa.app.ui.testing.DiagnosticsRoute
import com.signa.app.ui.testing.DiagnosticsTab

@Composable
internal fun DeveloperToolsEntry(controller: NavHostController) {
    TextButton(onClick = { controller.navigate("debug-tools") }) { Text(stringResource(R.string.testing_title)) }
}

internal fun NavGraphBuilder.developerDestinations(controller: NavHostController) {
    val back: () -> Unit = { controller.popBackStack() }
    composable("debug-tools") {
        SignaPage(stringResource(R.string.testing_title), onBack = back) {
            Text(stringResource(R.string.testing_notice))
            if (Build.VERSION.SDK_INT >= 28) {
                TextButton(onClick = { controller.navigate("debug-tools/video") }) { Text(stringResource(R.string.testing_video)) }
            } else Text(stringResource(R.string.testing_api_required))
            TextButton(onClick = { controller.navigate("debug-tools/camera") }) { Text(stringResource(R.string.testing_camera)) }
            TextButton(onClick = { controller.navigate("debug-tools/gps") }) { Text(stringResource(R.string.testing_gps)) }
            TextButton(onClick = { controller.navigate("debug-tools/version") }) { Text(stringResource(R.string.testing_version)) }
        }
    }
    if (Build.VERSION.SDK_INT >= 28) composable("debug-tools/video") { VideoReplayRoute(back) }
    composable("debug-tools/camera") { DiagnosticsRoute(DiagnosticsTab.Camera, back) }
    composable("debug-tools/gps") { DiagnosticsRoute(DiagnosticsTab.Gps, back) }
    composable("debug-tools/version") { DiagnosticsRoute(DiagnosticsTab.Version, back) }
}
