package com.goldai.analyst.analysis

/**
 * Independent, deterministic consistency review for an already-built analysis report.
 *
 * This checker does not generate a direction or estimate outcome probability. It
 * detects internal contradictions, provenance mismatches and evidence that cannot
 * safely support the report. A finding means "review required", not "market signal".
 */
enum class ConsistencySeverity { INFO, WARNING, BLOCKER }

data class ConsistencyFinding(
    val code: String,
    val severity: ConsistencySeverity,
    val message: String
)

data class AnalysisConsistencyResult(
    val findings: List<ConsistencyFinding>
) {
    val requiresReview: Boolean get() = findings.any {
        it.severity == ConsistencySeverity.WARNING || it.severity == ConsistencySeverity.BLOCKER
    }
    val isBlocked: Boolean get() = findings.any { it.severity == ConsistencySeverity.BLOCKER }
}

object AnalysisConsistencyChecker {
    fun inspect(report: AnalysisReport): AnalysisConsistencyResult {
        val findings = mutableListOf<ConsistencyFinding>()
        val errors = report.validationErrors()
        if (errors.isNotEmpty()) {
            findings += ConsistencyFinding(
                "report-contract-invalid",
                ConsistencySeverity.BLOCKER,
                "ساختار گزارش با قرارداد تحلیل سازگار نیست: ${errors.joinToString(" ")}"
            )
        }

        val evidence = report.supportingEvidence + report.contradictingEvidence
        val duplicateIds = evidence.groupingBy { it.id }.eachCount().filterValues { it > 1 }.keys
        if (duplicateIds.isNotEmpty()) {
            findings += ConsistencyFinding(
                "duplicate-evidence-id",
                ConsistencySeverity.BLOCKER,
                "شناسه شواهد تکراری است: ${duplicateIds.sorted().joinToString(", ")}"
            )
        }

        val foreignInstrument = evidence.filter { it.instrument != report.instrument }
        if (foreignInstrument.isNotEmpty()) {
            findings += ConsistencyFinding(
                "instrument-provenance-mismatch",
                ConsistencySeverity.BLOCKER,
                "برخی شواهد متعلق به نماد گزارش‌شده نیستند؛ تطبیق نماد و منبع لازم است."
            )
        }

        val futureEvidence = evidence.filter { it.observedAtMillis > report.generatedAtMillis }
        if (futureEvidence.isNotEmpty()) {
            findings += ConsistencyFinding(
                "future-evidence",
                ConsistencySeverity.BLOCKER,
                "زمان ثبت برخی شواهد از زمان تولید گزارش جلوتر است."
            )
        }

        val afterDataCutoff = report.dataAsOfMillis?.let { cutoff ->
            evidence.filter { it.observedAtMillis > cutoff }
        }.orEmpty()
        if (afterDataCutoff.isNotEmpty()) {
            findings += ConsistencyFinding(
                "evidence-after-data-cutoff",
                ConsistencySeverity.BLOCKER,
                "شواهدی پس از زمان مرجع داده گزارش ثبت شده‌اند؛ احتمال نشت اطلاعات زمانی وجود دارد."
            )
        }

        val support = report.supportingEvidence.size
        val contradict = report.contradictingEvidence.size
        if (support > 0 && contradict > 0) {
            findings += ConsistencyFinding(
                "mixed-evidence",
                ConsistencySeverity.WARNING,
                "گزارش هم شواهد موافق و هم مخالف دارد؛ اختلاف باید در توضیح نهایی برجسته شود."
            )
        }

        val expectedPolarity = when (report.scenario.direction) {
            AnalysisDirection.BUY -> EvidencePolarity.SUPPORTS
            AnalysisDirection.SELL -> EvidencePolarity.CONTRADICTS
            AnalysisDirection.WAIT, AnalysisDirection.UNAVAILABLE -> null
        }
        if (expectedPolarity != null && evidence.isNotEmpty()) {
            val aligned = evidence.count { it.polarity == expectedPolarity }
            val opposed = evidence.size - aligned
            if (opposed > aligned) {
                findings += ConsistencyFinding(
                    "scenario-evidence-conflict",
                    ConsistencySeverity.WARNING,
                    "جهت سناریو با اکثریت شواهد هم‌راستا نیست؛ سناریو باید بازبینی شود."
                )
            }
        }

        val timeframes = evidence.map { it.timeframe }.distinct()
        if (timeframes.size > 1) {
            findings += ConsistencyFinding(
                "multi-timeframe-evidence",
                ConsistencySeverity.INFO,
                "شواهد چند تایم‌فریم را ترکیب می‌کنند؛ نقش زمینه و تایم‌فریم محرک باید جداگانه مشخص شود."
            )
        }

        return AnalysisConsistencyResult(findings.distinctBy { it.code })
    }
}
