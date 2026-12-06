package com.signa.app.data.local.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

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

/** v4 gộp danh mục ngoại tuyến và hàng đợi vào signa.db. */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `sign_catalog` (`source` TEXT NOT NULL, `payload` TEXT NOT NULL, PRIMARY KEY(`source`))")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `submission_queue` (`orderId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`clientId` TEXT NOT NULL, `owner` TEXT NOT NULL, `signTypeCode` TEXT NOT NULL, `capturedAt` TEXT NOT NULL, " +
                "`metadataJson` TEXT NOT NULL, `jpeg` BLOB NOT NULL, `state` TEXT NOT NULL, `error` TEXT)"
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_submission_queue_clientId` ON `submission_queue` (`clientId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_submission_queue_owner` ON `submission_queue` (`owner`)")
    }
}

/** Dấu đã nhập được commit cùng hàng đợi để tránh nhập lại khi chưa dọn được tệp nguồn. */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `imported_queue` (`name` TEXT NOT NULL, PRIMARY KEY(`name`))")
    }
}
