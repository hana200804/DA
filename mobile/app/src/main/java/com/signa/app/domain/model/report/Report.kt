package com.signa.app.domain.model.report

data class Report(
    val id: String,
    val signId: String,
    val reason: ReportReason,
    val description: String? = null,
    val status: ReportStatus,
    val resolution: ReportResolution? = null,
    val resolutionNote: String? = null,
    val createdAt: String,
    val resolvedAt: String? = null,
    val signTypeCode: String? = null,
    val signName: String? = null,
    val signVisible: Boolean? = null,
    val photoUrl: String? = null
)
