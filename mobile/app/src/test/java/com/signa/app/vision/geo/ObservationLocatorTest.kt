package com.signa.app.vision.geo

import com.signa.app.domain.model.location.DeviceLocation
import com.signa.app.domain.model.map.GeoPoint
import com.signa.app.domain.model.recognition.ObservationGeo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ObservationLocatorTest {
    private val point = GeoPoint(21.0285, 105.8048)
    private val frame = 10_000_000_000L

    private fun fix(
        accuracy: Float = 8f,
        approximate: Boolean = false,
        ageNanos: Long = 500_000_000L,
        speed: Float? = 10f,
        bearing: Float? = 359.6f
    ) = DeviceLocation(point, accuracy, 0L, approximate, speed, bearing, frame - ageNanos)

    @Test
    fun `fix chinh xac va moi gan vi tri va huong da lam tron`() {
        assertEquals(ObservationGeo(point, 0), ObservationLocator.locate(fix(), frame))
    }

    @Test
    fun `bo fix xap xi, kem chinh xac, qua cu hoac sau khung`() {
        assertNull(ObservationLocator.locate(fix(approximate = true), frame))
        assertNull(ObservationLocator.locate(fix(accuracy = 15.5f), frame))
        assertNull(ObservationLocator.locate(fix(ageNanos = 2_000_000_001L), frame))
        assertNull(ObservationLocator.locate(fix(ageNanos = -1L), frame))
        assertNull(ObservationLocator.locate(DeviceLocation(point, 5f, 0L, false), frame))
    }

    @Test
    fun `chi dung huong khi xe di tu 5 km h`() {
        assertNull(ObservationLocator.locate(fix(speed = 1f), frame)?.headingDeg)
        assertNull(ObservationLocator.locate(fix(speed = null), frame)?.headingDeg)
        assertEquals(90, ObservationLocator.locate(fix(bearing = 90.2f), frame)?.headingDeg)
    }
}
