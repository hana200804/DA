package com.signa.app.data.remote.signa.dto

import com.signa.app.domain.model.sign.SignRating
import com.signa.app.domain.model.sign.SignSource
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class SignLocationDto(val lat: Double, val lng: Double)

@Serializable
enum class MapModeDto { SIGNS, CLUSTERS }

@Serializable
data class SignMapDto(val mode: MapModeDto, val items: List<JsonElement>, val truncated: Boolean = false)

@Serializable
data class SignDto(
    val id: String,
    val signTypeCode: String,
    val categoryCode: String,
    val location: SignLocationDto,
    val headingDeg: Int? = null,
    val status: String,
    val confidence: Double,
    val source: SignSource = SignSource.FIELD
)

@Serializable
data class MapClusterDto(val location: SignLocationDto, val count: Long)

@Serializable
data class SignDetailDto(
    val id: String,
    val signTypeCode: String,
    val categoryCode: String,
    val location: SignLocationDto,
    val headingDeg: Int? = null,
    val status: String,
    val confidence: Double,
    val confirmCount: Int,
    val denyCount: Int,
    val updatedAt: String,
    val coverCropUrl: String? = null,
    val myRating: SignRating? = null,
    val source: SignSource = SignSource.FIELD
)

@Serializable
data class RatingRequestDto(val value: SignRating)
