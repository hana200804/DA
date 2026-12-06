package com.signa.app.domain.model.submission

import com.signa.app.domain.model.map.GeoPoint
import com.signa.app.domain.model.recognition.RecognitionModel

/** Đề xuất biển gửi lên backend kèm ảnh cắt; clientId giữ nguyên khi gửi lại để backend chống trùng. */
data class Submission(
    val clientId: String,
    val signTypeCode: String,
    val confidence: Double,
    val position: GeoPoint,
    val headingDeg: Int?,
    val source: SubmissionSource,
    val flags: List<String>,
    val model: RecognitionModel,
    val capturedAt: String
)

/** Giới hạn ảnh cắt kèm đề xuất theo hợp đồng API. */
const val MAX_CROP_BYTES = 200 * 1024
