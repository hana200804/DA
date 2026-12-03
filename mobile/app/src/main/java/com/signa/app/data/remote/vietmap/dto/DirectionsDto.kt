package com.signa.app.data.remote.vietmap.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonPrimitive

@Serializable data class SuggestionDto(@SerialName("ref_id") val refId: String, val display: String = "", val name: String = "", val address: String = "")
@Serializable data class PlaceDto(val display: String = "", val name: String = "", val address: String = "", val lat: Double? = null, val lng: Double? = null)
@Serializable data class RoutesDto(val code: JsonPrimitive? = null, val paths: List<RoutePathDto> = emptyList())
@Serializable data class RoutePathDto(
    val distance: Double, val time: Double, val points: String,
    @SerialName("points_encoded") val pointsEncoded: Boolean = true
)
