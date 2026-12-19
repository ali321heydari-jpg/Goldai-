package com.goldai.analyst.analysis

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Additional deterministic indicators. All calculations use only the candles
 * supplied by the caller; callers must pass closed candles for historical analysis.
 */
data class AdvancedIndicatorSnapshot(
    val adx14: Double?,
    val anchoredVwap: Double?,
    val bollingerBandwidthPercent: Double?,
    val obv: Double?,
    val vwapAnchorMillis: Long?,
    val warnings: List<String>
)

object AdvancedIndicatorEngine {
    fun analyze(
        candles: List<Candle>,
        vwapAnchorMillis: Long? = candles.firstOrNull()?.timestampMillis,
        period: Int = 14,
        bollingerPeriod: Int = 20,
        bollingerDeviations: Double = 2.0
    ): AdvancedIndicatorSnapshot {
        require(period > 0 && bollingerPeriod > 1)
        require(bollingerDeviations.isFinite() && bollingerDeviations > 0.0)
        val warnings = mutableListOf<String>()
        if (candles.any { !it.isValid() } ||
            candles.zipWithNext().any { (a, b) -> b.timestampMillis <= a.timestampMillis }) {
            return AdvancedIndicatorSnapshot(null, null, null, null, vwapAnchorMillis,
                listOf("کندل نامعتبر یا ترتیب زمانی نادرست است؛ اندیکاتورهای تکمیلی محاسبه نشدند."))
        }
        if (candles.isEmpty()) {
            return AdvancedIndicatorSnapshot(null, null, null, null, vwapAnchorMillis,
                listOf("داده‌ای برای محاسبه اندیکاتورهای تکمیلی وجود ندارد."))
        }

        val adx = adxWilder(candles, period)
        if (adx == null) warnings += "برای ADX$period تاریخچه کافی نیست؛ حداقل ${2 * period + 1} کندل لازم است."

        val vwap = if (vwapAnchorMillis == null) null else anchoredVwap(candles, vwapAnchorMillis)
        if (vwap == null) warnings += "VWAP در دسترس نیست؛ حجم معتبر و مثبت پس از نقطه شروع لازم است."

        val bandwidth = bollingerBandwidth(candles.map { it.close }, bollingerPeriod, bollingerDeviations)
        if (bandwidth == null) warnings += "برای پهنای باند بولینگر حداقل $bollingerPeriod قیمت بسته‌شدن لازم است."

        val obv = onBalanceVolume(candles)
        if (obv == null) warnings += "OBV در دسترس نیست؛ حجم معتبر برای تمام کندل‌های لازم وجود ندارد."

        return AdvancedIndicatorSnapshot(adx, vwap, bandwidth, obv, vwapAnchorMillis, warnings)
    }

    /** Wilder ADX; requires enough bars to form period DX values after initial DM/TR smoothing. */
    fun adxWilder(candles: List<Candle>, period: Int = 14): Double? {
        if (period <= 0 || candles.size < 2 * period + 1 || candles.any { !it.isValid() }) return null
        if (candles.zipWithNext().any { (a, b) -> b.timestampMillis <= a.timestampMillis }) return null

        var trSum = 0.0
        var plusDmSum = 0.0
        var minusDmSum = 0.0
        val dxValues = mutableListOf<Double>()

        for (i in 1 until candles.size) {
            val current = candles[i]
            val previous = candles[i - 1]
            val upMove = current.high - previous.high
            val downMove = previous.low - current.low
            val plusDm = if (upMove > downMove && upMove > 0.0) upMove else 0.0
            val minusDm = if (downMove > upMove && downMove > 0.0) downMove else 0.0
            val tr = maxOf(
                current.high - current.low,
                abs(current.high - previous.close),
                abs(current.low - previous.close)
            )

            if (i <= period) {
                trSum += tr
                plusDmSum += plusDm
                minusDmSum += minusDm
                if (i == period) dxValues += directionalIndex(trSum, plusDmSum, minusDmSum)
            } else {
                trSum = trSum - trSum / period + tr
                plusDmSum = plusDmSum - plusDmSum / period + plusDm
                minusDmSum = minusDmSum - minusDmSum / period + minusDm
                dxValues += directionalIndex(trSum, plusDmSum, minusDmSum)
            }
        }
        if (dxValues.size < period) return null
        var adx = dxValues.take(period).average()
        for (dx in dxValues.drop(period)) adx = ((adx * (period - 1)) + dx) / period
        return adx.takeIf { it.isFinite() }
    }

    private fun directionalIndex(tr: Double, plusDm: Double, minusDm: Double): Double {
        if (tr <= 0.0) return 0.0
        val plusDi = 100.0 * plusDm / tr
        val minusDi = 100.0 * minusDm / tr
        val denominator = plusDi + minusDi
        return if (denominator == 0.0) 0.0 else 100.0 * abs(plusDi - minusDi) / denominator
    }

    /** Explicitly anchored VWAP; no implicit timezone/session reset is assumed. */
    fun anchoredVwap(candles: List<Candle>, anchorTimestampMillis: Long): Double? {
        if (anchorTimestampMillis < 0L || candles.any { !it.isValid() } ||
            candles.zipWithNext().any { (a, b) -> b.timestampMillis <= a.timestampMillis }) return null
        val selected = candles.filter { it.timestampMillis >= anchorTimestampMillis }
        if (selected.isEmpty() || selected.any { it.volume == null }) return null
        var totalVolume = 0.0
        var totalPriceVolume = 0.0
        for (candle in selected) {
            val volume = candle.volume ?: return null
            if (volume <= 0.0) continue
            val typicalPrice = (candle.high + candle.low + candle.close) / 3.0
            totalPriceVolume += typicalPrice * volume
            totalVolume += volume
        }
        if (totalVolume <= 0.0) return null
        return (totalPriceVolume / totalVolume).takeIf { it.isFinite() }
    }

    fun bollingerBandwidth(
        closes: List<Double>,
        period: Int = 20,
        deviations: Double = 2.0
    ): Double? {
        if (period <= 1 || closes.size < period || closes.any { !it.isFinite() || it <= 0.0 } ||
            !deviations.isFinite() || deviations <= 0.0) return null
        val window = closes.takeLast(period)
        val middle = window.average()
        if (middle <= 0.0) return null
        val variance = window.sumOf { (it - middle) * (it - middle) } / period
        val standardDeviation = sqrt(variance)
        val upper = middle + deviations * standardDeviation
        val lower = middle - deviations * standardDeviation
        return ((upper - lower) / middle * 100.0).takeIf { it.isFinite() }
    }

    /** OBV requires an explicit volume value on every candle; null is not treated as zero. */
    fun onBalanceVolume(candles: List<Candle>): Double? {
        if (candles.size < 2 || candles.any { !it.isValid() || it.volume == null } ||
            candles.zipWithNext().any { (a, b) -> b.timestampMillis <= a.timestampMillis }) return null
        var obv = 0.0
        for (i in 1 until candles.size) {
            val volume = candles[i].volume ?: return null
            obv += when {
                candles[i].close > candles[i - 1].close -> volume
                candles[i].close < candles[i - 1].close -> -volume
                else -> 0.0
            }
        }
        return obv.takeIf { it.isFinite() }
    }
}
