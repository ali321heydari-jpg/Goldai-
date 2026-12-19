package com.goldai.analyst.analysis

import org.junit.Assert.*
import org.junit.Test

class ZoneLifecycleEngineTest {
    private fun candle(t: Int, high: Double, low: Double, close: Double) =
        Candle(t * 60_000L, close, high, low, close, 10.0)

    @Test fun excludesFormationCandleAndMarksUntouchedZoneFresh() {
        val zone = PriceZone(98.0, 100.0, ZoneKind.DEMAND, 60_000L, "test")
        val result = ZoneLifecycleEngine.evaluate(zone, listOf(
            candle(1, 100.0, 98.0, 99.0),
            candle(2, 105.0, 102.0, 104.0)
        ))
        assertEquals(ZoneLifecycleStatus.FRESH, result.status)
        assertEquals(0, result.touchCount)
        assertTrue(result.isValid())
    }

    @Test fun countsLaterOverlapsAndMarksZoneTested() {
        val zone = PriceZone(98.0, 100.0, ZoneKind.DEMAND, 60_000L, "test")
        val result = ZoneLifecycleEngine.evaluate(zone, listOf(
            candle(2, 101.0, 99.0, 100.0),
            candle(3, 102.0, 99.5, 101.0)
        ))
        assertEquals(ZoneLifecycleStatus.TESTED, result.status)
        assertEquals(2, result.touchCount)
        assertEquals(120_000L, result.firstTouchAtMillis)
        assertEquals(180_000L, result.lastTouchAtMillis)
    }

    @Test fun bullishZoneIsInvalidatedOnlyByCloseBelowItsLowerBoundary() {
        val zone = PriceZone(98.0, 100.0, ZoneKind.BULLISH_FVG, 60_000L, "test")
        val result = ZoneLifecycleEngine.evaluate(zone, listOf(
            candle(2, 99.0, 97.0, 98.5),
            candle(3, 99.0, 96.0, 97.5)
        ))
        assertEquals(ZoneLifecycleStatus.INVALIDATED, result.status)
        assertEquals(180_000L, result.invalidatedAtMillis)
        assertTrue(result.isValid())
    }

    @Test fun bearishZoneInvalidationUsesCloseAboveUpperBoundary() {
        val zone = PriceZone(100.0, 102.0, ZoneKind.SUPPLY, 60_000L, "test")
        val result = ZoneLifecycleEngine.evaluate(zone, listOf(candle(2, 103.0, 101.0, 102.5))
        )
        assertEquals(ZoneLifecycleStatus.INVALIDATED, result.status)
    }

    @Test fun invalidInputReturnsWarningWithoutInventingLifecycle() {
        val zone = PriceZone(98.0, 100.0, ZoneKind.DEMAND, 60_000L, "test")
        val result = ZoneLifecycleEngine.evaluate(zone, listOf(candle(2, 97.0, 99.0, 98.0)))
        assertEquals(ZoneLifecycleStatus.FRESH, result.status)
        assertTrue(result.warnings.isNotEmpty())
    }
}
