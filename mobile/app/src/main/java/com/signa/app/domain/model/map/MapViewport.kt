package com.signa.app.domain.model.map

/** Vùng bản đồ đang hiển thị, tính bằng độ; west có thể lớn hơn east khi vùng cắt kinh tuyến 180. */
data class MapViewport(
    val west: Double,
    val south: Double,
    val east: Double,
    val north: Double,
    val zoom: Int
)
