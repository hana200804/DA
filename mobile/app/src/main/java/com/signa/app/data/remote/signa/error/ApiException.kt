package com.signa.app.data.remote.signa.error

import com.signa.app.data.remote.signa.dto.ApiErrorDto
import java.io.IOException

class ApiException(
    val status: Int,
    val error: ApiErrorDto?,
    cause: Throwable,
    val retryAfterSeconds: Int? = null
) : IOException("HTTP $status", cause)
