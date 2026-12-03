package com.signa.app.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.signa.app.data.local.database.dao.SubmissionDao
import com.signa.app.data.local.database.entity.SubmissionEntity

@Database(entities = [SubmissionEntity::class], version = 1, exportSchema = true)
abstract class SubmissionDatabase : RoomDatabase() {
    abstract fun submissions(): SubmissionDao
}
