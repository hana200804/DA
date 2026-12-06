package com.signa.app.domain.model.sign

import com.signa.app.domain.model.map.GeoPoint

data class Sign(
    val id: String,
    val signTypeCode: String,
    val categoryCode: String,
    val position: GeoPoint?,
    val headingDeg: Int? = null,
    val status: String,
    val confidence: Double,
    val source: SignSource = SignSource.FIELD
)
