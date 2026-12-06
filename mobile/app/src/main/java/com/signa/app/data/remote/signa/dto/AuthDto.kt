package com.signa.app.data.remote.signa.dto

import kotlinx.serialization.Serializable

@Serializable
data class LoginRequestDto(val email: String, val password: String, val client: String)

@Serializable
data class RegisterRequestDto(val displayName: String, val email: String, val password: String)

@Serializable
data class ForgotPasswordRequestDto(val email: String)

@Serializable
data class ResetPasswordRequestDto(val email: String, val code: String, val newPassword: String)

@Serializable
data class ChangePasswordRequestDto(val currentPassword: String, val newPassword: String)

@Serializable
data class UpdateProfileRequestDto(val displayName: String)

@Serializable
data class UserDto(
    val id: String,
    val displayName: String,
    val email: String,
    val role: String,
    val permissions: List<String>
)

@Serializable
data class LoginUserDto(
    val id: String,
    val displayName: String,
    val role: String,
    val permissions: List<String>
)

@Serializable
data class LoginResponseDto(val token: String, val expiresAt: String, val user: LoginUserDto)

@Serializable
data class ApiFieldErrorDto(val field: String, val issue: String)

@Serializable
data class ApiErrorDto(
    val code: String,
    val message: String,
    val details: List<ApiFieldErrorDto> = emptyList(),
    val requestId: String? = null
)
