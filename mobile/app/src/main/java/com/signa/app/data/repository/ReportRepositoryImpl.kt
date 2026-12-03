package com.signa.app.data.repository

import com.signa.app.data.mapper.toDomain
import com.signa.app.data.mapper.toDto
import com.signa.app.data.remote.signa.api.ReportApi
import com.signa.app.data.remote.signa.error.apiCall
import com.signa.app.domain.model.report.ReportDraft
import com.signa.app.domain.model.report.ReportPhoto
import com.signa.app.domain.repository.ReportRepository
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

class ReportRepositoryImpl(
    private val api: ReportApi,
    private val json: Json
) : ReportRepository {
    override suspend fun report(signId: String, report: ReportDraft, photo: ReportPhoto?) = signFeedback {
        apiCall(json) {
            val metadata = report.toDto()
            if (photo == null) api.report(signId, metadata)
            else {
                val metadataBody = json.encodeToString(metadata).toRequestBody("application/json".toMediaType())
                api.reportWithPhoto(
                    signId,
                    MultipartBody.Part.createFormData("metadata", "metadata.json", metadataBody),
                    MultipartBody.Part.createFormData("photo", photo.filename, photo.bytes.toRequestBody(photo.mimeType.toMediaType()))
                )
            }
        }.toDomain()
    }

    override suspend fun myReports(page: Int) = apiCall(json) { api.myReports(page, REPORT_PAGE_SIZE) }.toDomain()
}

internal const val REPORT_PAGE_SIZE = 20
