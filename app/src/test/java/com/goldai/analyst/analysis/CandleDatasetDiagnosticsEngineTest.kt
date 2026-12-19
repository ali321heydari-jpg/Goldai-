package com.goldai.analyst.analysis

import org.junit.Assert.*
import org.junit.Test

class CandleDatasetDiagnosticsEngineTest {
    private fun candle(time: Long, volume: Double? = 10.0, price: Double = 100.0) =
        Candle(time, price, price + 2.0, price - 2.0, price + 1.0, volume)

    @Test fun computesMedianIntervalRangeAndVolumeCoverage() {
        val input = listOf(candle(0), candle(60_000), candle(120_000, null), candle(180_000))
        val result = CandleDatasetDiagnosticsEngine.inspect(input)!!
        assertEquals(4, result.candleCount)
        assertEquals(60_000L, result.medianIntervalMillis)
        assertEquals(60_000L, result.largestIntervalMillis)
        assertEquals(0, result.gapCount)
        assertEquals(75.0, result.volumeCoveragePercent, 1e-9)
        assertEquals(98.0, result.minimumPrice, 0.0)
        assertEquals(102.0, result.maximumPrice, 0.0)
    }

    @Test fun detectsLargeTimeGapsUsingMedianNotMean() {
        val input = listOf(candle(0), candle(60_000), candle(120_000), candle(600_000), candle(660_000))
        val result = CandleDatasetDiagnosticsEngine.inspect(input)!!
        assertEquals(60_000L, result.medianIntervalMillis)
        assertEquals(1, result.gapCount)
        assertEquals(480_000L, result.largestIntervalMillis)
        assertTrue(result.warnings.any { it.contains("فاصله زمانی") })
    }

    @Test fun oneCandleHasNoIntervalEstimate() {
        val result = CandleDatasetDiagnosticsEngine.inspect(listOf(candle(1)))!!
        assertNull(result.medianIntervalMillis)
        assertNull(result.largestIntervalMillis)
        assertTrue(result.warnings.isNotEmpty())
    }

    @Test fun rejectsEmptyInvalidOrUnorderedInput() {
        assertNull(CandleDatasetDiagnosticsEngine.inspect(emptyList()))
        assertNull(CandleDatasetDiagnosticsEngine.inspect(listOf(candle(0), candle(0))))
        assertNull(CandleDatasetDiagnosticsEngine.inspect(listOf(candle(10), candle(5))))
        assertNull(CandleDatasetDiagnosticsEngine.inspect(listOf(candle(0).copy(high = -1.0))))
    }
}
