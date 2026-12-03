package com.signa.app.ui.auth

import com.signa.app.domain.model.auth.AuthError
import com.signa.app.domain.model.auth.PasswordResetChallenge

/** Kept in memory by AuthViewModel. Passwords must not be placed in saved instance state. */
data class AuthFormState(val values: Map<AuthField, String> = emptyMap()) {
    operator fun get(field: AuthField): String = values[field].orEmpty()

    fun withValue(field: AuthField, value: String): AuthFormState {
        val input = if (field == AuthField.Otp) {
            value.filter { it in '0'..'9' }.take(6)
        } else {
            value
        }
        return copy(values = values + (field to input))
    }
}

enum class AuthFieldError {
    Required,
    InvalidEmail,
    PasswordTooShort,
    PasswordMismatch,
    InvalidOtp
}

data class AuthUiState(
    val form: AuthFormState = AuthFormState(),
    val errors: Map<AuthField, AuthFieldError> = emptyMap(),
    val isSubmitting: Boolean = false,
    val requestError: AuthError? = null,
    val retryAfterSeconds: Int? = null,
    val resetChallenge: PasswordResetChallenge? = null
)

/** Fields rendered by each account form. These are UI concepts, independent of API DTOs. */
enum class AuthField {
    DisplayName,
    Email,
    Password,
    Confirmation,
    Otp,
    OldPassword
}

enum class AuthMode(val fields: List<AuthField>) {
    Login(listOf(AuthField.Email, AuthField.Password)),
    Register(listOf(AuthField.DisplayName, AuthField.Email, AuthField.Password, AuthField.Confirmation)),
    ForgotPassword(listOf(AuthField.Email)),
    /** Bước 2 của quên mật khẩu: chỉ nhập mã OTP gửi về email. */
    VerifyOtp(listOf(AuthField.Otp)),
    /** Bước 3: email và mã đã có từ bước trước, chỉ nhập mật khẩu mới. */
    ResetPassword(listOf(AuthField.Password, AuthField.Confirmation)),
    ChangePassword(listOf(AuthField.OldPassword, AuthField.Password, AuthField.Confirmation))
}
