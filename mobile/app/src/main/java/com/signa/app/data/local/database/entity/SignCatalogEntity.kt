package com.signa.app.data.local.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sign_catalog")
data class SignCatalogEntity(@PrimaryKey val source: String, val payload: String)
