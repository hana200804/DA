package com.signa.app.domain.usecase

import com.signa.app.domain.model.recognition.SignSighting
import com.signa.app.domain.model.submission.Submission
import com.signa.app.domain.model.submission.SubmissionSource
import com.signa.app.domain.repository.SubmissionRepository
import java.util.UUID
import javax.inject.Inject

/** Biển camera đã theo dõi xong (vị trí + ảnh cắt) thành một đề xuất trong hàng đợi gửi. */
class SubmitDetectionUseCase @Inject constructor(private val submissions: SubmissionRepository) {
    suspend operator fun invoke(sighting: SignSighting) {
        val (owner, geo, capturedAt) = sighting.context
        val submission = Submission(
            clientId = UUID.randomUUID().toString(),
            signTypeCode = sighting.label.code,
            confidence = sighting.confidence,
            position = geo.point,
            headingDeg = geo.headingDeg,
            source = SubmissionSource.CAMERA,
            flags = if (sighting.splitVote) listOf(SPLIT_VOTE_FLAG) else emptyList(),
            model = sighting.model,
            capturedAt = capturedAt.toString()
        )
        submissions.enqueue(owner, submission, sighting.jpeg)
    }

    private companion object {
        const val SPLIT_VOTE_FLAG = "SPLIT_VOTE"
    }
}
