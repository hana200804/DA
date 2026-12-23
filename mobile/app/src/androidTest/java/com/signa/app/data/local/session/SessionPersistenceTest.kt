package com.signa.app.data.local.session

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.signa.app.data.local.database.SignaDatabase
import com.signa.app.data.local.security.KeystoreSessionCipher
import com.signa.app.domain.model.auth.Session
import com.signa.app.domain.model.auth.User
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Phiên đăng nhập backend được mã hóa trong Room, khôi phục sau khi mở lại và bị loại khi không hợp lệ. */
@RunWith(AndroidJUnit4::class)
class SessionPersistenceTest {
    private lateinit var context: Context
    private lateinit var database: SignaDatabase
    private lateinit var scope: CoroutineScope
    private lateinit var sessions: SessionManager
    private val clock = MutableClock()
    private val cipher = KeystoreSessionCipher()
    private val json = Json { ignoreUnknownKeys = true }

    @Before fun prepare() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        context.deleteDatabase(DATABASE)
        open()
    }

    @After fun cleanup() = runBlocking {
        close()
        context.deleteDatabase(DATABASE)
        Unit
    }

    private fun open() {
        database = Room.databaseBuilder(context, SignaDatabase::class.java, DATABASE).build()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        sessions = SessionManager(SessionStoreImpl(database.sessions(), cipher, json), clock, scope)
    }

    private suspend fun close() {
        scope.coroutineContext[Job]?.cancelAndJoin()
        database.close()
    }

    private suspend fun current(predicate: (Session?) -> Boolean): Session? =
        withTimeout(10_000) { sessions.session.first(predicate) }

    private fun session(expiresInMillis: Long = 60 * 60 * 1_000L) =
        Session("token-$TOKEN_SUFFIX", User("user-1", "Test Driver", EMAIL), clock.now + expiresInMillis)

    @Test fun encryptedSessionSurvivesRecreationAndClear() = runBlocking {
        current { it == null }
        val saved = session()
        sessions.save(saved)
        assertEquals(saved, current { it != null })
        val row = database.sessions().observe().first()!!
        assertFalse(row.encryptedPayload.contains(saved.id))
        assertNotEquals(saved.id, row.tokenHash)
        close()
        open()
        assertEquals(saved, current { it != null })
        sessions.clear()
        assertNull(current { it == null })
        close()
        open()
        assertNull(current { it == null })
    }

    @Test fun expiredSessionReturnsToSignedOut() = runBlocking {
        current { it == null }
        sessions.save(session(expiresInMillis = 60_000))
        current { it != null }
        clock.now += 60_001
        sessions.revalidate()
        assertNull(current { it == null })
        assertNull(database.sessions().observe().first { it == null })
    }

    @Test fun legacyFakeSessionIsDiscarded() = runBlocking {
        current { it == null }
        sessions.save(session())
        val row = database.sessions().observe().first { it != null }!!
        close()
        open()
        database.sessions().save(row.copy(source = "FAKE"))
        assertNull(current { it == null })
        assertNull(database.sessions().observe().first { it == null })
    }

    @Test fun corruptedCiphertextIsRemovedAndReturnsToSignedOut() = runBlocking {
        current { it == null }
        sessions.save(session())
        current { it != null }
        val row = database.sessions().observe().first()!!
        database.sessions().save(row.copy(encryptedPayload = "invalid-payload"))
        assertNull(current { it == null })
        assertNull(database.sessions().observe().first { it == null })
    }

    @Test fun cipherUsesFreshIvAndRoundTripsPayload() {
        val first = cipher.encrypt("session-content")
        val second = cipher.encrypt("session-content")
        assertNotEquals(first, second)
        assertEquals("session-content", cipher.decrypt(first))
        assertEquals("session-content", cipher.decrypt(second))
    }

    private class MutableClock : Clock() {
        @Volatile var now = System.currentTimeMillis()
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = this
        override fun millis(): Long = now
        override fun instant(): Instant = Instant.ofEpochMilli(now)
    }

    private companion object {
        const val DATABASE = "session-persistence-test.db"
        const val EMAIL = "driver@example.com"
        const val TOKEN_SUFFIX = "a1b2c3"
    }
}
