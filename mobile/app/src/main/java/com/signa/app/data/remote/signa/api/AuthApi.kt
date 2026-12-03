package com.signa.app.data.remote.signa.api

import com.signa.app.data.remote.signa.dto.ChangePasswordRequestDto
import com.signa.app.data.remote.signa.dto.ForgotPasswordRequestDto
import com.signa.app.data.remote.signa.dto.LoginRequestDto
import com.signa.app.data.remote.signa.dto.LoginResponseDto
import com.signa.app.data.remote.signa.dto.RegisterRequestDto
import com.signa.app.data.remote.signa.dto.ResetPasswordRequestDto
import com.signa.app.data.remote.signa.dto.UpdateProfileRequestDto
import com.signa.app.data.remote.signa.dto.UserDto
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT

interface AuthApi {
    @POST("auth/login") suspend fun login(@Body request: LoginRequestDto): LoginResponseDto
    @POST("auth/register") suspend fun register(@Body request: RegisterRequestDto)
    @POST("auth/logout") suspend fun logout()
    @POST("auth/password/forgot") suspend fun forgotPassword(@Body request: ForgotPasswordRequestDto)
    @POST("auth/password/reset") suspend fun resetPassword(@Body request: ResetPasswordRequestDto)
    @PUT("me/password") suspend fun changePassword(@Body request: ChangePasswordRequestDto)
    @GET("me") suspend fun currentUser(): UserDto
    @PATCH("me") suspend fun updateProfile(@Body request: UpdateProfileRequestDto): UserDto
}
