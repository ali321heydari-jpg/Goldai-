package com.goldai.analyst.signal

import com.goldai.analyst.analysis.AnalysisDirection
import com.goldai.analyst.analysis.OfflineAnalysisResult
import com.goldai.analyst.analysis.OfflineAnalysisStatus
import com.goldai.analyst.analysis.OfflineDirectionalBias
import com.goldai.analyst.analysis.StructureBreak
import com.goldai.analyst.market.Instrument
import com.goldai.analyst.market.MarketDataQualityResult
import com.goldai.analyst.market.MarketDataQualityStatus
import com.goldai.analyst.market.Timeframe
import org.junit.Assert.*
import org.junit.Test

class AlertDeduplicatorTest {

    private var eventIdCounter = 0
    private val fixedEventId: () -> String = { "event-${++eventIdCounter}" }

    private fun bullishAnalysis(dataAsOf: Long) = OfflineAnalysisResult(
        status = OfflineAnalysisStatus.AVAILABLE,
        bias = OfflineDirectionalBias.BULLISH,
        score = 4,
        ruleStrength = 0.68,
        latestClose = 2050.0,
        ema20 = 2048.0,
        ema50 = 2040.0,
        rsi14 = 58.0,
        atr14 = 12.5,
        latestBreak = StructureBreak.BULLISH_BOS,
        nearestSupport = 2030.0,
        nearestResistance = 2070.0,
        dataAsOfMillis = dataAsOf,
        evidence = listOf("شاهد آزمایشی."),
        warnings = emptyList()
    )

    private fun bullishReport(dataAsOf: Long, now: Long) = SignalReportFactory.build(
        instrument = Instrument.XAU_USD,
        timeframe = Timeframe.M5,
        analysis = bullishAnalysis(dataAsOf),
        quality = MarketDataQualityResult(MarketDataQualityStatus.READY, 60, dataAsOf, emptyList()),
        datasetSource = "Biquote",
        datasetObservedAtMillis = dataAsOf,
        nowMillis = now
    )

    private fun unavailableReport(now: Long) = SignalReportFactory.build(
        instrument = Instrument.XAU_USD,
        timeframe = Timeframe.M5,
        analysis = null,
        quality = null,
        datasetSource = "—",
        datasetObservedAtMillis = null,
        nowMillis = now
    )

    private fun bearishReport(dataAsOf: Long, now: Long) = bullishReport(dataAsOf, now).copy(
        direction = AnalysisDirection.SELL,
        signalId = "signal-v1|XAU_USD|M5|AVAILABLE|SELL|$dataAsOf"
    )

    private fun invalidReport(dataAsOf: Long, now: Long) = bullishReport(dataAsOf, now).copy(
        contractVersion = 99
    )

    private fun deduplicator() = AlertDeduplicator(newEventId = fixedEventId)

    @Test fun firstScenarioNotifies() {
        val d = deduplicator()
        val event = d.evaluate(bullishReport(dataAsOf = 1_000_000L, now = 1_050_000L), 1_050_000L)
        assertEquals(AlertDecision.NOTIFY, event.decision)
        assertTrue(event.isValid)
        assertEquals(1_050_000L, event.evaluatedAtMillis)
        assertTrue(event.summary.contains("توصیفی"))
        assertEquals(
            bullishReport(dataAsOf = 1_000_000L, now = 1_050_000L).deduplicationKey(),
            d.lastNotifiedKey(Instrument.XAU_USD, Timeframe.M5)
        )
    }

    @Test fun identicalScenarioOnFreshCandlesIsDuplicate() {
        val d = deduplicator()
        d.evaluate(bullishReport(dataAsOf = 1_000_000L, now = 1_050_000L), 1_050_000L)
        val second = d.evaluate(bullishReport(dataAsOf = 2_000_000L, now = 1_060_000L), 1_060_000L)
        assertEquals(AlertDecision.SUPPRESSED_DUPLICATE, second.decision)
        assertTrue(second.isValid)
    }

    @Test fun scenarioChangeNotifiesAgain() {
        val d = deduplicator()
        d.evaluate(bullishReport(dataAsOf = 1_000_000L, now = 1_050_000L), 1_050_000L)
        d.evaluate(bearishReport(dataAsOf = 2_000_000L, now = 1_060_000L), 1_060_000L)
        val back = d.evaluate(bullishReport(dataAsOf = 3_000_000L, now = 1_070_000L), 1_070_000L)
        assertEquals(AlertDecision.NOTIFY, back.decision)
    }

    @Test fun unavailableIsSuppressedAndDoesNotResetScenarioMemory() {
        val d = deduplicator()
        d.evaluate(bullishReport(dataAsOf = 1_000_000L, now = 1_050_000L), 1_050_000L)
        val outage = d.evaluate(unavailableReport(now = 1_060_000L), 1_060_000L)
        assertEquals(AlertDecision.SUPPRESSED_UNAVAILABLE, outage.decision)
        assertEquals(
            bullishReport(dataAsOf = 1_000_000L, now = 1_050_000L).deduplicationKey(),
            d.lastNotifiedKey(Instrument.XAU_USD, Timeframe.M5)
        )
        val afterOutage = d.evaluate(bullishReport(dataAsOf = 3_000_000L, now = 1_070_000L), 1_070_000L)
        assertEquals(AlertDecision.SUPPRESSED_DUPLICATE, afterOutage.decision)
    }

    @Test fun invalidContractIsSuppressed() {
        val d = deduplicator()
        val event = d.evaluate(invalidReport(dataAsOf = 1_000_000L, now = 1_050_000L), 1_050_000L)
        assertEquals(AlertDecision.SUPPRESSED_INVALID_REPORT, event.decision)
        assertTrue(event.isValid)
        assertNull(d.lastNotifiedKey(Instrument.XAU_USD, Timeframe.M5))
    }

    @Test fun differentTimeframesNotifyIndependently() {
        val d = deduplicator()
        d.evaluate(bullishReport(dataAsOf = 1_000_000L, now = 1_050_000L), 1_050_000L)
        val otherTimeframe = SignalReportFactory.build(
            instrument = Instrument.XAU_USD,
            timeframe = Timeframe.H1,
            analysis = bullishAnalysis(1_000_000L),
            quality = MarketDataQualityResult(MarketDataQualityStatus.READY, 60, 1_000_000L, emptyList()),
            datasetSource = "Biquote",
            datasetObservedAtMillis = 1_000_000L,
            nowMillis = 1_050_000L
        )
        val event = d.evaluate(otherTimeframe, 1_050_000L)
        assertEquals(AlertDecision.NOTIFY, event.decision)
        assertNotNull(d.lastNotifiedKey(Instrument.XAU_USD, Timeframe.H1))
    }

    @Test fun everyEmittedEventIsValidAndCarriesDedupKey() {
        val d = deduplicator()
        listOf(
            bullishReport(1_000_000L, 1_050_000L),
            bullishReport(2_000_000L, 1_060_000L),
            unavailableReport(1_070_000L),
            bearishReport(3_000_000L, 1_080_000L)
        ).forEach { report ->
            val event = d.evaluate(report, report.generatedAtMillis)
            assertTrue(event.isValid)
            assertEquals(report.deduplicationKey(), event.deduplicationKey)
            assertEquals(report.signalId, event.signalId)
        }
    }
}
