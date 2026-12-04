package com.signa.app.data.local.database

import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.io.File

/** Add nullable coordinates while preserving existing cached signs and account/session tables. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE traffic_signs ADD COLUMN latitude REAL")
        db.execSQL("ALTER TABLE traffic_signs ADD COLUMN longitude REAL")
    }
}

/**
 * Bỏ các bảng chỉ phục vụ chế độ giả lập (biển mẫu, tài khoản và mã đặt lại mật khẩu giả).
 * Phiên giả lập cũ trong current_session bị SessionStoreImpl loại khi khôi phục.
 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("DROP TABLE IF EXISTS traffic_signs")
        db.execSQL("DROP TABLE IF EXISTS fake_accounts")
        db.execSQL("DROP TABLE IF EXISTS password_resets")
        db.execSQL("DELETE FROM current_session WHERE source <> 'REMOTE'")
    }
}

/** File database cũ trước khi gộp vào signa.db (v4). */
val LEGACY_DATABASES = listOf("sign-catalog.db", "submission.db", "signa-photo-queue.db")
private const val LEGACY_QUEUE = "submission.db"

/**
 * v4 gộp danh mục ngoại tuyến và hàng đợi đề xuất từ hai file riêng vào signa.db.
 * Hàng đợi chưa gửi được chép sang để không mất đề xuất; danh mục là bộ nhớ đệm nên tải lại.
 * [databaseDir] là thư mục chứa database cũ; null khi không cần chép (test).
 */
class Migration3To4(private val databaseDir: File?) : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `sign_catalog` (`source` TEXT NOT NULL, `payload` TEXT NOT NULL, PRIMARY KEY(`source`))")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `submission_queue` (`orderId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`clientId` TEXT NOT NULL, `owner` TEXT NOT NULL, `signTypeCode` TEXT NOT NULL, `capturedAt` TEXT NOT NULL, " +
                "`metadataJson` TEXT NOT NULL, `jpeg` BLOB NOT NULL, `state` TEXT NOT NULL, `error` TEXT)"
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_submission_queue_clientId` ON `submission_queue` (`clientId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_submission_queue_owner` ON `submission_queue` (`owner`)")
        val legacy = databaseDir?.resolve(LEGACY_QUEUE)?.takeIf(File::exists) ?: return
        try {
            copyQueue(legacy, db)
        } catch (failure: SQLiteException) {
            // File cũ hỏng thì bỏ qua để ứng dụng vẫn mở được; chỉ mất các đề xuất chưa gửi.
            Log.w("SignaDatabase", "Không chép được hàng đợi cũ", failure)
        }
    }

    private fun copyQueue(legacy: File, target: SupportSQLiteDatabase) {
        SQLiteDatabase.openDatabase(legacy.path, null, SQLiteDatabase.OPEN_READWRITE).use { source ->
            source.rawQuery(
                "SELECT orderId, clientId, owner, signTypeCode, capturedAt, metadataJson, jpeg, state, error " +
                    "FROM submission_queue ORDER BY orderId", null
            ).use { row ->
                while (row.moveToNext()) {
                    target.execSQL(
                        "INSERT OR IGNORE INTO submission_queue " +
                            "(orderId, clientId, owner, signTypeCode, capturedAt, metadataJson, jpeg, state, error) " +
                            "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                        arrayOf<Any?>(
                            row.getLong(0), row.getString(1), row.getString(2), row.getString(3), row.getString(4),
                            row.getString(5), row.getBlob(6), row.getString(7), if (row.isNull(8)) null else row.getString(8)
                        )
                    )
                }
            }
        }
    }
}

/** Sau khi signa.db mở thành công (migration đã commit), xoá file database cũ còn sót. */
class LegacyDatabaseCleanup(private val databaseDir: File) : RoomDatabase.Callback() {
    override fun onOpen(db: SupportSQLiteDatabase) {
        LEGACY_DATABASES.forEach { name ->
            listOf("", "-wal", "-shm", "-journal").forEach { suffix -> databaseDir.resolve(name + suffix).delete() }
        }
    }
}
