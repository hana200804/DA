package com.signa.app.data.repository

import com.signa.app.data.mapper.toDomain
import com.signa.app.data.remote.signa.api.RecognitionApi
import com.signa.app.data.remote.signa.client.jpegMediaType
import com.signa.app.data.remote.signa.error.ApiException
import com.signa.app.data.remote.signa.error.apiCall
import com.signa.app.domain.model.recognition.RecognitionError
import com.signa.app.domain.model.recognition.RecognitionException
import com.signa.app.domain.model.recognition.RecognitionModelOptions
import com.signa.app.domain.model.recognition.RecognitionResult
import com.signa.app.domain.repository.RecognitionRepository
import java.time.Clock
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import kotlinx.serialization.json.Json
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

class RecognitionRepositoryImpl @Inject constructor(
    private val api: RecognitionApi,
    private val json: Json,
    private val clock: Clock
) : RecognitionRepository {
    override suspend fun models(): RecognitionModelOptions = request { api.models() }.toDomain()

    override suspend fun detect(jpeg: ByteArray, model: String?): RecognitionResult = request {
        api.detect(
            MultipartBody.Part.createFormData("image", "photo.jpg", jpeg.toRequestBody(jpegMediaType)),
            model?.let { MultipartBody.Part.createFormData("model", it) }
        )
    }.toDomain()

    /** Lỗi chung của API đi qua [apiCall]; ở đây chỉ đổi các mã riêng của dịch vụ nhận diện sang lỗi domain. */
    private suspend fun <T> request(block: suspend () -> T): T = try {
        apiCall(json, block)
    } catch (failure: ApiException) {
        val code = failure.error?.code
        throw when {
            failure.status == 503 && code == "RECOGNITION_UNAVAILABLE" ->
                RecognitionException(RecognitionError.UNAVAILABLE, cause = failure)
            failure.status == 429 && code == "RATE_LIMITED" ->
                RecognitionException(RecognitionError.RATE_LIMITED, retryAfterSeconds(failure.retryAfter), failure)
            failure.status == 413 -> RecognitionException(RecognitionError.PHOTO_TOO_LARGE, cause = failure)
            else -> failure
        }
    }

    private fun retryAfterSeconds(value: String?): Long? {
        if (value == null) return null
        return value.toLongOrNull()?.coerceAtLeast(0) ?: runCatching {
            val at = ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME)
            (at.toEpochSecond() - clock.instant().epochSecond).coerceAtLeast(0)
        }.getOrNull()
    }
}
