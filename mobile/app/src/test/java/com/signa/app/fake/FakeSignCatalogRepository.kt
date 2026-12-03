package com.signa.app.fake

import com.signa.app.domain.model.sign.SignCatalog
import com.signa.app.domain.model.sign.SignCategory
import com.signa.app.domain.model.sign.SignType
import com.signa.app.domain.repository.SignCatalogRepository
import kotlinx.coroutines.flow.flowOf

class FakeSignCatalogRepository : SignCatalogRepository {
    private val sample = SignCatalog(
        listOf(SignCategory(PROHIBITORY, "Biển cấm", sortOrder = 1)),
        TestSigns.speedLimits.map {
            SignType(it.code, PROHIBITORY, it.name, it.meaning, it.speedLimitKmh, recognizable = true)
        },
        labelMapVersion = 1
    )
    override val catalog = flowOf(sample)
    override suspend fun refresh() = Unit
    override suspend fun type(code: String) = sample.types.firstOrNull { it.code == code }
}
