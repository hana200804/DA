
package com.signa.app.ui.components

import android.net.Uri
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.signa.app.R
import java.io.File

@Composable
internal fun PhotoCaptureDialog(onClose: () -> Unit, onError: () -> Unit, onPhoto: (Uri, File) -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val error by rememberUpdatedState(onError)
    val photo by rememberUpdatedState(onPhoto)
    val executor = remember(context) { ContextCompat.getMainExecutor(context) }
    val controller = remember(context) {
        LifecycleCameraController(context).apply { setEnabledUseCases(CameraController.IMAGE_CAPTURE) }
    }
    val preview = remember(context) {
        PreviewView(context).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE }
    }
    var streaming by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var active by remember { mutableStateOf(true) }
    val close = {
        active = false
        onClose()
    }
    DisposableEffect(owner, preview, controller) {
        val observer = Observer<PreviewView.StreamState> { streaming = it == PreviewView.StreamState.STREAMING }
        preview.previewStreamState.observe(owner, observer)
        runCatching {
            preview.controller = controller
            controller.bindToLifecycle(owner)
            val initialization = controller.initializationFuture
            initialization.addListener({ if (active && runCatching { initialization.get() }.isFailure) error() }, executor)
        }.onFailure { error() }
        onDispose {
            active = false
            preview.previewStreamState.removeObserver(observer)
            preview.controller = null
            controller.unbind()
        }
    }
    Dialog(onDismissRequest = close,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            AndroidView(factory = { preview }, modifier = Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
                FilledTonalIconButton(onClick = close, modifier = Modifier.align(Alignment.TopEnd)) {
                    Icon(painterResource(R.drawable.ic_close), stringResource(R.string.camera_exit))
                }
                FilledIconButton(
                    modifier = Modifier.align(Alignment.BottomCenter),
                    enabled = streaming && !busy,
                    onClick = {
                        busy = true
                        var output: File? = null
                        try {
                            val dir = File(context.cacheDir, "recognition-capture")
                            dir.mkdirs()
                            val file = File.createTempFile("signa-photo-", ".jpg", dir)
                            output = file
                            val uri = FileProvider.getUriForFile(context, context.packageName + ".recognition.capture", file)
                            controller.takePicture(ImageCapture.OutputFileOptions.Builder(file).build(), executor,
                                object : ImageCapture.OnImageSavedCallback {
                                    override fun onImageSaved(result: ImageCapture.OutputFileResults) {
                                        if (active) {
                                            active = false
                                            photo(uri, file)
                                        } else file.delete()
                                    }
                                    override fun onError(exception: ImageCaptureException) {
                                        file.delete()
                                        if (active) error()
                                    }
                                })
                        } catch (_: Exception) {
                            output?.delete()
                            if (active) error()
                        }
                    }
                ) {
                    Icon(painterResource(R.drawable.ic_camera), stringResource(R.string.report_camera))
                }
            }
        }
    }
}
