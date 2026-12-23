package com.signa.app.diagnostics

import com.signa.app.domain.model.diagnostics.Measurement
import com.signa.app.domain.model.recognition.FrameTiming
import org.junit.Assert.assertEquals
import org.junit.Test

class MeasurementTest {
    @Test fun emptySessionHasFiniteZeroMetrics() {
        val result = Measurement().summary()
        assertEquals(0, result.frames)
        assertEquals(0.0, result.fps, 0.0)
        assertEquals(0.0, result.latency.last().p95Ms, 0.0)
    }

    @Test fun wallTimeIncludesDeliveryGapsAndUsesNearestRankPercentiles() {
        val measurement = Measurement()
        // First frame begins at 0 ns, ends at 10 ms; second ends at 100 ms.
        measurement.add(FrameTiming(1_000_000, 7_000_000, 1_000_000, 1_000_000), 10_000_000)
        measurement.add(FrameTiming(2_000_000, 14_000_000, 2_000_000, 2_000_000), 100_000_000)
        val result = measurement.summary()
        assertEquals(20.0, result.fps, 1e-8)
        assertEquals(10.0, result.latency.last().p50Ms, 0.0)
        assertEquals(20.0, result.latency.last().p95Ms, 0.0)
        assertEquals(14.0, result.latency[1].p95Ms, 0.0)
    }
}
