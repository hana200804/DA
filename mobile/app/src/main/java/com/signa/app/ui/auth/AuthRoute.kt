package com.signa.app.ui.auth

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun AuthRoute(
    mode: AuthMode,
    onSignedIn: () -> Unit = {},
    onRegistered: () -> Unit = {},
    onPasswordReset: () -> Unit = {},
    onPasswordChanged: () -> Unit = {},
    onBack: () -> Unit = {},
    onRegister: () -> Unit = {},
    onForgot: () -> Unit = {},
    onOtpSent: (email: String) -> Unit = {},
    onOtpEntered: (email: String, code: String) -> Unit = { _, _ -> },
    showBackOnLogin: Boolean = false,
    viewModel: AuthViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val latestState by rememberUpdatedState(state)
    val latestOtpSent by rememberUpdatedState(onOtpSent)
    val latestOtpEntered by rememberUpdatedState(onOtpEntered)
    val latestSignedIn by rememberUpdatedState(onSignedIn)
    val latestRegistered by rememberUpdatedState(onRegistered)
    val latestReset by rememberUpdatedState(onPasswordReset)
    val latestChanged by rememberUpdatedState(onPasswordChanged)
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                AuthEvent.SignedIn -> latestSignedIn()
                AuthEvent.Registered -> latestRegistered()
                AuthEvent.OtpSent -> latestOtpSent(latestState.form[AuthField.Email].trim())
                AuthEvent.OtpEntered -> latestOtpEntered(
                    latestState.form[AuthField.Email].trim(), latestState.form[AuthField.Otp]
                )
                AuthEvent.PasswordReset -> latestReset()
                AuthEvent.PasswordChanged -> latestChanged()
            }
        }
    }
    AuthScreen(
        mode = mode,
        state = state,
        onFieldChange = viewModel::setField,
        onSubmit = { viewModel.submit(mode) },
        onBack = onBack,
        onRegister = onRegister,
        onForgot = onForgot,
        onResend = viewModel::resendOtp,
        showBackOnLogin = showBackOnLogin
    )
}
