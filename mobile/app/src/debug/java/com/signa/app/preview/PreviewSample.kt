package com.signa.app.preview

import com.signa.app.domain.model.auth.User
import com.signa.app.domain.model.map.GeoPoint
import com.signa.app.ui.map.MapUiState
import com.signa.app.ui.map.SignMarkerUiState

/** Dữ liệu chỉ để xem thiết kế trong @Preview và snapshot test; không được đóng gói vào bản release. */
internal object PreviewSample {
    val profile = User("sample-user", "Minh Anh", "minhanh@example.com")

    private val signs: List<SignMarkerUiState> = listOf(50, 60, 80).map { speed ->
        SignMarkerUiState(
            id = "sample-speed-$speed",
            code = "P.127_$speed",
            name = "Giới hạn tốc độ $speed",
            meaning = "Tốc độ tối đa cho phép là $speed km/h.",
            locationName = "Bình Thạnh · Dữ liệu mẫu",
            speedLimitKmh = speed,
            position = when (speed) {
                50 -> GeoPoint(10.80318, 106.71430)
                60 -> GeoPoint(10.80790, 106.71685)
                else -> GeoPoint(10.79980, 106.70985)
            }
        )
    }

    val map: MapUiState = MapUiState(signs = signs)
}
