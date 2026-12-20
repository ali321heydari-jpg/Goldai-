package com.goldai.analyst.analysis

/**
 * Descriptive integrity passport for an imported candle series.
 * It does not infer the instrument, timeframe, exchange session or candle closure.
 */
enum class DatasetIssueType { TIME_GAP, MISSING_VOLUME, TIMEFRAME_MISMATCH }

data class CandleDatasetIssue(
    val type: DatasetIssueType,
    val fromTimestampMillis: Long,
    val toTimestampMillis: Long,
    val observedIntervalMillis: Long?,
    val expectedIntervalMillis: Long?,
    val detail: String
)

data class CandleDatasetDiagnostics(
    val candleCount: Int,
    val firstTimestampMillis: Long,
    val lastTimestampMillis: Long,
    val medianIntervalMillis: Long?,
    val largestIntervalMillis: Long?,
    val gapCount: Int,
    val volumeCoveragePercent: Double,
    val minimumPrice: Double,
    val maximumPrice: Double,
    val warnings: List<String>,
    val issues: List<CandleDatasetIssue> = emptyList()
)

object CandleDatasetDiagnosticsEngine {
    fun inspect(candles: List<Candle>): CandleDatasetDiagnostics? {
        if (candles.isEmpty() || candles.any { !it.isValid() } ||
            candles.zipWithNext().any { (a, b) -> b.timestampMillis <= a.timestampMillis }
        ) return null

        val intervals = candles.zipWithNext { a, b -> b.timestampMillis - a.timestampMillis }.sorted()
        val median = when {
            intervals.isEmpty() -> null
            intervals.size % 2 == 1 -> intervals[intervals.size / 2]
            else -> {
                val lower = intervals[intervals.size / 2 - 1]
                val upper = intervals[intervals.size / 2]
                lower + (upper - lower) / 2
            }
        }
        val largest = intervals.maxOrNull()
        val gapThreshold = median?.toDouble()?.times(1.5)
        val gaps = if (gapThreshold == null) 0 else intervals.count { it.toDouble() > gapThreshold }
        val volumeCoverage = candles.count { it.volume != null } * 100.0 / candles.size
        val issues = mutableListOf<CandleDatasetIssue>()
        if (median != null) {
            candles.zipWithNext().forEach { (previous, current) ->
                val interval = current.timestampMillis - previous.timestampMillis
                if (interval.toDouble() > median.toDouble() * 1.5) {
                    issues += CandleDatasetIssue(
                        DatasetIssueType.TIME_GAP, previous.timestampMillis, current.timestampMillis,
                        interval, median, "فاصله زمانی از آستانه ۱٫۵ برابر میانه بیشتر است."
                    )
                }
            }
        }
        candles.filter { it.volume == null }.forEach { candle ->
            issues += CandleDatasetIssue(
                DatasetIssueType.MISSING_VOLUME, candle.timestampMillis, candle.timestampMillis,
                null, median, "حجم این کندل در فایل ورودی موجود نیست."
            )
        }
        val warnings = mutableListOf<String>()
        if (candles.size < 50) warnings += "کمتر از ۵۰ کندل وجود دارد؛ برخی محاسبات کامل ممکن است در دسترس نباشند."
        if (gaps > 0) warnings += "$gaps فاصله زمانی بزرگ‌تر از ۱٫۵ برابر فاصله میانه مشاهده شد."
        if (volumeCoverage < 100.0) warnings += "حجم برای همه کندل‌ها موجود نیست؛ اندیکاتورهای حجمی ممکن است قابل محاسبه نباشند."
        if (intervals.isEmpty()) warnings += "فقط یک کندل وجود دارد؛ فاصله زمانی قابل تخمین نیست."
        return CandleDatasetDiagnostics(
            candleCount = candles.size,
            firstTimestampMillis = candles.first().timestampMillis,
            lastTimestampMillis = candles.last().timestampMillis,
            medianIntervalMillis = median,
            largestIntervalMillis = largest,
            gapCount = gaps,
            volumeCoveragePercent = volumeCoverage,
            minimumPrice = candles.minOf { it.low },
            maximumPrice = candles.maxOf { it.high },
            warnings = warnings,
            issues = issues
        )
    }
}
