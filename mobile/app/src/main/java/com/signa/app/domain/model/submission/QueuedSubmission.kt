package com.signa.app.domain.model.submission

/** Đề xuất còn trong hàng đợi trên máy. */
data class QueuedSubmission(
    val clientId: String,
    val signTypeCode: String,
    val capturedAt: String,
    val state: String,
    val error: String?
)
