package com.signa.app.data.mapper

import com.signa.app.data.remote.signa.dto.LoginUserDto
import com.signa.app.data.remote.signa.dto.UserDto
import com.signa.app.domain.model.auth.User

fun UserDto.toDomain() = User(
    id = id,
    displayName = displayName,
    email = email,
    role = role,
    permissions = permissions
)

/** Phản hồi đăng nhập không kèm email, nên dùng email người dùng vừa nhập. */
fun LoginUserDto.toDomain(email: String) = User(
    id = id,
    displayName = displayName,
    email = email,
    role = role,
    permissions = permissions
)
