package com.signa.app.data.mapper

import com.signa.app.data.remote.signa.dto.MapClusterDto
import com.signa.app.data.remote.signa.dto.SignDetailDto
import com.signa.app.data.remote.signa.dto.SignDto
import com.signa.app.data.remote.signa.dto.SignLocationDto
import com.signa.app.domain.model.map.GeoPoint
import com.signa.app.domain.model.map.MapCluster
import com.signa.app.domain.model.map.MapViewport
import com.signa.app.domain.model.sign.Sign
import com.signa.app.domain.model.sign.SignDetail

fun SignLocationDto.toDomain(): GeoPoint? = GeoPoint.fromOrNull(lat, lng)

fun SignDto.toDomain() = Sign(id, signTypeCode, categoryCode, location.toDomain(), headingDeg, status, confidence, source)

fun MapClusterDto.toDomain() = MapCluster(location.toDomain(), count)

fun SignDetailDto.toDomain() = SignDetail(
    id, signTypeCode, categoryCode, location.toDomain(), headingDeg, status, confidence,
    confirmCount, denyCount, updatedAt, coverCropUrl, myRating, source
)

/** Tách làm hai khi vùng cắt kinh tuyến 180. */
fun MapViewport.splitBounds(): List<MapViewport> {
    if (south >= north || west == east) return emptyList()
    val ranges = if (west < east) listOf(west to east) else listOf(west to 180.0, -180.0 to east)
    return ranges.filter { (left, right) -> left < right }
        .map { (left, right) -> copy(west = left, east = right) }
}

fun MapViewport.toBoundsQuery(): String = listOf(west, south, east, north).joinToString(",")
