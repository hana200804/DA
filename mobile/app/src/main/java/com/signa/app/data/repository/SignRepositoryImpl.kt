package com.signa.app.data.repository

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
import com.signa.app.domain.model.map.VisibleSigns
import com.signa.app.domain.model.sign.SignError
import com.signa.app.domain.model.sign.SignException
import com.signa.app.domain.model.sign.SignRating
import com.signa.app.domain.repository.SignRepository
import kotlinx.serialization.json.Json

class SignRepositoryImpl(
    private val api: SignApi,
    private val json: Json
) : SignRepository {
    override suspend fun visible(viewport: MapViewport, categories: Set<String>, signTypeCodes: Set<String>) =
        apiCall(json) {
            val signs = mutableListOf<SignDto>()
            val clusters = mutableListOf<MapClusterDto>()
            for (bounds in viewport.toBoundsQuery()) {
                val result = api.signs(bounds, viewport.zoom, categories.query(), signTypeCodes.query())
                when (result.mode) {
                    MapModeDto.SIGNS -> signs += result.items.map { json.decodeFromJsonElement(SignDto.serializer(), it) }
                    MapModeDto.CLUSTERS -> clusters += result.items.map { json.decodeFromJsonElement(MapClusterDto.serializer(), it) }
                }
            }
            VisibleSigns(signs.distinctBy { it.id }.map { it.toDomain() }, clusters.map { it.toDomain() })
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
