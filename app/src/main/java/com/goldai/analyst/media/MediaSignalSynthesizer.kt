package com.goldai.analyst.media

import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * Pure, Android-free synthesis of ONE informational trading signal (BUY / SELL / WAIT with
 * entry reference, stop-loss and two take-profit estimates) from the structured chart-image
 * assessments returned by the /v1/analyze-image gateway. This is the media counterpart of the
 * §23 candle-path AiConsensusSignal: the same verdict trio, the same "never pick a side on
 * conflict" rule, the same validation invariants — but levels are READ OFF THE PICTURE by the
 * vision providers and are therefore labelled image-derived estimates, never live prices.
 *
 * Deterministic rules (user requirement 2026-12-29: technical analysis with indicators,
 * named strategies, and a buy/sell/wait verdict with SL/TP on live chart, video AND photo):
 *  - Direction: provider trend votes per image; an UP-vs-DOWN split degrades to WAIT with the
 *    conflict recorded (never picks a side). RANGE runs an edge-reversal rule, UNCLEAR waits.
 *  - Strategies (named, regime-based, the canonical set): trend continuation after a pullback,
 *    resistance/support breakout, range-edge mean reversion, otherwise WAIT for structure.
 *  - Levels (BUY): SL = nearest seen support − 0.25% buffer, floored at 0.4% below the
 *    reference, abstention if the nearest support sits more than 4% away; TP1/TP2 = nearest
 *    valid resistances, else 1.5R / 3R fallbacks (R = risk). SELL mirrors exactly.
 *  - Risk gate: TP1 must keep risk-reward ≥ 0.5 or the unit abstains honestly.
 *  - No readable reference price → WAIT; a price is never fabricated.
 *  - Aggregation across images/frames: any BUY-vs-SELL split → WAIT; the actionable direction
 *    must also be the majority of valid units; levels are the median of agreeing units.
 *
 * HARD BOUNDARY UNCHANGED: this object produces analysis text only. It never places orders,
 * never touches /ws/{n}/trading/, never reads or writes an account. Output is informational,
 * educational, always carries the disclaimer, and must be confirmed against live data.
 */
object MediaSignalSynthesizer {

    const val BUFFER_FRACTION: Double = 0.0025
    const val SL_MIN_FRACTION: Double = 0.004
    const val SL_MAX_FRACTION: Double = 0.04
    const val TP_NOISE_FRACTION: Double = 0.005
    const val MIN_RISK_REWARD: Double = 0.5
    const val RANGE_EDGE_FRACTION: Double = 0.25
    const val TP1_R: Double = 1.5
    const val TP2_R: Double = 3.0

    /** Default actionable-majority floor; raised by the self-improvement engine when strategies underperform. */
    const val DEFAULT_AGREEMENT_FLOOR: Double = 0.5

    const val DISCLAIMER =
        "این سیگنال فقط آموزشی و اطلاع‌رسانی است: از روی تصویر برآورد شده، قیمت زنده را اثبات نمی‌کند، " +
            "سفارشی ثبت نمی‌کند و باید پیش از هر تصمیم با دادهٔ زنده، تایم‌فریم بالاتر و مدیریت ریسک تأیید شود."

    val KNOWN_TRENDS: Set<String> = setOf("UP", "DOWN", "RANGE", "UNCLEAR")

    enum class MediaSignalDirection { BUY, SELL, WAIT, UNAVAILABLE }

    /** One parsed chart level read from the image. */
    data class MediaLevel(val label: String, val value: Double, val confidence: Double?)

    /** Result of synthesizing ONE image (or one video frame) from its provider assessments. */
    data class MediaSignalUnitResult(
        val direction: MediaSignalDirection,
        val trendVotes: Map<String, Int>,
        val referencePrice: Double?,
        val stopLoss: Double?,
        val takeProfit1: Double?,
        val takeProfit2: Double?,
        val riskRewardRatio: Double?,
        val strategyLabel: String,
        val levelsBasis: String,
        val evidence: List<String>,
        val conflictingEvidence: List<String>,
        val abstentionReasons: List<String>
    )

