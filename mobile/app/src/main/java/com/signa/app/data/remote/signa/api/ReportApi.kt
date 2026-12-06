package com.signa.app.data.remote.signa.api

import com.signa.app.data.remote.signa.dto.ReportDraftDto
import com.signa.app.data.remote.signa.dto.ReportPageDto
import com.signa.app.data.remote.signa.dto.ReportReceiptDto
import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

interface ReportApi {
    @POST("signs/{id}/reports")
    suspend fun report(@Path("id") id: String, @Body metadata: ReportDraftDto): ReportReceiptDto

    @Multipart
    @POST("signs/{id}/reports")
    suspend fun reportWithPhoto(
        @Path("id") id: String,
        @Part metadata: MultipartBody.Part,
        @Part photo: MultipartBody.Part
    ): ReportReceiptDto

    @GET("me/reports")
    suspend fun myReports(@Query("page") page: Int, @Query("size") size: Int): ReportPageDto
}
