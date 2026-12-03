package com.signa.app.domain.model.recognition

import com.signa.app.domain.model.auth.Session
import com.signa.app.domain.model.location.DeviceLocation
import com.signa.app.domain.model.map.GeoPoint
import java.time.Instant

/** Vị trí xe gắn với một khung hình; hướng chỉ có khi xe đủ nhanh để bearing đáng tin. */
data class ObservationGeo(val point: GeoPoint, val headingDeg: Int?)

/** Phiên và vị trí mới nhất lúc khung hình tới; tầng vision quyết định vị trí có dùng được không. */
data class CaptureSource(val owner: Session, val location: DeviceLocation, val capturedAt: Instant)

/** Ngữ cảnh lúc chụp khung: chỉ có khi người dùng đăng nhập, bật đóng góp và GPS hợp lệ. */
data class CaptureContext(val owner: Session, val geo: ObservationGeo, val capturedAt: Instant)

/** Một biển camera đã theo dõi xong, kèm ảnh cắt JPEG để gửi đề xuất. */
class SignSighting(
    val model: RecognitionModel,
    val label: VisionLabel,
    val confidence: Double,
    val splitVote: Boolean,
    val context: CaptureContext,
    val jpeg: ByteArray
)
