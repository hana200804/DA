package com.signa.app.domain.model.recognition

/** Các mô hình server cho phép chọn; defaultModel được dùng khi người dùng không chọn. */
data class RecognitionModelOptions(val defaultModel: String, val models: List<RecognitionModel>)

data class RecognitionModel(val name: String, val version: String, val labelMapVersion: Int)
