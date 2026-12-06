package com.signa.app.data.remote.signa.api

import com.signa.app.data.remote.signa.dto.RatingRequestDto
import com.signa.app.data.remote.signa.dto.SignDetailDto
import com.signa.app.data.remote.signa.dto.SignMapDto
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface SignApi {
    @GET("signs")
    suspend fun signs(
        @Query("bbox") bbox: String,
        @Query("zoom") zoom: Int,
        @Query("categories") categories: String?,
        @Query("signTypeCodes") signTypeCodes: String?
    ): SignMapDto

    @GET("signs/{id}")
    suspend fun detail(@Path("id") id: String): SignDetailDto

    @PUT("signs/{id}/rating")
    suspend fun rate(@Path("id") id: String, @Body rating: RatingRequestDto)
}
