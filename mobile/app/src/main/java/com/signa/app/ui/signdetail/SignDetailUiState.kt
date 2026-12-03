package com.signa.app.ui.signdetail

import com.signa.app.domain.model.sign.SignDetail
import com.signa.app.domain.model.sign.SignType

data class SignDetailUiState(
    val detail: SignDetail? = null,
    val type: SignType? = null,
    val loading: Boolean = true,
    val busy: Boolean = false,
    val loadFailed: Boolean = false,
    val actionMessage: Int? = null,
    val reportSubmitted: Boolean = false
)
