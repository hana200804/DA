package com.signa.app.data.remote.signa.api

import com.signa.app.data.remote.signa.dto.DetectedPhotoDto
import com.signa.app.data.remote.signa.dto.RecognitionModelsDto
import okhttp3.MultipartBody
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part

interface RecognitionApi {
    @GET("recognition/models")
    suspend fun models(): RecognitionModelsDto

    @Multipart
    @POST("recognition/detect")
    suspend fun detect(@Part image: MultipartBody.Part, @Part model: MultipartBody.Part?): DetectedPhotoDto
}
