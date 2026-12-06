package com.signa.app.ui.sign.detail

import com.signa.app.domain.model.sign.SignDetail
import com.signa.app.domain.model.sign.SignType

data class SignDetailUiState(
    val detail: SignDetail? = null,
    val type: SignType? = null,
    val loading: Boolean = true,
    val busy: Boolean = false,
    val loadFailed: Boolean = false,
    val actionMessage: Int? = null,
    val reportSubmitted: Boolean = false,
    /** Đã đăng nhập; chưa thì đánh giá/báo cáo chuyển sang đăng nhập. */
    val signedIn: Boolean = false,
    val categoryName: String? = null
)
