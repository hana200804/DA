package com.signa.app.ui.account.report

import com.signa.app.domain.model.report.Report

data class ReportUiState(
    val signedIn: Boolean? = null,
    val reports: List<Report> = emptyList(),
    val page: Int = 0,
    val hasMore: Boolean = false,
    val loading: Boolean = false,
    val failed: Boolean = false
)
