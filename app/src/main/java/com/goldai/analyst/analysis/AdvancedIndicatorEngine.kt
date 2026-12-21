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
    val macdLine: Double?,
    val macdSignal: Double?,
    val macdHistogram: Double?,
    val stochasticRsiK: Double?,
    val stochasticRsiD: Double?,
    val mfi14: Double?,
    val relativeVolumeRatio: Double?,
    val mixVolumePressure: Double?,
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
            return AdvancedIndicatorSnapshot(null, null, null, null, null, null, null, null, null, null, null, null, vwapAnchorMillis,
                listOf("کندل نامعتبر یا ترتیب زمانی نادرست است؛ اندیکاتورهای تکمیلی محاسبه نشدند."))
        }
        if (candles.isEmpty()) {
            return AdvancedIndicatorSnapshot(null, null, null, null, null, null, null, null, null, null, null, null, vwapAnchorMillis,
                listOf("داده‌ای برای محاسبه اندیکاتورهای تکمیلی وجود ندارد."))
        }

        val adx = adxWilder(candles, period)
        if (adx == null) warnings += "برای ADX$period تاریخچه کافی نیست؛ حداقل ${2 * period} کندل لازم است."

        val vwap = if (vwapAnchorMillis == null) null else anchoredVwap(candles, vwapAnchorMillis)
        if (vwap == null) warnings += "VWAP در دسترس نیست؛ حجم معتبر و مثبت پس از نقطه شروع لازم است."

        val bandwidth = bollingerBandwidth(candles.map { it.close }, bollingerPeriod, bollingerDeviations)
        if (bandwidth == null) warnings += "برای پهنای باند بولینگر حداقل $bollingerPeriod قیمت بسته‌شدن لازم است."

        val obv = onBalanceVolume(candles)
        if (obv == null) warnings += "OBV در دسترس نیست؛ حجم معتبر برای تمام کندل‌های لازم وجود ندارد."
        val macd = macd(candles.map { it.close })
        if (macd == null) warnings += "MACD برای محاسبه به تاریخچه کافی نیاز دارد."
        val stoch = stochasticRsi(candles.map { it.close })
        if (stoch == null) warnings += "Stochastic RSI برای محاسبه به تاریخچه کافی نیاز دارد."
        val mfi = moneyFlowIndex(candles, period)
        if (mfi == null) warnings += "MFI به حجم معتبر و تاریخچه کافی نیاز دارد."
        val relativeVolume = relativeVolumeRatio(candles, period)
        if (relativeVolume == null) warnings += "حجم نسبی به مقادیر حجم کافی نیاز دارد."
        val mixVolume = mixVolumePressure(candles, period)
        if (mixVolume == null) warnings += "MIX Volume به OHLCV معتبر و تاریخچه کافی نیاز دارد."

        return AdvancedIndicatorSnapshot(
            adx, vwap, bandwidth, obv,
            macd?.line, macd?.signal, macd?.histogram,
            stoch?.first, stoch?.second, mfi, relativeVolume, mixVolume,
            vwapAnchorMillis, warnings
        )
    }


    data class MacdSnapshot(val line: Double, val signal: Double, val histogram: Double)

    /** MACD(12,26,9), calculated from the complete supplied close series. */
    fun macd(closes: List<Double>): MacdSnapshot? {
        if (closes.size < 35 || closes.any { !it.isFinite() || it <= 0.0 }) return null
        val alphaFast = 2.0 / 13.0
        val alphaSlow = 2.0 / 27.0
        var fast = closes.first()
        var slow = closes.first()
        val macdValues = mutableListOf<Double>()
        closes.forEachIndexed { index, value ->
            if (index > 0) {
                fast = alphaFast * value + (1.0 - alphaFast) * fast
                slow = alphaSlow * value + (1.0 - alphaSlow) * slow
            }
            if (index >= 25) macdValues += fast - slow
        }
        if (macdValues.size < 9) return null
        val alphaSignal = 2.0 / 10.0
        var signal = macdValues.take(9).average()
        for (value in macdValues.drop(9)) signal = alphaSignal * value + (1.0 - alphaSignal) * signal
        val line = macdValues.last()
        return MacdSnapshot(line, signal, line - signal)
    }

    /** Stochastic RSI(14,14) with simple 3-period K and D smoothing. */
    fun stochasticRsi(closes: List<Double>, rsiPeriod: Int = 14, stochPeriod: Int = 14): Pair<Double, Double>? {
        if (rsiPeriod <= 0 || stochPeriod <= 1 || closes.size < rsiPeriod + stochPeriod + 3 ||
            closes.any { !it.isFinite() || it <= 0.0 }) return null
        val rsiSeries = mutableListOf<Double>()
        for (end in rsiPeriod..closes.lastIndex) {
            val window = closes.subList(0, end + 1)
            val changes = window.zipWithNext { a, b -> b - a }
            var gain = changes.take(rsiPeriod).sumOf { maxOf(it, 0.0) } / rsiPeriod
            var loss = changes.take(rsiPeriod).sumOf { kotlin.math.abs(minOf(it, 0.0)) } / rsiPeriod
            for (change in changes.drop(rsiPeriod)) {
                gain = (gain * (rsiPeriod - 1) + maxOf(change, 0.0)) / rsiPeriod
                loss = (loss * (rsiPeriod - 1) + kotlin.math.abs(minOf(change, 0.0))) / rsiPeriod
            }
            val value = when {
                gain == 0.0 && loss == 0.0 -> 50.0
                loss == 0.0 -> 100.0
                gain == 0.0 -> 0.0
                else -> 100.0 - 100.0 / (1.0 + gain / loss)
            }
            rsiSeries += value
        }
        if (rsiSeries.size < stochPeriod + 2) return null
        val raw = (stochPeriod - 1..rsiSeries.lastIndex).map { end ->
            val window = rsiSeries.subList(end - stochPeriod + 1, end + 1)
            val low = window.minOrNull() ?: return null
            val high = window.maxOrNull() ?: return null
            if (high == low) 50.0 else (rsiSeries[end] - low) / (high - low) * 100.0
        }
        if (raw.size < 3) return null
        val kSeries = raw.indices.mapNotNull { i ->
            if (i < 2) null else raw.subList(i - 2, i + 1).average()
        }
        if (kSeries.size < 3) return null
        return kSeries.last() to kSeries.takeLast(3).average()
    }

    /** Money Flow Index; null volume is never silently treated as zero. */
    fun moneyFlowIndex(candles: List<Candle>, period: Int = 14): Double? {
        if (period <= 0 || candles.size < period + 1 || candles.any { !it.isValid() || it.volume == null } ||
            candles.zipWithNext().any { (a, b) -> b.timestampMillis <= a.timestampMillis }) return null
        var positive = 0.0
        var negative = 0.0
        for (i in candles.size - period until candles.size) {
            val current = candles[i]
            val previous = candles[i - 1]
            val typical = (current.high + current.low + current.close) / 3.0
            val previousTypical = (previous.high + previous.low + previous.close) / 3.0
            val flow = typical * (current.volume ?: return null)
            if (typical > previousTypical) positive += flow
            else if (typical < previousTypical) negative += flow
        }
        return when {
            positive == 0.0 && negative == 0.0 -> 50.0
            negative == 0.0 -> 100.0
            positive == 0.0 -> 0.0
            else -> (100.0 - 100.0 / (1.0 + positive / negative)).takeIf { it.isFinite() }
        }
    }

    /** Current volume divided by the mean of the preceding N bars (current bar excluded). */
    fun relativeVolumeRatio(candles: List<Candle>, period: Int = 20): Double? {
        if (period <= 0 || candles.size < period + 1 || candles.any { !it.isValid() || it.volume == null } ||
            candles.zipWithNext().any { (a, b) -> b.timestampMillis <= a.timestampMillis }) return null
        val baseline = candles.takeLast(period + 1).dropLast(1).map { it.volume ?: return null }.average()
        val current = candles.last().volume ?: return null
        if (baseline <= 0.0) return null
        return (current / baseline).takeIf { it.isFinite() }
    }


    /**
     * MIX Volume Pressure v1: bounded composite of money-flow pressure,
     * normalized OBV change and relative participation. It is descriptive,
     * not a buy/sell signal. Returns null unless all OHLCV inputs are valid.
     */
    fun mixVolumePressure(candles: List<Candle>, period: Int = 14): Double? {
        if (period < 2 || candles.size < period + 2 ||
            candles.any { !it.isValid() || it.volume == null || it.volume!! < 0.0 } ||
            candles.zipWithNext().any { (a, b) -> b.timestampMillis <= a.timestampMillis }) return null
        val mfi = moneyFlowIndex(candles, period) ?: return null
        val volumes = candles.takeLast(period + 1).map { it.volume ?: return null }
        val baseline = volumes.dropLast(1).average()
        if (baseline <= 0.0) return null
        val relative = volumes.last() / baseline
        val participation = (((relative.coerceIn(0.0, 3.0) / 3.0) * 2.0) - 1.0) * 100.0
        val signed = candles.takeLast(period + 1)
        var signedVolume = 0.0
        var totalVolume = 0.0
        for (i in 1 until signed.size) {
            val volume = signed[i].volume ?: return null
            totalVolume += volume
            signedVolume += when {
                signed[i].close > signed[i - 1].close -> volume
                signed[i].close < signed[i - 1].close -> -volume
                else -> 0.0
            }
        }
        if (totalVolume <= 0.0) return null
        val obvPressure = (signedVolume / totalVolume * 100.0).coerceIn(-100.0, 100.0)
        val moneyPressure = ((mfi - 50.0) * 2.0).coerceIn(-100.0, 100.0)
        return (moneyPressure * 0.50 + obvPressure * 0.35 + participation * 0.15)
            .coerceIn(-100.0, 100.0).takeIf { it.isFinite() }
    }

    /** Wilder ADX; requires enough bars to form period DX values after initial DM/TR smoothing. */
    fun adxWilder(candles: List<Candle>, period: Int = 14): Double? {
        if (period <= 0 || candles.size < 2 * period || candles.any { !it.isValid() }) return null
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
