package com.signa.app.di

import android.content.Context
import com.signa.app.data.local.database.dao.SignCatalogDao
import com.signa.app.data.local.security.KeystoreSessionCipher
import com.signa.app.data.local.security.SessionCipher
import com.signa.app.data.local.session.SessionStore
import com.signa.app.data.local.session.SessionStoreImpl
import com.signa.app.data.remote.signa.api.ReportApi
import com.signa.app.data.remote.signa.api.SignApi
import com.signa.app.data.remote.signa.api.SignCatalogApi
import com.signa.app.data.remote.signa.client.ApiConfig
import com.signa.app.data.remote.signa.dto.SignCatalogSnapshot
import com.signa.app.data.repository.AuthRepositoryImpl
import com.signa.app.data.repository.DirectionsRepositoryImpl
import com.signa.app.data.repository.MapFilterRepositoryImpl
import com.signa.app.data.repository.RecognitionRepositoryImpl
import com.signa.app.data.repository.ReportRepositoryImpl
import com.signa.app.data.repository.SettingsRepositoryImpl
import com.signa.app.data.repository.SignCatalogRepositoryImpl
import com.signa.app.data.repository.SignRepositoryImpl
import com.signa.app.data.repository.SubmissionRepositoryImpl
import com.signa.app.domain.repository.AuthRepository
import com.signa.app.domain.repository.DirectionsRepository
import com.signa.app.domain.repository.MapFilterRepository
import com.signa.app.domain.repository.RecognitionRepository
import com.signa.app.domain.repository.ReportRepository
import com.signa.app.domain.repository.SettingsRepository
import com.signa.app.domain.repository.SignCatalogRepository
import com.signa.app.domain.repository.SignRepository
import com.signa.app.domain.repository.SubmissionRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.serialization.json.Json

/** Nối interface trong domain với lớp triển khai trong data. */
@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds @Singleton abstract fun bindAuth(implementation: AuthRepositoryImpl): AuthRepository
    @Binds abstract fun bindRecognition(implementation: RecognitionRepositoryImpl): RecognitionRepository
    @Binds abstract fun bindSubmissions(implementation: SubmissionRepositoryImpl): SubmissionRepository
    @Binds @Singleton abstract fun bindSettings(implementation: SettingsRepositoryImpl): SettingsRepository
    @Binds @Singleton abstract fun bindDirections(implementation: DirectionsRepositoryImpl): DirectionsRepository
    @Binds abstract fun bindMapFilters(implementation: MapFilterRepositoryImpl): MapFilterRepository
    @Binds @Singleton abstract fun bindSessionCipher(implementation: KeystoreSessionCipher): SessionCipher
    @Binds @Singleton abstract fun bindSessionStore(implementation: SessionStoreImpl): SessionStore

    companion object {
        @Provides
        @Singleton
        fun provideSignCatalog(
            @ApplicationContext context: Context,
            api: SignCatalogApi,
            dao: SignCatalogDao,
            config: ApiConfig,
            json: Json
        ): SignCatalogRepository {
            val bundled = context.assets.open("sign-catalog-v1.json").bufferedReader().use {
                json.decodeFromString<SignCatalogSnapshot>(it.readText())
            }
            return SignCatalogRepositoryImpl(api, dao, bundled, config, json)
        }

        @Provides @Singleton fun provideSigns(api: SignApi, json: Json): SignRepository = SignRepositoryImpl(api, json)
        @Provides @Singleton fun provideReports(api: ReportApi, json: Json): ReportRepository = ReportRepositoryImpl(api, json)
    }
}