    /** Final aggregated signal for the whole run (all images + video frames). */
    data class MediaSignalResult(
        val direction: MediaSignalDirection,
        val strategyLabel: String,
        val referencePrice: Double?,
        val stopLoss: Double?,
        val takeProfit1: Double?,
        val takeProfit2: Double?,
        val riskRewardRatio: Double?,
        val levelsBasis: String,
        val agreementSummary: String,
        val evidence: List<String>,
        val conflictingEvidence: List<String>,
        val abstentionReasons: List<String>,
        val unitCount: Int,
        val actionableCount: Int,
        val disclaimer: String
    ) {
        /** Mirrors the AiConsensusSignal invariants: ordered levels for BUY/SELL, reasons for WAIT. */
        fun validationErrors(): List<String> {
            val errors = mutableListOf<String>()
            if (strategyLabel.isBlank()) errors += "برچسب استراتژی لازم است."
            if (disclaimer.isBlank()) errors += "سلب مسئولیت لازم است."
            when (direction) {
                MediaSignalDirection.BUY -> {
                    val ref = referencePrice
                    val sl = stopLoss
                    val tp1 = takeProfit1
                    val tp2 = takeProfit2
                    if (ref == null || sl == null || tp1 == null || tp2 == null ||
                        !listOf(ref, sl, tp1, tp2).all { it.isFinite() && it > 0 }
                    ) errors += "سناریوی خرید باید مرجع و سطوح TP و SL معتبر داشته باشد."
                    else {
                        if (!(sl < ref)) errors += "سطح ضرر خرید باید پایین‌تر از مرجع باشد."
                        if (!(ref < tp1)) errors += "حد سود اول خرید باید بالاتر از مرجع باشد."
                        if (!(tp1 <= tp2)) errors += "حد سود دوم باید بالای حد سود اول باشد."
                    }
                }
                MediaSignalDirection.SELL -> {
                    val ref = referencePrice
                    val sl = stopLoss
                    val tp1 = takeProfit1
                    val tp2 = takeProfit2
                    if (ref == null || sl == null || tp1 == null || tp2 == null ||
                        !listOf(ref, sl, tp1, tp2).all { it.isFinite() && it > 0 }
                    ) errors += "سناریوی فروش باید مرجع و سطوح TP و SL معتبر داشته باشد."
                    else {
                        if (!(sl > ref)) errors += "سطح ضرر فروش باید بالاتر از مرجع باشد."
                        if (!(ref > tp1)) errors += "حد سود اول فروش باید پایین‌تر از مرجع باشد."
                        if (!(tp1 >= tp2)) errors += "حد سود دوم باید زیر حد سود اول باشد."
                    }
                }
                MediaSignalDirection.WAIT, MediaSignalDirection.UNAVAILABLE -> {
                    if (abstentionReasons.isEmpty()) errors += "انتظار/ناموجود باید دلیل صرف‌نظر داشته باشد."
                }
            }
            return errors
        }
    }

    // ---------- numeric parsing ----------

    private val NUMBER_REGEX = Regex("""\d+(?:\.\d+)?""")

