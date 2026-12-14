package com.signa.app.domain.model.recognition

/** Kết quả một khung: các biển đang hiển thị, FPS trượt và thời gian từng giai đoạn. */
data class VisionFrame(
    val detections: List<VisionDetection>,
    val fps: Float,
    val timing: FrameTiming,
    val rawDetections: List<VisionDetection> = detections,
    val runtime: String = ""
)

data class FrameTiming(
    val preprocessNs: Long,
    val inferenceNs: Long,
    val postprocessNs: Long,
    val trackerNs: Long
) {
    val totalNs get() = preprocessNs + inferenceNs + postprocessNs + trackerNs
}
