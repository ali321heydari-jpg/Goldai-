package com.goldai.analyst.signal

import com.goldai.analyst.analysis.AnalysisDirection
import com.goldai.analyst.market.Instrument
import com.goldai.analyst.market.Timeframe

/**
 * Informational-signal contract (handoff section 4).
 *
 * This layer describes evidence and uncertainty around the deterministic local
 * analysis output. It is informational only: it never connects to broker APIs,
 * order endpoints or wallets, and never claims a guaranteed outcome.
 */
enum class SignalAvailability { AVAILABLE, UNCERTAIN, UNAVAILABLE }

enum class AlertDecision {
    NOTIFY,
    SUPPRESSED_DUPLICATE,
    SUPPRESSED_UNAVAILABLE,
    SUPPRESSED_INVALID_REPORT
}

/**
 * Versioned signal report produced from the local deterministic analysis plus
 * the input-quality gate. Every field is descriptive; nothing here is an order
 * or a probability of success.
 */
data class SignalReport(
    val contractVersion: Int,
    val signalId: String,
    val instrument: Instrument,
    val timeframe: Timeframe,
    val datasetSnapshotId: String,
    val generatedAtMillis: Long,
    val dataAsOfMillis: Long?,
    val dataAgeSeconds: Long?,
    val availability: SignalAvailability,
    val direction: AnalysisDirection,
    val strength: Double,
    val strengthMeaning: String = STRENGTH_MEANING,
    val evidenceSummary: List<String>,
    val contradictoryEvidence: List<String>,
    val confirmConditions: List<String>,
    val weakenConditions: List<String>,
    val invalidateConditions: List<String>,
    val abstentionReasons: List<String>
) {
    fun validationErrors(): List<String> {
        val errors = mutableListOf<String>()
        if (contractVersion != CURRENT_CONTRACT_VERSION) errors += "نسخهٔ قرارداد سیگنال پشتیبانی نمی‌شود."
        if (signalId.isBlank()) errors += "شناسهٔ سیگنال لازم است."
        if (datasetSnapshotId.isBlank()) errors += "شناسهٔ اسنپ‌شات داده لازم است."
        if (generatedAtMillis < 0L) errors += "زمان تولید سیگنال نامعتبر است."
        if (dataAsOfMillis != null && dataAsOfMillis < 0L) errors += "زمان داده نامعتبر است."
        if (dataAgeSeconds != null && dataAgeSeconds < 0L) errors += "عمر داده نمی‌تواند منفی باشد."
        if (!strength.isFinite() || strength !in 0.0..1.0) errors += "قدرت قواعد باید بین ۰ و ۱ نرمال‌شده باشد."
        if (strengthMeaning.isBlank()) errors += "معنای مستند قدرت قواعد لازم است."
        if (evidenceSummary.any { it.isBlank() }) errors += "خلاصهٔ شواهد نمی‌تواند متن خالی داشته باشد."
        if (contradictoryEvidence.any { it.isBlank() }) errors += "شواهد متناقض نمی‌تواند متن خالی داشته باشد."
        if (confirmConditions.any { it.isBlank() }) errors += "شرط تأیید نمی‌تواند متن خالی داشته باشد."
        if (weakenConditions.any { it.isBlank() }) errors += "شرط تضعیف نمی‌تواند متن خالی داشته باشد."
        if (invalidateConditions.any { it.isBlank() }) errors += "شرط ابطال نمی‌تواند متن خالی داشته باشد."
        if (abstentionReasons.any { it.isBlank() }) errors += "دلیل صرف‌نظر نمی‌تواند متن خالی داشته باشد."
        if (availability == SignalAvailability.UNAVAILABLE) {
            if (direction != AnalysisDirection.UNAVAILABLE) errors += "سیگنال غیرقابل ارائه باید جهت UNAVAILABLE داشته باشد."
            if (abstentionReasons.isEmpty()) errors += "سیگنال غیرقابل ارائه باید دلیل صرف‌نظر داشته باشد."
        }
        if (availability != SignalAvailability.UNAVAILABLE && direction == AnalysisDirection.UNAVAILABLE) {
            errors += "جهت UNAVAILABLE فقط برای سیگنال غیرقابل ارائه مجاز است."
        }
        if (direction == AnalysisDirection.BUY || direction == AnalysisDirection.SELL) {
            if (invalidateConditions.none { it.isNotBlank() }) errors += "سناریوی جهت‌دار باید شرط ابطال داشته باشد."
        }
        return errors
    }

    val isValid: Boolean get() = validationErrors().isEmpty()

    /**
     * Stable identity of the currently stated scenario. Deliberately excludes
     * timestamps so a repeated identical scenario is recognized as duplicate
     * instead of firing again on every poll.
     */
    fun deduplicationKey(): String =
        listOf(
            "signal-v$contractVersion",
            instrument.name,
            timeframe.name,
            availability.name,
            direction.name
        ).joinToString("|")

    companion object {
        const val CURRENT_CONTRACT_VERSION = 1
        const val STRENGTH_MEANING =
            "شدت امتیازدهی قواعد داخلی روی کندل‌های بسته‌شده (نرمال‌شده ۰ تا ۱)؛ احتمال آماری موفقیت یا نرخ برد نیست و با بک‌تست کالیبره نشده است."
    }
}

/**
 * One auditable evaluation of a [SignalReport] by the alert layer. The event is
 * informational: a notification decision with a deduplication key and timestamp,
 * never an execution instruction.
 */
data class AlertEvent(
    val contractVersion: Int,
    val alertEventId: String,
    val deduplicationKey: String,
    val signalId: String,
    val instrument: Instrument,
    val timeframe: Timeframe,
    val decision: AlertDecision,
    val direction: AnalysisDirection,
    val availability: SignalAvailability,
    val signalGeneratedAtMillis: Long,
    val evaluatedAtMillis: Long,
    val summary: String
) {
    fun validationErrors(): List<String> {
        val errors = mutableListOf<String>()
        if (contractVersion != SignalReport.CURRENT_CONTRACT_VERSION) errors += "نسخهٔ قرارداد رویداد هشدار پشتیبانی نمی‌شود."
        if (alertEventId.isBlank()) errors += "شناسهٔ رویداد هشدار لازم است."
        if (deduplicationKey.isBlank()) errors += "کلید حذف تکرار لازم است."
        if (signalId.isBlank()) errors += "شناسهٔ سیگنال منبع لازم است."
        if (summary.isBlank()) errors += "خلاصهٔ رویداد هشدار لازم است."
        if (signalGeneratedAtMillis < 0L || evaluatedAtMillis < 0L) errors += "زمان‌بندی رویداد هشدار نامعتبر است."
        if (decision == AlertDecision.NOTIFY && availability == SignalAvailability.UNAVAILABLE) {
            errors += "برای سیگنال غیرقابل ارائه نباید رویداد اطلاع‌رسانی صادر شود."
        }
        if (decision == AlertDecision.NOTIFY && evaluatedAtMillis < signalGeneratedAtMillis) {
            errors += "زمان ارزیابی رویداد نمی‌تواند قبل از تولید سیگنال باشد."
        }
        return errors
    }

    val isValid: Boolean get() = validationErrors().isEmpty()
}
