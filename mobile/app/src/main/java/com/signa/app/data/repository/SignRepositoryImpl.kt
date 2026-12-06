package com.signa.app.data.repository

import com.signa.app.data.mapper.splitBounds
import com.signa.app.data.mapper.toBoundsQuery
import com.signa.app.data.mapper.toDomain
import com.signa.app.data.remote.signa.api.SignApi
import com.signa.app.data.remote.signa.dto.MapClusterDto
import com.signa.app.data.remote.signa.dto.MapModeDto
import com.signa.app.data.remote.signa.dto.RatingRequestDto
import com.signa.app.data.remote.signa.dto.SignDto
import com.signa.app.data.remote.signa.error.ApiException
import com.signa.app.data.remote.signa.error.apiCall
import com.signa.app.domain.model.map.MapViewport
import com.signa.app.domain.model.map.GeoPoint
import com.signa.app.domain.model.map.MapCluster
import com.signa.app.domain.model.map.VisibleSigns
import com.signa.app.domain.model.sign.SignError
import com.signa.app.domain.model.sign.SignException
import com.signa.app.domain.model.sign.SignRating
import com.signa.app.domain.repository.SignRepository
import kotlinx.serialization.json.Json
import kotlin.math.floor

class SignRepositoryImpl(
    private val api: SignApi,
    private val json: Json
) : SignRepository {
    override suspend fun visible(viewport: MapViewport, categories: Set<String>, signTypeCodes: Set<String>) =
        apiCall(json) {
            val typeQueries = signTypeCodes.sorted().chunked(50).map { it.joinToString(",") }.ifEmpty { listOf(null) }
            val regions = viewport.splitBounds().map { bounds -> visibleRegion(bounds, categories.query(), typeQueries) }
            VisibleSigns(
                regions.flatMap { it.signs }.distinctBy { it.id },
                regions.flatMap { it.clusters },
                regions.any { it.truncated }
            )
        }

    private suspend fun visibleRegion(view: MapViewport, categories: String?, typeQueries: List<String?>): VisibleSigns {
        val results = typeQueries.map { api.signs(view.toBoundsQuery(), view.zoom, categories, it) }
        val signs = results.filter { it.mode == MapModeDto.SIGNS }.flatMap { result ->
            result.items.map { json.decodeFromJsonElement(SignDto.serializer(), it).toDomain() }
        }
        val clusters = results.filter { it.mode == MapModeDto.CLUSTERS }.flatMap { result ->
            result.items.map { json.decodeFromJsonElement(MapClusterDto.serializer(), it).toDomain() }
        }
        if (results.size == 1) return VisibleSigns(signs, clusters, results.single().truncated)
        if (view.zoom < 17 && (clusters.isNotEmpty() || signs.size > 500)) {
            val positions = signs.mapNotNull { it.position?.let { point -> MapCluster(point, 1) } }
            return VisibleSigns(clusters = mergeCells(clusters + positions, view))
        }
        return VisibleSigns(signs.take(2_000), clusters, results.any { it.truncated } || signs.size > 2_000)
    }

    /** Ghép các nhóm mã rời nhau theo cùng cách chia ô của GET /signs. */
    private fun mergeCells(items: List<MapCluster>, view: MapViewport): List<MapCluster> {
        val cell = maxOf(360.0 / (1L shl view.zoom) / 8, maxOf(view.east - view.west, view.north - view.south) / 128)
        return items.mapNotNull { cluster -> cluster.position?.let { it to cluster.count } }
            .groupBy { (point, _) -> floor(point.latitude / cell) to floor(point.longitude / cell) }
            .values.map { points ->
                val count = points.sumOf { it.second }
                val lat = points.sumOf { (point, weight) -> point.latitude * weight } / count
                val lng = points.sumOf { (point, weight) -> point.longitude * weight } / count
                MapCluster(GeoPoint.fromOrNull(lat, lng), count)
            }
    }

    override suspend fun detail(id: String) = apiCall(json) { api.detail(id) }.toDomain()

    override suspend fun rate(id: String, rating: SignRating) = signFeedback {
        apiCall(json) { api.rate(id, RatingRequestDto(rating)) }
    }

    private fun Set<String>.query(): String? = sorted().joinToString(",").ifEmpty { null }
}

/** Đổi mã HTTP mà người dùng cần hiểu khi đánh giá/báo cáo biển thành lỗi nghiệp vụ; lỗi khác giữ nguyên. */
internal suspend fun <T> signFeedback(block: suspend () -> T): T = try {
    block()
} catch (failure: ApiException) {
    val error = when (failure.status) {
        409 -> SignError.CONFLICT
        403 -> SignError.FORBIDDEN
        422 -> SignError.OWN_SUBMISSION
        413, 415 -> SignError.BAD_PHOTO
        else -> throw failure
    }
    throw SignException(error, failure)
}
