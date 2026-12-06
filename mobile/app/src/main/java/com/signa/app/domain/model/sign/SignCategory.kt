package com.signa.app.domain.model.sign

data class SignCategory(
    val code: String,
    val name: String,
    val description: String? = null,
    val sortOrder: Int
)
