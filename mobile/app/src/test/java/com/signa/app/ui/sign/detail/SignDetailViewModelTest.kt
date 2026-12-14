package com.signa.app.ui.sign.detail

import com.signa.app.ui.navigation.SIGN_ID_ARGUMENT
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.signa.app.domain.model.auth.Session
import com.signa.app.domain.model.auth.User
import com.signa.app.domain.model.sign.SignRating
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
            repository, FakeSignCatalogRepository(), auth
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

    @Test fun switchingMapMarkersKeepsEachRatingOnItsOwnSign() = runTest(dispatcher) {
        signIn()
        advanceUntilIdle()
        model.open("sample-speed-60")
        advanceUntilIdle()
        model.rate(SignRating.DENY)
        advanceUntilIdle()
        model.open("sample-speed-50")
        advanceUntilIdle()
        assertEquals("sample-speed-50", model.state.value.detail?.id)
        assertNull(model.state.value.detail?.myRating)
        assertNull(model.state.value.actionMessage)
        model.open("sample-speed-60")
        advanceUntilIdle()
        assertEquals(SignRating.DENY, model.state.value.detail?.myRating)
    }

    private fun signIn() {
        auth.session.value = Session("test", User("u", "An", "an@example.com"), Long.MAX_VALUE)
    }

    private class FeedbackRepository(private val fake: FakeSignRepository = FakeSignRepository()) : SignRepository by fake {
        var ratingCount = 0

        override suspend fun rate(id: String, rating: SignRating) {
            ratingCount++
            fake.rate(id, rating)
        }

    }
}
