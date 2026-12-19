package com.goldai.analyst.analysis

import org.junit.Assert.*
import org.junit.Test

class AnalysisConsistencyCheckerTest {
    private fun evidence(
        id: String,
        polarity: EvidencePolarity,
        instrument: String = "XAUUSD",
        timeframe: String = "5m",
        observedAt: Long = 900L
    ) = EvidenceItem(id, polarity, "evidence $id", instrument, timeframe, observedAt, "test", 0.8)

    private fun report(
        direction: AnalysisDirection = AnalysisDirection.BUY,
        support: List<EvidenceItem> = listOf(evidence("a", EvidencePolarity.SUPPORTS)),
        against: List<EvidenceItem> = emptyList(),
        generatedAt: Long = 1_000L,
        cutoff: Long? = 950L
    ) = AnalysisReport(
        contractVersion = AnalysisReport.CURRENT_CONTRACT_VERSION,
        reportId = "test-report",
        mode = AnalysisMode.EDUCATIONAL,
        instrument = "XAUUSD",
        generatedAtMillis = generatedAt,
        dataAsOfMillis = cutoff,
        regime = MarketRegime.BULLISH,
        scenario = AnalysisScenario(direction, "Educational rationale", "Invalid below structure"),
        supportingEvidence = support,
        contradictingEvidence = against,
        abstentionReasons = emptyList(),
        confidence = 0.5
    )

    @Test fun cleanAlignedReportHasNoFindings() {
        val result = AnalysisConsistencyChecker.inspect(report())
        assertTrue(result.findings.isEmpty())
        assertFalse(result.requiresReview)
        assertFalse(result.isBlocked)
    }

    @Test fun blocksEvidenceFromAnotherInstrument() {
        val result = AnalysisConsistencyChecker.inspect(
            report(support = listOf(evidence("foreign", EvidencePolarity.SUPPORTS, instrument = "BTCUSD")))
        )
        assertTrue(result.isBlocked)
        assertTrue(result.findings.any { it.code == "instrument-provenance-mismatch" })
    }

    @Test fun blocksEvidenceAfterDataCutoffOrReportTime() {
        val afterCutoff = AnalysisConsistencyChecker.inspect(
            report(support = listOf(evidence("late", EvidencePolarity.SUPPORTS, observedAt = 980L)))
        )
        assertTrue(afterCutoff.isBlocked)
        assertTrue(afterCutoff.findings.any { it.code == "evidence-after-data-cutoff" })

        val future = AnalysisConsistencyChecker.inspect(
            report(support = listOf(evidence("future", EvidencePolarity.SUPPORTS, observedAt = 1_001L)), cutoff = null)
        )
        assertTrue(future.findings.any { it.code == "future-evidence" })
    }

    @Test fun warnsWhenScenarioConflictsWithEvidenceAndEvidenceIsMixed() {
        val result = AnalysisConsistencyChecker.inspect(
            report(
                direction = AnalysisDirection.BUY,
                support = listOf(evidence("a", EvidencePolarity.SUPPORTS)),
                against = listOf(
                    evidence("b", EvidencePolarity.CONTRADICTS),
                    evidence("c", EvidencePolarity.CONTRADICTS)
                )
            )
        )
        assertTrue(result.requiresReview)
        assertTrue(result.findings.any { it.code == "scenario-evidence-conflict" })
        assertTrue(result.findings.any { it.code == "mixed-evidence" })
    }

    @Test fun reportsMixedTimeframesAsContextNotBlocker() {
        val result = AnalysisConsistencyChecker.inspect(
            report(support = listOf(
                evidence("a", EvidencePolarity.SUPPORTS, timeframe = "5m"),
                evidence("b", EvidencePolarity.SUPPORTS, timeframe = "1h")
            ))
        )
        assertFalse(result.isBlocked)
        assertTrue(result.findings.any { it.code == "multi-timeframe-evidence" })
    }
}
