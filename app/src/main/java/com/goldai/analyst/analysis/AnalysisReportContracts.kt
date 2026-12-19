package com.goldai.analyst.analysis

/**
 * Versioned, provider-neutral report contract. This layer describes evidence and
 * uncertainty; it does not place orders or claim that a scenario will occur.
 */
enum class AnalysisDirection { BUY, SELL, WAIT, UNAVAILABLE }
enum class MarketRegime { BULLISH, BEARISH, RANGE, UNKNOWN }
enum class EvidencePolarity { SUPPORTS, CONTRADICTS, NEUTRAL }
enum class AnalysisMode { EDUCATIONAL, SIMULATION }

data class EvidenceItem(
    val id: String,
    val polarity: EvidencePolarity,
    val summary: String,
    val instrument: String,
    val timeframe: String,
    val observedAtMillis: Long,
    val source: String,
    val confidence: Double
) {
    fun isValid(): Boolean =
        id.isNotBlank() && summary.isNotBlank() && instrument.isNotBlank() &&
            timeframe.isNotBlank() && observedAtMillis >= 0L && source.isNotBlank() &&
            confidence.isFinite() && confidence in 0.0..1.0
}

data class AnalysisScenario(
    val direction: AnalysisDirection,
    val rationale: String,
    val invalidationCondition: String?,
    val educationalOnly: Boolean = true
) {
    fun isValid(): Boolean =
        rationale.isNotBlank() &&
            (direction == AnalysisDirection.WAIT || direction == AnalysisDirection.UNAVAILABLE ||
                !invalidationCondition.isNullOrBlank()) &&
            educationalOnly
}

data class AnalysisReport(
    val contractVersion: Int,
    val reportId: String,
    val mode: AnalysisMode,
    val instrument: String,
    val generatedAtMillis: Long,
    val dataAsOfMillis: Long?,
    val regime: MarketRegime,
    val scenario: AnalysisScenario,
    val supportingEvidence: List<EvidenceItem>,
    val contradictingEvidence: List<EvidenceItem>,
    val abstentionReasons: List<String>,
    val confidence: Double
) {
    fun validationErrors(): List<String> {
        val errors = mutableListOf<String>()
        if (contractVersion != CURRENT_CONTRACT_VERSION) errors += "Unsupported contract version."
        if (reportId.isBlank()) errors += "Report id is required."
        if (instrument.isBlank()) errors += "Instrument is required."
        if (generatedAtMillis < 0L) errors += "Generation timestamp is invalid."
        if (dataAsOfMillis != null && (dataAsOfMillis < 0L || dataAsOfMillis > generatedAtMillis)) {
            errors += "Data timestamp is invalid or in the future."
        }
        if (!confidence.isFinite() || confidence !in 0.0..1.0) errors += "Confidence must be between 0 and 1."
        if (!scenario.isValid()) errors += "Scenario is invalid or not marked educational."
        if ((supportingEvidence + contradictingEvidence).any { !it.isValid() }) {
            errors += "Evidence item is invalid."
        }
        if (supportingEvidence.any { it.polarity == EvidencePolarity.CONTRADICTS } ||
            contradictingEvidence.any { it.polarity == EvidencePolarity.SUPPORTS }) {
            errors += "Evidence is stored in the wrong polarity group."
        }
        if (supportingEvidence.map { it.id }.intersect(contradictingEvidence.map { it.id }.toSet()).isNotEmpty()) {
            errors += "Evidence cannot support and contradict the same report simultaneously."
        }
        if (scenario.direction == AnalysisDirection.UNAVAILABLE && abstentionReasons.isEmpty()) {
            errors += "Unavailable analysis requires an abstention reason."
        }
        if (abstentionReasons.any { it.isBlank() }) errors += "Abstention reasons cannot be blank."
        return errors
    }

    val isValid: Boolean get() = validationErrors().isEmpty()

    companion object {
        const val CURRENT_CONTRACT_VERSION = 1
    }
}
