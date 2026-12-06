package com.signa.app.domain.model.recognition

/** Trạng thái tạm thời của camera, không phụ thuộc đăng nhập, backend hay nhận diện. */
enum class CameraStatus {
    Opening, Streaming, Paused, PermissionRequired, NoRearCamera, Busy, Disabled, Unavailable, AnalysisError, ModelHashError
}
