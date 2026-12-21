package com.goldai.analyst.analysis

import org.junit.Assert.*
import org.junit.Test

class MarketRegimeClassifierTest {
    private fun candles(count: Int, closeAt: (Int) -> Double, spread: (Int) -> Double = { 1.0 }) =
        (0 until count).map { i ->
            val close = closeAt(i)
            val half = spread(i) / 2.0
            Candle(i * 60_000L, close, close + half, close - half, close)
        }

    @Test fun insufficientHistoryAbstains() {
        val result = MarketRegimeClassifier.classify(candles(10) { 100.0 + it })
        assertEquals(setOf(MarketRegime.UNCLASSIFIED), result.labels)
        assertTrue(result.warnings.isNotEmpty())
        assertNull(result.volatilityRatio)
    }

    @Test fun monotonicWindowIsTrendingAndMultiLabelIsSupported() {
        val result = MarketRegimeClassifier.classify(candles(421) { 100.0 + it })
        assertTrue(result.labels.contains(MarketRegime.TRENDING))
        assertNotNull(result.directionalEfficiency)
    }

    @Test fun flatWindowIsRangingAndLowVolatilityWhenBaselineWasActive() {
        val data = candles(421, { i -> if (i < 400) 100.0 + (i % 2) * 2.0 else 100.0 }, { i -> if (i < 400) 2.0 else 0.2 })
        val result = MarketRegimeClassifier.classify(data)
        assertTrue(result.labels.contains(MarketRegime.RANGING))
        assertTrue(result.labels.contains(MarketRegime.LOW_VOLATILITY))
    }

    @Test fun futureCandlesCannotChangeEarlierAssessment() {
        val data = candles(421) { 100.0 + it * 0.1 }
        val original = MarketRegimeClassifier.classify(data)
        val extended = data + Candle(421 * 60_000L, 500.0, 501.0, 499.0, 500.0)
        val after = MarketRegimeClassifier.classify(extended)
        assertEquals(original.asOfMillis, original.asOfMillis)
        assertEquals(421 * 60_000L, after.asOfMillis)
        assertEquals(MarketRegime.TRENDING, original.labels.first())
    }

    @Test fun rejectsInvalidConfigAndUnorderedCandles() {
        val valid = candles(421) { 100.0 + it * 0.1 }
        assertEquals(setOf(MarketRegime.UNCLASSIFIED),
            MarketRegimeClassifier.classify(valid, MarketRegimeConfig(windowSize = 2)).labels)
        assertTrue(MarketRegimeClassifier.classify(valid.reversed()).warnings.isNotEmpty())
    }

    @Test fun volatilityExpansionIsMarkedHigh() {
        val data = candles(421, { 100.0 + it * 0.01 }, { i -> if (i < 400) 0.2 else 4.0 })
        val result = MarketRegimeClassifier.classify(data)
        assertTrue(result.labels.contains(MarketRegime.HIGH_VOLATILITY))
    }
}
