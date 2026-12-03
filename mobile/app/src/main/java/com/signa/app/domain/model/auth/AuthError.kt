package com.signa.app.domain.model.auth

enum class AuthError {
    InvalidCredentials, EmailExists, AccountMissing, InvalidOtp, ExpiredOtp,
    TooManyAttempts, OtpCooldown, NotSignedIn, WrongPassword,
    Network, Unauthorized, Forbidden, Validation, RateLimited, Server, InvalidResponse, Storage
}

class AuthException(
    val error: AuthError,
    cause: Throwable? = null,
    val retryAfterSeconds: Int? = null
) : Exception(error.name, cause)
