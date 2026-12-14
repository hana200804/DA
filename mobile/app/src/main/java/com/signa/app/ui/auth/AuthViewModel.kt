package com.signa.app.ui.auth

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.signa.app.domain.model.auth.AuthError
import com.signa.app.domain.model.auth.AuthException
import com.signa.app.domain.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

const val EMAIL_ARGUMENT = "email"

const val CODE_ARGUMENT = "code"

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val repository: AuthRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {
    private val initialEmail = savedStateHandle.get<String>(EMAIL_ARGUMENT).orEmpty()
    private val initialForm = AuthFormState()
        .withValue(AuthField.Email, initialEmail)
        .withValue(AuthField.Otp, savedStateHandle.get<String>(CODE_ARGUMENT).orEmpty())
    private val mutableState = MutableStateFlow(AuthUiState(form = initialForm))
    val state = mutableState.asStateFlow()
    private val eventChannel = Channel<AuthEvent>(Channel.BUFFERED)
    internal val events = eventChannel.receiveAsFlow()

    fun setField(field: AuthField, value: String) {
        if (mutableState.value.isSubmitting) return
        mutableState.update {
            it.copy(
                form = it.form.withValue(field, value),
                errors = it.errors - field,
                requestError = null,
                retryAfterSeconds = null,
                resetChallenge = if (field == AuthField.Email) null else it.resetChallenge
            )
        }
    }

    fun resendOtp() {
        submit(AuthMode.ForgotPassword, isResend = true)
    }

    fun submit(mode: AuthMode) = submit(mode, isResend = false)

    private fun submit(mode: AuthMode, isResend: Boolean) {
        if (mutableState.value.isSubmitting) return
        val form = mutableState.value.form
        val errors = AuthFormValidator.validate(mode, form)
        mutableState.update { it.copy(errors = errors, requestError = null, retryAfterSeconds = null) }
        if (errors.isNotEmpty()) return
        mutableState.update { it.copy(isSubmitting = true) }
        viewModelScope.launch {
            try {
                when (mode) {
                    AuthMode.Login -> {
                        repository.login(form[AuthField.Email].trim(), form[AuthField.Password])
                        mutableState.value = AuthUiState()
                    }
                    AuthMode.Register -> {
                        repository.register(form[AuthField.DisplayName], form[AuthField.Email].trim(), form[AuthField.Password])
                        complete(AuthEvent.Registered)
                    }
                    AuthMode.ForgotPassword -> {
                        val challenge = repository.requestPasswordReset(form[AuthField.Email].trim())
                        mutableState.update { it.copy(resetChallenge = challenge, form = it.form.withValue(AuthField.Otp, "")) }
                        if (!isResend) eventChannel.send(AuthEvent.OtpSent)
                    }
                    // Backend chỉ kiểm mã khi đặt lại mật khẩu, nên bước này chỉ kiểm định dạng 6 số.
                    AuthMode.VerifyOtp -> eventChannel.send(AuthEvent.OtpEntered)
                    AuthMode.ResetPassword -> {
                        repository.resetPassword(form[AuthField.Email].trim(), form[AuthField.Otp], form[AuthField.Password])
                        complete(AuthEvent.PasswordReset)
                    }
                    AuthMode.ChangePassword -> {
                        repository.changePassword(form[AuthField.OldPassword], form[AuthField.Password])
                        complete(AuthEvent.PasswordChanged)
                    }
                }
            } catch (error: AuthException) {
                mutableState.update { it.copy(requestError = error.error, retryAfterSeconds = error.retryAfterSeconds) }
            } catch (_: IOException) {
                mutableState.update { it.copy(requestError = AuthError.Storage) }
            } catch (_: IllegalArgumentException) {
                mutableState.update { it.copy(requestError = AuthError.InvalidResponse) }
            } finally {
                mutableState.update { it.copy(isSubmitting = false) }
            }
        }
    }

    private suspend fun complete(event: AuthEvent) {
        mutableState.value = AuthUiState()
        eventChannel.send(event)
    }
}

/** Client-side feedback only. The account service remains authoritative. */
object AuthFormValidator {
    private val emailPattern = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

    fun validate(mode: AuthMode, form: AuthFormState): Map<AuthField, AuthFieldError> {
        val errors = mutableMapOf<AuthField, AuthFieldError>()

        mode.fields.forEach { field ->
            if (form[field].isBlank()) {
                errors[field] = AuthFieldError.Required
            }
        }

        if (AuthField.Email in mode.fields && AuthField.Email !in errors) {
            if (!emailPattern.matches(form[AuthField.Email].trim())) {
                errors[AuthField.Email] = AuthFieldError.InvalidEmail
            }
        }

        if (AuthField.Password in mode.fields && AuthField.Password !in errors) {
            if (form[AuthField.Password].length < 8) {
                errors[AuthField.Password] = AuthFieldError.PasswordTooShort
            }
        }

        if (AuthField.Confirmation in mode.fields && AuthField.Confirmation !in errors) {
            if (form[AuthField.Confirmation] != form[AuthField.Password]) {
                errors[AuthField.Confirmation] = AuthFieldError.PasswordMismatch
            }
        }

        if (AuthField.Otp in mode.fields && AuthField.Otp !in errors) {
            if (!form[AuthField.Otp].matches(Regex("[0-9]{6}"))) {
                errors[AuthField.Otp] = AuthFieldError.InvalidOtp
            }
        }

        return errors
    }
}
