package com.goldai.analyst.analysis

import kotlin.math.abs

/**
 * Deterministic, past-only descriptive regime baseline.
 * Labels are multi-label: trend/range and volatility states may coexist.
 * This is a research classifier, not a forecast or trading signal.
 */
enum class RegimeFeatureLabel { TRENDING, RANGING, HIGH_VOLATILITY, LOW_VOLATILITY, UNCLASSIFIED }

data class MarketRegimeConfig(
    val windowSize: Int = 20,
    val volatilityBaselineWindows: Int = 20,
    val trendEfficiencyThreshold: Double = 0.55,
    val rangeEfficiencyThreshold: Double = 0.25,
    val highVolatilityRatio: Double = 1.5,
    val lowVolatilityRatio: Double = 0.67
) {
    fun validationError(): String? {
        if (windowSize < 3 || volatilityBaselineWindows < 5) return "طول پنجره برای طبقه‌بندی کافی نیست."
        if (!trendEfficiencyThreshold.isFinite() || !rangeEfficiencyThreshold.isFinite() ||
            trendEfficiencyThreshold !in 0.0..1.0 || rangeEfficiencyThreshold !in 0.0..1.0 ||
            rangeEfficiencyThreshold >= trendEfficiencyThreshold
        ) return "آستانه‌های کارایی روند نامعتبرند."
        if (!highVolatilityRatio.isFinite() || !lowVolatilityRatio.isFinite() ||
            highVolatilityRatio <= 1.0 || lowVolatilityRatio <= 0.0 || lowVolatilityRatio >= 1.0
        ) return "آستانه‌های نوسان نامعتبرند."
        return null
    }
}

data class MarketRegimeAssessment(
    val asOfMillis: Long,
    val labels: Set<RegimeFeatureLabel>,
    val directionalEfficiency: Double?,
    val windowAtr: Double?,
    val baselineAtr: Double?,
    val volatilityRatio: Double?,
    val sampleCount: Int,
    val warnings: List<String>,
    val classifierVersion: String = "deterministic-regime-v1"
)

object MarketRegimeClassifier {
    fun classify(
        candles: List<Candle>,
        config: MarketRegimeConfig = MarketRegimeConfig()
    ): MarketRegimeAssessment {
        val configError = config.validationError()
        if (configError != null) return unavailable(candles.lastOrNull()?.timestampMillis ?: 0L, candles.size, configError)
        if (candles.any { !it.isValid() } ||
            candles.zipWithNext().any { (a, b) -> b.timestampMillis <= a.timestampMillis }
        ) return unavailable(candles.lastOrNull()?.timestampMillis ?: 0L, candles.size,
            "کندل‌ها نامعتبر یا از نظر زمانی نامرتب‌اند.")

        // Baseline windows are rolling and overlap. Include the target window plus
        // enough prior candles to construct the requested number of prior windows.
        val required = 2 * config.windowSize + config.volatilityBaselineWindows - 1
        if (candles.size < required) return unavailable(candles.lastOrNull()?.timestampMillis ?: 0L,
            candles.size, "برای طبقه‌بندی به حداقل $required کندل بسته‌شده نیاز است.")

        val windowStart = candles.size - config.windowSize
        val window = candles.subList(windowStart, candles.size)
        val returnsPath = window.zipWithNext { a, b -> b.close - a.close }
        val netMove = abs(window.last().close - window.first().close)
        val pathLength = returnsPath.sumOf { abs(it) }
        val efficiency = if (pathLength <= 0.0) 0.0 else (netMove / pathLength).coerceIn(0.0, 1.0)

        val windowAtr = meanTrueRange(window)
        // Baseline uses only windows ending strictly before the classified window.
        val baselineValues = (0 until config.volatilityBaselineWindows).map { offset ->
            val endExclusive = windowStart - offset
            val start = endExclusive - config.windowSize
            meanTrueRange(candles.subList(start, endExclusive))
        }
        val baselineAtr = median(baselineValues)
        if (windowAtr == null || baselineAtr == null || baselineAtr <= 0.0) {
            return unavailable(candles.last().timestampMillis, candles.size,
                "مبنای نوسان برای این پنجره قابل محاسبه نیست.")
        }
        val ratio = windowAtr / baselineAtr
        val labels = linkedSetOf<RegimeFeatureLabel>()
        if (efficiency >= config.trendEfficiencyThreshold) labels += RegimeFeatureLabel.TRENDING
        else if (efficiency <= config.rangeEfficiencyThreshold) labels += RegimeFeatureLabel.RANGING
        if (ratio >= config.highVolatilityRatio) labels += RegimeFeatureLabel.HIGH_VOLATILITY
        else if (ratio <= config.lowVolatilityRatio) labels += RegimeFeatureLabel.LOW_VOLATILITY
        if (labels.isEmpty()) labels += RegimeFeatureLabel.UNCLASSIFIED

        return MarketRegimeAssessment(
            asOfMillis = candles.last().timestampMillis,
            labels = labels,
            directionalEfficiency = efficiency,
            windowAtr = windowAtr,
            baselineAtr = baselineAtr,
            volatilityRatio = ratio,
            sampleCount = required,
            warnings = listOf(
                "برچسب‌ها چندگانه و مبتنی بر آستانه‌های قطعی‌اند؛ مدل آموزش‌دیده یا احتمال کالیبره‌شده نیستند.",
                "این نسخه فقط از کندل‌های موجود تا زمان ارزیابی استفاده می‌کند."
            )
        )
    }

    private fun meanTrueRange(candles: List<Candle>): Double? {
        if (candles.size < 2) return null
        val ranges = candles.drop(1).mapIndexed { index, candle ->
            val previousClose = candles[index].close
            maxOf(candle.high - candle.low, abs(candle.high - previousClose), abs(candle.low - previousClose))
        }
        return ranges.takeIf { values -> values.isNotEmpty() && values.all { it.isFinite() } }?.average()
    }

    private fun median(values: List<Double?>): Double? {
        if (values.isEmpty() || values.any { it == null || !it.isFinite() }) return null
        val sorted = values.filterNotNull().sorted()
        val middle = sorted.size / 2
        return if (sorted.size % 2 == 0) (sorted[middle - 1] + sorted[middle]) / 2.0 else sorted[middle]
    }

    private fun unavailable(timestamp: Long, count: Int, reason: String) = MarketRegimeAssessment(
        asOfMillis = timestamp,
        labels = setOf(RegimeFeatureLabel.UNCLASSIFIED),
        directionalEfficiency = null,
        windowAtr = null,
        baselineAtr = null,
        volatilityRatio = null,
        sampleCount = count,
        warnings = listOf(reason)
    )
}
