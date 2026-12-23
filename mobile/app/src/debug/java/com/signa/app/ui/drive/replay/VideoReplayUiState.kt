package com.signa.app.ui.drive.replay

import android.graphics.Bitmap
import com.signa.app.domain.model.recognition.VisionFrame
import com.signa.app.domain.model.diagnostics.MeasurementSummary

data class VideoReplayUiState(
    /** Đã chọn video. */
    val selected: Boolean = false,
    val processing: Boolean = false,
    /** Số khung đã xử lý xong; 0 khi chưa chạy hết. */
    val completedFrames: Int = 0,
    val error: VideoReplayError? = null,
    val trackerEnabled: Boolean = true,
    val warmup: Boolean = true,
    val summary: MeasurementSummary? = null,
    val report: String? = null,
    val exportFailed: Boolean = false,
    val exported: Boolean = false
)

/** Khung đang hiển thị kèm kết quả nhận diện; tách khỏi UiState vì chứa Bitmap. */
class VideoReplayPreview(val bitmap: Bitmap, val frame: VisionFrame)
