package com.signa.app.ui.navigation

import android.net.Uri
import com.signa.app.ui.signdetail.SIGN_ID_ARGUMENT

/** Navigation identifiers live here so callers do not construct route strings. */
internal object AppRoutes {
    const val MAP = "map"
    const val DRIVE = "drive"
    const val SIGN_LOOKUP = "sign"
    const val SETTINGS = "settings"
    const val ACCOUNT = "account"
    const val DRIVE_ACTIVE = "drive-active"
    const val CONTRIBUTIONS = "contributions"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val FORGOT_PASSWORD = "forgot"
    const val VERIFY_OTP = "otp?email={email}"
    const val RESET_PASSWORD = "reset?email={email}&code={code}"
    const val CHANGE_PASSWORD = "change-password"
    const val SIGN_ARGUMENT = SIGN_ID_ARGUMENT
    const val SIGN_DETAIL = "sign-detail/{$SIGN_ARGUMENT}"

    fun signDetail(id: String): String = "sign-detail/${Uri.encode(id)}"
    fun verifyOtp(email: String): String = "otp?email=${Uri.encode(email)}"
    fun resetPassword(email: String, code: String): String =
        "reset?email=${Uri.encode(email)}&code=${Uri.encode(code)}"
}
