package com.signa.app.data.remote.vietmap.api

import com.signa.app.data.remote.vietmap.dto.PlaceDto
import com.signa.app.data.remote.vietmap.dto.RoutesDto
import com.signa.app.data.remote.vietmap.dto.SuggestionDto
import retrofit2.http.GET
import retrofit2.http.Query

interface DirectionsApi {
    @GET("autocomplete/v4") suspend fun search(
        @Query("text") text: String, @Query("focus") focus: String?, @Query("display_type") displayType: Int = 1
    ): List<SuggestionDto>
    @GET("place/v4") suspend fun place(@Query("refid") refId: String): PlaceDto
    @GET("route/v4") suspend fun route(
        @Query("point") points: List<String>, @Query("vehicle") vehicle: String,
        @Query("capacity") capacity: Int?, @Query("time") departureTime: String,
        @Query("points_encoded") encoded: Boolean = true
    ): RoutesDto
}
