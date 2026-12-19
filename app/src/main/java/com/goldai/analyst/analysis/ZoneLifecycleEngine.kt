package com.goldai.analyst.analysis

/** Lifecycle state for an algorithmically detected price zone. */
enum class ZoneLifecycleStatus { FRESH, TESTED, INVALIDATED }

data class ZoneLifecycleSnapshot(
    val zone: PriceZone,
    val status: ZoneLifecycleStatus,
    val touchCount: Int,
    val firstTouchAtMillis: Long?,
    val lastTouchAtMillis: Long?,
    val invalidatedAtMillis: Long?,
    val warnings: List<String>
) {
    fun isValid(): Boolean = zone.isValid() && touchCount >= 0 &&
        (firstTouchAtMillis == null || firstTouchAtMillis >= zone.formedAtMillis) &&
        (lastTouchAtMillis == null || lastTouchAtMillis >= (firstTouchAtMillis ?: zone.formedAtMillis)) &&
        (invalidatedAtMillis == null || invalidatedAtMillis >= zone.formedAtMillis) &&
        (status == ZoneLifecycleStatus.INVALIDATED) == (invalidatedAtMillis != null)
}

/**
 * Replays candles strictly after a zone's formation time.
 * This is a descriptive heuristic, not evidence of institutional orders or future reaction.
 */
object ZoneLifecycleEngine {
    fun evaluate(zone: PriceZone, candles: List<Candle>): ZoneLifecycleSnapshot {
        require(zone.isValid()) { "Zone must be valid." }
        if (candles.any { !it.isValid() } ||
            candles.zipWithNext().any { (a, b) -> b.timestampMillis <= a.timestampMillis }
        ) {
            return ZoneLifecycleSnapshot(
                zone, ZoneLifecycleStatus.FRESH, 0, null, null, null,
                listOf("کندل نامعتبر یا ترتیب زمانی نادرست است؛ چرخه عمر ناحیه محاسبه نشد.")
            )
        }

        var touches = 0
        var firstTouch: Long? = null
        var lastTouch: Long? = null
        var invalidatedAt: Long? = null

        for (candle in candles) {
            // The formation candle and all earlier candles are excluded.
            if (candle.timestampMillis <= zone.formedAtMillis) continue
            val overlaps = candle.high >= zone.low && candle.low <= zone.high
            if (overlaps) {
                touches += 1
                if (firstTouch == null) firstTouch = candle.timestampMillis
                lastTouch = candle.timestampMillis
            }

            val invalidated = when (zone.kind) {
                ZoneKind.SUPPORT, ZoneKind.DEMAND, ZoneKind.BULLISH_FVG ->
                    candle.close < zone.low
                ZoneKind.RESISTANCE, ZoneKind.SUPPLY, ZoneKind.BEARISH_FVG ->
                    candle.close > zone.high
            }
            if (invalidated) {
                invalidatedAt = candle.timestampMillis
                break
            }
        }

        val status = when {
            invalidatedAt != null -> ZoneLifecycleStatus.INVALIDATED
            touches > 0 -> ZoneLifecycleStatus.TESTED
            else -> ZoneLifecycleStatus.FRESH
        }
        return ZoneLifecycleSnapshot(
            zone, status, touches, firstTouch, lastTouch, invalidatedAt,
            listOf("تعداد برخورد و ابطال بر اساس OHLC کندل‌ها تخمین زده می‌شود؛ ترتیب رخدادهای درون کندل و سفارش‌های واقعی مشخص نیست.")
        )
    }
}
