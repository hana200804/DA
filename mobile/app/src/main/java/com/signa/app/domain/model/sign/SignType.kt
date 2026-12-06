package com.signa.app.domain.model.sign

data class SignType(
    val code: String,
    val categoryCode: String,
    val name: String,
    val description: String? = null,
    val speedKmh: Int? = null,
    val iconUrl: String? = null,
    val recognizable: Boolean
)
