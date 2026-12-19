package com.goldai.analyst.analysis

import kotlin.math.abs

/**
 * Deterministic indicator calculations for educational chart analysis.
 * Inputs must be supplied by a trusted data adapter; this class never invents prices.
 */
data class Candle(
    val timestampMillis: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double? = null
) {
    fun isValid(): Boolean =
        timestampMillis >= 0 &&
            open.isFinite() && high.isFinite() && low.isFinite() && close.isFinite() &&
            open > 0.0 && high > 0.0 && low > 0.0 && close > 0.0 &&
            high >= maxOf(open, close, low) &&
            low <= minOf(open, close, high) &&
            (volume == null || (volume.isFinite() && volume >= 0.0))
}

data class IndicatorSnapshot(
    val ema20: Double?,
    val ema50: Double?,
    val rsi14: Double?,
    val atr14: Double?,
    val candleCount: Int,
    val isSufficient: Boolean,
    val warnings: List<String>
)

object IndicatorEngine {
    fun analyze(candles: List<Candle>): IndicatorSnapshot {
        val warnings = mutableListOf<String>()
        if (candles.isEmpty()) {
            return IndicatorSnapshot(null, null, null, null, 0, false, listOf("داده‌ای دریافت نشده است."))
        }

        val invalidIndex = candles.indexOfFirst { !it.isValid() }
        if (invalidIndex >= 0) {
            warnings += "کندل شماره ${invalidIndex + 1} نامعتبر است؛ محاسبه متوقف شد."
            return IndicatorSnapshot(null, null, null, null, candles.size, false, warnings)
        }
        if (candles.zipWithNext().any { (a, b) -> b.timestampMillis <= a.timestampMillis }) {
            warnings += "ترتیب زمانی کندل‌ها معتبر نیست."
            return IndicatorSnapshot(null, null, null, null, candles.size, false, warnings)
        }

        val closes = candles.map { it.close }
        val ema20 = if (closes.size >= 20) ema(closes, 20) else null
        val ema50 = if (closes.size >= 50) ema(closes, 50) else null
        val rsi14 = if (closes.size >= 15) rsiWilder(closes, 14) else null
        val atr14 = if (candles.size >= 15) atrWilder(candles, 14) else null

        if (ema20 == null) warnings += "برای EMA20 حداقل ۲۰ کندل لازم است."
        if (ema50 == null) warnings += "برای EMA50 حداقل ۵۰ کندل لازم است."
        if (rsi14 == null) warnings += "برای RSI14 حداقل ۱۵ قیمت بسته‌شدن لازم است."
        if (atr14 == null) warnings += "برای ATR14 حداقل ۱۵ کندل لازم است."

        return IndicatorSnapshot(
            ema20, ema50, rsi14, atr14, candles.size,
            isSufficient = ema20 != null && ema50 != null && rsi14 != null && atr14 != null,
            warnings = warnings
        )
    }

    fun ema(values: List<Double>, period: Int): Double? {
        if (period <= 0 || values.size < period || values.any { !it.isFinite() }) return null
        val alpha = 2.0 / (period + 1.0)
        // Seed with the first-period simple average, then apply the standard EMA recurrence.
        var current = values.take(period).average()
        for (value in values.drop(period)) {
            current = alpha * value + (1.0 - alpha) * current
        }
        return current
    }

    fun rsiWilder(closes: List<Double>, period: Int = 14): Double? {
        if (period <= 0 || closes.size < period + 1 || closes.any { !it.isFinite() }) return null
        val changes = closes.zipWithNext { a, b -> b - a }
        var averageGain = changes.take(period).sumOf { maxOf(it, 0.0) } / period
        var averageLoss = changes.take(period).sumOf { abs(minOf(it, 0.0)) } / period
        for (change in changes.drop(period)) {
            averageGain = (averageGain * (period - 1) + maxOf(change, 0.0)) / period
            averageLoss = (averageLoss * (period - 1) + abs(minOf(change, 0.0))) / period
        }
        if (averageGain == 0.0 && averageLoss == 0.0) return 50.0
        if (averageLoss == 0.0) return 100.0
        if (averageGain == 0.0) return 0.0
        val rs = averageGain / averageLoss
        return 100.0 - (100.0 / (1.0 + rs))
    }

    fun atrWilder(candles: List<Candle>, period: Int = 14): Double? {
        if (period <= 0 || candles.size < period + 1 || candles.any { !it.isValid() }) return null
        val trueRanges = candles.drop(1).mapIndexed { index, candle ->
            val previousClose = candles[index].close
            maxOf(
                candle.high - candle.low,
                abs(candle.high - previousClose),
                abs(candle.low - previousClose)
            )
        }
        var atr = trueRanges.take(period).average()
        for (tr in trueRanges.drop(period)) {
            atr = (atr * (period - 1) + tr) / period
        }
        return atr
    }
}
