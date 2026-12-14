package com.signa.app.data.remote.signa.dto

import com.signa.app.domain.model.report.ReportReason
import com.signa.app.domain.model.report.ReportResolution
import com.signa.app.domain.model.report.ReportStatus
import kotlinx.serialization.Serializable

@Serializable
data class ReportDraftDto(val reason: ReportReason, val description: String? = null)

@Serializable
data class ReportReceiptDto(val id: String, val status: ReportStatus)

@Serializable
data class ReportDto(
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

@Serializable
data class ReportPageDto(val items: List<ReportDto>, val page: Int, val size: Int, val total: Long)
