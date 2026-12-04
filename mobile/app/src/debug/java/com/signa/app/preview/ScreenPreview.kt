package com.signa.app.preview

import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import com.signa.app.domain.model.recognition.CameraStatus
import com.signa.app.domain.model.recognition.Detection
import com.signa.app.domain.model.recognition.ImageBox
import com.signa.app.domain.model.recognition.ImageSize
import com.signa.app.domain.model.recognition.RecognitionModel
import com.signa.app.domain.model.recognition.RecognitionModelOptions
import com.signa.app.domain.model.recognition.RecognitionResult
import com.signa.app.ui.account.AccountContent
import com.signa.app.ui.auth.AuthField
import com.signa.app.ui.auth.AuthFormState
import com.signa.app.ui.auth.AuthMode
import com.signa.app.ui.auth.AuthScreen
import com.signa.app.ui.auth.AuthUiState
import com.signa.app.ui.drive.DriveIntroScreen
import com.signa.app.ui.drive.DriveScreen
import com.signa.app.ui.drive.DriveUiState
import com.signa.app.ui.map.MapScreen
import com.signa.app.ui.navigation.SignaAppContent
import com.signa.app.ui.navigation.SignaAppUiState
import com.signa.app.ui.sign.recognition.RecognitionScreen
import com.signa.app.ui.sign.recognition.RecognitionUiState
import com.signa.app.ui.settings.SettingsScreen
import com.signa.app.ui.settings.SettingsUiState
import com.signa.app.ui.account.submission.SubmissionItemUiState
import com.signa.app.ui.account.submission.SubmissionScreen
import com.signa.app.ui.account.submission.SubmissionUiState
import com.signa.app.ui.theme.SignaTheme

@Composable
private fun PreviewPage(content: @Composable () -> Unit) {
    SignaTheme {
        Scaffold { padding -> Box(Modifier.padding(padding)) { content() } }
    }
}

