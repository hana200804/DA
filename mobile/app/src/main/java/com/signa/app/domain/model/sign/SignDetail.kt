package com.signa.app.domain.model.sign

import com.signa.app.domain.model.map.GeoPoint

data class SignDetail(
    val id: String,
    val signTypeCode: String,
    val categoryCode: String,
    val position: GeoPoint?,
    val headingDeg: Int? = null,
    val status: String,
    val confidence: Double,
    val confirmCount: Int,
    val denyCount: Int,
    val updatedAt: String,
    val coverCropUrl: String? = null,
    val myRating: SignRating? = null,
    val source: SignSource = SignSource.FIELD
)
