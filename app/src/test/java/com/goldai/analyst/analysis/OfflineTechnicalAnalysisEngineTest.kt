package com.goldai.analyst.analysis

import com.goldai.analyst.market.Timeframe
import org.junit.Assert.*
import org.junit.Test

class OfflineTechnicalAnalysisEngineTest {
    private fun candles(count: Int = 60, step: Double = 0.0): List<Candle> =
        (0 until count).map { i ->
            val close = 100.0 + i * step + kotlin.math.sin(i * 1.1) * 0.8
            Candle(
                timestampMillis = (i + 1L) * Timeframe.M5.durationMillis,
                open = close - 0.1,
                high = close + 0.7,
                low = close - 0.7,
                close = close,
                volume = 10.0 + i
            )
        }

    @Test fun computesLocallyWithoutAnyProviderDependency() {
        val data = candles()
        val asOf = data.last().timestampMillis
        val result = OfflineTechnicalAnalysisEngine.analyze(
            data, Timeframe.M5, asOf + 1_000L, asOf
        )
        assertTrue(result.isAvailable)
        assertNotNull(result.ema20)
        assertNotNull(result.ema50)
        assertNotNull(result.rsi14)
        assertNotNull(result.atr14)
        assertEquals(asOf, result.dataAsOfMillis)
        assertTrue(result.warnings.any { it.contains("محلی") })
    }

    @Test fun refusesToInventAnalysisWhenHistoryIsInsufficient() {
        val data = candles(20)
        val result = OfflineTechnicalAnalysisEngine.analyze(
            data, Timeframe.M5, data.last().timestampMillis, data.last().timestampMillis
        )
        assertEquals(OfflineAnalysisStatus.INSUFFICIENT_HISTORY, result.status)
        assertEquals(OfflineDirectionalBias.NEUTRAL, result.bias)
        assertNull(result.latestClose)
    }

    @Test fun staleCachedDataIsRejectedWhenOffline() {
        val data = candles()
        val asOf = data.last().timestampMillis
        val result = OfflineTechnicalAnalysisEngine.analyze(
            data, Timeframe.M5, asOf + 60 * 60_000L, asOf
        )
        assertEquals(OfflineAnalysisStatus.STALE_DATA, result.status)
        assertFalse(result.isAvailable)
    }

    @Test fun usesCallerProvidedFreshnessWindowForHigherTimeframes() {
        val data = candles()
        val asOf = data.last().timestampMillis
        val maxAge = Timeframe.M30.durationMillis * 2

        val withinWindow = OfflineTechnicalAnalysisEngine.analyze(
            data, Timeframe.M30, asOf + 45 * 60_000L, asOf, maxAge
        )
        assertTrue(withinWindow.isAvailable)

        val outsideWindow = OfflineTechnicalAnalysisEngine.analyze(
            data, Timeframe.M30, asOf + maxAge + 1L, asOf, maxAge
        )
        assertEquals(OfflineAnalysisStatus.STALE_DATA, outsideWindow.status)
    }

    @Test fun invalidOrUnorderedCandlesAreRejected() {
        val data = candles().toMutableList()
        data[10] = data[10].copy(high = -1.0)
        val result = OfflineTechnicalAnalysisEngine.analyze(
            data, Timeframe.M5, data.last().timestampMillis, data.last().timestampMillis
        )
        assertEquals(OfflineAnalysisStatus.INVALID_DATA, result.status)
    }

    @Test fun futureDataTimestampIsRejected() {
        val data = candles()
        val asOf = data.last().timestampMillis
        val result = OfflineTechnicalAnalysisEngine.analyze(
            data, Timeframe.M5, asOf, asOf + 1L
        )
        assertEquals(OfflineAnalysisStatus.INVALID_DATA, result.status)
    }
}
