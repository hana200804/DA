package com.signa.app.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.signa.app.data.local.database.dao.SessionDao
import com.signa.app.data.local.database.dao.SignCatalogDao
import com.signa.app.data.local.database.dao.SubmissionDao
import com.signa.app.data.local.database.entity.ImportedQueueEntity
import com.signa.app.data.local.database.entity.SessionEntity
import com.signa.app.data.local.database.entity.SignCatalogEntity
import com.signa.app.data.local.database.entity.SubmissionEntity

/** Database duy nhất của ứng dụng: phiên đăng nhập, danh mục ngoại tuyến và hàng đợi đề xuất. */
@Database(
    entities = [SessionEntity::class, SignCatalogEntity::class, SubmissionEntity::class, ImportedQueueEntity::class],
    version = 5,
    exportSchema = true
)
abstract class SignaDatabase : RoomDatabase() {
    abstract fun sessions(): SessionDao
    abstract fun catalog(): SignCatalogDao
    abstract fun submissions(): SubmissionDao

    companion object {
        const val NAME = "signa.db"
    }
}
