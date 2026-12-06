package com.signa.app.data.mapper

import com.signa.app.data.remote.signa.dto.DetectedPhotoDto
import com.signa.app.data.remote.signa.dto.PhotoBoxDto
import com.signa.app.data.remote.signa.dto.PhotoDetectionDto
import com.signa.app.data.remote.signa.dto.PhotoModelDto
import com.signa.app.data.remote.signa.dto.PhotoSizeDto
import com.signa.app.data.remote.signa.dto.RecognitionModelDto
import com.signa.app.data.remote.signa.dto.RecognitionModelsDto
import com.signa.app.domain.model.recognition.Detection
import com.signa.app.domain.model.recognition.ImageBox
import com.signa.app.domain.model.recognition.ImageSize
import com.signa.app.domain.model.recognition.RecognitionModel
import com.signa.app.domain.model.recognition.RecognitionModelOptions
import com.signa.app.domain.model.recognition.RecognitionResult

fun RecognitionModelDto.toDomain() = RecognitionModel(modelName, modelVersion, labelMapVersion)

fun RecognitionModelsDto.toDomain() = RecognitionModelOptions(defaultModel, models.map { it.toDomain() })

fun PhotoModelDto.toDomain() = RecognitionModel(name, version, labelMapVersion)

fun RecognitionModel.toPhotoModelDto() = PhotoModelDto(name, version, labelMapVersion)

fun PhotoSizeDto.toDomain() = ImageSize(width, height)

fun PhotoBoxDto.toDomain() = ImageBox(x, y, width, height)

fun PhotoDetectionDto.toDomain() = Detection(box.toDomain(), signTypeCode, confidence, name, description, iconUrl)

fun DetectedPhotoDto.toDomain() = RecognitionResult(model.toDomain(), image.toDomain(), inferenceMs, detections.map { it.toDomain() })
