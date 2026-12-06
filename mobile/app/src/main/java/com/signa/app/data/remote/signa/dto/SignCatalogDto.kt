package com.signa.app.data.remote.signa.dto

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class SignCategoryDto(
    val code: String,
    val name: String,
    val description: String? = null,
    val sortOrder: Int
)

@Serializable
data class SignCategoriesDto(val items: List<SignCategoryDto>)

@Serializable
data class SignTypeDto(
    val code: String,
    val categoryCode: String,
    val name: String,
    val description: String? = null,
    val speedKmh: Int? = null,
    val iconUrl: String? = null,
    val recognizable: Boolean
)

@Serializable
data class SignTypesDto(val labelMapVersion: Int? = null, val items: List<SignTypeDto>)

@Serializable
data class SignCatalogSnapshot(
    val categories: List<SignCategoryDto>,
    val types: SignTypesDto,
    val etag: String? = null
)
