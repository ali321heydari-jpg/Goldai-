package com.goldai.analyst.analysis

import org.junit.Assert.*
import org.junit.Test

class AnalysisControlRoomEngineTest {
    private fun report() = AnalysisReport(
        AnalysisReport.CURRENT_CONTRACT_VERSION,
        "control-room-test",
        AnalysisMode.EDUCATIONAL,
        "XAUUSD",
        1_000L,
        900L,
        MarketRegime.BULLISH,
        AnalysisScenario(AnalysisDirection.WAIT, "Educational report only", null),
        listOf(EvidenceItem("ema", EvidencePolarity.NEUTRAL, "EMA context", "XAUUSD", "5m", 900L, "fixture", 0.5)),
        emptyList(),
        emptyList(),
        0.5
    )

    private fun candle(time: Long, volume: Double? = 10.0) =
        Candle(time, 100.0, 102.0, 98.0, 101.0, volume)

    private fun series(gapAt: Int? = null, missingVolumeAt: Int? = null): List<Candle> =
        (0 until 60).map { index ->
            val timestamp = index.toLong() * 60_000L + if (gapAt != null && index >= gapAt) 600_000L else 0L
            Candle(timestamp, 100.0, 102.0, 98.0, 101.0, if (index == missingVolumeAt) null else 10.0)
        }

    @Test fun clearWhenReportAndDatasetAreConsistent() {
        val diagnostics = CandleDatasetDiagnosticsEngine.inspect(
            series()
        )!!
        val result = AnalysisControlRoomEngine.review(report(), diagnostics)
        assertEquals(ControlRoomStatus.CLEAR, result.status)
        assertTrue(result.notices.isEmpty())
        assertTrue(result.traceability.isEmpty())
    }

    @Test fun missingDatasetPassportRequiresReview() {
        val result = AnalysisControlRoomEngine.review(report())
        assertEquals(ControlRoomStatus.REVIEW_REQUIRED, result.status)
        assertTrue(result.notices.any { it.contains("در دسترس نیست") })
    }

    @Test fun gapsAndMissingVolumeAreSurfacedWithoutInventingADataBlocker() {
        val diagnostics = CandleDatasetDiagnosticsEngine.inspect(
            series(gapAt = 30, missingVolumeAt = 40)
        )!!
        val result = AnalysisControlRoomEngine.review(report(), diagnostics)
        assertEquals(ControlRoomStatus.REVIEW_REQUIRED, result.status)
        assertTrue(result.notices.any { it.contains("فاصله زمانی") })
        assertTrue(result.notices.any { it.contains("حجم") })
        assertTrue(result.traceability.any { it.findingCode.startsWith("dataset-time_gap") })
        assertTrue(result.traceability.any { it.findingCode.startsWith("dataset-missing_volume") })
    }

    @Test fun provenanceBlockerDominatesAllOtherStatuses() {
        val invalid = report().copy(
            supportingEvidence = listOf(
                EvidenceItem("foreign", EvidencePolarity.NEUTRAL, "foreign evidence", "BTCUSD", "5m", 900L, "fixture", 0.5)
            )
        )
        val diagnostics = CandleDatasetDiagnosticsEngine.inspect(
            listOf(candle(0), candle(60_000), candle(120_000))
        )!!
        val result = AnalysisControlRoomEngine.review(invalid, diagnostics)
        assertEquals(ControlRoomStatus.BLOCKED, result.status)
        assertTrue(result.consistency.isBlocked)
    }
}
