package com.signa.app.fake

import com.signa.app.domain.model.auth.AuthError
import com.signa.app.domain.model.auth.AuthException
import com.signa.app.domain.model.auth.PasswordResetChallenge
import com.signa.app.domain.model.auth.Session
import com.signa.app.domain.model.auth.User
import com.signa.app.domain.repository.AuthRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow

class FakeAuthRepository : AuthRepository {
    override val session = MutableStateFlow<Session?>(null)
    override val currentSession: Session? get() = session.value
    var failure: AuthError? = null
    var loginCount = 0
    var registerCount = 0
    var resetCount = 0
    var changeCount = 0

    private fun checkFailure() { failure?.let { throw AuthException(it) } }
    override suspend fun login(email: String, password: String) {
        loginCount++
        delay(100)
        checkFailure()
        session.value = Session("test-session", User("u", "An", email), Long.MAX_VALUE)
    }
    override suspend fun register(displayName: String, email: String, password: String) { checkFailure(); registerCount++ }
    override suspend fun refreshProfile() { checkFailure() }
    override suspend fun updateProfile(displayName: String) { checkFailure() }
    override suspend fun logout() { session.value = null }
    override suspend fun requestPasswordReset(email: String): PasswordResetChallenge {
        checkFailure()
        return PasswordResetChallenge(email, Long.MAX_VALUE)
    }
    override suspend fun resetPassword(email: String, otp: String, newPassword: String) { checkFailure(); resetCount++ }
    override suspend fun changePassword(oldPassword: String, newPassword: String) { checkFailure(); changeCount++ }
}
