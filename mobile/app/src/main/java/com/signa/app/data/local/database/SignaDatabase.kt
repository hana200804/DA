package com.signa.app.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.signa.app.data.local.database.dao.SessionDao
import com.signa.app.data.local.database.entity.SessionEntity

@Database(
    entities = [SessionEntity::class],
    version = 3,
    exportSchema = true
)
abstract class SignaDatabase : RoomDatabase() {
    abstract fun sessions(): SessionDao
}
