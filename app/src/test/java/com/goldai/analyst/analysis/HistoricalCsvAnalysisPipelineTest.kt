package com.goldai.analyst.analysis

import com.goldai.analyst.market.Instrument
import com.goldai.analyst.market.Timeframe
import org.junit.Assert.*
import org.junit.Test

class HistoricalCsvAnalysisPipelineTest {
    private fun candles(count: Int = 80, gapAt: Int? = null): List<Candle> =
        (0 until count).map { index ->
            val close = 2_300.0 + index * 0.2 + if (index % 2 == 0) 0.4 else -0.4
            val timestamp = index * 60_000L + if (gapAt != null && index >= gapAt) 600_000L else 0L
            Candle(timestamp, close - 0.2, close + 0.8, close - 0.8, close, 12.0)
        }

    @Test fun buildsHistoricalReportAndTraceableControlRoom() {
        val result = HistoricalCsvAnalysisPipeline.analyze(
            candles(), Instrument.XAU_USD, Timeframe.M1, generatedAtMillis = 10_000_000L, allCandlesConfirmedClosed = true
        )!!
        assertEquals("XAU_USD", result.report.instrument)
        assertEquals(Timeframe.M1.displayName, result.report.supportingEvidence.first().timeframe)
        assertEquals(79 * 60_000L, result.report.dataAsOfMillis)
        assertEquals(AnalysisDirection.WAIT, result.report.scenario.direction)
        assertTrue(result.report.isValid)
        val evidenceIds = result.report.supportingEvidence.map { it.id }.toSet()
        assertTrue(evidenceIds.contains("volume-profile-fixed-range"))
        assertTrue(evidenceIds.contains("momentum-macd-12-26-9"))
        assertTrue(evidenceIds.contains("momentum-stochastic-rsi"))
        assertTrue(evidenceIds.contains("volume-money-flow-index"))
        assertTrue(evidenceIds.contains("volume-relative-20"))
        assertTrue(result.notes.any { it.contains("قیمت زنده نیست") })
        assertTrue(result.controlRoom.traceability.none { it.datasetIssues.isNotEmpty() })
        assertNotEquals(ControlRoomStatus.BLOCKED, result.controlRoom.status)
    }

    @Test fun insufficientHistoryProducesUnavailableReportNotInventedAnalysis() {
        val result = HistoricalCsvAnalysisPipeline.analyze(
            candles(20), Instrument.GOLD_18K_IRAN, Timeframe.M5, 5_000_000L, allCandlesConfirmedClosed = true
        )!!
        assertEquals(AnalysisDirection.UNAVAILABLE, result.report.scenario.direction)
        assertTrue(result.report.abstentionReasons.isNotEmpty())
        assertTrue(result.notes.any { it.contains("حداقل ۵۰ کندل") })
    }

    @Test fun gapsRequireReviewAndAreLinkedToExactInterval() {
        val result = HistoricalCsvAnalysisPipeline.analyze(
            candles(80, gapAt = 40), Instrument.MELTED_GOLD_IRAN, Timeframe.M1, 10_000_000L, allCandlesConfirmedClosed = true
        )!!
        assertEquals(ControlRoomStatus.REVIEW_REQUIRED, result.controlRoom.status)
        val trace = result.controlRoom.traceability.single { it.findingCode.startsWith("dataset-time_gap") }
        val issue = trace.datasetIssues.single()
        assertEquals(39 * 60_000L, issue.fromTimestampMillis)
        assertEquals(40 * 60_000L + 600_000L, issue.toTimestampMillis)
    }

    @Test fun declaredTimeframeMismatchIsVisibleAndTraceable() {
        val result = HistoricalCsvAnalysisPipeline.analyze(
            candles(), Instrument.XAU_USD, Timeframe.M5, 10_000_000L, allCandlesConfirmedClosed = true
        )!!
        val issue = result.diagnostics.issues.single { it.type == DatasetIssueType.TIMEFRAME_MISMATCH }
        assertEquals(60_000L, issue.observedIntervalMillis)
        assertEquals(Timeframe.M5.durationMillis, issue.expectedIntervalMillis)
        assertTrue(result.controlRoom.traceability.any { it.datasetIssues.contains(issue) })
        assertEquals(ControlRoomStatus.REVIEW_REQUIRED, result.controlRoom.status)
    }

    @Test fun parsedCsvFlowsIntoConfirmedHistoricalReport() {
        val csv = buildString {
            append("timestamp,open,high,low,close,volume\n")
            repeat(80) { index ->
                val close = 2_300.0 + index * 0.2 + if (index % 2 == 0) 0.4 else -0.4
                val open = close - 0.2
                append("${index * 60_000L},$open,${close + 0.8},${close - 0.8},$close,12\n")
            }
        }
        val parsed = CandleCsvParser.parse(csv)
        assertTrue(parsed.errors.joinToString(), parsed.isSuccess)
        val result = HistoricalCsvAnalysisPipeline.analyze(
            parsed.candles, Instrument.XAU_USD, Timeframe.M1, 10_000_000L,
            allCandlesConfirmedClosed = true
        )
        assertNotNull(result)
        assertEquals(80, result!!.diagnostics.candleCount)
        assertEquals(AnalysisDirection.WAIT, result.report.scenario.direction)
    }

    @Test fun refusesToAnalyzeUntilClosedCandleStatusIsExplicitlyConfirmed() {
        assertNull(HistoricalCsvAnalysisPipeline.analyze(candles(), Instrument.XAU_USD, Timeframe.M1, 10_000_000L))
    }


    @Test fun carriesDeclaredMetadataWithExplicitUnverifiedTrustLabel() {
        val metadata = HistoricalDatasetMetadata(
            Instrument.XAU_USD, Timeframe.M1, com.goldai.analyst.market.PriceUnit.USD_PER_TROY_OUNCE,
            DatasetVolumeMeaning.TICK_COUNT, DatasetTimestampBasis.UTC,
            "Test provider export"
        )
        val result = HistoricalCsvAnalysisPipeline.analyze(
            candles(), Instrument.XAU_USD, Timeframe.M1, 10_000_000L,
            allCandlesConfirmedClosed = true, metadata = metadata
        )!!
        assertEquals(metadata, result.metadata)
        assertTrue(result.notes.any { it.contains("اعلام‌شده توسط کاربر؛ مستقلاً تأیید نشده") })
    }

    @Test fun rejectsMetadataThatConflictsWithPipelineInstrumentOrTimeframe() {
        val metadata = HistoricalDatasetMetadata(
            Instrument.GOLD_18K_IRAN, Timeframe.M5,
            com.goldai.analyst.market.PriceUnit.IRR_PER_GRAM,
            sourceLabel = "User declaration"
        )
        assertNull(
            HistoricalCsvAnalysisPipeline.analyze(
                candles(), Instrument.XAU_USD, Timeframe.M1, 10_000_000L,
                allCandlesConfirmedClosed = true, metadata = metadata
            )
        )
    }

    @Test fun rejectsFutureTimestampAndInvalidDataset() {
        assertNull(HistoricalCsvAnalysisPipeline.analyze(candles(), Instrument.XAU_USD, Timeframe.M1, 1L, allCandlesConfirmedClosed = true))
        assertNull(HistoricalCsvAnalysisPipeline.analyze(emptyList(), Instrument.XAU_USD, Timeframe.M1, 1L, allCandlesConfirmedClosed = true))
    }
}
