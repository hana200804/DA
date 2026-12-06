package com.signa.app.data.remote.signa.dto

import kotlinx.serialization.Serializable

@Serializable
data class SubmissionMetadataDto(
    val clientId: String,
    val signTypeCode: String,
    val confidence: Double,
    val location: SubmissionLocationDto,
    val headingDeg: Int?,
    val source: String,
    val flags: List<String>,
    val model: PhotoModelDto,
    val capturedAt: String
)

@Serializable
data class SubmissionLocationDto(val lat: Double, val lng: Double)

@Serializable
data class SubmissionReceiptDto(val id: String, val status: String)

@Serializable
data class SubmissionPageDto(val items: List<SubmissionItemDto>, val page: Int, val size: Int, val total: Long)

@Serializable
data class SubmissionItemDto(
    val id: String,
    val signTypeCode: String,
    val status: String,
    val rejectReason: String? = null,
    val signId: String? = null,
    val location: SubmissionLocationDto,
    val receivedAt: String,
    val capturedAt: String
)
