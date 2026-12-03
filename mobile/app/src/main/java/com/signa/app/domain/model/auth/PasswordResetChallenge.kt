package com.signa.app.domain.model.auth

data class PasswordResetChallenge(
    val email: String,
    val expiresAtEpochMillis: Long
)
