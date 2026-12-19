package com.goldai.analyst.analysis

import org.junit.Assert.*
import org.junit.Test

class HistoricalReplayEngineTest {
    private fun bar(t: Long, open: Double, high: Double, low: Double, close: Double) =
        Candle(t, open, high, low, close, 100.0)

    private val config = ReplayConfig(initialEquity = 1_000.0)

    @Test fun signalAfterCloseFillsAtNextCandleOpen() {
        val candles = listOf(
            bar(1, 100.0, 101.0, 99.0, 100.0),
            bar(2, 102.0, 104.0, 101.0, 103.0),
            bar(3, 103.0, 106.0, 102.0, 105.0)
        )
        val result = HistoricalReplayEngine.run(candles, config) { history ->
            assertEquals(history.last().timestampMillis, history.size.toLong())
            if (history.size == 1) ReplayPlan(ReplaySide.LONG, 95.0, 110.0) else null
        }
        assertEquals(ReplayStatus.COMPLETE, result.status)
        val trade = result.metrics!!.trades.single()
        assertEquals(2L, trade.entryTimestampMillis)
        assertEquals(102.0, trade.entryPrice, 0.0001)
        assertEquals(3L, trade.exitTimestampMillis)
        assertEquals("پایان داده", trade.exitReason)
    }

    @Test fun stopWinsWhenStopAndTargetAreBothTouchedInSameCandle() {
        val candles = listOf(
            bar(1, 100.0, 101.0, 99.0, 100.0),
            bar(2, 100.0, 112.0, 88.0, 101.0),
            bar(3, 100.0, 101.0, 99.0, 100.0)
        )
        val result = HistoricalReplayEngine.run(candles, config) { history ->
            if (history.size == 1) ReplayPlan(ReplaySide.LONG, 90.0, 110.0) else null
        }
        val trade = result.metrics!!.trades.single()
        assertEquals(90.0, trade.exitPrice, 0.0001)
        assertTrue(trade.exitReason.contains("فرض محافظه‌کارانه"))
        assertTrue(trade.netPnl < 0.0)
    }

    @Test fun appliesRoundTripFeesAndSlippage() {
        val candles = listOf(
            bar(1, 100.0, 101.0, 99.0, 100.0),
            bar(2, 100.0, 111.0, 99.0, 105.0),
            bar(3, 105.0, 106.0, 104.0, 105.0)
        )
        val result = HistoricalReplayEngine.run(
            candles,
            ReplayConfig(1_000.0, quantity = 2.0, feePerUnitPerSide = 0.5, slippagePerUnitPerSide = 0.25)
        ) { history ->
            if (history.size == 1) ReplayPlan(ReplaySide.LONG, 90.0, 110.0) else null
        }
        val trade = result.metrics!!.trades.single()
        assertEquals(2.0, trade.totalCosts, 0.0001)
        assertEquals(trade.grossPnl - trade.totalCosts, trade.netPnl, 0.0001)
    }

    @Test fun rejectsUnorderedCandlesAndInvalidPlans() {
        val unordered = listOf(
            bar(2, 100.0, 101.0, 99.0, 100.0),
            bar(1, 100.0, 101.0, 99.0, 100.0),
            bar(3, 100.0, 101.0, 99.0, 100.0)
        )
        assertEquals(
            ReplayStatus.INVALID_INPUT,
            HistoricalReplayEngine.run(unordered, config) { null }.status
        )
        val valid = listOf(
            bar(1, 100.0, 101.0, 99.0, 100.0),
            bar(2, 100.0, 101.0, 99.0, 100.0),
            bar(3, 100.0, 101.0, 99.0, 100.0)
        )
        assertEquals(
            ReplayStatus.INVALID_INPUT,
            HistoricalReplayEngine.run(valid, config) { ReplayPlan(ReplaySide.LONG, 110.0, 90.0) }.status
        )
    }

    @Test fun reportsEmptySampleWithoutInventingWinRate() {
        val candles = listOf(
            bar(1, 100.0, 101.0, 99.0, 100.0),
            bar(2, 100.0, 101.0, 99.0, 100.0),
            bar(3, 100.0, 101.0, 99.0, 100.0)
        )
        val metrics = HistoricalReplayEngine.run(candles, config) { null }.metrics!!
        assertEquals(0, metrics.tradeCount)
        assertNull(metrics.winRate)
        assertNull(metrics.expectancyPerTrade)
    }
}
