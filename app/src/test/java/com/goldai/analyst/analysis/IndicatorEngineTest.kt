package com.goldai.analyst.analysis

import org.junit.Assert.*
import org.junit.Test

class IndicatorEngineTest {
    private fun candles(closes: List<Double>): List<Candle> =
        closes.mapIndexed { index, close ->
            Candle(
                timestampMillis = index * 60_000L,
                open = close,
                high = close + 1.0,
                low = close - 1.0,
                close = close
            )
        }

    @Test fun emaUsesSeedAndSmoothingFactor() {
        assertEquals(2.5555555555555554, IndicatorEngine.ema(listOf(1.0, 2.0, 3.0), 2)!!, 1e-9)
    }

    @Test fun rsiReturnsFiftyForFlatSeries() {
        assertEquals(50.0, IndicatorEngine.rsiWilder(List(15) { 100.0 })!!, 1e-9)
    }

    @Test fun rsiReturnsHundredForOnlyGains() {
        assertEquals(100.0, IndicatorEngine.rsiWilder((1..15).map { it.toDouble() })!!, 1e-9)
    }

    @Test fun rsiReturnsZeroForOnlyLosses() {
        assertEquals(0.0, IndicatorEngine.rsiWilder((15 downTo 1).map { it.toDouble() })!!, 1e-9)
    }

    @Test fun atrUsesTrueRangeAndWilderSmoothing() {
        val input = candles(List(15) { 100.0 })
        assertEquals(2.0, IndicatorEngine.atrWilder(input)!!, 1e-9)
    }

    @Test fun insufficientHistoryDoesNotInventValues() {
        val result = IndicatorEngine.analyze(candles(List(14) { 100.0 }))
        assertFalse(result.isSufficient)
        assertNull(result.rsi14)
        assertNull(result.atr14)
        assertNull(result.ema20)
    }

    @Test fun invalidCandleStopsCalculation() {
        val input = candles(List(50) { 100.0 }).toMutableList()
        input[4] = input[4].copy(high = 1.0)
        val result = IndicatorEngine.analyze(input)
        assertFalse(result.isSufficient)
        assertTrue(result.warnings.isNotEmpty())
    }

    @Test fun nonIncreasingTimestampsAreRejected() {
        val input = candles(List(50) { 100.0 }).toMutableList()
        input[10] = input[10].copy(timestampMillis = input[9].timestampMillis)
        val result = IndicatorEngine.analyze(input)
        assertFalse(result.isSufficient)
        assertTrue(result.warnings.any { it.contains("زمانی") })
    }

    @Test fun fullSnapshotContainsAllIndicatorsWithEnoughCandles() {
        val result = IndicatorEngine.analyze(candles((1..60).map { it.toDouble() }))
        assertTrue(result.isSufficient)
        assertNotNull(result.ema20)
        assertNotNull(result.ema50)
        assertNotNull(result.rsi14)
        assertNotNull(result.atr14)
    }
}
