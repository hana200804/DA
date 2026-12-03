package com.signa.app.domain.repository

import com.signa.app.domain.model.recognition.RecognitionModelOptions
import com.signa.app.domain.model.recognition.RecognitionResult

/** Nhận diện ảnh chụp bằng các mô hình trên server. */
interface RecognitionRepository {
    suspend fun models(): RecognitionModelOptions
    suspend fun detect(jpeg: ByteArray, model: String?): RecognitionResult
}
