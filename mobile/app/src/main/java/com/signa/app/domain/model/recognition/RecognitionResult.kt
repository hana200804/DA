package com.signa.app.domain.model.recognition

data class RecognitionResult(
    val model: RecognitionModel,
    val image: ImageSize,
    val inferenceMs: Long,
    val detections: List<Detection>
)
