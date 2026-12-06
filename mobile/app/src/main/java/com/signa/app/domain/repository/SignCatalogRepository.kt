package com.signa.app.domain.repository

import com.signa.app.domain.model.sign.SignCatalog
import com.signa.app.domain.model.sign.SignType
import kotlinx.coroutines.flow.Flow

interface SignCatalogRepository {
    val catalog: Flow<SignCatalog>
    suspend fun refresh()
    suspend fun type(code: String): SignType?
}
