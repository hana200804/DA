package com.signa.app.di

import com.signa.app.data.remote.signa.api.ReportApi
import com.signa.app.data.remote.signa.api.SignApi
import com.signa.app.data.repository.AuthRepositoryImpl
import com.signa.app.data.repository.DirectionsRepositoryImpl
import com.signa.app.data.repository.LocationRepositoryImpl
import com.signa.app.data.repository.MapFilterRepositoryImpl
import com.signa.app.data.repository.RecognitionRepositoryImpl
import com.signa.app.data.repository.ReportRepositoryImpl
import com.signa.app.data.repository.SettingsRepositoryImpl
import com.signa.app.data.repository.SignCatalogRepositoryImpl
import com.signa.app.data.repository.SignRepositoryImpl
import com.signa.app.data.repository.SubmissionRepositoryImpl
import com.signa.app.domain.repository.AuthRepository
import com.signa.app.domain.repository.DirectionsRepository
import com.signa.app.domain.repository.LocationRepository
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
    @Binds @Singleton abstract fun bindLocation(implementation: LocationRepositoryImpl): LocationRepository
    @Binds @Singleton abstract fun bindSignCatalog(implementation: SignCatalogRepositoryImpl): SignCatalogRepository

    companion object {
        @Provides @Singleton fun provideSigns(api: SignApi, json: Json): SignRepository = SignRepositoryImpl(api, json)
        @Provides @Singleton fun provideReports(api: ReportApi, json: Json): ReportRepository = ReportRepositoryImpl(api, json)
    }
}
