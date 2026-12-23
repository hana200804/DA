package com.signa.app.ui.testing.components

import androidx.camera.view.PreviewView
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.signa.app.domain.model.recognition.CameraStatus
import com.signa.app.domain.model.recognition.VisionFrame
import com.signa.app.vision.analyzer.FrameAnalyzer
import com.signa.app.vision.camera.CameraController

/** Debug camera lifecycle adapter, equivalent to the production CameraPreview boundary.
 * Captures no contribution evidence; records every analyzed frame before UI coalescing.
 */
@Composable
@androidx.annotation.OptIn(androidx.camera.view.TransformExperimental::class)
internal fun TestCameraPreview(
    active: Boolean,
    onFrame: (VisionFrame) -> Unit,
    onStatus: (CameraStatus) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val frame by rememberUpdatedState(onFrame)
    val status by rememberUpdatedState(onStatus)
    val view = remember(context) { PreviewView(context).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE } }
    AndroidView(factory = { view }, modifier = modifier)
    DisposableEffect(active, view, owner) {
        val controller = if (active) CameraController(context, view, owner,
            createAnalyzer = { error -> FrameAnalyzer(context, captureSource = { null }, onSighting = {},
                onFrame = { _, _ -> }, onError = error, onAnalyzedFrame = { frame(it) }) },
            onStatus = { status(it) }) else null
        onDispose { controller?.close() }
    }
}
