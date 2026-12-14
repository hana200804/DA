package com.signa.app.ui.account.submission

import androidx.lifecycle.viewModelScope
import com.signa.app.domain.model.auth.Session
import com.signa.app.domain.model.auth.User
import com.signa.app.domain.model.recognition.SignSighting
import com.signa.app.domain.model.submission.QueuedSubmission
import com.signa.app.domain.model.submission.Submission
import com.signa.app.domain.model.submission.SubmissionPage
import com.signa.app.domain.model.submission.SubmissionStatus
import com.signa.app.domain.repository.SubmissionRepository
import com.signa.app.fake.FakeAuthRepository
import com.signa.app.fake.FakeSignCatalogRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SubmissionViewModelTest {
    @Test fun refreshMovesAnOlderSubmissionIntoApproved() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val auth = FakeAuthRepository().apply {
            session.value = Session("test", User("u", "An", "an@example.com"), Long.MAX_VALUE)
        }
        val repository = FakeSubmissionRepository()
        val model = SubmissionViewModel(auth, repository, FakeSignCatalogRepository())
        try {
            advanceUntilIdle()
            assertEquals(listOf("recent", "older"), model.state.value.items.map { it.id })

            repository.olderStatus = "ACCEPTED"
            model.refresh()
            advanceUntilIdle()
            assertEquals(listOf("recent"), model.state.value.items.map { it.id })
            model.selectGroup(1)
            advanceUntilIdle()
            assertEquals(listOf("older"), model.state.value.items.map { it.id })
        } finally {
            model.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }

    private class FakeSubmissionRepository : SubmissionRepository {
        var olderStatus = "GROUPED"
        override fun startSync() = Unit
        override fun observeQueue(session: Session) = flowOf(emptyList<QueuedSubmission>())
        override suspend fun enqueue(session: Session, submission: Submission, jpeg: ByteArray) = error("Unexpected enqueue")
        override suspend fun enqueueSighting(sighting: SignSighting) = error("Unexpected enqueue")
        override suspend fun submitted(userId: String, page: Int, size: Int): SubmissionPage {
            val id = if (page == 0) "recent" else "older"
            val status = if (page == 0) "RECEIVED" else olderStatus
            val date = "2026-12-10T09:00:00Z"
            return SubmissionPage(listOf(SubmissionStatus(id, "P.102", status,
                position = null, receivedAt = date, capturedAt = date)), page, 1, 2)
        }
    }
}
