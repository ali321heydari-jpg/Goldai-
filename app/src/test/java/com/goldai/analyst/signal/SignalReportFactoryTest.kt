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

class SignalReportFactoryTest {

    private fun bullishAnalysis(dataAsOf: Long = 1_000_000L) = OfflineAnalysisResult(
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
        evidence = listOf("روند صعودی: قیمت بالای EMA20 و EMA20 بالای EMA50 است."),
        warnings = listOf("این تحلیل محلی و قانون‌محور است.")
    )

    private fun neutralAnalysis(dataAsOf: Long = 1_000_000L) = bullishAnalysis(dataAsOf).copy(
        bias = OfflineDirectionalBias.NEUTRAL,
        score = 0,
        ruleStrength = 0.35,
        latestBreak = StructureBreak.NONE
    )

    private fun quality(
        status: MarketDataQualityStatus,
        reasons: List<String> = emptyList(),
        latestAt: Long? = 1_000_000L
    ) = MarketDataQualityResult(status = status, candleCount = 60, latestCandleAtMillis = latestAt, reasons = reasons)

    private fun build(
        instrument: Instrument = Instrument.XAU_USD,
        timeframe: Timeframe = Timeframe.M5,
        analysis: OfflineAnalysisResult? = bullishAnalysis(),
        qualityResult: MarketDataQualityResult? = quality(MarketDataQualityStatus.READY),
        source: String = "Biquote",
        observedAt: Long? = 1_000_000L,
        now: Long = 1_050_000L
    ) = SignalReportFactory.build(
        instrument = instrument,
        timeframe = timeframe,
        analysis = analysis,
        quality = qualityResult,
        datasetSource = source,
        datasetObservedAtMillis = observedAt,
        nowMillis = now
    )

    @Test fun readyBullishInputProducesAvailableBuySignal() {
        val r = build()
        assertEquals(SignalAvailability.AVAILABLE, r.availability)
        assertEquals(AnalysisDirection.BUY, r.direction)
        assertEquals(0.68, r.strength, 1e-9)
        assertTrue(r.isValid)
        assertTrue(r.confirmConditions.isNotEmpty())
        assertTrue(r.invalidateConditions.any { it.contains("حمایت") })
        assertTrue(r.weakenConditions.isNotEmpty())
    }

    @Test fun warningQualityProducesUncertainSignalWithGateReasonsAsWeakenConditions() {
        val r = build(
            qualityResult = quality(MarketDataQualityStatus.WARNING, reasons = listOf("تازگی داده کمتر از حالت مطلوب است."))
        )
        assertEquals(SignalAvailability.UNCERTAIN, r.availability)
        assertEquals(AnalysisDirection.BUY, r.direction)
        assertTrue(r.weakenConditions.any { it.contains("تازگی داده") })
        assertTrue(r.isValid)
    }

    @Test fun blockedQualityProducesUnavailableSignalWithReasons() {
        val r = build(qualityResult = quality(MarketDataQualityStatus.BLOCKED, reasons = listOf("آخرین کندل قدیمی است؛ تحلیل متوقف شد.")))
        assertEquals(SignalAvailability.UNAVAILABLE, r.availability)
        assertEquals(AnalysisDirection.UNAVAILABLE, r.direction)
        assertEquals(0.0, r.strength, 1e-9)
        assertTrue(r.abstentionReasons.any { it.contains("قدیمی") })
        assertTrue(r.isValid)
        assertTrue(r.evidenceSummary.isEmpty())
    }

    @Test fun staleEngineStatusProducesUnavailableSignal() {
        val stale = bullishAnalysis().copy(
            status = OfflineAnalysisStatus.STALE_DATA,
            bias = OfflineDirectionalBias.NEUTRAL,
            evidence = emptyList(),
            warnings = listOf("آخرین داده ذخیره‌شده قدیمی است.")
        )
        val r = build(analysis = stale)
        assertEquals(SignalAvailability.UNAVAILABLE, r.availability)
        assertTrue(r.abstentionReasons.any { it.contains("قدیمی") })
        assertTrue(r.isValid)
    }

    @Test fun nullInputsProduceUnavailableSignalWithReasons() {
        val r = build(analysis = null, qualityResult = null)
        assertEquals(SignalAvailability.UNAVAILABLE, r.availability)
        assertEquals(AnalysisDirection.UNAVAILABLE, r.direction)
        assertTrue(r.abstentionReasons.isNotEmpty())
        assertTrue(r.isValid)
    }

    @Test fun neutralBiasMapsToWaitDirection() {
        val r = build(analysis = neutralAnalysis())
        assertEquals(AnalysisDirection.WAIT, r.direction)
        assertTrue(r.isValid)
    }

    @Test fun dataAgeSecondsIsDerivedFromNowAndDataAsOf() {
        val r = build(now = 1_120_000L)
        assertEquals(120L, r.dataAgeSeconds)
    }

    @Test fun datasetSnapshotIdTracesSourceAndObservationTime() {
        val r = build(source = "Biquote", observedAt = 1_000_000L)
        assertEquals("Biquote@1000000", r.datasetSnapshotId)
        val withoutData = build(analysis = null, qualityResult = null, source = "—", observedAt = null)
        assertEquals("—@nodata", withoutData.datasetSnapshotId)
    }

    @Test fun dedupKeyIsStableAcrossFreshCandlesButSignalIdTracksDataTimestamp() {
        val first = build(observedAt = 1_000_000L)
        val second = build(analysis = bullishAnalysis(dataAsOf = 2_000_000L), observedAt = 2_000_000L)
        assertEquals(first.deduplicationKey(), second.deduplicationKey())
        assertNotEquals(first.signalId, second.signalId)
    }

    @Test fun bearishSellSignalInvalidatesAboveResistance() {
        val bearish = bullishAnalysis().copy(
            bias = OfflineDirectionalBias.BEARISH,
            score = -4,
            latestBreak = StructureBreak.BEARISH_BOS,
            evidence = listOf("روند نزولی: قیمت زیر EMA20 و EMA20 زیر EMA50 است.")
        )
        val r = build(analysis = bearish)
        assertEquals(AnalysisDirection.SELL, r.direction)
        assertTrue(r.invalidateConditions.any { it.contains("مقاومت") })
        assertTrue(r.isValid)
    }

    @Test fun everyProducedReportIsValid() {
        val combinations = listOf(
            Triple(bullishAnalysis() as OfflineAnalysisResult?, quality(MarketDataQualityStatus.READY) as MarketDataQualityResult?, 1_050_000L),
            Triple(bullishAnalysis(), quality(MarketDataQualityStatus.WARNING, reasons = listOf("فاصلهٔ زمانی غیرمعمول.")), 1_050_000L),
            Triple(neutralAnalysis(), quality(MarketDataQualityStatus.READY), 1_050_000L),
            Triple(bullishAnalysis().copy(status = OfflineAnalysisStatus.INSUFFICIENT_HISTORY), quality(MarketDataQualityStatus.READY), 1_050_000L),
            Triple(null, null, 1_050_000L)
        )
        combinations.forEach { (analysis, qualityResult, now) ->
            val r = SignalReportFactory.build(
                Instrument.XAU_USD, Timeframe.M15, analysis, qualityResult, "Biquote",
                analysis?.dataAsOfMillis, now
            )
            assertTrue("گزارش باید معتبر باشد: ${r.validationErrors()}", r.isValid)
        }
    }
}
