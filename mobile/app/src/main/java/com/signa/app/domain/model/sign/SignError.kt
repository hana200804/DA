package com.signa.app.domain.model.sign

/** Lý do backend từ chối đánh giá hoặc báo cáo biển. */
enum class SignError { CONFLICT, FORBIDDEN, OWN_SUBMISSION, BAD_PHOTO }

class SignException(val error: SignError, cause: Throwable? = null) : Exception(error.name, cause)
