package com.goldai.analyst.analysis

/**
 * Aggregates independent quality checks into one auditable control-room result.
 * It never changes the underlying analysis report or invents market evidence.
 */
enum class ControlRoomStatus { CLEAR, REVIEW_REQUIRED, BLOCKED }

data class AnalysisControlRoomResult(
    val status: ControlRoomStatus,
    val consistency: AnalysisConsistencyResult,
    val datasetDiagnostics: CandleDatasetDiagnostics?,
    val notices: List<String>,
    val traceability: List<EvidenceTraceEntry>
)

object AnalysisControlRoomEngine {
    fun review(
        report: AnalysisReport,
        datasetDiagnostics: CandleDatasetDiagnostics? = null
    ): AnalysisControlRoomResult {
        val consistency = AnalysisConsistencyChecker.inspect(report)
        val notices = mutableListOf<String>()

        if (datasetDiagnostics == null) {
            notices += "گزارش تشخیص سلامت مجموعه‌داده در دسترس نیست؛ کیفیت داده مستقل تأیید نشده است."
        } else {
            if (datasetDiagnostics.gapCount > 0) {
                notices += "در مجموعه‌داده ${datasetDiagnostics.gapCount} فاصله زمانی غیرعادی شناسایی شده است."
            }
            if (datasetDiagnostics.volumeCoveragePercent < 100.0) {
                notices += "پوشش حجم کامل نیست؛ شاخص‌های وابسته به حجم باید با احتیاط تفسیر شوند."
            }
            notices += datasetDiagnostics.warnings
        }

        val status = when {
            consistency.isBlocked -> ControlRoomStatus.BLOCKED
            consistency.requiresReview || notices.isNotEmpty() -> ControlRoomStatus.REVIEW_REQUIRED
            else -> ControlRoomStatus.CLEAR
        }
        return AnalysisControlRoomResult(
            status = status,
            consistency = consistency,
            datasetDiagnostics = datasetDiagnostics,
            notices = notices.distinct(),
            traceability = EvidenceTraceabilityEngine.build(report, consistency, datasetDiagnostics)
        )
    }
}
