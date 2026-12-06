package com.signa.app.ui.sign.recognition

import android.graphics.Bitmap
import com.signa.app.domain.model.recognition.RecognitionModelOptions
import com.signa.app.domain.model.recognition.RecognitionResult

data class RecognitionUiState(
    val open: Boolean = false,
    val bitmap: Bitmap? = null,
    val models: RecognitionModelOptions? = null,
    val model: String? = null,
    val modelsLoading: Boolean = false,
    val modelsError: String? = null,
    val result: RecognitionResult? = null,
    val busy: Boolean = false,
    val message: String? = null,
    val queued: Set<Int> = emptySet()
)
