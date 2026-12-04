package com.signa.app.di

import com.signa.app.data.local.security.KeystoreSessionCipher
import com.signa.app.data.local.security.SessionCipher
import com.signa.app.data.local.session.SessionStore
import com.signa.app.data.local.session.SessionStoreImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Lưu phiên đăng nhập: mã hoá bằng Android Keystore rồi ghi vào Room. */
@Module
@InstallIn(SingletonComponent::class)
abstract class SessionModule {
    @Binds @Singleton abstract fun bindSessionCipher(implementation: KeystoreSessionCipher): SessionCipher
    @Binds @Singleton abstract fun bindSessionStore(implementation: SessionStoreImpl): SessionStore
}
