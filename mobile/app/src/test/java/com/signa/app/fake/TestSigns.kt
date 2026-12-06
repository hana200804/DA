package com.signa.app.fake

import com.signa.app.domain.model.map.GeoPoint
import com.signa.app.ui.map.SignMarkerUiState

/** Biển giới hạn tốc độ dùng chung cho test; tọa độ minh họa, không phải dữ liệu thật. */
object TestSigns {
    val speedLimits = listOf(50, 60, 80).map { speed ->
        SignMarkerUiState(
            id = "sample-speed-$speed",
            code = "P.127_$speed",
            name = "Giới hạn tốc độ $speed",
            meaning = "Tốc độ tối đa cho phép là $speed km/h.",
            locationName = "Bình Thạnh",
            speedLimitKmh = speed,
            position = when (speed) {
                50 -> GeoPoint(10.80318, 106.71430)
                60 -> GeoPoint(10.80790, 106.71685)
                else -> GeoPoint(10.79980, 106.70985)
            }
        )
    }
}
