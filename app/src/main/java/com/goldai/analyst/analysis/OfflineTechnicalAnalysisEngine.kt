package com.goldai.analyst.analysis

import com.goldai.analyst.market.Timeframe

enum class OfflineAnalysisStatus { AVAILABLE, INSUFFICIENT_HISTORY, INVALID_DATA, STALE_DATA }
enum class OfflineDirectionalBias { BULLISH, BEARISH, NEUTRAL }

/** Local-only descriptive analysis. Input must contain CLOSED candles only. */
data class OfflineAnalysisResult(
    val status: OfflineAnalysisStatus,
    val bias: OfflineDirectionalBias,
    val score: Int,
    val ruleStrength: Double,
    val latestClose: Double?,
    val ema20: Double?,
    val ema50: Double?,
    val rsi14: Double?,
    val atr14: Double?,
    val latestBreak: StructureBreak,
    val nearestSupport: Double?,
    val nearestResistance: Double?,
    val dataAsOfMillis: Long?,
    val evidence: List<String>,
    val warnings: List<String>
) {
    val isAvailable: Boolean get() = status == OfflineAnalysisStatus.AVAILABLE
}

/**
 * No network, AI-provider, or API-key dependency. The caller supplies locally stored candles.
 * This engine produces directional context, never an order or a promise of future price movement.
 */
object OfflineTechnicalAnalysisEngine {
    const val MIN_CANDLES = 50
    const val DEFAULT_MAX_DATA_AGE_MILLIS = 15 * 60_000L

    fun analyze(
        closedCandles: List<Candle>,
        timeframe: Timeframe,
        nowMillis: Long,
        dataAsOfMillis: Long,
        maxDataAgeMillis: Long = DEFAULT_MAX_DATA_AGE_MILLIS
    ): OfflineAnalysisResult {
        fun unavailable(status: OfflineAnalysisStatus, warning: String) = OfflineAnalysisResult(
            status, OfflineDirectionalBias.NEUTRAL, 0, 0.0, null, null, null, null, null,
            StructureBreak.NONE, null, null, dataAsOfMillis, emptyList(), listOf(warning)
        )

        if (nowMillis < 0L || dataAsOfMillis < 0L || maxDataAgeMillis < 0L ||
            dataAsOfMillis > nowMillis
        ) return unavailable(OfflineAnalysisStatus.INVALID_DATA, "زمان داده یا تنظیم تازگی معتبر نیست.")

        if (closedCandles.size < MIN_CANDLES) {
            return unavailable(
                OfflineAnalysisStatus.INSUFFICIENT_HISTORY,
                "حداقل $MIN_CANDLES کندل بسته‌شده لازم است؛ داده فعلی ${closedCandles.size} کندل است."
            )
        }
        if (closedCandles.any { !it.isValid() } ||
            closedCandles.zipWithNext().any { (a, b) -> b.timestampMillis <= a.timestampMillis } ||
            closedCandles.last().timestampMillis > dataAsOfMillis
        ) return unavailable(OfflineAnalysisStatus.INVALID_DATA, "کندل‌ها نامعتبر، نامرتب یا جدیدتر از زمان ثبت داده‌اند.")

        if (nowMillis - dataAsOfMillis > maxDataAgeMillis) {
            return unavailable(OfflineAnalysisStatus.STALE_DATA, "آخرین داده ذخیره‌شده برای تایم‌فریم ${timeframe.displayName} قدیمی است؛ تحلیل جهت‌دار متوقف شد.")
        }

        val indicators = IndicatorEngine.analyze(closedCandles)
        if (!indicators.isSufficient) {
            return unavailable(OfflineAnalysisStatus.INSUFFICIENT_HISTORY, indicators.warnings.joinToString(" "))
        }

        val close = closedCandles.last().close
        val ema20 = indicators.ema20!!
        val ema50 = indicators.ema50!!
        val rsi = indicators.rsi14!!
        val atr = indicators.atr14!!
        val structure = MarketStructureEngine.analyze(closedCandles)
        var score = 0
        val evidence = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        when {
            close > ema20 && ema20 > ema50 -> { score += 2; evidence += "روند صعودی: قیمت بالای EMA20 و EMA20 بالای EMA50 است." }
            close < ema20 && ema20 < ema50 -> { score -= 2; evidence += "روند نزولی: قیمت زیر EMA20 و EMA20 زیر EMA50 است." }
            else -> evidence += "چیدمان EMA20/EMA50 هم‌جهت نیست؛ بازار می‌تواند خنثی یا در حال اصلاح باشد."
        }
        when {
            rsi >= 55.0 && rsi < 75.0 -> { score += 1; evidence += "مومنتوم RSI14 به نفع خریداران است." }
            rsi <= 45.0 && rsi > 25.0 -> { score -= 1; evidence += "مومنتوم RSI14 به نفع فروشندگان است." }
            rsi >= 75.0 -> { score -= 1; warnings += "RSI در محدوده بسیار بالا است؛ احتمال خستگی حرکت را بررسی کن." }
            rsi <= 25.0 -> { score += 1; warnings += "RSI در محدوده بسیار پایین است؛ احتمال برگشت یا نوسان شدید را بررسی کن." }
            else -> evidence += "RSI14 در محدوده میانی است و برتری روشنی نشان نمی‌دهد."
        }
        when (structure.latestBreak) {
            StructureBreak.BULLISH_BOS -> { score += 2; evidence += "BOS صعودی بر اساس پیوت تأییدشده کندل‌های بسته‌شده شناسایی شد." }
            StructureBreak.BEARISH_BOS -> { score -= 2; evidence += "BOS نزولی بر اساس پیوت تأییدشده کندل‌های بسته‌شده شناسایی شد." }
            StructureBreak.NONE -> evidence += "شکست ساختاری تأییدشده‌ای شناسایی نشد."
        }

        val bias = when {
            score >= 3 -> OfflineDirectionalBias.BULLISH
            score <= -3 -> OfflineDirectionalBias.BEARISH
            else -> OfflineDirectionalBias.NEUTRAL
        }
        val support = structure.swingLows.lastOrNull()?.low
        val resistance = structure.swingHighs.lastOrNull()?.high
        warnings += structure.warnings
        warnings += "این تحلیل محلی و قانون‌محور است؛ خبر، اونس/دلار زنده و داده پس از قطع اینترنت در آن وجود ندارد."
        warnings += "پیوت، BOS و سطوح حمایت/مقاومت تقریبی‌اند؛ این خروجی دستور خرید/فروش یا نقطه ورود نیست."
        warnings += "قدرت قواعد (Rule Strength) فقط شدت امتیازدهی داخلی است؛ احتمال آماری موفقیت یا نرخ برد نیست و با بک‌تست کالیبره نشده است."
        val ruleStrength = when (kotlin.math.abs(score)) {
            0, 1 -> 0.35
            2 -> 0.45
            3 -> 0.60
            4 -> 0.68
            else -> 0.75
        }
        return OfflineAnalysisResult(
            OfflineAnalysisStatus.AVAILABLE, bias, score, ruleStrength, close, ema20, ema50,
            rsi, atr, structure.latestBreak, support, resistance, dataAsOfMillis,
            evidence, warnings
        )
    }
}
