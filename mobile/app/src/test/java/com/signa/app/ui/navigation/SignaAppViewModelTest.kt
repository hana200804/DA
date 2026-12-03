package com.signa.app.ui.navigation

import androidx.lifecycle.viewModelScope
import com.signa.app.domain.model.auth.Session
import com.signa.app.domain.model.auth.User
import com.signa.app.domain.repository.AuthRepository
import com.signa.app.fake.FakeAuthRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SignaAppViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeAuthRepository()
    private lateinit var viewModel: SignaAppViewModel
    private val session = Session("s", User("u", "An", "an@example.com"), Long.MAX_VALUE)

    @Before fun prepare() {
        Dispatchers.setMain(dispatcher)
        viewModel = SignaAppViewModel(repository)
    }

    @After fun cleanup() {
        viewModel.viewModelScope.cancel()
        Dispatchers.resetMain()
    }

    @Test fun waitsForRestoreThenRequiresSignIn() = runTest(dispatcher) {
        viewModel.viewModelScope.cancel()
        val restoredSessions = MutableSharedFlow<Session?>()
        viewModel = SignaAppViewModel(object : AuthRepository by repository {
            override val session = restoredSessions
        })
        runCurrent()
        assertEquals(SignaAppUiState.Loading, viewModel.access.value)
        viewModel.requestSignIn()
        assertEquals(SignaAppUiState.Loading, viewModel.access.value)
        restoredSessions.emit(null)
        runCurrent()
        assertEquals(SignaAppUiState.SignedOut, viewModel.access.value)
    }

    @Test fun signedOutStaysOnAuthWithoutGuestMode() = runTest(dispatcher) {
        advanceUntilIdle()
        assertEquals(SignaAppUiState.SignedOut, viewModel.access.value)
        viewModel.requestSignIn()
        assertEquals(SignaAppUiState.SignedOut, viewModel.access.value)
    }

    @Test fun validRestoredSessionEntersMainApp() = runTest(dispatcher) {
        repository.session.value = session
        advanceUntilIdle()
        assertEquals(SignaAppUiState.Authenticated, viewModel.access.value)
    }

    @Test fun signInRequestFromMainAppReturnsToAuth() = runTest(dispatcher) {
        repository.session.value = session
        advanceUntilIdle()
        viewModel.requestSignIn()
        assertEquals(SignaAppUiState.SignedOut, viewModel.access.value)
    }

    @Test fun logoutOrExpiryReturnsToAuth() = runTest(dispatcher) {
        advanceUntilIdle()
        repository.session.value = session
        advanceUntilIdle()
        assertEquals(SignaAppUiState.Authenticated, viewModel.access.value)
        repository.session.value = null
        advanceUntilIdle()
        assertEquals(SignaAppUiState.SignedOut, viewModel.access.value)
    }
}
