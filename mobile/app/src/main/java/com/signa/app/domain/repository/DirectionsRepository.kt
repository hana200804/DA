package com.signa.app.domain.repository

import com.signa.app.domain.model.map.GeoPoint
import com.signa.app.domain.model.map.MapDestination
import com.signa.app.domain.model.map.PlaceSuggestion
import com.signa.app.domain.model.map.RoadRoute
import com.signa.app.domain.model.map.RoutingOptions

interface DirectionsRepository {
    suspend fun search(text: String, focus: GeoPoint?): List<PlaceSuggestion>
    suspend fun resolve(suggestion: PlaceSuggestion): MapDestination
    suspend fun route(origin: GeoPoint, destination: GeoPoint, options: RoutingOptions): RoadRoute
}