    /**
     * Tolerant price-text parser: Persian/Arabic digits and separators are normalized, then the
     * first number in the string is returned. "2,354.30", "۲٬۳۵۴٫۳۰", "$2354", "حمایت ۲۳۳۸" all work.
     */
    fun parsePriceText(raw: String?): Double? {
        if (raw.isNullOrBlank()) return null
        val normalized = buildString {
            raw.forEach { ch ->
                when (ch) {
                    in '۰'..'۹' -> append(('0' + (ch - '۰')))
                    in '٠'..'٩' -> append(('0' + (ch - '٠')))
                    '٫' -> append('.')
                    '،', '٬', ',' -> { /* thousands separator: dropped */ }
                    else -> append(ch)
                }
            }
        }
        val match = NUMBER_REGEX.find(normalized) ?: return null
        return match.value.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 }
    }

    private fun median(values: List<Double>): Double? {
        if (values.isEmpty()) return null
        val sorted = values.sorted()
        return if (sorted.size % 2 == 1) sorted[sorted.size / 2]
        else (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2.0
    }

    /** ASCII digits → Persian digits inside user-facing reason/evidence strings. */
    fun persianDigits(value: String): String = buildString {
        value.forEach { ch -> append(if (ch in '0'..'9') ('۰' + (ch - '0')) else ch) }
    }

    // ---------- unit synthesis (one image / one frame) ----------

    /** Extracts parseable levels from one provider assessment. */
    fun extractLevels(assessment: JSONObject): List<MediaLevel> {
        val array = assessment.optJSONArray("possibleLevels") ?: return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            val level = array.optJSONObject(index) ?: return@mapNotNull null
            val label = level.optString("label").trim().takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val value = parsePriceText(level.optString("priceText")) ?: return@mapNotNull null
            val confidence = if (level.has("confidence") && !level.isNull("confidence"))
                level.optDouble("confidence").takeIf { it.isFinite() } else null
            MediaLevel(label, value, confidence)
        }
    }

    /**
     * Synthesizes the verdict for ONE image from all its provider assessments.
     * Never throws on malformed content — malformed providers count as absent votes.
     */
    /** WAIT factory shared by every path — carries the vote map and honest reason lines. */
    private fun waitUnit(
        votes: Map<String, Int>,
        strategy: String,
        reasons: List<String>,
        conflicts: List<String> = emptyList(),
        ref: Double? = null
    ): MediaSignalUnitResult = MediaSignalUnitResult(
        direction = MediaSignalDirection.WAIT, trendVotes = votes, referencePrice = ref,
        stopLoss = null, takeProfit1 = null, takeProfit2 = null, riskRewardRatio = null,
        strategyLabel = strategy, levelsBasis = "بدون سطوح — سیگنال صرف‌نظر شد.",
        evidence = emptyList(), conflictingEvidence = conflicts, abstentionReasons = reasons
    )

    fun synthesizeUnit(assessments: List<JSONObject>): MediaSignalUnitResult {
        val valid = assessments.filter { it.optString("trend") in KNOWN_TRENDS }
        val votes = valid.groupingBy { it.optString("trend") }.eachCount()

        fun wait(
            strategy: String,
            reasons: List<String>,
            conflicts: List<String> = emptyList(),
            ref: Double? = null
        ): MediaSignalUnitResult = waitUnit(votes, strategy, reasons, conflicts, ref)

        if (valid.isEmpty()) return wait("انتظار ساختار واضح‌تر", listOf("هیچ ارزیابی معتبری از منابع دریافت نشد."))

        val refPrices = valid.mapNotNull { parsePriceText(it.optString("visiblePriceText")) }
        val ref = median(refPrices)

        val hasUp = (votes["UP"] ?: 0) > 0
        val hasDown = (votes["DOWN"] ?: 0) > 0
        if (hasUp && hasDown) {
            return wait(
                "انتظار ساختار واضح‌تر",
                listOf("منابع دربارهٔ جهت تصویر هم‌نظر نیستند؛ بر پایهٔ قاعدهٔ تعارض، طرفی انتخاب نمی‌شود."),
                conflicts = listOf("روندهای متضاد دیده شد: UP و DOWN هم‌زمان."),
                ref = ref
            )
        }

        if (ref == null) {
            return wait(
                "انتظار ساختار واضح‌تر",
                listOf("قیمت مرجع در تصویر خوانا نبود؛ بدون قیمت مرجع، سطح ضرر و سود برآورد نمی‌شود.")
            )
        }

        val allLevels = valid.flatMap { extractLevels(it) }.distinctBy { (it.label to it.value) }
        val supports = allLevels.map { it.value }.filter { it < ref - ref * TP_NOISE_FRACTION }
        val resistances = allLevels.map { it.value }.filter { it > ref + ref * TP_NOISE_FRACTION }.sorted()

        val trend = if ((votes["UP"] ?: 0) >= (votes["DOWN"] ?: 0) && (votes["RANGE"] ?: 0) < (votes["UP"] ?: 0))
            "UP"
        else if ((votes["DOWN"] ?: 0) > (votes["RANGE"] ?: 0)) "DOWN"
        else "RANGE"

        val voteSummary = persianDigits(
            votes.entries.sortedByDescending { it.value }
                .joinToString("، ") { "${persianTrend(it.key)}: ${it.value} منبع" }
        )

        return when (trend) {
            "UP" -> directionalUnit(ref, allLevels.map { it.value }, isBuy = true, voteSummary = voteSummary, votes = votes)
            "DOWN" -> directionalUnit(ref, allLevels.map { it.value }, isBuy = false, voteSummary = voteSummary, votes = votes)
            else -> rangeUnit(ref, allLevels.map { it.value }, voteSummary, votes)
        }
    }

    /**
     * Trend continuation / breakout unit. BUY and SELL are exact mirrors: the protective level
     * (SL) sits on the LOSING side of the reference (support for BUY, resistance for SELL) and
     * targets sit on the winning side. Breakout is detected from the raw level list because
     * near-opposing levels are deliberately excluded from the noise-filtered sides.
     */
    private fun directionalUnit(
        ref: Double,
        allLevelValues: List<Double>,
        isBuy: Boolean,
        voteSummary: String,
        votes: Map<String, Int>
    ): MediaSignalUnitResult {
        val supports = allLevelValues.filter { it < ref - ref * TP_NOISE_FRACTION }
        val resistances = allLevelValues.filter { it > ref + ref * TP_NOISE_FRACTION }.sorted()

        val nearOpposing = if (isBuy)
            allLevelValues.filter { it > ref && it < ref * (1 + TP_NOISE_FRACTION) }.minOrNull()
        else
            allLevelValues.filter { it < ref && it > ref * (1 - TP_NOISE_FRACTION) }.maxOrNull()
        val strategy = when {
            isBuy && nearOpposing != null -> "شکست مقاومت در روند صعودی"
            !isBuy && nearOpposing != null -> "شکست حمایت در روند نزولی"
            isBuy -> "ادامهٔ روند صعودی پس از اصلاح"
            else -> "ادامهٔ روند نزولی پس از اصلاح"
        }

        // SL from the protective (losing) side; TP from the target (winning) side.
        val structural: Double? = if (isBuy) supports.maxOrNull() else resistances.minOrNull()
        val stopLoss: Double
        val basis: String
        if (structural == null) {
            stopLoss = if (isBuy) ref * (1 - 0.01) else ref * (1 + 0.01)
            basis = "حمایت/مقاومت نزدیک دیده نشد؛ حد ضرر پیش‌فرض ۱٪ از مرجع."
        } else {
            val buffered = if (isBuy) structural - ref * BUFFER_FRACTION else structural + ref * BUFFER_FRACTION
            val distance = abs(ref - buffered)
            if (distance > ref * SL_MAX_FRACTION) {
                return waitUnit(
                    votes,
                    strategy,
                    listOf(
                        "نزدیک‌ترین " + (if (isBuy) "حمایت" else "مقاومت") +
                            " بیش از ۴٪ از قیمت فاصله دارد؛ حد ضرر نامعقول می‌شد و سیگنال صرف‌نظر کرد."
                    ),
                    ref = ref
                )
            }
            stopLoss = if (distance < ref * SL_MIN_FRACTION)
                (if (isBuy) ref * (1 - SL_MIN_FRACTION) else ref * (1 + SL_MIN_FRACTION))
            else buffered
            basis = "حد ضرر از نزدیک‌ترین " + (if (isBuy) "حمایت" else "مقاومت") +
                " دیده‌شده با بافر ۰٫۲۵٪ (کف فاصلهٔ ۰٫۴٪)."
        }

        val risk = abs(ref - stopLoss)
        val orderedTargets = if (isBuy)
            resistances.filter { it >= ref + risk * 0.1 }
        else
            supports.filter { it <= ref - risk * 0.1 }.sortedDescending()
        val tp1 = orderedTargets.firstOrNull() ?: (if (isBuy) ref + TP1_R * risk else ref - TP1_R * risk)
        val tp2 = orderedTargets.firstOrNull { target ->
            if (isBuy) target >= tp1 + ref * TP_NOISE_FRACTION else target <= tp1 - ref * TP_NOISE_FRACTION
        } ?: (if (isBuy) ref + TP2_R * risk else ref - TP2_R * risk)

        val reward = abs(tp1 - ref)
        val rr = reward / risk
        if (rr < MIN_RISK_REWARD) {
            return waitUnit(
                votes,
                strategy,
                listOf(
                    "نسبت سود به ضرر کاندید فقط " + persianDigits(String.format(java.util.Locale.US, "%.2f", rr)) +
                        " است (کمینهٔ مجاز ۰٫۵)؛ سیگنال صرف‌نظر کرد."
                ),
                ref = ref
            )
        }

        val evidence = listOf(
            "رأی روند منابع: $voteSummary",
            "قیمت مرجع (میانهٔ خوانش‌ها): " + fmt(ref),
            "تعداد سطح خوانده‌شده از تصویر: " + persianDigits((supports.size + resistances.size).toString())
        )

        return MediaSignalUnitResult(
            direction = if (isBuy) MediaSignalDirection.BUY else MediaSignalDirection.SELL,
            trendVotes = votes,
            referencePrice = ref, stopLoss = stopLoss, takeProfit1 = tp1, takeProfit2 = tp2,
            riskRewardRatio = rr, strategyLabel = strategy,
            levelsBasis = basis + " سودها از مقاومت‌های دیده‌شده؛ در نبودشان ضریب R (۱٫۵ و ۳).",
            evidence = evidence, conflictingEvidence = emptyList(), abstentionReasons = emptyList()
        )
    }

    /** Range-edge mean reversion unit: act only within the edge band, wait in the middle. */
    private fun rangeUnit(
        ref: Double,
        levels: List<Double>,
        voteSummary: String,
        votes: Map<String, Int>
    ): MediaSignalUnitResult {
        val top = levels.maxOrNull()
        val bottom = levels.minOrNull()
        if (top == null || bottom == null || top <= bottom) {
            return waitUnit(votes, "انتظار ساختار واضح‌تر", listOf("سطوح کافی برای تشخیص محدوده دیده نشد."), ref = ref)
        }
        val height = top - bottom
        val strategyTop = "برگشت از سقف محدوده (برگشت میانگین)"
        val strategyBottom = "برگشت از کف محدوده (برگشت میانگین)"

        val atTop = ref >= top - RANGE_EDGE_FRACTION * height
        val atBottom = ref <= bottom + RANGE_EDGE_FRACTION * height
        if (!atTop && !atBottom) {
            return waitUnit(
                votes,
                "انتظار در میانهٔ محدوده",
                listOf("قیمت در میانهٔ محدوده است؛ ورود در میانه، برتری آماری ندارد — لبه یا شکست منتظر می‌مانیم."),
                ref = ref
            )
        }

        val isBuy = atBottom
        val strategy = if (isBuy) strategyBottom else strategyTop
        // SL sits just beyond the near edge with the 0.25% buffer, widened to the 0.4% floor
        // when the edge is too close (BUY: below ref → min; SELL: above ref → max).
        val stopLoss = if (isBuy) min(bottom - ref * BUFFER_FRACTION, ref * (1 - SL_MIN_FRACTION))
        else max(top + ref * BUFFER_FRACTION, ref * (1 + SL_MIN_FRACTION))
        // Targets point INTO and ACROSS the range: TP1 at the inner edge band, TP2 at the far edge.
        val tp1 = if (isBuy) bottom + RANGE_EDGE_FRACTION * height else top - RANGE_EDGE_FRACTION * height
        val tp2 = if (isBuy) top else bottom
        val risk = abs(ref - stopLoss)
        val reward = abs(tp1 - ref)
        if (risk <= 0 || reward / risk < MIN_RISK_REWARD) {
            return waitUnit(
                votes,
                strategy,
                listOf("لبهٔ محدوده نزدیک است و نسبت سود به ضرر کاندید کمتر از ۰٫۵ شد؛ صرف‌نظر."),
                ref = ref
            )
        }

        val evidence = listOf(
            "رأی روند منابع: $voteSummary",
            "قیمت مرجع (میانهٔ خوانش‌ها): " + fmt(ref),
            "کف محدوده: " + fmt(bottom) + " — سقف محدوده: " + fmt(top)
        )
        return MediaSignalUnitResult(
            direction = if (isBuy) MediaSignalDirection.BUY else MediaSignalDirection.SELL,
            trendVotes = votes,
            referencePrice = ref, stopLoss = stopLoss, takeProfit1 = tp1, takeProfit2 = tp2,
            riskRewardRatio = reward / risk, strategyLabel = strategy,
            levelsBasis = "حد ضرر پشت لبهٔ محدوده با بافر ۰٫۲۵٪؛ سودها به سمت لبهٔ مقابل محدوده.",
            evidence = evidence, conflictingEvidence = emptyList(), abstentionReasons = emptyList()
        )
    }

    // ---------- aggregation across images / frames ----------

    /**
     * Aggregates per-unit results into ONE final signal. Any BUY-vs-SELL split across units
     * degrades to WAIT (never picks a side); the actionable direction must also be the majority
     * of valid units under [agreementFloor] (raised by the self-improvement engine after weak
     * outcomes); levels are the median of the agreeing units.
     */
    fun aggregate(
        units: List<MediaSignalUnitResult>,
        agreementFloor: Double = DEFAULT_AGREEMENT_FLOOR
    ): MediaSignalResult {
        val valid = units.filter { it.direction != MediaSignalDirection.UNAVAILABLE }
        val buys = valid.filter { it.direction == MediaSignalDirection.BUY }
        val sells = valid.filter { it.direction == MediaSignalDirection.SELL }
        val waits = valid.filter { it.direction == MediaSignalDirection.WAIT }

        val unitEvidence = units.mapIndexed { index, unit ->
            sourceLabel(index) + ": " + persianDirection(unit.direction) +
                (unit.referencePrice?.let { " — مرجع " + fmt(it) } ?: "")
        }

        fun finalWait(
            strategy: String,
            reasons: List<String>,
            conflicts: List<String> = emptyList()
        ): MediaSignalResult = MediaSignalResult(
            direction = MediaSignalDirection.WAIT, strategyLabel = strategy,
            referencePrice = median(valid.mapNotNull { it.referencePrice }),
            stopLoss = null, takeProfit1 = null, takeProfit2 = null, riskRewardRatio = null,
            levelsBasis = "بدون سطوح — سیگنال صرف‌نظر شد.",
            agreementSummary = persianDigits(
                "خرید: ${buys.size} — فروش: ${sells.size} — انتظار: ${waits.size} از ${units.size} منبع"
            ),
            evidence = unitEvidence, conflictingEvidence = conflicts,
            abstentionReasons = (reasons + waits.flatMap { it.abstentionReasons }).distinct().take(6),
            unitCount = units.size, actionableCount = buys.size + sells.size, disclaimer = DISCLAIMER
        )

        if (valid.isEmpty()) {
            return finalWait("انتظار ساختار واضح‌تر", listOf("هیچ منبع معتبری برای جمع‌بندی پاسخ نداد."))
        }
        if (buys.isNotEmpty() && sells.isNotEmpty()) {
            return finalWait(
                "انتظار ساختار واضح‌تر",
                listOf("تصاویر/فریم‌ها هم‌جهت نیستند؛ بر پایهٔ قاعدهٔ تعارض، طرفی انتخاب نمی‌شود."),
                conflicts = listOf("خرید از ${buys.size} منبع و فروش از ${sells.size} منبع — تعارض.")
            )
        }
        val actionable = buys + sells
        if (actionable.isEmpty()) {
            return finalWait("انتظار ساختار واضح‌تر", emptyList())
        }
        val floor = agreementFloor.coerceIn(DEFAULT_AGREEMENT_FLOOR, 0.9)
        if (actionable.size < ceil(valid.size * floor)) {
            return finalWait(
                "انتظار ساختار واضح‌تر",
                listOf(
                    persianDigits("فقط ${actionable.size} از ${valid.size} منبع شرایط اقدام داد؛ هم‌خوانی برای سیگنال کافی نیست.")
                )
            )
        }

        val direction = actionable.first().direction
        val ref = median(actionable.mapNotNull { it.referencePrice })
        val sl = median(actionable.mapNotNull { it.stopLoss })
        val tp1 = median(actionable.mapNotNull { it.takeProfit1 })
        val tp2 = median(actionable.mapNotNull { it.takeProfit2 })
        val rr = if (ref != null && sl != null && tp1 != null && riskOf(direction, ref, sl) > 0)
            abs(tp1 - ref) / riskOf(direction, ref, sl) else null
        val strategy = actionable.groupingBy { it.strategyLabel }.eachCount()
            .maxWithOrNull(compareBy({ it.value }, { it.key }))?.key ?: "انتظار ساختار واضح‌تر"

        val result = MediaSignalResult(
            direction = direction,
            strategyLabel = strategy,
            referencePrice = ref, stopLoss = sl, takeProfit1 = tp1, takeProfit2 = tp2,
            riskRewardRatio = rr,
            levelsBasis = actionable.map { it.levelsBasis }.distinct().joinToString(" "),
            agreementSummary = persianDirection(direction) + " " + persianDigits(
                "با هم‌خوانی ${actionable.size} از ${valid.size} منبع (انتظار: ${waits.size})"
            ),
            evidence = (unitEvidence + actionable.flatMap { it.evidence }).distinct().take(10),
            conflictingEvidence = emptyList(), abstentionReasons = emptyList(),
            unitCount = units.size, actionableCount = actionable.size, disclaimer = DISCLAIMER
        )
        val errors = result.validationErrors()
        if (errors.isNotEmpty()) {
            return finalWait(
                "انتظار ساختار واضح‌تر",
                listOf("جمع‌بندی سطوح نامعتبر شد: " + errors.joinToString(" ")) + waits.flatMap { it.abstentionReasons }
            )
        }
        return result
    }

    private fun riskOf(direction: MediaSignalDirection, ref: Double, sl: Double): Double =
        if (direction == MediaSignalDirection.BUY) ref - sl else sl - ref

    // ---------- labels ----------

    fun persianTrend(code: String): String = when (code) {
        "UP" -> "صعودی"; "DOWN" -> "نزولی"; "RANGE" -> "رنج"; else -> "نامشخص"
    }

    fun persianDirection(direction: MediaSignalDirection): String = when (direction) {
        MediaSignalDirection.BUY -> "خرید"
        MediaSignalDirection.SELL -> "فروش"
        MediaSignalDirection.WAIT -> "انتظار"
        MediaSignalDirection.UNAVAILABLE -> "ناموجود"
    }

    fun sourceLabel(index: Int): String = "تصویر/فریم " + (index + 1)

    private fun fmt(value: Double): String =
        String.format(java.util.Locale.US, "%.2f", value)
}
