package com.goldai.analyst.market

import com.goldai.analyst.analysis.Candle
import org.junit.Assert.*
import org.junit.Test

class MarketDataQualityGateTest {
    private fun candles(count: Int = 60, start: Long = 1_000_000L): List<Candle> =
        (0 until count).map { index ->
            val close = 2_000.0 + index
            Candle(
                timestampMillis = start + index * Timeframe.M5.durationMillis,
                open = close - 1.0,
                high = close + 2.0,
                low = close - 2.0,
                close = close,
                volume = 10.0
            )
        }

    @Test fun sufficientFreshOrderedCandlesAreReady() {
        val input = candles()
        val result = MarketDataQualityGate.evaluate(
            input, Timeframe.M5, input.last().timestampMillis + 30_000L
        )
        assertEquals(MarketDataQualityStatus.READY, result.status)
        assertTrue(result.canAnalyze)
        assertTrue(result.reasons.isEmpty())
    }

    @Test fun emptyInputIsBlocked() {
        val result = MarketDataQualityGate.evaluate(emptyList(), Timeframe.M5, 2_000_000L)
        assertEquals(MarketDataQualityStatus.BLOCKED, result.status)
        assertFalse(result.canAnalyze)
    }

    @Test fun staleLatestCandleIsBlocked() {
        val input = candles()
        val result = MarketDataQualityGate.evaluate(
            input, Timeframe.M5, input.last().timestampMillis + 20 * Timeframe.M5.durationMillis
        )
        assertEquals(MarketDataQualityStatus.BLOCKED, result.status)
    }

    @Test fun insufficientHistoryProducesWarningNotSyntheticData() {
        val input = candles(count = 20)
        val result = MarketDataQualityGate.evaluate(
            input, Timeframe.M5, input.last().timestampMillis + 10_000L
        )
        assertEquals(MarketDataQualityStatus.WARNING, result.status)
        assertTrue(result.canAnalyze)
        assertTrue(result.reasons.any { it.contains("کندل") })
    }

    @Test fun duplicateOrReversedTimestampsAreBlocked() {
        val input = candles()
        val invalid = input.toMutableList().also { it[10] = it[9] }
        val result = MarketDataQualityGate.evaluate(
            invalid, Timeframe.M5, input.last().timestampMillis + 10_000L
        )
        assertEquals(MarketDataQualityStatus.BLOCKED, result.status)
    }

    @Test fun futureCandleIsBlocked() {
        val input = candles()
        val result = MarketDataQualityGate.evaluate(
            input, Timeframe.M5, input.last().timestampMillis - 1L
        )
        assertEquals(MarketDataQualityStatus.BLOCKED, result.status)
    }

    @Test fun largeTimeGapIsReported() {
        val input = candles().toMutableList()
        val last = input.last()
        input[input.lastIndex] = last.copy(timestampMillis = last.timestampMillis + 4 * Timeframe.M5.durationMillis)
        val result = MarketDataQualityGate.evaluate(
            input, Timeframe.M5, input.last().timestampMillis + 10_000L
        )
        assertEquals(MarketDataQualityStatus.WARNING, result.status)
        assertTrue(result.reasons.any { it.contains("فاصله زمانی") })
    }
}
