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
