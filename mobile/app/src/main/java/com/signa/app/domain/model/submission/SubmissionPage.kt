package com.signa.app.domain.model.submission

data class SubmissionPage(val items: List<SubmissionStatus>, val page: Int, val size: Int, val total: Long)
