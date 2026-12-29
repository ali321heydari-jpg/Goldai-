package com.goldai.analyst.analysis

import org.junit.Assert.*
import org.junit.Test

class AdvancedIndicatorEngineTest {
    private fun series(size: Int, volume: Double? = 10.0): List<Candle> =
        (0 until size).map { i ->
            val close = 100.0 + i
            Candle(i * 60_000L, close - 0.5, close + 1.0, close - 1.0, close, volume)
        }

    @Test fun adxIsBoundedAndNeedsSufficientHistory() {
        assertNull(AdvancedIndicatorEngine.adxWilder(series(27), 14))
        assertNotNull(AdvancedIndicatorEngine.adxWilder(series(28), 14))
        val value = AdvancedIndicatorEngine.adxWilder(series(40), 14)
        assertNotNull(value)
        assertTrue(value!! in 0.0..100.0)
    }


    @Test fun adxMatchesIndependentDirectionalReferenceVectorsAtMinimumLength() {
        val rising = (0 until 28).map { i ->
            val close = 100.0 + i
            Candle(i * 60_000L, close - 0.5, close + 1.0, close - 1.0, close, 10.0)
        }
        val falling = (0 until 28).map { i ->
            val close = 100.0 - i
            Candle(i * 60_000L, close + 0.5, close + 1.0, close - 1.0, close, 10.0)
        }
        val flat = (0 until 28).map { i ->
            Candle(i * 60_000L, 100.0, 101.0, 99.0, 100.0, 10.0)
        }

        assertEquals(100.0, AdvancedIndicatorEngine.adxWilder(rising, 14)!!, 1e-9)
        assertEquals(100.0, AdvancedIndicatorEngine.adxWilder(falling, 14)!!, 1e-9)
        assertEquals(0.0, AdvancedIndicatorEngine.adxWilder(flat, 14)!!, 1e-9)
    }

    @Test fun adxIsNullForInvalidCandles() {
        val invalid = series(40).toMutableList()
        invalid[4] = invalid[4].copy(high = 1.0)
        assertNull(AdvancedIndicatorEngine.adxWilder(invalid))
    }

    @Test fun anchoredVwapUsesOnlyCandlesAtOrAfterExplicitAnchor() {
        val input = listOf(
            Candle(1, 10.0, 12.0, 8.0, 10.0, 100.0),
            Candle(2, 20.0, 22.0, 18.0, 20.0, 1.0),
            Candle(3, 30.0, 32.0, 28.0, 30.0, 3.0)
        )
        val expected = (((18.0 + 22.0 + 20.0) / 3.0) * 1.0 +
            ((28.0 + 32.0 + 30.0) / 3.0) * 3.0) / 4.0
        assertEquals(expected, AdvancedIndicatorEngine.anchoredVwap(input, 2)!!, 1e-9)
    }

    @Test fun vwapRejectsMissingOrZeroTotalVolume() {
        assertNull(AdvancedIndicatorEngine.anchoredVwap(series(3, null), 0))
        assertNull(AdvancedIndicatorEngine.anchoredVwap(series(3, 0.0), 0))
    }

    @Test fun vwapIgnoresZeroVolumeBarsWhenPositiveVolumeRemains() {
        val input = listOf(
            Candle(1, 10.0, 12.0, 8.0, 10.0, 0.0),
            Candle(2, 20.0, 22.0, 18.0, 20.0, 2.0),
            Candle(3, 30.0, 32.0, 28.0, 30.0, 0.0)
        )
        assertEquals(20.0, AdvancedIndicatorEngine.anchoredVwap(input, 1)!!, 1e-9)
    }

    @Test fun vwapAnchorIsInclusiveAndReturnsNullWhenNoCandlesRemain() {
        val input = listOf(
            Candle(10, 10.0, 12.0, 8.0, 10.0, 1.0),
            Candle(20, 20.0, 22.0, 18.0, 20.0, 3.0)
        )
        assertEquals(17.5, AdvancedIndicatorEngine.anchoredVwap(input, 10)!!, 1e-9)
        assertEquals(20.0, AdvancedIndicatorEngine.anchoredVwap(input, 20)!!, 1e-9)
        assertNull(AdvancedIndicatorEngine.anchoredVwap(input, 21))
    }

