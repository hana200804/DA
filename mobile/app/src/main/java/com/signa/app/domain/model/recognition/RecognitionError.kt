package com.signa.app.domain.model.recognition

enum class RecognitionError { UNAVAILABLE, RATE_LIMITED, PHOTO_TOO_LARGE }

class RecognitionException(
    val failure: RecognitionError,
    val retryAfterSeconds: Long? = null,
    cause: Throwable? = null
) : Exception(failure.name, cause)

/** Ảnh vượt 10 MB khi đọc hoặc sau khi nén. */
class PhotoTooLargeException : Exception("PHOTO_TOO_LARGE")
