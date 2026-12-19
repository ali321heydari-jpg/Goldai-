package com.goldai.analyst.analysis

/**
 * Descriptive integrity passport for an imported candle series.
 * It does not infer the instrument, timeframe, exchange session or candle closure.
 */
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
    val warnings: List<String>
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
            warnings = warnings
        )
    }
}
