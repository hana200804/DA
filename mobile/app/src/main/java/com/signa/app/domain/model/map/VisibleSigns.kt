package com.signa.app.domain.model.map

import com.signa.app.domain.model.sign.Sign

data class VisibleSigns(
    val signs: List<Sign> = emptyList(),
    val clusters: List<MapCluster> = emptyList(),
    val truncated: Boolean = false
)
