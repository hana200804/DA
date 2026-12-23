package com.signa.app.ui.drive.replay

import android.graphics.Bitmap
import com.signa.app.domain.model.recognition.VisionFrame

/**
 * Chạy pipeline nhận diện trên từng khung của một video.
 * Cài đặt nối với `vision/replay` nằm trong `di/VisionModule`, để màn hình không phụ thuộc tầng vision.
 */
fun interface VideoReplayRunner {
    /**
     * @param uri địa chỉ video người dùng chọn.
     * @return số khung đã xử lý.
     * @throws VideoReplayException khi không chạy được, kèm lý do để màn hình hiển thị.
     */
    suspend fun run(uri: String, trackerEnabled: Boolean, onFrame: (Bitmap, VisionFrame) -> Unit): Int
}

enum class VideoReplayError { ModelIntegrity, OpenFailed, Analysis }

class VideoReplayException(val error: VideoReplayError, cause: Throwable? = null) : Exception(error.name, cause)
