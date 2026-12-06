package com.signa.app.domain.model.location

import com.signa.app.domain.model.map.GeoPoint

data class DeviceLocation(
    val point: GeoPoint,
    val accuracyMeters: Float,
    val capturedAtEpochMillis: Long,
    val isApproximate: Boolean,
    val speedMetersPerSecond: Float? = null,
    val bearingDegrees: Float? = null,
    val elapsedRealtimeNanos: Long? = null
)

enum class LocationProblem { PermissionDenied, Disabled, Unavailable, TimedOut }

sealed interface LocationResult {
    data class Available(val location: DeviceLocation) : LocationResult
    data class Unavailable(val problem: LocationProblem) : LocationResult
}
