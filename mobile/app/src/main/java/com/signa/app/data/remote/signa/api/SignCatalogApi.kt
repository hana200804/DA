package com.signa.app.data.remote.signa.api

import com.signa.app.data.remote.signa.dto.SignCategoriesDto
import com.signa.app.data.remote.signa.dto.SignTypeDto
import com.signa.app.data.remote.signa.dto.SignTypesDto
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path

interface SignCatalogApi {
    @GET("sign-categories")
    suspend fun categories(): SignCategoriesDto

    @GET("sign-types")
    suspend fun signTypes(@Header("If-None-Match") etag: String?): Response<SignTypesDto>

    @GET("sign-types/{code}")
    suspend fun signType(@Path("code") code: String): SignTypeDto
}
