package com.signa.app.data.remote.signa.api

import com.signa.app.data.remote.signa.client.jpegMediaType
import com.signa.app.data.remote.signa.dto.SubmissionPageDto
import com.signa.app.data.remote.signa.dto.SubmissionReceiptDto
import com.signa.app.domain.model.submission.MAX_CROP_BYTES
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Query
import retrofit2.http.Tag

data class SubmissionOwner(val userId: String)

/** Kết quả gửi một đề xuất: `created` là false khi máy chủ đã nhận `clientId` này trước đó. */
data class SubmissionUpload(val receipt: SubmissionReceiptDto, val created: Boolean)

interface SubmissionApi {
    @Multipart
    @POST("submissions")
    suspend fun submit(
        @Tag owner: SubmissionOwner,
        @Part("metadata") metadata: RequestBody,
        @Part crop: MultipartBody.Part
    ): Response<SubmissionReceiptDto>

    @GET("me/submissions")
    suspend fun list(
        @Tag owner: SubmissionOwner,
        @Query("page") page: Int,
        @Query("size") size: Int
    ): SubmissionPageDto
}

/** Gửi metadata JSON đã mã hoá cùng ảnh cắt; lỗi HTTP ném [HttpException]. */
suspend fun SubmissionApi.upload(owner: SubmissionOwner, metadata: String, jpeg: ByteArray): SubmissionUpload {
    require(jpeg.isNotEmpty() && jpeg.size <= MAX_CROP_BYTES)
    val response = submit(
        owner,
        metadata.toRequestBody("application/json".toMediaType()),
        MultipartBody.Part.createFormData("crop", "crop.jpg", jpeg.toRequestBody(jpegMediaType))
    )
    if (!response.isSuccessful) {
        response.errorBody()?.close()
        throw HttpException(response)
    }
    check(response.code() == 200 || response.code() == 201)
    return SubmissionUpload(checkNotNull(response.body()), created = response.code() == 201)
}
