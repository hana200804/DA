package com.signa.app.domain.model.submission

import com.signa.app.domain.model.map.GeoPoint

/** Đề xuất backend đã nhận. */
data class SubmissionStatus(
    val id: String,
    val signTypeCode: String,
    val status: String,
    val rejectReason: String? = null,
    val signId: String? = null,
    val position: GeoPoint?,
    val receivedAt: String,
    val capturedAt: String
)