    @Test fun vwapRejectsUnorderedCandlesEvenWhenTheyPrecedeAnchor() {
        val input = listOf(
            Candle(20, 10.0, 12.0, 8.0, 10.0, 1.0),
            Candle(10, 20.0, 22.0, 18.0, 20.0, 3.0)
        )
        assertNull(AdvancedIndicatorEngine.anchoredVwap(input, 30))
    }

    @Test fun bollingerBandwidthIsZeroForFlatPrices() {
        assertEquals(0.0, AdvancedIndicatorEngine.bollingerBandwidth(List(20) { 100.0 })!!, 1e-9)
        assertNull(AdvancedIndicatorEngine.bollingerBandwidth(List(19) { 100.0 }))
    }

    @Test fun obvTracksSignedVolumeAndRejectsMissingVolume() {
        val input = listOf(
            Candle(1, 10.0, 11.0, 9.0, 10.0, 5.0),
            Candle(2, 11.0, 12.0, 10.0, 11.0, 7.0),
            Candle(3, 10.0, 11.0, 9.0, 10.0, 3.0),
            Candle(4, 10.0, 11.0, 9.0, 10.0, 8.0)
        )
        assertEquals(4.0, AdvancedIndicatorEngine.onBalanceVolume(input)!!, 1e-9)
        assertNull(AdvancedIndicatorEngine.onBalanceVolume(series(3, null)))
    }

    @Test fun analysisReturnsWarningsInsteadOfInventingVolumeIndicators() {
        val result = AdvancedIndicatorEngine.analyze(series(40, null))
        assertNull(result.anchoredVwap)
        assertNull(result.obv)
        assertTrue(result.warnings.isNotEmpty())
    }

    @Test fun macdReturnsFiniteLineSignalAndHistogram() {
        val result = AdvancedIndicatorEngine.macd((0 until 80).map { 100.0 + it * 0.4 + kotlin.math.sin(it * 0.7) })
        assertNotNull(result)
        assertTrue(result!!.line.isFinite())
        assertTrue(result.signal.isFinite())
        assertEquals(result.line - result.signal, result.histogram, 1e-9)
        assertNull(AdvancedIndicatorEngine.macd(List(30) { 100.0 }))
    }

    @Test fun stochasticRsiIsBoundedAndRequiresHistory() {
        val result = AdvancedIndicatorEngine.stochasticRsi((0 until 80).map { 100.0 + it * 0.2 + kotlin.math.sin(it * 0.8) })
        assertNotNull(result)
        assertTrue(result!!.first in 0.0..100.0)
        assertTrue(result.second in 0.0..100.0)
        assertNull(AdvancedIndicatorEngine.stochasticRsi(List(20) { 100.0 }))
    }

    @Test fun mfiAndRelativeVolumeRequireRealVolume() {
        val input = (0 until 40).map { i ->
            val close = 100.0 + i * 0.5 + kotlin.math.sin(i.toDouble())
            Candle(i * 60_000L, close - 0.2, close + 1.0, close - 1.0, close, 10.0 + i)
        }
        assertNotNull(AdvancedIndicatorEngine.moneyFlowIndex(input))
        assertNotNull(AdvancedIndicatorEngine.relativeVolumeRatio(input))
        assertTrue(AdvancedIndicatorEngine.moneyFlowIndex(input)!! in 0.0..100.0)
        assertNull(AdvancedIndicatorEngine.moneyFlowIndex(input.map { it.copy(volume = null) }))
        assertNull(AdvancedIndicatorEngine.relativeVolumeRatio(input.map { it.copy(volume = null) }))
    }


    @Test fun mixVolumePressureIsBoundedAndRequiresValidVolume() {
        val rising = (0 until 40).map { i ->
            val close = 100.0 + i * 0.4
            Candle(i * 60_000L, close - 0.2, close + 0.5, close - 0.5, close, 100.0 + i)
        }
        val value = AdvancedIndicatorEngine.mixVolumePressure(rising)
        assertNotNull(value)
        assertTrue(value!! in -100.0..100.0)
        assertNull(AdvancedIndicatorEngine.mixVolumePressure(rising.map { it.copy(volume = null) }))
        assertNull(AdvancedIndicatorEngine.mixVolumePressure(rising.take(10)))
    }

}