@Preview(showBackground = true, name = "Map")
@Preview(showBackground = true, name = "Map dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
internal fun MapPreview() = PreviewPage { MapScreen(PreviewSample.map, {}, {}) }

@Preview(showBackground = true, name = "Settings")
@Preview(showBackground = true, name = "Settings large text", fontScale = 1.5f)
@Composable
internal fun SettingsPreview() = PreviewPage { SettingsScreen(SettingsUiState(), {}, {}, {}, {}) }

@Preview(showBackground = true, name = "Login")
@Composable
internal fun LoginPreview() = PreviewPage { AuthScreen(AuthMode.Login, AuthUiState(), { _, _ -> }, {}) }

@Preview(showBackground = true, name = "Register")
@Composable
internal fun RegisterPreview() = PreviewPage { AuthScreen(AuthMode.Register, AuthUiState(), { _, _ -> }, {}) }

@Preview(showBackground = true, name = "Forgot password")
@Composable
internal fun ForgotPreview() = PreviewPage { AuthScreen(AuthMode.ForgotPassword, AuthUiState(), { _, _ -> }, {}) }

@Preview(showBackground = true, name = "Verify OTP")
@Composable
private fun VerifyOtpPreview() = PreviewPage { AuthScreen(AuthMode.VerifyOtp, AuthUiState(form = AuthFormState().withValue(AuthField.Email, PreviewSample.profile.email)), { _, _ -> }, {}) }

@Preview(showBackground = true, name = "Reset password")
@Composable
internal fun ResetPreview() = PreviewPage { AuthScreen(AuthMode.ResetPassword, AuthUiState(form = AuthFormState().withValue(AuthField.Email, PreviewSample.profile.email)), { _, _ -> }, {}) }

@Preview(showBackground = true, name = "Change password")
@Composable
internal fun ChangePreview() = PreviewPage { AuthScreen(AuthMode.ChangePassword, AuthUiState(), { _, _ -> }, {}) }

@Preview(showBackground = true, name = "Account")
@Preview(showBackground = true, name = "Account dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
internal fun AccountPreview() = PreviewPage { AccountContent(PreviewSample.profile, {}, {}, {}) }

@Preview(showBackground = true, name = "Sign in first")
@Preview(showBackground = true, name = "Sign in dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
internal fun SignaAppPreview() {
    SignaTheme { SignaAppContent(SignaAppUiState.SignedOut, {}) }
}

/** Preview cho các màn nhận diện ảnh, lái xe và đề xuất. Dữ liệu chỉ để xem giao diện. */
@Composable
private fun NewPreviewPage(content: @Composable () -> Unit) {
    SignaTheme {
        Scaffold { padding -> Box(Modifier.padding(padding)) { content() } }
    }
}

private object RecognitionSamples {
    val models = RecognitionModelOptions(
        defaultModel = "yolov8",
        models = listOf(
            RecognitionModel("yolov5", "yolov5s-v1.0", 1),
            RecognitionModel("yolov8", "yolov8s-v1.0", 1),
            RecognitionModel("detr", "detr-r50-v1.0", 1)
        )
    )

    fun bitmap(): Bitmap = Bitmap.createBitmap(640, 480, Bitmap.Config.ARGB_8888).apply {
        eraseColor(android.graphics.Color.rgb(120, 140, 160))
    }

    val result = RecognitionResult(
        model = RecognitionModel("yolov8", "yolov8s-v1.0", 1),
        image = ImageSize(640, 480),
        inferenceMs = 182,
        detections = listOf(
            Detection(ImageBox(220.0, 120.0, 90.0, 90.0), "P.127", 0.91, "Tốc độ tối đa cho phép", "Cấm xe chạy quá tốc độ ghi trên biển"),
            Detection(ImageBox(360.0, 140.0, 80.0, 80.0), "P.102", 0.64, "Cấm đi ngược chiều")
        )
    )
}

@Composable
private fun RecognitionPreviewContent(state: RecognitionUiState, signedIn: Boolean = true) = NewPreviewPage {
    RecognitionScreen(
        state = state, signedIn = signedIn, onBack = {}, onTakePhoto = {}, onChoosePhoto = {},
        onRefreshModels = {}, onModel = {}, onDetect = {}, onSignIn = {}, onSubmit = { _, _ -> }
    )
}

@Preview(showBackground = true, name = "Nhận diện - chưa chọn ảnh")
@Composable
private fun RecognitionEmptyPreview() =
    RecognitionPreviewContent(RecognitionUiState(open = true, models = RecognitionSamples.models))

@Preview(showBackground = true, name = "Nhận diện - có kết quả", heightDp = 1000)
@Preview(showBackground = true, name = "Nhận diện - có kết quả dark", heightDp = 1000, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun RecognitionResultPreview() = RecognitionPreviewContent(
    RecognitionUiState(
        open = true,
        bitmap = RecognitionSamples.bitmap(),
        models = RecognitionSamples.models,
        result = RecognitionSamples.result,
        queued = setOf(1)
    )
)

@Preview(showBackground = true, name = "Nhận diện - chưa đăng nhập", heightDp = 1000)
@Composable
private fun RecognitionGuestPreview() = RecognitionPreviewContent(
    RecognitionUiState(open = true, bitmap = RecognitionSamples.bitmap(), models = RecognitionSamples.models, result = RecognitionSamples.result),
    signedIn = false
)

@Preview(showBackground = true, name = "Nhận diện - lỗi tải mô hình")
@Composable
private fun RecognitionErrorPreview() = RecognitionPreviewContent(
    RecognitionUiState(open = true, modelsError = "Dịch vụ nhận diện không phản hồi")
)

@Preview(showBackground = true, name = "Lái xe", heightDp = 800)
@Preview(showBackground = true, name = "Lái xe dark", heightDp = 800, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DrivePreview() = NewPreviewPage { DriveIntroScreen(onStart = {}, onReplay = {}) }

@Composable
private fun ActiveDrivePreviewContent(status: CameraStatus, permissionBlocked: Boolean = false) = NewPreviewPage {
    DriveScreen(
        state = DriveUiState(status = status, permissionBlocked = permissionBlocked),
        onEnd = {}, onPause = {}, onResume = {}, onRequestPermission = {}, onOpenSettings = {},
        onRequestLocation = {},
        // Preview không mở được camera thật, dùng nền xám thay khung hình.
        preview = { modifier -> Box(modifier.background(Color(0xFF55606B))) }
    )
}

@Preview(showBackground = true, name = "Đang lái - camera chạy", heightDp = 900)
@Composable
private fun ActiveDriveStreamingPreview() = ActiveDrivePreviewContent(CameraStatus.Streaming)

@Preview(showBackground = true, name = "Đang lái - đang mở camera", heightDp = 900)
@Composable
private fun ActiveDriveOpeningPreview() = ActiveDrivePreviewContent(CameraStatus.Opening)

@Preview(showBackground = true, name = "Đang lái - cần quyền camera", heightDp = 900)
@Composable
private fun ActiveDrivePermissionPreview() = ActiveDrivePreviewContent(CameraStatus.PermissionRequired)

@Preview(showBackground = true, name = "Đang lái - tạm dừng", heightDp = 900)
@Composable
private fun ActiveDrivePausedPreview() = ActiveDrivePreviewContent(CameraStatus.Paused)

@Preview(showBackground = true, name = "Đề xuất của tôi", heightDp = 900)
@Preview(showBackground = true, name = "Đề xuất của tôi dark", heightDp = 900, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun PhotoContributionsPreview() = NewPreviewPage {
    SubmissionScreen(
        state = SubmissionUiState(
            signedIn = true,
            loading = false,
            hasMore = true,
            items = listOf(
                SubmissionItemUiState("1", "P.127", "ACCEPTED", "2026-11-28T08:15:00Z", null, "sign-1"),
                SubmissionItemUiState("2", "P.102", "RECEIVED", "2026-11-29T10:40:00Z", null, null),
                SubmissionItemUiState("3", "W.207a", "REJECTED", "2026-11-30T14:05:00Z", "Ảnh mờ, không thấy rõ biển", null)
            )
        ),
        onBack = {}, onOpenSign = {}, onRefresh = {}, onLoad = {}
    )
}

@Preview(showBackground = true, name = "Đề xuất của tôi - trống")
@Composable
private fun PhotoContributionsEmptyPreview() = NewPreviewPage {
    SubmissionScreen(SubmissionUiState(signedIn = true, loading = false), {}, {}, {}, {})
}
