package com.signa.app.ui.sign.detail

import com.signa.app.ui.navigation.SIGN_ID_ARGUMENT
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.signa.app.R
import com.signa.app.domain.model.auth.Session
import com.signa.app.domain.model.auth.User
import com.signa.app.domain.model.report.ReportDraft
import com.signa.app.domain.model.report.ReportPhoto
import com.signa.app.domain.model.report.ReportReason
import com.signa.app.domain.model.sign.SignRating
import com.signa.app.domain.repository.ReportRepository
import com.signa.app.domain.repository.SignRepository
import com.signa.app.fake.FakeAuthRepository
import com.signa.app.fake.FakeSignCatalogRepository
import com.signa.app.fake.FakeSignRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SignDetailViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val auth = FakeAuthRepository()
    private val repository = FeedbackRepository()
    private lateinit var model: SignDetailViewModel

    @Before fun prepare() {
        Dispatchers.setMain(dispatcher)
        model = SignDetailViewModel(
            SavedStateHandle(mapOf(SIGN_ID_ARGUMENT to "sample-speed-50")),
            repository, repository, FakeSignCatalogRepository(), auth
        )
    }

    @After fun cleanUp() {
        model.viewModelScope.cancel()
        Dispatchers.resetMain()
    }

    @Test fun ratingRequiresSessionAndChangingItUpdatesCounts() = runTest(dispatcher) {
        advanceUntilIdle()
        assertEquals("P.127_50", model.state.value.type?.code)
        model.rate(SignRating.CONFIRM)
        advanceUntilIdle()
        assertEquals(0, repository.ratingCount)

        signIn()
        advanceUntilIdle()
        model.rate(SignRating.CONFIRM)
        advanceUntilIdle()
        assertEquals(SignRating.CONFIRM, model.state.value.detail?.myRating)
        assertEquals(1, model.state.value.detail?.confirmCount)
        model.rate(SignRating.DENY)
        advanceUntilIdle()
        assertEquals(SignRating.DENY, model.state.value.detail?.myRating)
        assertEquals(0, model.state.value.detail?.confirmCount)
        assertEquals(1, model.state.value.detail?.denyCount)
        assertEquals(2, repository.ratingCount)
    }

    @Test fun otherReportValidatesDescriptionBeforeReadingPhotoAndSending() = runTest(dispatcher) {
        signIn()
        advanceUntilIdle()
        model.report(ReportReason.OTHER, "  ") { error("Không được đọc ảnh khi mô tả trống") }
        advanceUntilIdle()
        assertEquals(R.string.sign_report_description_required, model.state.value.actionMessage)
        assertNull(repository.reported)
        val photo = ReportPhoto(byteArrayOf(1, 2), "image/jpeg", "report.jpg")
        model.report(ReportReason.OTHER, "  Biển bị che  ") { photo }
        advanceUntilIdle()
        assertEquals(ReportDraft(ReportReason.OTHER, "Biển bị che") to photo, repository.reported)
        assertTrue(model.state.value.reportSubmitted)
    }

    private fun signIn() {
        auth.session.value = Session("test", User("u", "An", "an@example.com"), Long.MAX_VALUE)
    }

    private class FeedbackRepository(private val fake: FakeSignRepository = FakeSignRepository()) : SignRepository by fake, ReportRepository by fake {
        var ratingCount = 0
        var reported: Pair<ReportDraft, ReportPhoto?>? = null

        override suspend fun rate(id: String, rating: SignRating) {
            ratingCount++
            fake.rate(id, rating)
        }

        override suspend fun report(signId: String, report: ReportDraft, photo: ReportPhoto?) =
            fake.report(signId, report, photo).also { reported = report to photo }
    }
}
