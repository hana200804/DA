package com.signa.app.data.local.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.signa.app.data.local.database.entity.SignCatalogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SignCatalogDao {
    @Query("SELECT * FROM sign_catalog WHERE source = :source")
    fun observe(source: String): Flow<SignCatalogEntity?>

    @Upsert
    suspend fun save(entity: SignCatalogEntity)
}
