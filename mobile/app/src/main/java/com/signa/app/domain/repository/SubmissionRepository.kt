package com.signa.app.domain.repository

import com.signa.app.domain.model.auth.Session
import com.signa.app.domain.model.recognition.SignSighting
import com.signa.app.domain.model.submission.QueuedSubmission
import com.signa.app.domain.model.submission.Submission
import com.signa.app.domain.model.submission.SubmissionPage
import kotlinx.coroutines.flow.Flow

interface SubmissionRepository {
    /** Lên lịch gửi lại hàng đợi khi có mạng; gọi một lần khi ứng dụng mở. */
    fun startSync()
    fun observeQueue(session: Session): Flow<List<QueuedSubmission>>
    suspend fun enqueue(session: Session, submission: Submission, jpeg: ByteArray)
    /** Biển camera đã theo dõi xong (vị trí + ảnh cắt) thành một đề xuất trong hàng đợi gửi. */
    suspend fun enqueueSighting(sighting: SignSighting)
    suspend fun submitted(userId: String, page: Int, size: Int): SubmissionPage
}
