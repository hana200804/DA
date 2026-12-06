package com.signa.app.di

import com.signa.app.BuildConfig
import com.signa.app.data.local.session.SessionManager
import com.signa.app.data.remote.signa.api.AuthApi
import com.signa.app.data.remote.signa.api.RecognitionApi
import com.signa.app.data.remote.signa.api.ReportApi
import com.signa.app.data.remote.signa.api.SignApi
import com.signa.app.data.remote.signa.api.SignCatalogApi
import com.signa.app.data.remote.signa.api.SubmissionApi
import com.signa.app.data.remote.signa.api.SubmissionOwner
import com.signa.app.data.remote.signa.client.ApiClientFactory
import com.signa.app.data.remote.signa.client.ApiConfig
import com.signa.app.data.remote.signa.interceptor.SessionInterceptor
import com.signa.app.data.remote.vietmap.api.DirectionsApi
import com.signa.app.data.remote.vietmap.client.VietMapApiKeys
import com.signa.app.data.remote.vietmap.client.VietMapClientFactory
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.io.IOException
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import retrofit2.Retrofit

/** OkHttp, Retrofit và các Api của backend Signa và VietMap. */
@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    @Provides @Singleton fun provideJson(): Json = Json { ignoreUnknownKeys = true }
    @Provides @Singleton fun provideConfig(): ApiConfig = ApiConfig(BuildConfig.API_BASE_URL)
    @Provides @Singleton fun provideClient(interceptor: SessionInterceptor): OkHttpClient = ApiClientFactory.client(interceptor)
    @Provides @Singleton fun provideRetrofit(config: ApiConfig, client: OkHttpClient, json: Json): Retrofit = ApiClientFactory.retrofit(config, client, json)

    @Provides @Singleton fun provideAuthApi(retrofit: Retrofit): AuthApi = retrofit.create(AuthApi::class.java)
    @Provides @Singleton fun provideSignCatalogApi(retrofit: Retrofit): SignCatalogApi = retrofit.create(SignCatalogApi::class.java)
    @Provides @Singleton fun provideSignApi(retrofit: Retrofit): SignApi = retrofit.create(SignApi::class.java)
    @Provides @Singleton fun provideReportApi(retrofit: Retrofit): ReportApi = retrofit.create(ReportApi::class.java)
    @Provides fun provideRecognitionApi(retrofit: Retrofit): RecognitionApi = retrofit.create(RecognitionApi::class.java)

    @Provides
    fun provideSubmissionApi(retrofit: Retrofit, client: OkHttpClient, sessions: SessionManager): SubmissionApi {
        // SessionInterceptor supplies the Bearer token. Check it still belongs to the queued account.
        val guardedClient = client.newBuilder().addInterceptor { chain ->
            val request = chain.request()
            val owner = request.tag(SubmissionOwner::class.java)
            val session = sessions.current
            if (session == null || owner?.userId != session.user.id ||
                request.header("Authorization") != "Bearer ${session.id}"
            ) throw IOException("Phiên gửi đề xuất đã thay đổi")
            chain.proceed(request)
        }.build()
        return retrofit.newBuilder().client(guardedClient).build().create(SubmissionApi::class.java)
    }

    @Provides @Singleton
    fun provideVietMapKeys() = VietMapApiKeys(BuildConfig.VIETMAP_SEARCH_API_KEY, BuildConfig.VIETMAP_ROUTE_API_KEY)

    @Provides @Singleton
    fun provideDirectionsApi(keys: VietMapApiKeys, json: Json): DirectionsApi =
        VietMapClientFactory.create("https://maps.vietmap.vn/api/".toHttpUrl(), keys, json)
}
