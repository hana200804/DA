package com.signa.app.domain.repository

import com.signa.app.domain.model.auth.PasswordResetChallenge
import com.signa.app.domain.model.auth.Session
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    val session: Flow<Session?>
    /** Phiên còn hạn tại thời điểm gọi; null khi chưa đăng nhập hoặc phiên đã hết hạn. */
    val currentSession: Session?
    suspend fun register(displayName: String, email: String, password: String)
    suspend fun login(email: String, password: String)
    suspend fun refreshProfile()
    suspend fun updateProfile(displayName: String)
    suspend fun logout()
    suspend fun requestPasswordReset(email: String): PasswordResetChallenge
    suspend fun resetPassword(email: String, otp: String, newPassword: String)
    suspend fun changePassword(oldPassword: String, newPassword: String)
}
