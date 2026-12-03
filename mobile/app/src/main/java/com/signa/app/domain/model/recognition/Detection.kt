package com.signa.app.domain.model.recognition

data class Detection(
    val box: ImageBox,
    val signTypeCode: String,
    val confidence: Double,
    val name: String? = null,
    val description: String? = null,
    val iconUrl: String? = null
)
