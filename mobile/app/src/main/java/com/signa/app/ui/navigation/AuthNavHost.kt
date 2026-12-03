package com.signa.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.signa.app.R
import com.signa.app.ui.auth.AuthMode
import com.signa.app.ui.auth.AuthRoute
import com.signa.app.ui.auth.CODE_ARGUMENT
import com.signa.app.ui.auth.EMAIL_ARGUMENT

private fun stringArguments(vararg names: String) = names.map { name ->
    navArgument(name) {
        type = NavType.StringType
        defaultValue = ""
    }
}

/** This graph has no main-app destinations and never displays the bottom bar. */
@Composable
internal fun AuthNavHost(
    controller: NavHostController,
    onMessage: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val goBack: () -> Unit = { controller.popBackStack() }
    val returnToLogin: () -> Unit = {
        controller.navigate(AppRoutes.LOGIN) {
            popUpTo(AppRoutes.LOGIN) { inclusive = true }
            launchSingleTop = true
        }
    }
    NavHost(controller, startDestination = AppRoutes.LOGIN, modifier = modifier) {
        composable(AppRoutes.LOGIN) {
            AuthRoute(
                mode = AuthMode.Login,
                onRegister = { controller.navigate(AppRoutes.REGISTER) },
                onForgot = { controller.navigate(AppRoutes.FORGOT_PASSWORD) }
            )
        }
        composable(AppRoutes.REGISTER) {
            AuthRoute(mode = AuthMode.Register, onBack = goBack, onRegistered = {
                onMessage(R.string.auth_register_success)
                returnToLogin()
            })
        }
        composable(AppRoutes.FORGOT_PASSWORD) {
            AuthRoute(
                mode = AuthMode.ForgotPassword,
                onBack = goBack,
                onOtpSent = { email -> controller.navigate(AppRoutes.verifyOtp(email)) }
            )
        }
        composable(AppRoutes.VERIFY_OTP, arguments = stringArguments(EMAIL_ARGUMENT)) {
            AuthRoute(
                mode = AuthMode.VerifyOtp,
                onBack = goBack,
                onOtpEntered = { email, code -> controller.navigate(AppRoutes.resetPassword(email, code)) }
            )
        }
        composable(AppRoutes.RESET_PASSWORD, arguments = stringArguments(EMAIL_ARGUMENT, CODE_ARGUMENT)) {
            AuthRoute(mode = AuthMode.ResetPassword, onBack = goBack, onPasswordReset = {
                onMessage(R.string.auth_reset_success)
                returnToLogin()
            })
        }
    }
}
