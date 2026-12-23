package com.signa.app.ui.account.report

import com.signa.app.ui.navigation.SIGN_ID_ARGUMENT
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.signa.app.R
import com.signa.app.domain.model.auth.Session
import com.signa.app.domain.model.auth.User
import com.signa.app.domain.model.report.ReportDraft
import com.signa.app.domain.model.report.ReportPhoto
import com.signa.app.domain.model.report.ReportReason
import com.signa.app.domain.model.recognition.ImageBox
import com.signa.app.domain.model.recognition.ImageSize
import com.signa.app.domain.model.recognition.PreparedPhoto
import com.signa.app.domain.vision.PhotoProcessor
import com.signa.app.domain.repository.ReportRepository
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
class ReportViewModelTest {
    @Test fun validatesOtherAndSendsPreparedPhoto() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val auth = FakeAuthRepository()
        auth.session.value = Session("test", User("u", "An", "an@example.com"), Long.MAX_VALUE)
        val signs = FakeSignRepository()
        var sent: Pair<ReportDraft, ReportPhoto?>? = null
        val reports = object : ReportRepository by signs {
            override suspend fun report(signId: String, report: ReportDraft, photo: ReportPhoto?) =
                signs.report(signId, report, photo).also { sent = report to photo }
        }
        val photos = object : PhotoProcessor {
            override suspend fun prepare(uri: String) = PreparedPhoto(byteArrayOf(1, 2), ImageSize(32, 32))
            override suspend fun crop(photo: PreparedPhoto, image: ImageSize, box: ImageBox): ByteArray = error("Unexpected crop")
        }
        val model = ReportViewModel(reports, auth, SavedStateHandle(mapOf(SIGN_ID_ARGUMENT to "sample-speed-50")),
            signs, FakeSignCatalogRepository(), photos)
        try {
            advanceUntilIdle()
            model.send(ReportReason.OTHER, " ")
            assertEquals(R.string.sign_report_description_required, model.draft.value.message)
            assertNull(sent)
            model.preparePhoto("content://test/photo")
            advanceUntilIdle()
            val photo = requireNotNull(model.draft.value.photo)
            model.send(ReportReason.OTHER, "  Biển bị che  ")
            advanceUntilIdle()
            assertEquals(ReportDraft(ReportReason.OTHER, "Biển bị che") to photo, sent)
            assertTrue(model.draft.value.sent)
        } finally {
            model.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }
}
