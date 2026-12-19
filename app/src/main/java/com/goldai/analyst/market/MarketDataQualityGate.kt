package com.goldai.analyst.market

import com.goldai.analyst.analysis.Candle

/**
 * Conservative input-quality gate for educational analysis.
 *
 * It never creates or repairs market data. Callers must pass candles from a
 * provider adapter and should exclude the currently-forming candle.
 */
enum class MarketDataQualityStatus { READY, WARNING, BLOCKED }

data class MarketDataQualityResult(
    val status: MarketDataQualityStatus,
    val candleCount: Int,
    val latestCandleAtMillis: Long?,
    val reasons: List<String>
) {
    val canAnalyze: Boolean get() = status != MarketDataQualityStatus.BLOCKED
}

object MarketDataQualityGate {
    fun evaluate(
        candles: List<Candle>,
        timeframe: Timeframe,
        nowMillis: Long,
        minimumCandles: Int = 50,
        maxLatestCandleAgeMillis: Long = timeframe.durationMillis * 2
    ): MarketDataQualityResult {
        val reasons = mutableListOf<String>()
        if (nowMillis < 0L || minimumCandles <= 0 || maxLatestCandleAgeMillis < 0L) {
            return blocked(candles.size, null, "پارامترهای ارزیابی کیفیت داده نامعتبرند.")
        }
        if (candles.isEmpty()) {
            return blocked(0, null, "هیچ کندلی دریافت نشده است.")
        }
        val invalidIndex = candles.indexOfFirst { !it.isValid() }
        if (invalidIndex >= 0) {
            return blocked(candles.size, null, "کندل شماره ${invalidIndex + 1} نامعتبر است.")
        }
        if (candles.zipWithNext().any { (a, b) -> b.timestampMillis <= a.timestampMillis }) {
            return blocked(candles.size, candles.last().timestampMillis, "ترتیب زمانی کندل‌ها معتبر نیست.")
        }

        val latest = candles.last().timestampMillis
        if (latest > nowMillis) {
            return blocked(candles.size, latest, "زمان آخرین کندل در آینده قرار دارد.")
        }
        val age = nowMillis - latest
        if (age > maxLatestCandleAgeMillis) {
            return blocked(candles.size, latest, "آخرین کندل قدیمی است؛ تحلیل متوقف شد.")
        }
        if (age > timeframe.durationMillis) {
            reasons += "تازگی داده کمتر از حالت مطلوب است."
        }
        if (candles.size < minimumCandles) {
            reasons += "تعداد کندل‌ها برای مجموعه کامل اندیکاتورها کافی نیست."
        }

        val gaps = candles.zipWithNext().count { (a, b) ->
            b.timestampMillis - a.timestampMillis > timeframe.durationMillis * 2
        }
        if (gaps > 0) reasons += "بین برخی کندل‌ها فاصله زمانی غیرمعمول وجود دارد."

        val status = when {
            reasons.isEmpty() -> MarketDataQualityStatus.READY
            else -> MarketDataQualityStatus.WARNING
        }
        return MarketDataQualityResult(status, candles.size, latest, reasons)
    }

    private fun blocked(count: Int, latest: Long?, reason: String) =
        MarketDataQualityResult(MarketDataQualityStatus.BLOCKED, count, latest, listOf(reason))
}
