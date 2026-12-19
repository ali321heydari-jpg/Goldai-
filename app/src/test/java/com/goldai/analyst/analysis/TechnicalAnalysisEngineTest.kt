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

    @Test fun fixedRangeVolumeProfileIsAddedAsNeutralEvidence() {
        val candles = listOf(
            Candle(1_000L, 10.5, 12.0, 10.0, 11.0, 100.0),
            Candle(2_000L, 11.5, 13.0, 11.0, 12.0, 300.0),
            Candle(3_000L, 12.5, 14.0, 12.0, 13.0, 100.0)
        )
        val profile = FixedRangeVolumeProfileCalculator.calculate(
            candles, 1_000L, 3_000L, numberOfRows = 12
        )!!
        val quality = MarketDataQualityResult(
            MarketDataQualityStatus.READY, 60, 3_000L, emptyList()
        )

        val report = TechnicalAnalysisEngine.buildReport(
            "r6", "XAUUSD", Timeframe.M5, "test-feed", 4_000L, 110.0,
            complete, quality, profile
        )
        val evidence = report.supportingEvidence.single { it.id == "volume-profile-fixed-range" }

        assertTrue(report.isValid)
        assertEquals(EvidencePolarity.NEUTRAL, evidence.polarity)
        assertTrue(evidence.summary.contains("POC="))
        assertTrue(evidence.summary.contains("VAL="))
        assertTrue(evidence.summary.contains("VAH="))
        assertTrue(evidence.summary.contains("یكنواخت".replace("ی","ی")))
        assertEquals(3_000L, evidence.observedAtMillis)
        assertEquals(AnalysisDirection.WAIT, report.scenario.direction)
    }

    @Test fun futureOrOutOfScopeVolumeProfileIsNotIncluded() {
        val candles = listOf(
            Candle(1_000L, 10.5, 12.0, 10.0, 11.0, 100.0),
            Candle(2_000L, 11.5, 13.0, 11.0, 12.0, 300.0)
        )
        val profile = FixedRangeVolumeProfileCalculator.calculate(
            candles, 1_000L, 2_000L, numberOfRows = 12
        )!!
        val report = TechnicalAnalysisEngine.buildReport(
            "r7", "XAUUSD", Timeframe.M5, "test-feed", 4_000L, 110.0,
            complete, ready, profile
        )
        assertTrue(report.isValid)
        assertFalse(report.supportingEvidence.any { it.id == "volume-profile-fixed-range" })
    }
}
