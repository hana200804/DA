
package com.signa.app.ui.account.report

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.signa.app.R
import com.signa.app.domain.model.report.ReportReason
import com.signa.app.ui.components.PhotoCaptureDialog
import com.signa.app.ui.components.SignTypeIcon
import com.signa.app.ui.components.title

@Composable
internal fun SignReportDialogRoute(onClose: () -> Unit, onSent: () -> Unit, model: ReportViewModel = hiltViewModel()) {
    val state by model.draft.collectAsStateWithLifecycle()
    val history by model.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var camera by rememberSaveable { mutableStateOf(false) }
    var imageError by rememberSaveable { mutableStateOf<Int?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) camera = true else imageError = R.string.report_camera_permission
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) {
        it?.let { uri -> model.preparePhoto(uri.toString()) }
    }
    LaunchedEffect(state.sent) { if (state.sent) onSent() }
    SignReportDialog(
        state, history.signedIn == true, imageError, onClose, model::loadSign,
        onCamera = {
            imageError = null
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                camera = true
            } else permission.launch(Manifest.permission.CAMERA)
        },
        onGallery = {
            imageError = null
            runCatching { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                .onFailure { imageError = R.string.report_gallery_unavailable }
        },
        onRemove = { imageError = null; model.removePhoto() },
        onSend = { reason, description -> imageError = null; model.send(reason, description) }
    )
    if (camera) PhotoCaptureDialog(
        onClose = { camera = false },
        onError = { camera = false; imageError = R.string.report_camera_unavailable },
        onPhoto = { uri, file -> camera = false; model.preparePhoto(uri.toString()) { file.delete() } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SignReportDialog(
    state: SignReportDraftState,
    signedIn: Boolean,
    imageError: Int?,
    onClose: () -> Unit,
    onRetry: () -> Unit,
    onCamera: () -> Unit,
    onGallery: () -> Unit,
    onRemove: () -> Unit,
    onSend: (ReportReason, String) -> Unit
) {
    var reason by rememberSaveable { mutableStateOf<ReportReason?>(null) }
    var description by rememberSaveable { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val origin = remember { mutableStateOf(Offset.Zero) }
    val bounds = remember { mutableStateOf<Rect?>(null) }
    val enabled = !state.busy && !state.preparingPhoto
    Surface(
        Modifier.fillMaxWidth(.92f).widthIn(max = 460.dp)
            .onGloballyPositioned { origin.value = it.positionInRoot() }
            .pointerInput(focus, keyboard) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (bounds.value?.contains(down.position + origin.value) == false) {
                        focus.clearFocus()
                        keyboard?.hide()
                    }
                }
            },
        shape = MaterialTheme.shapes.extraLarge, tonalElevation = 3.dp
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.report_sign), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = onClose, enabled = !state.busy) {
                    Icon(painterResource(R.drawable.ic_close), stringResource(R.string.close))
                }
            }
            val code = state.code
            when {
                state.loading -> CircularProgressIndicator()
                code == null -> TextButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
                !signedIn -> Text(stringResource(R.string.contribution_sign_in))
                else -> {
                    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            SignTypeIcon(code, null, null, 40.dp)
                            Column {
                                Text(state.name ?: code, style = MaterialTheme.typography.titleMedium)
                                Text(code, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { if (enabled) expanded = it }) {
                        OutlinedTextField(reason?.let { stringResource(it.title()) }.orEmpty(), {},
                            Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled).fillMaxWidth(),
                            label = { Text(stringResource(R.string.report_reason_label)) },
                            readOnly = true, enabled = enabled,
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) })
                        ExposedDropdownMenu(expanded, { expanded = false }) {
                            ReportReason.entries.forEach { choice ->
                                DropdownMenuItem(text = { Text(stringResource(choice.title())) }, onClick = {
                                    reason = choice
                                    expanded = false
                                })
                            }
                        }
                    }
                    OutlinedTextField(description, { description = it },
                        Modifier.fillMaxWidth().onGloballyPositioned { bounds.value = it.boundsInRoot() },
                        enabled = enabled, minLines = 2, maxLines = 4, label = {
                            Text(stringResource(if (reason == ReportReason.OTHER) R.string.sign_report_description
                                else R.string.report_description_optional))
                        })
                    Text(stringResource(R.string.report_attachment_label), style = MaterialTheme.typography.titleSmall)
                    state.photo?.let { photo ->
                        val bitmap = remember(photo) {
                            BitmapFactory.decodeByteArray(photo.bytes, 0, photo.bytes.size,
                                BitmapFactory.Options().apply { inSampleSize = 2 })?.asImageBitmap()
                        }
                        bitmap?.let { Image(it, stringResource(R.string.report_attachment_label),
                            Modifier.fillMaxWidth().height(125.dp)) }
                    }
                    if (state.preparingPhoto) CircularProgressIndicator()
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = onCamera, enabled = enabled, modifier = Modifier.weight(1f)) {
                            Text(stringResource(if (state.photo == null) R.string.report_camera else R.string.report_retake))
                        }
                        OutlinedButton(onClick = onGallery, enabled = enabled, modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.report_gallery))
                        }
                    }
                    if (state.photo != null) TextButton(onClick = onRemove, enabled = enabled) {
                        Text(stringResource(R.string.sign_report_remove_photo))
                    }
                    Button(onClick = { reason?.let { onSend(it, description) } },
                        enabled = enabled && reason != null, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(if (state.busy) R.string.report_sending else R.string.sign_report_send))
                    }
                }
            }
            (imageError ?: state.message)?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
        }
    }
}
