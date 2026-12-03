package com.signa.app.data.mapper

import com.signa.app.data.remote.vietmap.dto.PlaceDto
import com.signa.app.data.remote.vietmap.dto.SuggestionDto
import com.signa.app.domain.model.map.GeoPoint
import com.signa.app.domain.model.map.MapDestination
import com.signa.app.domain.model.map.PlaceSuggestion

/** Trả về null khi VietMap thiếu mã địa điểm hoặc không có chữ nào để hiển thị. */
fun SuggestionDto.toDomain(): PlaceSuggestion? {
    val label = display.ifBlank { listOf(name, address).filter(String::isNotBlank).joinToString(", ") }
    return if (refId.isBlank() || label.isBlank()) null else PlaceSuggestion(refId, label)
}

/** Trả về null khi toạ độ không hợp lệ. */
fun PlaceDto.toDomain(suggestion: PlaceSuggestion): MapDestination? {
    val point = GeoPoint.fromOrNull(lat, lng) ?: return null
    return MapDestination(
        suggestion.refId,
        name.ifBlank { suggestion.label },
        display.ifBlank { suggestion.label },
        point
    )
}
