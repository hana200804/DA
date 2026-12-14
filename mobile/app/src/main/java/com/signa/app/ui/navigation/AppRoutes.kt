package com.signa.app.ui.navigation

import android.net.Uri

/** Tham số điều hướng đọc qua SavedStateHandle; các màn import từ đây thay vì import gói của nhau. */

/** Mã biển thật hoặc `catalog:<mã loại>` cho chi tiết loại biển. */
internal const val SIGN_ID_ARGUMENT = "signId"

/** Tiền tố của [SIGN_ID_ARGUMENT] khi mở chi tiết một loại biển trong danh mục. */
internal const val CATALOG_TYPE_PREFIX = "catalog:"

/** Mã loại biển khi mở bản đồ từ danh mục. */
internal const val CATALOG_MAP_ARGUMENT = "catalogMapCode"

/** Mọi route của ứng dụng; nơi gọi dùng hằng và hàm ở đây, không tự ghép chuỗi. */
internal object AppRoutes {
    const val MAP = "map"
    const val DRIVE = "drive"
    const val SIGN_LOOKUP = "sign"
    const val SETTINGS = "settings"
    const val ACCOUNT = "account"
    const val DRIVE_ACTIVE = "drive-active"
    const val CONTRIBUTIONS = "contributions"
    const val MY_SIGN_REPORTS = "my-sign-reports"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val FORGOT_PASSWORD = "forgot"
    const val VERIFY_OTP = "otp?email={email}"
    const val RESET_PASSWORD = "reset?email={email}&code={code}"
    const val CHANGE_PASSWORD = "change-password"
    const val SIGN_REPORT = "sign-report/{$SIGN_ID_ARGUMENT}"
    const val SIGN_DETAIL = "sign-detail/{$SIGN_ID_ARGUMENT}"
    const val CATALOG_MAP = "catalog-map/{$CATALOG_MAP_ARGUMENT}"

    fun signReport(id: String): String = "sign-report/${Uri.encode(id)}"
    fun signDetail(id: String): String = "sign-detail/${Uri.encode(id)}"
    fun catalogMap(code: String): String = "catalog-map/${Uri.encode(code)}"
    fun verifyOtp(email: String): String = "otp?email=${Uri.encode(email)}"
    fun resetPassword(email: String, code: String): String =
        "reset?email=${Uri.encode(email)}&code=${Uri.encode(code)}"
}
