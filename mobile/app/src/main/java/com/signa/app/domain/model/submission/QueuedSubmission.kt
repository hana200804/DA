package com.signa.app.domain.model.submission

/** Đề xuất còn trong hàng đợi trên máy. */
data class QueuedSubmission(
    val clientId: String,
    val signTypeCode: String,
    val capturedAt: String,
    val state: String,
    val failure: SubmissionFailure?
)

/** Lý do một đề xuất trong hàng đợi bị bỏ, không gửi lại nữa. */
enum class SubmissionFailure {
    /** Backend trả lỗi 4xx cố định (dữ liệu sai, không có quyền, ảnh quá lớn). */
    REJECTED,
    /** Ảnh hoặc metadata trên máy không hợp lệ nên không gửi được. */
    INVALID
}
