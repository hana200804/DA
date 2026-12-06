package com.signa.app.data.repository

import android.content.Context
import com.signa.app.di.DefaultDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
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
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import retrofit2.HttpException

@Singleton
class SignCatalogRepositoryImpl internal constructor(
    private val api: SignCatalogApi,
    private val dao: SignCatalogDao,
    readBundled: () -> SignCatalogSnapshot,
    private val config: ApiConfig,
    private val json: Json,
    private val dispatcher: CoroutineDispatcher
) : SignCatalogRepository {
    @Inject constructor(
        @ApplicationContext context: Context,
        api: SignCatalogApi,
        dao: SignCatalogDao,
        config: ApiConfig,
        json: Json,
        @DefaultDispatcher dispatcher: CoroutineDispatcher
    ) : this(api, dao, {
        context.assets.open(BUNDLED_CATALOG).bufferedReader().use { json.decodeFromString<SignCatalogSnapshot>(it.readText()) }
    }, config, json, dispatcher)

    private val bundled by lazy(readBundled)
    private val bundledDescriptions by lazy { bundled.types.items.associate { it.code to it.description } }
    private val refreshMutex = Mutex()
    private val source = config.baseUrl.toString()

    /** Bản lưu gần nhất theo máy chủ; chưa có thì dùng danh mục đóng gói trong assets. */
    private val snapshots = dao.observe(source).map { entity ->
        if (entity == null) return@map bundled
        val cached = json.decodeFromString<SignCatalogSnapshot>(entity.payload)
        cached.copy(types = cached.types.copy(items = cached.types.items.map { it.withBundledDescription() }))
    }.flowOn(dispatcher)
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
        return withContext(dispatcher) { type.withBundledDescription().toDomain() }
    }

    private suspend fun save(snapshot: SignCatalogSnapshot) = withContext(dispatcher) {
        dao.save(SignCatalogEntity(source, json.encodeToString(snapshot)))
    }

    private fun SignTypeDto.withResolvedIcon() = copy(iconUrl = iconUrl?.let(::publicUrl))

    private fun SignTypeDto.withBundledDescription() =
        if (description.isNullOrBlank()) copy(description = bundledDescriptions[code]) else this

    private fun publicUrl(value: String): String? = config.baseUrl.resolve(value)
        ?.takeIf { it.username.isEmpty() && it.password.isEmpty() }
        ?.toString()

    private companion object {
        const val BUNDLED_CATALOG = "sign-catalog-v1.json"
    }
}
