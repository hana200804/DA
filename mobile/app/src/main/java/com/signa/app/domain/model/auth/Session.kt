package com.signa.app.domain.model.auth

data class Session(
    val id: String,
    val user: User,
    val expiresAtEpochMillis: Long
) {
    /** Giữ tiền tố "REMOTE:" để không mất cài đặt và hàng đợi đề xuất đã lưu theo khóa cũ. */
    val accountKey get() = "REMOTE:${user.id}"
}
