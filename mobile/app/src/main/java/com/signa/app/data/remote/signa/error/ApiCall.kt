package com.signa.app.data.remote.signa.error

import com.signa.app.data.remote.signa.dto.ApiErrorDto
import java.io.IOException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import retrofit2.HttpException

suspend fun <T> apiCall(json: Json, call: suspend () -> T): T {
    try {
        return call()
    } catch (failure: HttpException) {
        val body = failure.response()?.errorBody()?.use { it.string() }
        val error = if (body.isNullOrBlank()) null else try {
            json.decodeFromString<ApiErrorDto>(body)
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
        val retryAfter = failure.response()?.headers()?.get("Retry-After")?.trim()
        val seconds = retryAfter?.toIntOrNull()?.takeIf { it > 0 }
        throw ApiException(failure.code(), error, failure, seconds, retryAfter)
    }
}

class ApiException(
    val status: Int,
    val error: ApiErrorDto?,
    cause: Throwable,
    val retryAfterSeconds: Int? = null,
    /** Giá trị Retry-After nguyên bản (số giây hoặc ngày HTTP). */
    val retryAfter: String? = null
) : IOException("HTTP $status", cause)
