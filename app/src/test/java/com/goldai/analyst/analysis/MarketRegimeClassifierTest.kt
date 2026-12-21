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


    @Test fun rollingBaselineRequiresExactlyItsActualHistoricalFootprint() {
        val config = MarketRegimeConfig(windowSize = 20, volatilityBaselineWindows = 20)
        val oneShort = MarketRegimeClassifier.classify(candles(58, closeAt = { 100.0 + it * 0.1 }), config)
        assertEquals(setOf(RegimeFeatureLabel.UNCLASSIFIED), oneShort.labels)
        assertTrue(oneShort.warnings.single().contains("59"))

        val exact = MarketRegimeClassifier.classify(candles(59, closeAt = { 100.0 + it * 0.1 }), config)
        assertNotEquals(setOf(RegimeFeatureLabel.UNCLASSIFIED), exact.labels)
        assertEquals(59, exact.sampleCount)
    }

    @Test fun insufficientHistoryAbstains() {
        val result = MarketRegimeClassifier.classify(candles(10, closeAt = { 100.0 + it }))
        assertEquals(setOf(RegimeFeatureLabel.UNCLASSIFIED), result.labels)
        assertTrue(result.warnings.isNotEmpty())
        assertNull(result.volatilityRatio)
    }

    @Test fun monotonicWindowIsTrendingAndMultiLabelIsSupported() {
        val result = MarketRegimeClassifier.classify(candles(421, closeAt = { 100.0 + it }))
        assertTrue(result.labels.contains(RegimeFeatureLabel.TRENDING))
        assertNotNull(result.directionalEfficiency)
    }

    @Test fun flatWindowIsRangingAndLowVolatilityWhenBaselineWasActive() {
        val data = candles(421, { i -> if (i < 400) 100.0 + (i % 2) * 2.0 else 100.0 }, { i -> if (i < 400) 2.0 else 0.2 })
        val result = MarketRegimeClassifier.classify(data)
        assertTrue(result.labels.contains(RegimeFeatureLabel.RANGING))
        assertTrue(result.labels.contains(RegimeFeatureLabel.LOW_VOLATILITY))
    }

    @Test fun volatilityBaselineUsesOnlyWindowsBeforeTheClassifiedWindow() {
        val data = candles(421, { i -> 100.0 + i * 0.1 }, { 1.0 })
        val result = MarketRegimeClassifier.classify(data)
        assertEquals(420 * 60_000L, result.asOfMillis)
        assertEquals(1.0, result.baselineAtr!!, 0.000001)
        assertTrue(result.warnings.any { it.contains("آستانه") })
    }

    @Test fun rejectsInvalidConfigAndUnorderedCandles() {
        val valid = candles(421, closeAt = { 100.0 + it * 0.1 })
        assertEquals(setOf(RegimeFeatureLabel.UNCLASSIFIED),
            MarketRegimeClassifier.classify(valid, MarketRegimeConfig(windowSize = 2)).labels)
        assertTrue(MarketRegimeClassifier.classify(valid.reversed()).warnings.isNotEmpty())
    }

    @Test fun volatilityExpansionIsMarkedHigh() {
        val data = candles(421, { 100.0 + it * 0.01 }, { i -> if (i < 400) 0.2 else 4.0 })
        val result = MarketRegimeClassifier.classify(data)
        assertTrue(result.labels.contains(RegimeFeatureLabel.HIGH_VOLATILITY))
    }
}
