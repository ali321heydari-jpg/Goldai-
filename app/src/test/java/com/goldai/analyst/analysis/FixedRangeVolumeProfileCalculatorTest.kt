package com.goldai.analyst.analysis

import org.junit.Assert.*
import org.junit.Test

class FixedRangeVolumeProfileCalculatorTest {
    private fun candle(t: Long, low: Double, high: Double, volume: Double) =
        Candle(t, (low + high) / 2.0, high, low, (low + high) / 2.0, volume)

    @Test fun buildsProfileAndValueAreaForFixedTimeRange() {
        val input = listOf(
            candle(1_000, 10.0, 12.0, 100.0),
            candle(2_000, 11.0, 13.0, 300.0),
            candle(3_000, 12.0, 14.0, 100.0),
            candle(4_000, 50.0, 52.0, 900.0)
        )
        val profile = FixedRangeVolumeProfileCalculator.calculate(
            input, 1_000, 3_000, numberOfRows = 12
        )!!
        assertTrue(profile.isValid())
        assertEquals(500.0, profile.totalVolume, 1e-8)
        assertEquals(11.1666666667, profile.pointOfControl, 1e-8)
        assertEquals(11.0, profile.valueAreaLow, 1e-8)
        assertEquals(13.0, profile.valueAreaHigh, 1e-8)
        assertTrue(profile.valueAreaLow <= profile.pointOfControl)
        assertTrue(profile.valueAreaHigh >= profile.pointOfControl)
    }

    @Test fun missingVolumeReturnsNull() {
        val input = listOf(candle(1_000, 10.0, 12.0, 100.0),
            Candle(2_000, 11.0, 13.0, 10.0, 12.0, null))
        assertNull(FixedRangeVolumeProfileCalculator.calculate(input, 1_000, 2_000))
    }

    @Test fun invalidRangeAndRowCountAreRejected() {
        val input = listOf(candle(1_000, 10.0, 12.0, 100.0))
        assertNull(FixedRangeVolumeProfileCalculator.calculate(input, 2_000, 1_000))
        assertNull(FixedRangeVolumeProfileCalculator.calculate(input, 1_000, 1_000, 1))
    }

    @Test fun candlesOutsideSelectedRangeAreExcluded() {
        val input = listOf(
            candle(1_000, 10.0, 12.0, 100.0),
            candle(2_000, 100.0, 102.0, 500.0)
        )
        val profile = FixedRangeVolumeProfileCalculator.calculate(input, 1_000, 1_000)!!
        assertEquals(100.0, profile.totalVolume, 1e-8)
        assertTrue(profile.pointOfControl < 20.0)
    }
}
