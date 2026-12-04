package com.signa.app.ui.drive.replay

import android.graphics.Bitmap
import com.signa.app.domain.model.recognition.VisionFrame

data class VideoReplayUiState(
    /** Đã chọn video. */
    val selected: Boolean = false,
    val processing: Boolean = false,
    /** Số khung đã xử lý xong; 0 khi chưa chạy hết. */
    val completedFrames: Int = 0,
    val error: VideoReplayError? = null
)

/** Khung đang hiển thị kèm kết quả nhận diện; tách khỏi UiState vì chứa Bitmap. */
class VideoReplayPreview(val bitmap: Bitmap, val frame: VisionFrame)
