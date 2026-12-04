package com.signa.app.data.local.database

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert
import com.signa.app.data.remote.backend.dto.SignCategoryDto
import com.signa.app.data.remote.backend.dto.SignTypesDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class SignCatalogSnapshot(
    val categories: List<SignCategoryDto>,
    val types: SignTypesDto,
    val etag: String? = null
)

interface SignCatalogStore {
    val snapshots: Flow<SignCatalogSnapshot>
    suspend fun save(snapshot: SignCatalogSnapshot)
}

@Entity(tableName = "sign_catalog")
data class SignCatalogEntity(@PrimaryKey val source: String, val payload: String)

@Dao
interface SignCatalogDao {
    @Query("SELECT * FROM sign_catalog WHERE source = :source")
    fun observe(source: String): Flow<SignCatalogEntity?>

    @Upsert
    suspend fun save(entity: SignCatalogEntity)
}

@Database(entities = [SignCatalogEntity::class], version = 1)
abstract class SignCatalogDatabase : RoomDatabase() {
    abstract fun catalog(): SignCatalogDao
}

class RoomSignCatalogStore(
    private val dao: SignCatalogDao,
    private val json: Json,
    private val source: String,
    bundled: SignCatalogSnapshot
) : SignCatalogStore {
    private val bundledDescriptions = bundled.types.items.associate { it.code to it.description }

    override val snapshots = dao.observe(source).map { entity ->
        if (entity == null) return@map bundled
        val cached = json.decodeFromString<SignCatalogSnapshot>(entity.payload)
        val items = cached.types.items.map { type ->
            if (!type.description.isNullOrBlank()) type
            else type.copy(description = bundledDescriptions[type.code])
        }
        cached.copy(types = cached.types.copy(items = items))
    }.flowOn(Dispatchers.Default)

    override suspend fun save(snapshot: SignCatalogSnapshot) = withContext(Dispatchers.Default) {
        dao.save(SignCatalogEntity(source, json.encodeToString(snapshot)))
    }
}
