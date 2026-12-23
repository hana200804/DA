package com.signa.app.ui.sign.recognition

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.signa.app.ui.components.PhotoCaptureDialog

@Composable
internal fun RecognitionRoute(
    viewModel: RecognitionViewModel = hiltViewModel(),
    content: @Composable (takePhoto: () -> Unit, choosePhoto: () -> Unit) -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    var cameraOpen by rememberSaveable { mutableStateOf(false) }
    var pendingIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var pendingCode by rememberSaveable { mutableStateOf("") }

    fun granted(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        if (allowed) cameraOpen = true else viewModel.showMessage("Hãy cấp quyền máy ảnh để chụp ảnh.")
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { viewModel.load(it, temporaryFile = null) }
    }
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        val index = pendingIndex
        pendingIndex = null
        if (index != null && it.values.any { allowed -> allowed }) viewModel.submit(index, pendingCode)
        else viewModel.showMessage("Cần quyền vị trí để gửi đề xuất.")
    }

    val takePhoto = {
        viewModel.show()
        if (granted(Manifest.permission.CAMERA)) cameraOpen = true
        else cameraPermission.launch(Manifest.permission.CAMERA)
    }
    val choosePhoto = {
        try {
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } catch (_: Exception) {
            viewModel.show()
            viewModel.showMessage("Không mở được thư viện ảnh.")
        }
    }
    if (cameraOpen) {
        PhotoCaptureDialog(
            onClose = { cameraOpen = false },
            onError = {
                cameraOpen = false
                viewModel.showMessage("Không mở được máy ảnh.")
            },
            onPhoto = { uri, file ->
                cameraOpen = false
                viewModel.load(uri, file)
            }
        )
    }
    if (!state.open) {
        content(takePhoto, choosePhoto)
        return
    }

    BackHandler { viewModel.close() }
    RecognitionScreen(
        state = state,
        onBack = viewModel::close,
        onTakePhoto = takePhoto,
        onChoosePhoto = choosePhoto,
        onRefreshModels = viewModel::refreshModels,
        onModel = viewModel::chooseModel,
        onDetect = viewModel::detect,
        onSubmit = { index, code ->
            if (granted(Manifest.permission.ACCESS_COARSE_LOCATION) || granted(Manifest.permission.ACCESS_FINE_LOCATION)) {
                viewModel.submit(index, code)
            } else {
                pendingIndex = index
                pendingCode = code
                locationPermission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            }
        }
    )
}
