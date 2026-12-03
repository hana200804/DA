package com.signa.app.domain.repository

import com.signa.app.domain.model.report.ReportDraft
import com.signa.app.domain.model.report.ReportPage
import com.signa.app.domain.model.report.ReportPhoto
import com.signa.app.domain.model.report.ReportReceipt

/** Báo cáo biển sai và danh sách báo cáo của tài khoản. */
interface ReportRepository {
    suspend fun report(signId: String, report: ReportDraft, photo: ReportPhoto?): ReportReceipt
    suspend fun myReports(page: Int): ReportPage
}
