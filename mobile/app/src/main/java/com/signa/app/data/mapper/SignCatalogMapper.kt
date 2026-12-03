package com.signa.app.data.mapper

import com.signa.app.data.remote.signa.dto.SignCatalogSnapshot
import com.signa.app.data.remote.signa.dto.SignCategoryDto
import com.signa.app.data.remote.signa.dto.SignTypeDto
import com.signa.app.domain.model.sign.SignCatalog
import com.signa.app.domain.model.sign.SignCategory
import com.signa.app.domain.model.sign.SignType

fun SignCategoryDto.toDomain() = SignCategory(code, name, description, sortOrder)

fun SignTypeDto.toDomain() = SignType(code, categoryCode, name, description, speedKmh, iconUrl, recognizable)

fun SignCatalogSnapshot.toDomain() = SignCatalog(
    categories = categories.map { it.toDomain() },
    types = types.items.map { it.toDomain() },
    labelMapVersion = types.labelMapVersion
)
