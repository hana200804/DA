package com.signa.app.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.signa.app.data.local.database.dao.SignCatalogDao
import com.signa.app.data.local.database.entity.SignCatalogEntity

@Database(entities = [SignCatalogEntity::class], version = 1)
abstract class SignCatalogDatabase : RoomDatabase() {
    abstract fun catalog(): SignCatalogDao
}
