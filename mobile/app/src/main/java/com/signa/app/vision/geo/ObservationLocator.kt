package com.signa.app.vision.geo

import com.signa.app.domain.model.location.DeviceLocation
import com.signa.app.domain.model.recognition.CaptureContext
import com.signa.app.domain.model.recognition.CaptureSource
import com.signa.app.domain.model.recognition.ObservationGeo
import kotlin.math.roundToInt

/** Gắn vị trí GPS cho biển phát hiện trong một khung hình camera. */
internal object ObservationLocator {
    private const val MAX_ACCURACY_METERS = 15f
    private const val MAX_FIX_AGE_NANOS = 2_000_000_000L
    private const val MIN_HEADING_SPEED_MPS = 5f / 3.6f

    /** Ghép fix chính xác và còn mới với khung hình, theo đồng hồ đơn điệu của thiết bị. */
    fun locate(location: DeviceLocation, frameNanos: Long): ObservationGeo? = with(location) {
        val fixNanos = elapsedRealtimeNanos ?: return null
        if (isApproximate || accuracyMeters !in 0f..MAX_ACCURACY_METERS ||
            frameNanos - fixNanos !in 0L..MAX_FIX_AGE_NANOS
        ) return null
        // Bearing chỉ đáng tin khi xe đủ nhanh.
        val heading = bearingDegrees?.takeIf {
            it.isFinite() && (speedMetersPerSecond ?: 0f) >= MIN_HEADING_SPEED_MPS
        }?.roundToInt()?.mod(360)
        ObservationGeo(point, heading)
    }

    fun capture(source: CaptureSource, frameNanos: Long): CaptureContext? =
        locate(source.location, frameNanos)?.let { CaptureContext(source.owner, it, source.capturedAt) }
}
