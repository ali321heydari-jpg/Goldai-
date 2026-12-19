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
        assertTrue(evidence.summary.contains("داده واقعی معاملات"))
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
    @Test fun closedCandleStructureIsIncludedAsNeutralEvidence() {
        val candles = listOf(
            Candle(60_000L, 10.0, 11.0, 9.0, 10.5, 100.0),
            Candle(120_000L, 10.5, 13.0, 10.2, 12.8, 100.0),
            Candle(180_000L, 12.8, 14.0, 11.5, 13.5, 100.0),
            Candle(240_000L, 13.5, 14.5, 12.0, 14.0, 100.0),
            Candle(300_000L, 14.0, 15.0, 13.0, 14.5, 100.0),
            Candle(360_000L, 14.5, 15.2, 13.8, 14.8, 100.0),
            Candle(420_000L, 14.8, 15.4, 14.0, 15.0, 100.0)
        )
        val quality = MarketDataQualityResult(
            MarketDataQualityStatus.READY, candles.size, 420_000L, emptyList()
        )
        val report = TechnicalAnalysisEngine.buildReport(
            "r8", "XAUUSD", Timeframe.M5, "test-feed", 500_000L, 110.0,
            complete, quality, closedCandles = candles
        )
        val evidence = report.supportingEvidence.single { it.id == "market-structure-zones" }
        assertTrue(report.isValid)
        assertEquals(EvidencePolarity.NEUTRAL, evidence.polarity)
        assertTrue(evidence.summary.contains("FVG"))
        assertEquals(420_000L, evidence.observedAtMillis)
        assertEquals(AnalysisDirection.WAIT, report.scenario.direction)
    }

    @Test fun futureClosedCandleSetIsExcludedFromStructureEvidence() {
        val candles = (1..7).map { i ->
            Candle(i * 60_000L, 10.0, 11.0, 9.0, 10.5, 100.0)
        }
        val quality = MarketDataQualityResult(
            MarketDataQualityStatus.READY, candles.size, 300_000L, emptyList()
        )
        val report = TechnicalAnalysisEngine.buildReport(
            "r9", "XAUUSD", Timeframe.M5, "test-feed", 500_000L, 110.0,
            complete, quality, closedCandles = candles
        )
        assertTrue(report.isValid)
        assertFalse(report.supportingEvidence.any { it.id.startsWith("market-structure-") })
    }


    @Test fun zoneLifecycleIsIntegratedAndUsesOnlyPostFormationClosedCandles() {
        val candles = listOf(
            Candle(60_000L, 10.0, 11.0, 9.0, 10.5, 100.0),
            Candle(120_000L, 10.5, 13.0, 10.2, 12.8, 100.0),
            Candle(180_000L, 12.8, 14.0, 11.5, 13.5, 100.0),
            Candle(240_000L, 13.5, 14.0, 11.2, 12.0, 100.0),
            Candle(300_000L, 11.0, 11.2, 10.0, 10.5, 100.0),
            Candle(360_000L, 10.5, 11.0, 9.8, 10.2, 100.0),
            Candle(420_000L, 10.2, 10.8, 9.5, 10.0, 100.0)
        )
        val quality = MarketDataQualityResult(
            MarketDataQualityStatus.READY, candles.size, 420_000L, emptyList()
        )

        val report = TechnicalAnalysisEngine.buildReport(
            "r10", "XAUUSD", Timeframe.M5, "test-feed", 500_000L, 110.0,
            complete, quality, closedCandles = candles
        )
        val lifecycle = report.supportingEvidence.single {
            it.id == "market-structure-zone-lifecycle"
        }

        assertTrue(report.isValid)
        assertEquals(EvidencePolarity.NEUTRAL, lifecycle.polarity)
        assertTrue(lifecycle.summary.contains("ابطال‌شده"))
        assertTrue(lifecycle.summary.contains("برخوردهای تخمینی"))
        assertEquals(420_000L, lifecycle.observedAtMillis)
        assertEquals(AnalysisDirection.WAIT, report.scenario.direction)
    }

    @Test fun lifecycleEvidenceIsExcludedWhenClosedCandlePrefixContainsFutureData() {
        val candles = (1..7).map { i ->
            Candle(i * 60_000L, 10.0, 11.0, 9.0, 10.5, 100.0)
        }
        val quality = MarketDataQualityResult(
            MarketDataQualityStatus.READY, candles.size, 300_000L, emptyList()
        )
        val report = TechnicalAnalysisEngine.buildReport(
            "r11", "XAUUSD", Timeframe.M5, "test-feed", 500_000L, 110.0,
            complete, quality, closedCandles = candles
        )
        assertTrue(report.isValid)
        assertFalse(report.supportingEvidence.any { it.id.startsWith("market-structure-zone-") })
    }

}
