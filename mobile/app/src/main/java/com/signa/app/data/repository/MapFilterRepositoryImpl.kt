package com.signa.app.data.repository

import com.signa.app.data.local.datastore.MapFilterDataStore
import com.signa.app.domain.repository.MapFilterRepository
import javax.inject.Inject

class MapFilterRepositoryImpl @Inject constructor(private val local: MapFilterDataStore) : MapFilterRepository {
    override val categories = local.categories

    override suspend fun toggle(code: String) = local.toggle(code)

    override suspend fun clear() = local.clear()

    override val hiddenTypes = local.hiddenTypes

    override suspend fun setHiddenTypes(codes: Set<String>) = local.setHiddenTypes(codes)
}
