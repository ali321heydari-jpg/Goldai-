package com.goldai.analyst.signal

import com.goldai.analyst.analysis.AnalysisDirection
import com.goldai.analyst.market.MarketDatasetKey
import java.util.UUID

/**
 * Stateful, in-memory deduplication for informational alerts.
 *
 * A notification fires only when the stated scenario identity (the dedup key)
 * changes for the same instrument/timeframe. Unavailable or invalid reports are
 * always suppressed and deliberately never update the last notified key, so a
 * temporary data outage cannot cause a duplicate burst when data returns.
 */
class AlertDeduplicator(private val newEventId: () -> String = { UUID.randomUUID().toString() }) {

    private val lastNotifiedKeys = mutableMapOf<MarketDatasetKey, String>()

    @Synchronized
    fun evaluate(report: SignalReport, nowMillis: Long): AlertEvent {
        val decision = when {
            report.availability == SignalAvailability.UNAVAILABLE -> AlertDecision.SUPPRESSED_UNAVAILABLE
            !report.isValid -> AlertDecision.SUPPRESSED_INVALID_REPORT
            lastNotifiedKeys[MarketDatasetKey(report.instrument, report.timeframe)] == report.deduplicationKey() ->
                AlertDecision.SUPPRESSED_DUPLICATE
            else -> AlertDecision.NOTIFY
        }
        if (decision == AlertDecision.NOTIFY) {
            lastNotifiedKeys[MarketDatasetKey(report.instrument, report.timeframe)] = report.deduplicationKey()
        }
        return AlertEvent(
            contractVersion = SignalReport.CURRENT_CONTRACT_VERSION,
            alertEventId = newEventId(),
            deduplicationKey = report.deduplicationKey(),
            signalId = report.signalId,
            instrument = report.instrument,
            timeframe = report.timeframe,
            decision = decision,
            direction = report.direction,
            availability = report.availability,
            signalGeneratedAtMillis = report.generatedAtMillis,
            evaluatedAtMillis = nowMillis,
            summary = summary(report, decision)
        )
    }

    @Synchronized
    fun lastNotifiedKey(instrument: com.goldai.analyst.market.Instrument, timeframe: com.goldai.analyst.market.Timeframe): String? =
        lastNotifiedKeys[MarketDatasetKey(instrument, timeframe)]

    private fun summary(report: SignalReport, decision: AlertDecision): String = when (decision) {
        AlertDecision.NOTIFY ->
            "سناریوی آموزشی تازه: ${SignalReportFactory.directionLabel(report.direction)} — " +
                "${report.instrument.displayName} (${report.timeframe.displayName}). " +
                "فقط توصیفی و غیراجرایی است."
        AlertDecision.SUPPRESSED_DUPLICATE ->
            "سناریو نسبت به آخرین اطلاع‌رسانی بدون تغییر است؛ رویداد تکراری ارسال نشد."
        AlertDecision.SUPPRESSED_UNAVAILABLE ->
            "تحلیل غیرقابل ارائه است؛ رویداد اطلاع‌رسانی ارسال نشد."
        AlertDecision.SUPPRESSED_INVALID_REPORT ->
            "قرارداد سیگنال نامعتبر بود؛ رویداد اطلاع‌رسانی ارسال نشد."
    }

    companion object {
        fun decisionLabel(decision: AlertDecision): String = when (decision) {
            AlertDecision.NOTIFY -> "هشدار تازه ثبت شد"
            AlertDecision.SUPPRESSED_DUPLICATE -> "تکراری؛ ارسال نشد"
            AlertDecision.SUPPRESSED_UNAVAILABLE -> "غیرقابل ارائه؛ ارسال نشد"
            AlertDecision.SUPPRESSED_INVALID_REPORT -> "قرارداد نامعتبر؛ ارسال نشد"
        }

        fun directionLabel(direction: AnalysisDirection): String =
            SignalReportFactory.directionLabel(direction)
    }
}
