package com.signa.app.domain.model.drive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DriveSignsTest {
    private val warning = SpeedWarning()
    private val signs = DriveSigns(warning)

    @Test fun correctedLimitRequiresThreeSuccessiveVotesAndDoesNotRepeatSpeech() {
        assertTrue(signs.observe(0, "P.127_60", null, 0))
        repeat(2) { assertFalse(signs.observe(0, "P.127_50", null, 100L + it)) }
        signs.observe(0, "P.127_60", null, 200)
        repeat(2) { signs.observe(0, "P.127_50", null, 300L + it) }
        assertEquals(60, warning.limit)
        assertFalse(signs.observe(0, "P.127_50", null, 400))
        assertEquals(50, warning.limit)
        assertNull(warning.measure(16f, 500, 500))
        assertEquals(50, warning.measure(16f, 3500, 3500))
        repeat(3) { assertFalse(signs.observe(0, "P.135", null, 3600L + it)) }
        assertNull(warning.limit)
        assertFalse(warning.status().exceeding)
    }

    @Test fun olderTrackCannotOverrideNewerLimitAndCameraResetAllowsReusedIds() {
        signs.observe(1, "W.207", null, 0)
        signs.observe(2, "P.127_40", null, 10)
        repeat(3) { signs.observe(1, "P.127_80", null, 20L + it) }
        assertEquals(40, warning.limit)
        signs.reset()
        assertNull(warning.limit)
        assertTrue(signs.observe(1, "P.127_80", null, 100))
        assertEquals(80, warning.limit)
    }
}
