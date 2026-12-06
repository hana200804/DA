package com.signa.app.domain.model.report

data class ReportPage(val items: List<Report>, val page: Int, val size: Int, val total: Long)
