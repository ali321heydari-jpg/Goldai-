package com.goldai.analyst.analysis

/**
 * Resolves review findings to the exact report evidence and imported-candle
 * timestamps that can be inspected. It is a navigation/provenance layer only.
 */
data class EvidenceTraceEntry(
    val findingCode: String,
    val severity: ConsistencySeverity,
    val message: String,
    val evidence: List<EvidenceTraceReference>,
    val datasetIssues: List<CandleDatasetIssue>
)

data class EvidenceTraceReference(
    val evidenceId: String,
    val instrument: String,
    val timeframe: String,
    val source: String,
    val observedAtMillis: Long,
    val polarity: EvidencePolarity,
    val summary: String
)

object EvidenceTraceabilityEngine {
    fun build(
        report: AnalysisReport,
        consistency: AnalysisConsistencyResult = AnalysisConsistencyChecker.inspect(report),
        datasetDiagnostics: CandleDatasetDiagnostics? = null
    ): List<EvidenceTraceEntry> {
        val allEvidence = report.supportingEvidence + report.contradictingEvidence
        return buildList {
            consistency.findings.forEach { finding ->
                val linkedEvidence = when (finding.code) {
                    "report-contract-invalid", "mixed-evidence", "scenario-evidence-conflict",
                    "multi-timeframe-evidence" -> allEvidence
                    "duplicate-evidence-id" -> allEvidence.groupBy { it.id }
                        .filterValues { it.size > 1 }.values.flatten()
                    "instrument-provenance-mismatch" -> allEvidence.filter { it.instrument != report.instrument }
                    "future-evidence" -> allEvidence.filter { it.observedAtMillis > report.generatedAtMillis }
                    "evidence-after-data-cutoff" -> report.dataAsOfMillis?.let { cutoff ->
                        allEvidence.filter { it.observedAtMillis > cutoff }
                    }.orEmpty()
                    else -> emptyList()
                }.distinctBy { Triple(it.id, it.source, it.observedAtMillis) }
                    .map {
                        EvidenceTraceReference(
                            evidenceId = it.id,
                            instrument = it.instrument,
                            timeframe = it.timeframe,
                            source = it.source,
                            observedAtMillis = it.observedAtMillis,
                            polarity = it.polarity,
                            summary = it.summary
                        )
                    }
                add(
                    EvidenceTraceEntry(
                        findingCode = finding.code,
                        severity = finding.severity,
                        message = finding.message,
                        evidence = linkedEvidence,
                        datasetIssues = emptyList()
                    )
                )
            }
            datasetDiagnostics?.issues.orEmpty().forEachIndexed { index, issue ->
                add(
                    EvidenceTraceEntry(
                        findingCode = "dataset-${issue.type.name.lowercase()}-$index",
                        severity = ConsistencySeverity.WARNING,
                        message = issue.detail,
                        evidence = emptyList(),
                        datasetIssues = listOf(issue)
                    )
                )
            }
        }
    }
}
