package com.signa.app.domain.repository

import com.signa.app.domain.model.map.MapViewport
import com.signa.app.domain.model.map.VisibleSigns
import com.signa.app.domain.model.sign.SignDetail
import com.signa.app.domain.model.sign.SignRating

/** Biển thực tế trên bản đồ: tìm theo vùng, xem chi tiết và đánh giá. */
interface SignRepository {
    suspend fun visible(viewport: MapViewport, categories: Set<String>, signTypeCodes: Set<String>): VisibleSigns
    suspend fun detail(id: String): SignDetail
    suspend fun rate(id: String, rating: SignRating)
}
