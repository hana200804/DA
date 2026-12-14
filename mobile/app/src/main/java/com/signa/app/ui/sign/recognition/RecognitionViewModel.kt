package com.signa.app.ui.sign.recognition

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.signa.app.domain.model.location.LocationResult
import com.signa.app.domain.model.map.GeoPoint
import com.signa.app.domain.model.recognition.PhotoTooLargeException
import com.signa.app.domain.model.recognition.PreparedPhoto
import com.signa.app.domain.model.recognition.RecognitionError
import com.signa.app.domain.model.recognition.RecognitionException
import com.signa.app.domain.model.submission.Submission
import com.signa.app.domain.model.submission.SubmissionSource
import com.signa.app.domain.repository.AuthRepository
import com.signa.app.domain.repository.LocationRepository
import com.signa.app.domain.repository.RecognitionRepository
import com.signa.app.domain.repository.SettingsRepository
import com.signa.app.domain.repository.SubmissionRepository
import com.signa.app.domain.vision.PhotoProcessor
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import java.time.Clock
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class RecognitionViewModel @Inject constructor(
    private val photos: PhotoProcessor,
    private val recognition: RecognitionRepository,
    private val submissions: SubmissionRepository,
    private val locations: LocationRepository,
    private val settings: SettingsRepository,
    private val auth: AuthRepository,
    private val clock: Clock
) : ViewModel() {
    private val mutableState = MutableStateFlow(RecognitionUiState())
    val state = mutableState.asStateFlow()
    val session = auth.session
    private var capturedAt: String? = null
    private var location: GeoPoint? = null
    private var locationJob: Job? = null
    private var photo: PreparedPhoto? = null
    private val draftMetadata = mutableMapOf<Int, Submission>()

    fun load(uri: Uri, temporaryFile: File?) {
        locationJob?.cancel()
        location = null
        photo = null
        capturedAt = clock.instant().toString()
        draftMetadata.clear()
        mutableState.update {
            it.copy(open = true, bitmap = null, result = null, busy = true, message = null, queued = emptySet())
        }
        if (auth.currentSession != null) {
            locationJob = viewModelScope.launch { location = currentPosition() }
        }
        if (state.value.models == null) refreshModels()
        viewModelScope.launch {
            try {
                val prepared = photos.prepare(uri.toString())
                val bitmap = withContext(Dispatchers.Default) {
                    requireNotNull(BitmapFactory.decodeByteArray(prepared.jpeg, 0, prepared.jpeg.size))
                }
                photo = prepared
                mutableState.update { it.copy(bitmap = bitmap) }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                showMessage(if (error is PhotoTooLargeException) "Ảnh vượt quá 10 MB." else "Không đọc được ảnh đã chọn.")
            } finally {
                temporaryFile?.delete()
                mutableState.update { it.copy(busy = false) }
            }
        }
    }

    fun refreshModels() {
        if (state.value.modelsLoading) return
        mutableState.update { it.copy(modelsLoading = true, modelsError = null) }
        viewModelScope.launch {
            try {
                val models = recognition.models()
                mutableState.update { it.copy(models = models) }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                mutableState.update { it.copy(modelsError = recognitionMessage(error)) }
            } finally {
                mutableState.update { it.copy(modelsLoading = false) }
            }
        }
    }

    fun chooseModel(model: String?) {
        if (state.value.busy) return
        mutableState.update { it.copy(model = model) }
    }

    fun detect() {
        val snapshot = state.value
        val prepared = photo ?: return
        if (snapshot.busy) return
        mutableState.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            try {
                val result = recognition.detect(prepared.jpeg, snapshot.model)
                draftMetadata.clear()
                mutableState.update { it.copy(result = result, queued = emptySet()) }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                showMessage(recognitionMessage(error))
            } finally {
                mutableState.update { it.copy(busy = false) }
            }
        }
    }

    fun submit(index: Int, code: String) {
        val snapshot = state.value
        val prepared = photo ?: return
        val result = snapshot.result ?: return
        val detection = result.detections.getOrNull(index) ?: return
        val time = capturedAt ?: return
        if (snapshot.busy || index in snapshot.queued) return
        val owner = auth.currentSession
        if (owner == null) {
            showMessage("Bạn cần đăng nhập để gửi đề xuất.")
            return
        }
        val typeCode = code.trim()
        if (typeCode.isEmpty() || typeCode.length > 30) {
            showMessage("Mã biển phải có từ 1 đến 30 ký tự.")
            return
        }

        mutableState.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            try {
                if (!settings.settingsFor(owner).first().contributionEnabled) {
                    showMessage("Hãy bật đóng góp dữ liệu trong Cài đặt để gửi đề xuất.")
                    return@launch
                }
                locationJob?.join()
                val point = location ?: currentPosition()?.also { location = it }
                if (point == null) {
                    showMessage("Chưa lấy được vị trí. Hãy cấp quyền vị trí, bật GPS và thử lại.")
                    return@launch
                }
                val jpeg = photos.crop(prepared, result.image, detection.box)
                val flags = if (typeCode == detection.signTypeCode) emptyList() else listOf("USER_EDITED")
                val metadata = draftMetadata[index]?.copy(signTypeCode = typeCode, flags = flags) ?: Submission(
                    clientId = UUID.randomUUID().toString(),
                    signTypeCode = typeCode,
                    confidence = detection.confidence,
                    position = point,
                    headingDeg = null,
                    source = SubmissionSource.PHOTO,
                    flags = flags,
                    model = result.model,
                    capturedAt = time
                )
                draftMetadata[index] = metadata
                submissions.enqueue(owner, metadata, jpeg)
                mutableState.update {
                    it.copy(queued = it.queued + index, message = "Đã lưu đề xuất để gửi. Xem trạng thái trong Đề xuất của tôi.")
                }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                showMessage("Không lưu được đề xuất. Vui lòng thử lại.")
            } finally {
                mutableState.update { it.copy(busy = false) }
            }
        }
    }

    fun showMessage(message: String) {
        mutableState.update { it.copy(message = message) }
    }

    fun show() {
        mutableState.update { it.copy(open = true, message = null) }
    }

    fun close() {
        if (state.value.busy) return
        locationJob?.cancel()
        location = null
        photo = null
        capturedAt = null
        draftMetadata.clear()
        mutableState.update { it.copy(open = false, bitmap = null, result = null, message = null, queued = emptySet()) }
    }

    private suspend fun currentPosition(): GeoPoint? =
        (locations.currentLocation() as? LocationResult.Available)?.location?.point

    private fun recognitionMessage(error: Exception): String = when (error) {
        is RecognitionException -> when (error.failure) {
            RecognitionError.UNAVAILABLE -> "Dịch vụ nhận diện tạm thời không khả dụng. Vui lòng thử lại sau."
            RecognitionError.RATE_LIMITED -> error.retryAfterSeconds?.takeIf { it > 0 }
                ?.let { "Bạn đã gửi quá nhiều yêu cầu. Vui lòng thử lại sau $it giây." }
                ?: "Bạn đã gửi quá nhiều yêu cầu. Vui lòng thử lại sau."
            RecognitionError.PHOTO_TOO_LARGE -> "Ảnh vượt quá giới hạn tải lên."
        }
        is PhotoTooLargeException -> "Ảnh vượt quá 10 MB."
        is java.io.IOException -> "Không kết nối được dịch vụ nhận diện. Vui lòng thử lại."
        else -> "Không nhận diện được ảnh. Vui lòng thử lại."
    }
}
