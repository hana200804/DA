package com.signa.app.di

import android.content.Context
import androidx.room.Room
import com.signa.app.data.local.database.MIGRATION_1_2
import com.signa.app.data.local.database.MIGRATION_2_3
import com.signa.app.data.local.database.SignCatalogDatabase
import com.signa.app.data.local.database.SignaDatabase
import com.signa.app.data.local.database.SubmissionDatabase
import com.signa.app.data.local.database.dao.SessionDao
import com.signa.app.data.local.database.dao.SignCatalogDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Ba Room database: phiên đăng nhập, danh mục ngoại tuyến và hàng đợi đề xuất. */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideSignaDatabase(@ApplicationContext context: Context): SignaDatabase =
        Room.databaseBuilder(context, SignaDatabase::class.java, "signa.db").addMigrations(MIGRATION_1_2, MIGRATION_2_3).build()

    @Provides fun provideSessionDao(database: SignaDatabase): SessionDao = database.sessions()

    @Provides
    @Singleton
    fun provideSignCatalogDatabase(@ApplicationContext context: Context): SignCatalogDatabase =
        Room.databaseBuilder(context, SignCatalogDatabase::class.java, "sign-catalog.db").build()

    @Provides fun provideSignCatalogDao(database: SignCatalogDatabase): SignCatalogDao = database.catalog()

    @Provides
    @Singleton
    fun provideSubmissionDatabase(@ApplicationContext context: Context): SubmissionDatabase {
        // Bản trước lưu hàng đợi trong file khác; đề xuất đang chờ ở đó bị bỏ khi đổi sang submission.db.
        context.deleteDatabase(LEGACY_SUBMISSION_DATABASE)
        return Room.databaseBuilder(context, SubmissionDatabase::class.java, "submission.db").build()
    }

    private const val LEGACY_SUBMISSION_DATABASE = "signa-photo-queue.db"
}
