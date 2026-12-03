package com.signa.app.data.repository

import com.signa.app.data.local.database.dao.SignCatalogDao
import com.signa.app.data.local.database.entity.SignCatalogEntity
import com.signa.app.data.mapper.toDomain
import com.signa.app.data.remote.signa.api.SignCatalogApi
import com.signa.app.data.remote.signa.client.ApiConfig
import com.signa.app.data.remote.signa.dto.SignCatalogSnapshot
import com.signa.app.data.remote.signa.dto.SignTypeDto
import com.signa.app.data.remote.signa.error.ApiException
import com.signa.app.data.remote.signa.error.apiCall
import com.signa.app.domain.model.sign.SignType
import com.signa.app.domain.repository.SignCatalogRepository
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import retrofit2.HttpException

class SignCatalogRepositoryImpl(
    private val api: SignCatalogApi,
    private val dao: SignCatalogDao,
    bundled: SignCatalogSnapshot,
    private val config: ApiConfig,
    private val json: Json
) : SignCatalogRepository {
    private val refreshMutex = Mutex()
    private val source = config.baseUrl.toString()

    /** Bản lưu gần nhất theo máy chủ; chưa có thì dùng danh mục đóng gói trong assets. */
    private val snapshots = dao.observe(source).map { entity ->
        entity?.let { json.decodeFromString<SignCatalogSnapshot>(it.payload) } ?: bundled
    }.flowOn(Dispatchers.Default)
    override val catalog = snapshots.map { it.toDomain() }

    override suspend fun refresh() = refreshMutex.withLock {
        apiCall(json) {
            val cached = snapshots.first()
            val response = api.signTypes(cached.etag)
            val categories = when {
                response.code() == 304 || response.isSuccessful -> api.categories().items
                else -> throw HttpException(response)
            }
            val updated = if (response.code() == 304) {
                response.errorBody()?.close()
                cached.copy(categories = categories)
            } else {
                val types = requireNotNull(response.body())
                SignCatalogSnapshot(
                    categories,
                    types.copy(items = types.items.map { it.withResolvedIcon() }),
                    response.headers()["ETag"]
                )
            }
            if (updated != cached) save(updated)
        }
    }

    override suspend fun type(code: String): SignType? {
        val type = try {
            apiCall(json) { api.signType(code).withResolvedIcon() }
        } catch (failure: IOException) {
            if (failure is ApiException && failure.status < 500) throw failure
            snapshots.first().types.items.firstOrNull { it.code == code } ?: throw failure
        }
        return type.toDomain()
    }

    private suspend fun save(snapshot: SignCatalogSnapshot) = withContext(Dispatchers.Default) {
        dao.save(SignCatalogEntity(source, json.encodeToString(snapshot)))
    }

    private fun SignTypeDto.withResolvedIcon() = copy(iconUrl = iconUrl?.let(::publicUrl))

    private fun publicUrl(value: String): String? = config.baseUrl.resolve(value)
        ?.takeIf { it.username.isEmpty() && it.password.isEmpty() }
        ?.toString()
}
