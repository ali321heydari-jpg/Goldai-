package com.goldai.analyst.signal

import com.goldai.analyst.analysis.AnalysisDirection
import com.goldai.analyst.market.Instrument
import com.goldai.analyst.market.Timeframe
import org.junit.Assert.*
import org.junit.Test

class SignalContractsTest {

    private fun report(
        contractVersion: Int = SignalReport.CURRENT_CONTRACT_VERSION,
        availability: SignalAvailability = SignalAvailability.AVAILABLE,
        direction: AnalysisDirection = AnalysisDirection.BUY,
        strength: Double = 0.68,
        invalidateConditions: List<String> = listOf("بسته‌شدن کندل زیر حمایت."),
        abstentionReasons: List<String> = emptyList(),
        dataAsOfMillis: Long? = 1_000_000L
    ) = SignalReport(
        contractVersion = contractVersion,
        signalId = "signal-v1|XAU_USD|M5|AVAILABLE|BUY|1000000",
        instrument = Instrument.XAU_USD,
        timeframe = Timeframe.M5,
        datasetSnapshotId = "Biquote@1000000",
        generatedAtMillis = 1_100_000L,
        dataAsOfMillis = dataAsOfMillis,
        dataAgeSeconds = 100L,
        availability = availability,
        direction = direction,
        strength = strength,
        evidenceSummary = listOf("شاهد آزمایشی"),
        contradictoryEvidence = emptyList(),
        confirmConditions = listOf("شرط تأیید."),
        weakenConditions = listOf("شرط تضعیف."),
        invalidateConditions = invalidateConditions,
        abstentionReasons = abstentionReasons
    )

    @Test fun validAvailableBuyReportPassesValidation() {
        val r = report()
        assertTrue(r.isValid)
        assertTrue(r.validationErrors().isEmpty())
    }

    @Test fun unavailableReportMustNotCarryDirectionalDirection() {
        val r = report(availability = SignalAvailability.UNAVAILABLE, direction = AnalysisDirection.BUY, abstentionReasons = listOf("داده در دسترس نیست."))
        assertTrue(r.validationErrors().any { it.contains("UNAVAILABLE") })
        assertFalse(r.isValid)
    }

    @Test fun unavailableReportRequiresAbstentionReason() {
        val r = report(availability = SignalAvailability.UNAVAILABLE, direction = AnalysisDirection.UNAVAILABLE)
        assertTrue(r.validationErrors().any { it.contains("دلیل صرف‌نظر") })
        assertFalse(r.isValid)
    }

    @Test fun directionalScenarioRequiresInvalidationCondition() {
        val r = report(invalidateConditions = emptyList())
        assertTrue(r.validationErrors().any { it.contains("شرط ابطال") })
        assertFalse(r.isValid)
    }

    @Test fun strengthMustBeNormalized() {
        assertFalse(report(strength = 1.5).isValid)
        assertFalse(report(strength = -0.1).isValid)
        assertFalse(report(strength = Double.NaN).isValid)
    }

    @Test fun blankEvidenceIsRejected() {
        val r = report().copy(evidenceSummary = listOf("  "))
        assertTrue(r.validationErrors().any { it.contains("شواهد") })
        assertFalse(r.isValid)
    }

    @Test fun unsupportedContractVersionIsRejected() {
        val r = report(contractVersion = 99)
        assertTrue(r.validationErrors().any { it.contains("نسخهٔ قرارداد") })
        assertFalse(r.isValid)
    }

    @Test fun waitDirectionDoesNotRequireInvalidationCondition() {
        val r = report(direction = AnalysisDirection.WAIT, invalidateConditions = emptyList())
        assertTrue(r.isValid)
    }

    @Test fun deduplicationKeyExcludesTimestamps() {
        val first = report(dataAsOfMillis = 1_000_000L)
        val second = report(dataAsOfMillis = 2_000_000L)
        assertEquals(first.deduplicationKey(), second.deduplicationKey())

        val otherDirection = report(direction = AnalysisDirection.SELL)
        assertNotEquals(first.deduplicationKey(), otherDirection.deduplicationKey())

        val uncertain = report(availability = SignalAvailability.UNCERTAIN)
        assertNotEquals(first.deduplicationKey(), uncertain.deduplicationKey())
    }

    @Test fun validNotifyEventPassesValidation() {
        val r = report()
        val event = AlertEvent(
            contractVersion = SignalReport.CURRENT_CONTRACT_VERSION,
            alertEventId = "event-1",
            deduplicationKey = r.deduplicationKey(),
            signalId = r.signalId,
            instrument = r.instrument,
            timeframe = r.timeframe,
            decision = AlertDecision.NOTIFY,
            direction = r.direction,
            availability = r.availability,
            signalGeneratedAtMillis = r.generatedAtMillis,
            evaluatedAtMillis = r.generatedAtMillis + 1_000L,
            summary = "سناریوی آزمایشی."
        )
        assertTrue(event.isValid)
    }

    @Test fun notifyEventForUnavailableSignalIsRejected() {
        val r = report(availability = SignalAvailability.UNAVAILABLE, direction = AnalysisDirection.UNAVAILABLE, abstentionReasons = listOf("داده در دسترس نیست."))
        val event = AlertEvent(
            contractVersion = SignalReport.CURRENT_CONTRACT_VERSION,
            alertEventId = "event-2",
            deduplicationKey = r.deduplicationKey(),
            signalId = r.signalId,
            instrument = r.instrument,
            timeframe = r.timeframe,
            decision = AlertDecision.NOTIFY,
            direction = r.direction,
            availability = r.availability,
            signalGeneratedAtMillis = r.generatedAtMillis,
            evaluatedAtMillis = r.generatedAtMillis + 1_000L,
            summary = "سناریوی آزمایشی."
        )
        assertFalse(event.isValid)
        assertTrue(event.validationErrors().any { it.contains("غیرقابل ارائه") })
    }

    @Test fun eventEvaluatedBeforeSignalIsRejected() {
        val r = report()
        val event = AlertEvent(
            contractVersion = SignalReport.CURRENT_CONTRACT_VERSION,
            alertEventId = "event-3",
            deduplicationKey = r.deduplicationKey(),
            signalId = r.signalId,
            instrument = r.instrument,
            timeframe = r.timeframe,
            decision = AlertDecision.NOTIFY,
            direction = r.direction,
            availability = r.availability,
            signalGeneratedAtMillis = r.generatedAtMillis,
            evaluatedAtMillis = r.generatedAtMillis - 1_000L,
            summary = "سناریوی آزمایشی."
        )
        assertFalse(event.isValid)
    }
}
