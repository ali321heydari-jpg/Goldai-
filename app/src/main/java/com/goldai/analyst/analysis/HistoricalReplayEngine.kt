package com.goldai.analyst.analysis

/**
 * Deterministic candle-by-candle replay harness.
 * Signals are evaluated after a closed candle; entry is attempted at the next candle open.
 * Stops win ambiguous same-candle stop/target touches. Gap-through exits fill at the opening
 * price (plus adverse slippage), not at the stale stop/target level.
 */
enum class ReplaySide { LONG, SHORT }

data class ReplayPlan(
    val side: ReplaySide,
    val stopLoss: Double,
    val takeProfit: Double,
    val entryZoneLow: Double? = null,
    val entryZoneHigh: Double? = null
) {
    fun isValid(): Boolean {
        val levelsValid = stopLoss.isFinite() && takeProfit.isFinite() &&
            stopLoss > 0.0 && takeProfit > 0.0 &&
            if (side == ReplaySide.LONG) stopLoss < takeProfit else stopLoss > takeProfit
        val hasZone = entryZoneLow != null || entryZoneHigh != null
        return levelsValid && (!hasZone ||
            (entryZoneLow != null && entryZoneHigh != null &&
                entryZoneLow.isFinite() && entryZoneHigh.isFinite() &&
                entryZoneLow > 0.0 && entryZoneHigh >= entryZoneLow))
    }
}

fun interface ReplaySignalProvider {
    /** Receives only candles available at the close of the signal candle. */
    fun signalAfterClose(historyThroughSignalCandle: List<Candle>): ReplayPlan?
}

data class ReplayConfig(
    val initialEquity: Double,
    val quantity: Double = 1.0,
    val feePerUnitPerSide: Double = 0.0,
    val slippagePerUnitPerSide: Double = 0.0
) {
    fun isValid(): Boolean =
        initialEquity.isFinite() && initialEquity > 0.0 &&
            quantity.isFinite() && quantity > 0.0 &&
            feePerUnitPerSide.isFinite() && feePerUnitPerSide >= 0.0 &&
            slippagePerUnitPerSide.isFinite() && slippagePerUnitPerSide >= 0.0
}

data class ReplayTrade(
    val signalTimestampMillis: Long,
    val entryTimestampMillis: Long,
    val exitTimestampMillis: Long,
    val side: ReplaySide,
    val entryPrice: Double,
    val exitPrice: Double,
    val grossPnl: Double,
    val totalCosts: Double,
    val netPnl: Double,
    val exitReason: String
)

data class ReplayMetrics(
    val tradeCount: Int,
    val wins: Int,
    val losses: Int,
    val winRate: Double?,
    val netPnl: Double,
    val endingEquity: Double,
    val maxDrawdown: Double,
    val expectancyPerTrade: Double?,
    val profitFactor: Double?,
    val trades: List<ReplayTrade>,
    val warnings: List<String>
)

enum class ReplayStatus { COMPLETE, INVALID_INPUT, INSUFFICIENT_DATA }
data class ReplayResult(val status: ReplayStatus, val metrics: ReplayMetrics?)

