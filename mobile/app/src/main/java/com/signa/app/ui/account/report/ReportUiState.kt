package com.signa.app.ui.account.report

import com.signa.app.domain.model.report.Report
import com.signa.app.domain.model.report.ReportPhoto

data class ReportUiState(
    val signedIn: Boolean? = null,
    val reports: List<Report> = emptyList(),
    val loading: Boolean = false,
    val failed: Boolean = false,
    val group: Int = 0
)

internal data class SignReportDraftState(
    val code: String? = null,
    val name: String? = null,
    val loading: Boolean = true,
    val busy: Boolean = false,
    val preparingPhoto: Boolean = false,
    val photo: ReportPhoto? = null,
    val message: Int? = null,
    val sent: Boolean = false
)
