package com.signa.app.domain.model.drive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeedWarningTest {
    private val warning = SpeedWarning().apply { changeLimit(50) }

    @Test
    fun requiresThreeContinuousSecondsAboveMargin() {
        assertNull(fix(54, 0))
        assertNull(fix(54, 2))
        assertNull(fix(53, 3))
        assertNull(fix(54, 4))
        assertNull(fix(54, 6))
        assertEquals(50, fix(54, 7))
        assertTrue(warning.status().exceeding)
        assertNull(fix(52, 8))
        assertFalse(warning.status().exceeding)
    }

    @Test
    fun repeatsAfterThirtySecondsOfContinuousOverspeed() {
        for (second in 0L..34L) {
            val expected = 50.takeIf { second == 3L || second == 33L }
            assertEquals(expected, fix(60, second))
        }
    }

    @Test
    fun staleOrMissingGpsRestartsTimingAndKeepsTheSignLimit() {
        assertNull(fix(60, 0))
        assertEquals(50, fix(60, 3))
        warning.expire(7_001)
        assertEquals(DriveSpeed(limit = 50), warning.status())
        assertNull(warning.measure(60 / 3.6f, 3_000, 8_000))
        assertNull(fix(60, 8))
        assertNull(warning.measure(null, 9_000, 9_000))
        assertNull(fix(60, 10))
        assertEquals(50, fix(60, 13))
    }

    @Test
    fun changingOrEndingLimitRestartsTiming() {
        assertNull(fix(65, 0))
        assertEquals(50, fix(65, 3))
        warning.changeLimit(60)
        assertFalse(warning.status().exceeding)
        assertNull(fix(65, 4))
        assertEquals(60, fix(65, 7))
        warning.changeLimit(null)
        assertNull(fix(65, 8))
        assertFalse(warning.status().exceeding)
        assertNull(warning.status().limit)
    }

    private fun fix(kmh: Int, second: Long) =
        warning.measure(kmh / 3.6f, second * 1_000, second * 1_000)
}
