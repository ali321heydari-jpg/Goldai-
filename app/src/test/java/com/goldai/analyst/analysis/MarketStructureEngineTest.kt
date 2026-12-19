package com.goldai.analyst.analysis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MarketStructureEngineTest {
    private fun c(t: Int, o: Double, h: Double, l: Double, close: Double) =
        Candle(t * 60_000L, o, h, l, close, 100.0)

    @Test fun insufficientOrUnorderedCandlesReturnWarning() {
        val result = MarketStructureEngine.analyze(listOf(c(1,10.0,11.0,9.0,10.0)))
        assertTrue(result.warnings.isNotEmpty())
        assertEquals(StructureBreak.NONE, result.latestBreak)
    }

    @Test fun detectsThreeCandleBullishFairValueGap() {
        val result = MarketStructureEngine.analyze(listOf(
            c(1,10.0,11.0,9.0,10.5),
            c(2,10.5,13.0,10.2,12.8),
            c(3,12.8,14.0,11.5,13.5),
            c(4,13.5,14.5,12.0,14.0),
            c(5,14.0,15.0,13.0,14.5),
            c(6,14.5,15.2,13.8,14.8),
            c(7,14.8,15.4,14.0,15.0)
        ))
        assertTrue(result.fairValueGaps.any { it.kind == ZoneKind.BULLISH_FVG })
        assertTrue(result.fairValueGaps.all { it.isValid() })
    }

    @Test fun zonesNeverHaveNegativeOrInvalidPrices() {
        val result = MarketStructureEngine.analyze((1..12).map { i ->
            val base = 100.0 + (i % 3)
            c(i, base, base + 2.0, base - 2.0, base + 0.5)
        })
        assertFalse((result.swingHighs + result.swingLows + result.fairValueGaps + result.supplyDemandZones).any { !it.isValid() })
    }
}
