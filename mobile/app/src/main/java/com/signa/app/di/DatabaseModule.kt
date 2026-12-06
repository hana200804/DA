package com.signa.app.di

import android.content.Context
import androidx.room.Room
import com.signa.app.data.local.database.LegacyQueueImport
import com.signa.app.data.local.database.MIGRATION_1_2
import com.signa.app.data.local.database.MIGRATION_2_3
import com.signa.app.data.local.database.MIGRATION_3_4
import com.signa.app.data.local.database.MIGRATION_4_5
import com.signa.app.data.local.database.SignaDatabase
import com.signa.app.data.local.database.dao.SessionDao
import com.signa.app.data.local.database.dao.SignCatalogDao
import com.signa.app.data.local.database.dao.SubmissionDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Một Room database cho phiên đăng nhập, danh mục ngoại tuyến và hàng đợi đề xuất. */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideSignaDatabase(@ApplicationContext context: Context): SignaDatabase = buildSignaDatabase(context)

    @Provides fun provideSessionDao(database: SignaDatabase): SessionDao = database.sessions()
    @Provides fun provideSignCatalogDao(database: SignaDatabase): SignCatalogDao = database.catalog()
    @Provides fun provideSubmissionDao(database: SignaDatabase): SubmissionDao = database.submissions()
}

internal fun buildSignaDatabase(context: Context, name: String = SignaDatabase.NAME): SignaDatabase {
    val directory = checkNotNull(context.getDatabasePath(name).parentFile)
    return Room.databaseBuilder(context, SignaDatabase::class.java, name)
        .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
        .addCallback(LegacyQueueImport(directory))
        .build()
}
