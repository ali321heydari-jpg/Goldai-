package com.goldai.analyst.analysis

import com.goldai.analyst.market.MarketDataQualityResult
import com.goldai.analyst.market.MarketDataQualityStatus
import com.goldai.analyst.market.Timeframe
import org.junit.Assert.*
import org.junit.Test

class TechnicalAnalysisEngineTest {
    private val complete = IndicatorSnapshot(
        ema20 = 105.0, ema50 = 100.0, rsi14 = 58.0, atr14 = 2.0,
        candleCount = 60, isSufficient = true, warnings = emptyList()
    )
    private val ready = MarketDataQualityResult(
        MarketDataQualityStatus.READY, 60, 1_000L, emptyList()
    )

    @Test fun bullishStructureIsDescriptiveAndWaitOnly() {
        val report = TechnicalAnalysisEngine.buildReport(
            "r1", "XAUUSD", Timeframe.M5, "test-feed", 2_000L, 110.0, complete, ready
        )
        assertTrue(report.isValid)
        assertEquals(MarketRegime.BULLISH, report.regime)
        assertEquals(AnalysisDirection.WAIT, report.scenario.direction)
        assertTrue(report.supportingEvidence.isNotEmpty())
        assertTrue(report.supportingEvidence.any { it.id == "volatility-atr14" })
        assertTrue(report.abstentionReasons.isEmpty())
    }

    @Test fun bearishStructureIsClassifiedWithoutSellInstruction() {
        val indicators = complete.copy(ema20 = 95.0, ema50 = 100.0)
        val report = TechnicalAnalysisEngine.buildReport(
            "r2", "XAUUSD", Timeframe.M5, "test-feed", 2_000L, 90.0, indicators, ready
        )
        assertTrue(report.isValid)
        assertEquals(MarketRegime.BEARISH, report.regime)
        assertEquals(AnalysisDirection.WAIT, report.scenario.direction)
    }

    @Test fun blockedQualityGateForcesAbstention() {
        val blocked = MarketDataQualityResult(
            MarketDataQualityStatus.BLOCKED, 60, 1_000L, listOf("stale")
        )
        val report = TechnicalAnalysisEngine.buildReport(
            "r3", "XAUUSD", Timeframe.M5, "test-feed", 2_000L, 110.0, complete, blocked
        )
        assertTrue(report.isValid)
        assertEquals(MarketRegime.UNKNOWN, report.regime)
        assertEquals(AnalysisDirection.UNAVAILABLE, report.scenario.direction)
        assertTrue(report.abstentionReasons.isNotEmpty())
        assertTrue(report.supportingEvidence.isEmpty())
    }

    @Test fun insufficientIndicatorsForceAbstention() {
        val incomplete = complete.copy(ema50 = null, isSufficient = false,
            warnings = listOf("not enough candles"))
        val report = TechnicalAnalysisEngine.buildReport(
            "r4", "XAUUSD", Timeframe.M5, "test-feed", 2_000L, 110.0, incomplete, ready
        )
        assertTrue(report.isValid)
        assertEquals(AnalysisDirection.UNAVAILABLE, report.scenario.direction)
    }

    @Test fun overboughtRsiIsRecordedAsContradictoryEvidence() {
        val indicators = complete.copy(rsi14 = 75.0)
        val report = TechnicalAnalysisEngine.buildReport(
            "r5", "XAUUSD", Timeframe.M5, "test-feed", 2_000L, 110.0, indicators, ready
        )
        assertTrue(report.isValid)
        assertTrue(report.contradictingEvidence.any { it.id == "momentum-rsi14" })
    }
}
