package com.goldai.analyst.analysis

import org.junit.Assert.*
import org.junit.Test

class EvidenceTraceabilityEngineTest {
    private fun evidence(id: String, instrument: String = "XAUUSD", time: Long = 900L) =
        EvidenceItem(id, EvidencePolarity.SUPPORTS, "evidence $id", instrument, "5m", time, "fixture-feed", 0.8)

    private fun report() = AnalysisReport(
        AnalysisReport.CURRENT_CONTRACT_VERSION, "trace-test", AnalysisMode.EDUCATIONAL,
        "XAUUSD", 1_000L, 950L, MarketRegime.BULLISH,
        AnalysisScenario(AnalysisDirection.BUY, "Educational only", "Invalid below support"),
        listOf(evidence("valid"), evidence("foreign", "BTCUSD"), evidence("late", time = 980L)),
        emptyList(), emptyList(), 0.5
    )

    @Test fun mapsProvenanceAndTimestampFindingsToExactEvidence() {
        val entries = EvidenceTraceabilityEngine.build(report())
        val foreign = entries.single { it.findingCode == "instrument-provenance-mismatch" }
        assertEquals(listOf("foreign"), foreign.evidence.map { it.evidenceId })
        assertEquals("fixture-feed", foreign.evidence.single().source)
        val late = entries.single { it.findingCode == "evidence-after-data-cutoff" }
        assertEquals(listOf(980L), late.evidence.map { it.observedAtMillis })
    }

    @Test fun mapsDatasetGapAndMissingVolumeToExactCandleTimes() {
        val candles = (0 until 60).map { index ->
            val time = index * 60_000L + if (index >= 30) 600_000L else 0L
            Candle(time, 100.0, 102.0, 98.0, 101.0, if (index == 40) null else 10.0)
        }
        val diagnostics = CandleDatasetDiagnosticsEngine.inspect(candles)!!
        val traces = EvidenceTraceabilityEngine.build(report(), datasetDiagnostics = diagnostics)
        val gap = traces.single { it.findingCode.startsWith("dataset-time_gap") }.datasetIssues.single()
        assertEquals(29 * 60_000L, gap.fromTimestampMillis)
        assertEquals(30 * 60_000L + 600_000L, gap.toTimestampMillis)
        val missing = traces.single { it.findingCode.startsWith("dataset-missing_volume") }.datasetIssues.single()
        assertEquals(40 * 60_000L + 600_000L, missing.fromTimestampMillis)
    }

    @Test fun cleanReportAndDatasetProduceNoTraceEntries() {
        val clean = report().copy(
            supportingEvidence = listOf(evidence("only")),
            contradictingEvidence = emptyList()
        )
        val candles = (0 until 60).map { index ->
            val time = index * 60_000L
            Candle(time, 100.0, 102.0, 98.0, 101.0, 10.0)
        }
        val diagnostics = CandleDatasetDiagnosticsEngine.inspect(candles)!!
        assertTrue(EvidenceTraceabilityEngine.build(clean, datasetDiagnostics = diagnostics).isEmpty())
    }
}
