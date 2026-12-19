package com.goldai.analyst.analysis

/**
 * Explicit, reproducible educational trade-plan scenarios for replay/backtesting.
 * These are NOT orders or personal trading recommendations. A setup is emitted only
 * when closed-candle evidence, freshness, invalidation and reward/risk checks pass.
 */
enum class ScenarioSide { BUY, SELL, NONE }
enum class ScenarioStatus { READY_FOR_REVIEW, WAIT_FOR_TRIGGER, NO_VALID_SETUP, INVALID_INPUT }
enum class TargetKind { STRUCTURE, R_MULTIPLE }

data class PriceRange(val low: Double, val high: Double) {
    fun isValid(): Boolean = low.isFinite() && high.isFinite() && low > 0.0 && high >= low
}

data class EducationalTradeScenario(
    val status: ScenarioStatus,
    val side: ScenarioSide,
    val entryZone: PriceRange?,
    val stopLoss: Double?,
    val takeProfit1: Double?,
    val takeProfit2: Double?,
    val riskPerUnit: Double?,
    val rewardRisk1: Double?,
    val rewardRisk2: Double?,
    val invalidation: String,
    val trigger: String,
    val rationale: List<String>,
    val warnings: List<String>
)

object EducationalScenarioEngine {
    fun build(
        analysis: OfflineAnalysisResult,
        minimumRewardRisk: Double = 1.5,
        entryAtrFraction: Double = 0.20,
        stopAtrBuffer: Double = 0.25
    ): EducationalTradeScenario {
        fun none(status: ScenarioStatus, message: String) = EducationalTradeScenario(
            status, ScenarioSide.NONE, null, null, null, null, null, null, null,
            message, "تا زمان تشکیل ستاپ معتبر، منتظر بمان.", emptyList(), listOf(message)
        )
        if (!analysis.isAvailable || analysis.latestClose == null || analysis.atr14 == null ||
            !minimumRewardRisk.isFinite() || minimumRewardRisk < 1.0 ||
            !entryAtrFraction.isFinite() || entryAtrFraction <= 0.0 ||
            !stopAtrBuffer.isFinite() || stopAtrBuffer < 0.0
        ) return none(ScenarioStatus.INVALID_INPUT, "داده یا تنظیمات برای ساخت سناریو معتبر نیست.")

        val close = analysis.latestClose
        val atr = analysis.atr14
        if (atr <= 0.0 || analysis.ruleStrength < 0.60) {
            return none(ScenarioStatus.NO_VALID_SETUP, "قدرت شواهد یا مقدار ATR برای ساخت سناریوی قابل ارزیابی کافی نیست.")
        }
        val side = when (analysis.bias) {
            OfflineDirectionalBias.BULLISH -> ScenarioSide.BUY
            OfflineDirectionalBias.BEARISH -> ScenarioSide.SELL
            OfflineDirectionalBias.NEUTRAL -> ScenarioSide.NONE
        }
        if (side == ScenarioSide.NONE) {
            return none(ScenarioStatus.NO_VALID_SETUP, "شواهد جهت‌دار هم‌سو نیستند؛ ورود خرید یا فروش پیشنهاد نمی‌شود.")
        }

        val support = analysis.nearestSupport
        val resistance = analysis.nearestResistance
        val entryHalfWidth = atr * entryAtrFraction
        val entry = PriceRange(close - entryHalfWidth, close + entryHalfWidth)
        val stop = when (side) {
            ScenarioSide.BUY -> minOf(support?.takeIf { it < entry.low } ?: (entry.low - atr), entry.low - atr * stopAtrBuffer)
            ScenarioSide.SELL -> maxOf(resistance?.takeIf { it > entry.high } ?: (entry.high + atr), entry.high + atr * stopAtrBuffer)
            ScenarioSide.NONE -> return none(ScenarioStatus.NO_VALID_SETUP, "جهت نامشخص است.")
        }
        val representativeEntry = (entry.low + entry.high) / 2.0
        val risk = if (side == ScenarioSide.BUY) representativeEntry - stop else stop - representativeEntry
        if (!risk.isFinite() || risk <= 0.0) {
            return none(ScenarioStatus.NO_VALID_SETUP, "فاصله حد ضرر معتبر نیست.")
        }
        val structuralTarget = when (side) {
            ScenarioSide.BUY -> resistance?.takeIf { it > representativeEntry }
            ScenarioSide.SELL -> support?.takeIf { it < representativeEntry }
            ScenarioSide.NONE -> null
        }
        val direction = if (side == ScenarioSide.BUY) 1.0 else -1.0
        val target1 = structuralTarget?.takeIf { kotlin.math.abs(it - representativeEntry) / risk >= minimumRewardRisk }
            ?: (representativeEntry + direction * risk * minimumRewardRisk)
        val target2 = representativeEntry + direction * risk * maxOf(2.0, minimumRewardRisk + 0.5)
        val rr1 = kotlin.math.abs(target1 - representativeEntry) / risk
        val rr2 = kotlin.math.abs(target2 - representativeEntry) / risk

        val rationale = buildList {
            add(if (side == ScenarioSide.BUY) "جهت زمینه‌ای صعودی است." else "جهت زمینه‌ای نزولی است.")
            add("ناحیه ورود صرفاً محدوده بازبینی پیرامون آخرین قیمت بسته‌شدن است؛ اجرای ورود نیازمند تأیید واکنش قیمت است.")
            add("حد ضرر پشت ناحیه ساختاری/بافر ATR قرار گرفته است.")
            add("اهداف با نسبت بازده به ریسک محاسبه شده‌اند؛ هدف ساختاری فقط در صورت رعایت حداقل نسبت پذیرفته می‌شود.")
        }
        return EducationalTradeScenario(
            ScenarioStatus.WAIT_FOR_TRIGGER, side, entry, stop, target1, target2, risk, rr1, rr2,
            "اگر کندل بسته‌شده در جهت مخالف حد ضرر/ساختار را بشکند، سناریو باطل است؛ پیش از هر بررسی مجدد داده تازه لازم است.",
            "پس از لمس ناحیه ورود، فقط با کندل بسته‌شده تأییدکننده در جهت سناریو قابل بازبینی است؛ لمس محدوده به‌تنهایی ماشه ورود نیست.",
            rationale,
            listOf(
                "سناریوی آموزشی محاسباتی است و سفارش واقعی ثبت نمی‌کند.",
                "هزینه، اسپرد، لغزش قیمت، محدودیت نقدشوندگی و قواعد کارگزاری لحاظ نشده‌اند.",
                "این سناریو از داده محلی استفاده می‌کند و خبر یا قیمت زنده بازارهای مرتبط را نمی‌بیند."
            )
        )
    }
}
