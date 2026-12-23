package com.signa.app.ui.account.submission

import com.signa.app.domain.model.submission.QueuedSubmission
import com.signa.app.domain.model.map.GeoPoint

data class SubmissionItemUiState(
    val id: String,
    val code: String,
    val status: String,
    val date: String,
    val reason: String?,
    val signId: String?,
    val position: GeoPoint? = null,
    val receivedAt: String? = null,
    val name: String? = null
)

data class SubmissionUiState(
    val signedIn: Boolean = false,
    val loading: Boolean = true,
    val failed: Boolean = false,
    val local: List<QueuedSubmission> = emptyList(),
    val items: List<SubmissionItemUiState> = emptyList(),
    val group: Int = 0
)
