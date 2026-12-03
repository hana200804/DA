package com.signa.app.data.mapper

import com.signa.app.domain.model.map.GeoPoint
import org.junit.Assert.*
import org.junit.Test

class MapCoordinatesTest {
    @Test fun invalidOrPartialCoordinatesDoNotProduceMarkers() {
        assertNull(GeoPoint.fromOrNull(Double.NaN, 106.0))
        assertNull(GeoPoint.fromOrNull(10.0, Double.POSITIVE_INFINITY))
        assertNull(GeoPoint.fromOrNull(91.0, 106.0))
        assertNull(GeoPoint.fromOrNull(10.0, 181.0))
        assertNull(GeoPoint.fromOrNull(null, 106.0))
        assertEquals(GeoPoint(10.8, 106.7), GeoPoint.fromOrNull(10.8, 106.7))
    }
}
