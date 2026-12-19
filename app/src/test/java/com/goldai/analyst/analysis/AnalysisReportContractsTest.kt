package com.goldai.analyst.analysis

import org.junit.Assert.*
import org.junit.Test

class AnalysisReportContractsTest {
    private fun evidence(
        id: String = "ema-cross",
        polarity: EvidencePolarity = EvidencePolarity.SUPPORTS
    ) = EvidenceItem(
        id = id,
        polarity = polarity,
        summary = "EMA alignment is consistent with the observed move.",
        instrument = "XAUUSD",
        timeframe = "5m",
        observedAtMillis = 1_000L,
        source = "validated-candle-series",
        confidence = 0.75
    )

    private fun report(
        scenario: AnalysisScenario = AnalysisScenario(
            direction = AnalysisDirection.BUY,
            rationale = "Educational scenario based on supplied evidence.",
            invalidationCondition = "The observed structure is invalidated."
        )
    ) = AnalysisReport(
        contractVersion = 1,
        reportId = "report-1",
        mode = AnalysisMode.EDUCATIONAL,
        instrument = "XAUUSD",
        generatedAtMillis = 2_000L,
        dataAsOfMillis = 1_000L,
        regime = MarketRegime.BULLISH,
        scenario = scenario,
        supportingEvidence = listOf(evidence()),
        contradictingEvidence = listOf(evidence("rsi-divergence", EvidencePolarity.CONTRADICTS)),
        abstentionReasons = emptyList(),
        confidence = 0.68
    )

    @Test fun acceptsValidReportWithOpposingEvidence() {
        assertTrue(report().isValid)
    }

    @Test fun rejectsUnknownContractVersion() {
        assertTrue(report().copy(contractVersion = 2).validationErrors().contains("Unsupported contract version."))
    }

    @Test fun rejectsFutureMarketDataTimestamp() {
        assertFalse(report().copy(dataAsOfMillis = 3_000L).isValid)
    }

    @Test fun rejectsConfidenceOutsideRange() {
        assertFalse(report().copy(confidence = 1.1).isValid)
    }

    @Test fun rejectsEvidenceInWrongPolarityGroup() {
        val invalid = report().copy(contradictingEvidence = listOf(evidence("wrong", EvidencePolarity.SUPPORTS)))
        assertFalse(invalid.isValid)
    }

    @Test fun rejectsEvidenceReusedAcrossGroups() {
        val invalid = report().copy(contradictingEvidence = listOf(evidence()))
        assertFalse(invalid.isValid)
    }

    @Test fun unavailableReportRequiresAbstentionReason() {
        val unavailable = report(
            AnalysisScenario(AnalysisDirection.UNAVAILABLE, "Insufficient reliable data.", null)
        )
        assertFalse(unavailable.isValid)
        assertTrue(unavailable.copy(abstentionReasons = listOf("Market data is stale.")).isValid)
    }

    @Test fun rejectsNonEducationalScenario() {
        val invalid = report().copy(scenario = report().scenario.copy(educationalOnly = false))
        assertFalse(invalid.isValid)
    }

    @Test fun rejectsBlankEvidenceAndAbstentionText() {
        val invalidEvidence = report().copy(supportingEvidence = listOf(evidence().copy(summary = " ")))
        assertFalse(invalidEvidence.isValid)
        val invalidAbstention = report(
            AnalysisScenario(AnalysisDirection.UNAVAILABLE, "No reliable data.", null)
        ).copy(abstentionReasons = listOf(" "))
        assertFalse(invalidAbstention.isValid)
    }
}
