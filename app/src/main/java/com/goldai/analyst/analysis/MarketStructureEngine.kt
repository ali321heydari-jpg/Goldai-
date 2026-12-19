package com.goldai.analyst.analysis

/**
 * Deterministic market-structure observations from closed OHLC candles.
 * These are descriptive zones, not entry instructions or guaranteed patterns.
 */
data class PriceZone(
    val low: Double,
    val high: Double,
    val kind: ZoneKind,
    val formedAtMillis: Long,
    val source: String
) {
    fun isValid(): Boolean = low.isFinite() && high.isFinite() &&
        low > 0.0 && high >= low && formedAtMillis >= 0L && source.isNotBlank()
}
enum class ZoneKind { SUPPORT, RESISTANCE, BULLISH_FVG, BEARISH_FVG, DEMAND, SUPPLY }
enum class StructureBreak { BULLISH_BOS, BEARISH_BOS, NONE }

data class MarketStructureSnapshot(
    val swingHighs: List<PriceZone>,
    val swingLows: List<PriceZone>,
    val fairValueGaps: List<PriceZone>,
    val supplyDemandZones: List<PriceZone>,
    val latestBreak: StructureBreak,
    val warnings: List<String>
)

object MarketStructureEngine {
    fun analyze(candles: List<Candle>, pivotStrength: Int = 2): MarketStructureSnapshot {
        require(pivotStrength >= 1)
        if (candles.size < pivotStrength * 2 + 3 ||
            candles.any { !it.isValid() } ||
            candles.zipWithNext().any { (a, b) -> b.timestampMillis <= a.timestampMillis }
        ) {
            return MarketStructureSnapshot(emptyList(), emptyList(), emptyList(), emptyList(),
                StructureBreak.NONE, listOf("برای تحلیل ساختار بازار، کندل‌های معتبر و مرتب کافی نیستند."))
        }

        val confirmed = candles.dropLast(pivotStrength)
        val highs = mutableListOf<PriceZone>()
        val lows = mutableListOf<PriceZone>()
        for (i in pivotStrength until candles.size - pivotStrength) {
            val current = candles[i]
            val left = candles.subList(i - pivotStrength, i)
            val right = candles.subList(i + 1, i + pivotStrength + 1)
            // A pivot is only knowable after the right-side confirmation candles close.
            // Use that confirmation timestamp as its lifecycle start to avoid look-ahead.
            val confirmedAtMillis = candles[i + pivotStrength].timestampMillis
            if (left.all { current.high > it.high } && right.all { current.high >= it.high }) {
                highs += PriceZone(current.high, current.high, ZoneKind.RESISTANCE, confirmedAtMillis, "pivot-high-confirmed")
            }
            if (left.all { current.low < it.low } && right.all { current.low <= it.low }) {
                lows += PriceZone(current.low, current.low, ZoneKind.SUPPORT, confirmedAtMillis, "pivot-low-confirmed")
            }
        }

        val lastClose = candles.last().close
        val lastHigh = highs.lastOrNull { it.formedAtMillis < candles.last().timestampMillis }?.high
        val lastLow = lows.lastOrNull { it.formedAtMillis < candles.last().timestampMillis }?.low
        val latestBreak = when {
            lastHigh != null && lastClose > lastHigh -> StructureBreak.BULLISH_BOS
            lastLow != null && lastClose < lastLow -> StructureBreak.BEARISH_BOS
            else -> StructureBreak.NONE
        }

        val gaps = mutableListOf<PriceZone>()
        for (i in 2 until candles.size) {
            val first = candles[i - 2]
            val third = candles[i]
            when {
                third.low > first.high -> gaps += PriceZone(first.high, third.low, ZoneKind.BULLISH_FVG, third.timestampMillis, "three-candle-gap")
                third.high < first.low -> gaps += PriceZone(third.high, first.low, ZoneKind.BEARISH_FVG, third.timestampMillis, "three-candle-gap")
            }
        }

        // Heuristic origin candles: last opposite candle before a displacement candle.
        val zones = mutableListOf<PriceZone>()
        for (i in 1 until candles.size) {
            val previous = candles[i - 1]
            val current = candles[i]
            val range = previous.high - previous.low
            if (range <= 0.0) continue
            val displacement = current.close - current.open
            if (displacement > 0.0 && previous.close < previous.open &&
                displacement >= range * 1.5
            ) zones += PriceZone(previous.low, previous.high, ZoneKind.DEMAND, current.timestampMillis, "opposite-candle-displacement-heuristic")
            if (displacement < 0.0 && previous.close > previous.open &&
                -displacement >= range * 1.5
            ) zones += PriceZone(previous.low, previous.high, ZoneKind.SUPPLY, current.timestampMillis, "opposite-candle-displacement-heuristic")
        }

        return MarketStructureSnapshot(
            swingHighs = highs.filter { it.isValid() },
            swingLows = lows.filter { it.isValid() },
            fairValueGaps = gaps.filter { it.isValid() },
            supplyDemandZones = zones.filter { it.isValid() },
            latestBreak = latestBreak,
            warnings = listOf("پیوت‌ها و نواحی عرضه/تقاضا با قواعد تقریبی محاسبه شده‌اند؛ Order Block نهادی یا حجم واقعی معاملات را اثبات نمی‌کنند.")
        )
    }
}
