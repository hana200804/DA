package com.signa.app.domain.model.map

/** Coordinates in WGS84; latitude is always the first argument. */
data class GeoPoint(val latitude: Double, val longitude: Double) {
    init { require(isValid(latitude, longitude)) }
    companion object {
        private fun isValid(lat: Double, lng: Double) = lat.isFinite() && lng.isFinite() && lat in -90.0..90.0 && lng in -180.0..180.0
        fun fromOrNull(latitude: Double?, longitude: Double?): GeoPoint? =
            if (latitude != null && longitude != null && isValid(latitude, longitude)) GeoPoint(latitude, longitude) else null
    }
}

/** Khoảng cách đường chim bay (mét) theo công thức haversine. */
fun GeoPoint.distanceTo(other: GeoPoint): Double {
    val earthRadius = 6_371_000.0
    val dLat = Math.toRadians(other.latitude - latitude)
    val dLng = Math.toRadians(other.longitude - longitude)
    val a = kotlin.math.sin(dLat / 2).let { it * it } +
        kotlin.math.cos(Math.toRadians(latitude)) * kotlin.math.cos(Math.toRadians(other.latitude)) *
        kotlin.math.sin(dLng / 2).let { it * it }
    return 2 * earthRadius * kotlin.math.asin(kotlin.math.sqrt(a.coerceIn(0.0, 1.0)))
}
