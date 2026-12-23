package com.signa.app.data.mapper

import com.signa.app.data.remote.signa.dto.ReportDraftDto
import com.signa.app.data.remote.signa.dto.ReportDto
import com.signa.app.data.remote.signa.dto.ReportPageDto
import com.signa.app.data.remote.signa.dto.ReportReceiptDto
import com.signa.app.domain.model.report.Report
import com.signa.app.domain.model.report.ReportDraft
import com.signa.app.domain.model.report.ReportPage
import com.signa.app.domain.model.report.ReportReceipt

fun ReportDraft.toDto() = ReportDraftDto(reason, description)

fun ReportReceiptDto.toDomain() = ReportReceipt(id, status)

fun ReportDto.toDomain() = Report(
    id, signId, reason, description, status, resolution, resolutionNote, createdAt, resolvedAt,
    signTypeCode, signName, signVisible, photoUrl
)

fun ReportPageDto.toDomain() = ReportPage(items.map { it.toDomain() }, page, size, total)
