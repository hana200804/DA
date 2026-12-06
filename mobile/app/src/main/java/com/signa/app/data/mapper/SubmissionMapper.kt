package com.signa.app.data.mapper

import com.signa.app.data.local.database.entity.SubmissionQueueItem
import com.signa.app.data.remote.signa.dto.SubmissionItemDto
import com.signa.app.data.remote.signa.dto.SubmissionLocationDto
import com.signa.app.data.remote.signa.dto.SubmissionMetadataDto
import com.signa.app.data.remote.signa.dto.SubmissionPageDto
import com.signa.app.domain.model.map.GeoPoint
import com.signa.app.domain.model.submission.QueuedSubmission
import com.signa.app.domain.model.submission.SubmissionFailure
import com.signa.app.domain.model.submission.Submission
import com.signa.app.domain.model.submission.SubmissionPage
import com.signa.app.domain.model.submission.SubmissionStatus

fun Submission.toDto() = SubmissionMetadataDto(
    clientId = clientId,
    signTypeCode = signTypeCode,
    confidence = confidence,
    location = SubmissionLocationDto(position.latitude, position.longitude),
    headingDeg = headingDeg,
    source = source.name,
    flags = flags,
    model = model.toPhotoModelDto(),
    capturedAt = capturedAt
)

fun SubmissionQueueItem.toDomain() = QueuedSubmission(clientId, signTypeCode, capturedAt, state, error?.let(::submissionFailure))

/** Cột `error` lưu tên [SubmissionFailure]; bản cũ lưu câu tiếng Việt, coi như bị máy chủ từ chối. */
private fun submissionFailure(value: String) =
    SubmissionFailure.entries.firstOrNull { it.name == value } ?: SubmissionFailure.REJECTED

fun SubmissionItemDto.toDomain() = SubmissionStatus(
    id, signTypeCode, status, rejectReason, signId,
    GeoPoint.fromOrNull(location.lat, location.lng), receivedAt, capturedAt
)

fun SubmissionPageDto.toDomain() = SubmissionPage(items.map { it.toDomain() }, page, size, total)
