package com.signa.app.data.remote.signa.dto

import kotlinx.serialization.Serializable

@Serializable
data class RecognitionModelsDto(val defaultModel: String, val models: List<RecognitionModelDto>)

@Serializable
data class RecognitionModelDto(val modelName: String, val modelVersion: String, val labelMapVersion: Int)

@Serializable
data class DetectedPhotoDto(
    val model: PhotoModelDto,
    val image: PhotoSizeDto,
    val inferenceMs: Long,
    val detections: List<PhotoDetectionDto>
)

@Serializable
data class PhotoModelDto(val name: String, val version: String, val labelMapVersion: Int)

@Serializable
data class PhotoSizeDto(val width: Int, val height: Int)

@Serializable
data class PhotoDetectionDto(
    val box: PhotoBoxDto,
    val signTypeCode: String,
    val confidence: Double,
    val name: String? = null,
    val description: String? = null,
    val iconUrl: String? = null
)

@Serializable
data class PhotoBoxDto(val x: Double, val y: Double, val width: Double, val height: Double)