object HistoricalReplayEngine {
    fun run(candles: List<Candle>, config: ReplayConfig, signalProvider: ReplaySignalProvider): ReplayResult {
        fun invalid(status: ReplayStatus, warning: String) = ReplayResult(
            status,
            ReplayMetrics(0, 0, 0, null, 0.0, config.initialEquity.takeIf { it.isFinite() && it > 0.0 } ?: 0.0,
                0.0, null, null, emptyList(), listOf(warning))
        )
        if (!config.isValid()) return invalid(ReplayStatus.INVALID_INPUT, "تنظیمات سرمایه، حجم یا هزینه‌ها معتبر نیست.")
        if (candles.size < 3) return invalid(ReplayStatus.INSUFFICIENT_DATA, "برای بازپخش حداقل سه کندل لازم است.")
        if (candles.any { !it.isValid() } ||
            candles.zipWithNext().any { (a, b) -> b.timestampMillis <= a.timestampMillis }
        ) return invalid(ReplayStatus.INVALID_INPUT, "کندل‌ها نامعتبر یا از نظر زمانی نامرتب‌اند.")

        val trades = mutableListOf<ReplayTrade>()
        var equity = config.initialEquity
        var peakEquity = equity
        var maxDrawdown = 0.0
        var index = 0
        while (index < candles.lastIndex) {
            val signalCandle = candles[index]
            val plan = try {
                signalProvider.signalAfterClose(candles.subList(0, index + 1).toList())
            } catch (_: Exception) {
                return invalid(ReplayStatus.INVALID_INPUT, "ارائه‌دهنده سیگنال هنگام بازپخش خطا داد.")
            }
            if (plan == null) { index++; continue }
            if (!plan.isValid()) return invalid(ReplayStatus.INVALID_INPUT, "سطوح حد ضرر، هدف یا محدوده ورود معتبر نیستند.")

            val entryCandle = candles[index + 1]
            val rawEntry = entryCandle.open
            if (plan.entryZoneLow != null &&
                (rawEntry < plan.entryZoneLow || rawEntry > plan.entryZoneHigh!!)
            ) { index++; continue }

            val slip = config.slippagePerUnitPerSide
            val entry = if (plan.side == ReplaySide.LONG) rawEntry + slip else rawEntry - slip
            val stopAlreadyCrossed = if (plan.side == ReplaySide.LONG) entry <= plan.stopLoss else entry >= plan.stopLoss
            val targetAlreadyCrossed = if (plan.side == ReplaySide.LONG) entry >= plan.takeProfit else entry <= plan.takeProfit
            if (stopAlreadyCrossed || targetAlreadyCrossed) { index++; continue }

            var exitIndex = index + 1
            var rawExit = entryCandle.close
            var reason = "پایان داده"
            while (exitIndex < candles.size) {
                val bar = candles[exitIndex]
                val gapStop = if (plan.side == ReplaySide.LONG) bar.open <= plan.stopLoss else bar.open >= plan.stopLoss
                val gapTarget = if (plan.side == ReplaySide.LONG) bar.open >= plan.takeProfit else bar.open <= plan.takeProfit
                if (gapStop) {
                    rawExit = bar.open
                    reason = "شکاف نامطلوب از حد ضرر؛ خروج با قیمت بازشدن"
                    break
                }
                if (gapTarget) {
                    rawExit = bar.open
                    reason = "شکاف مطلوب از حد هدف؛ خروج با قیمت بازشدن"
                    break
                }
                val stopHit = if (plan.side == ReplaySide.LONG) bar.low <= plan.stopLoss else bar.high >= plan.stopLoss
                val targetHit = if (plan.side == ReplaySide.LONG) bar.high >= plan.takeProfit else bar.low <= plan.takeProfit
                if (stopHit) {
                    rawExit = plan.stopLoss
                    reason = if (targetHit) "حد ضرر و هدف در یک کندل؛ فرض محافظه‌کارانه حد ضرر" else "حد ضرر"
                    break
                }
                if (targetHit) { rawExit = plan.takeProfit; reason = "حد سود"; break }
                exitIndex++
            }
            if (exitIndex >= candles.size) {
                exitIndex = candles.lastIndex
                rawExit = candles.last().close
            }
            val exit = if (plan.side == ReplaySide.LONG) rawExit - slip else rawExit + slip
            val direction = if (plan.side == ReplaySide.LONG) 1.0 else -1.0
            val gross = (exit - entry) * direction * config.quantity
            // Slippage is already reflected in fill prices; only explicit fees belong here.
            val costs = 2.0 * config.feePerUnitPerSide * config.quantity
            val net = gross - costs
            trades += ReplayTrade(signalCandle.timestampMillis, entryCandle.timestampMillis,
                candles[exitIndex].timestampMillis, plan.side, entry, exit, gross, costs, net, reason)
            equity += net
            peakEquity = maxOf(peakEquity, equity)
            if (peakEquity > 0.0) maxDrawdown = maxOf(maxDrawdown, (peakEquity - equity) / peakEquity)
            index = exitIndex + 1
        }

        val wins = trades.count { it.netPnl > 0.0 }
        val losses = trades.count { it.netPnl < 0.0 }
        val grossWins = trades.filter { it.netPnl > 0.0 }.sumOf { it.netPnl }
        val grossLosses = -trades.filter { it.netPnl < 0.0 }.sumOf { it.netPnl }
        val net = trades.sumOf { it.netPnl }
        val warnings = listOf(
            "بازپخش آموزشی است؛ نتیجه به کیفیت و پوشش داده تاریخی وابسته است.",
            "سیگنال پس از بسته‌شدن کندل و ورود در بازشدن کندل بعدی شبیه‌سازی می‌شود؛ محدوده ورود نیز کنترل می‌شود.",
            "در برخورد هم‌زمان حد ضرر و هدف، حد ضرر مقدم است؛ شکاف قیمت با قیمت بازشدن مدل می‌شود.",
            "لغزش فقط در قیمت اجرا اعمال شده و دوباره به هزینه‌ها اضافه نمی‌شود؛ کارمزد فقط از هزینه‌ها کسر می‌شود.",
            "مالیات، نقدشوندگی، funding، partial fills و محدودیت صف سفارش هنوز مدل نشده‌اند.",
            "افت سرمایه بر اساس معاملات بسته‌شده است، نه افت درون‌معامله‌ای؛ ارزیابی خارج از نمونه همچنان ضروری است."
        )
        return ReplayResult(ReplayStatus.COMPLETE, ReplayMetrics(
            trades.size, wins, losses, if (trades.isEmpty()) null else wins.toDouble() / trades.size,
            net, equity, maxDrawdown, if (trades.isEmpty()) null else net / trades.size,
            when { grossLosses > 0.0 -> grossWins / grossLosses; grossWins > 0.0 -> Double.POSITIVE_INFINITY; else -> null },
            trades, warnings
        ))
    }
}
