package com.goldai.analyst.analysis

import com.goldai.analyst.market.Instrument
import com.goldai.analyst.market.Timeframe
import com.goldai.analyst.signal.SignalAvailability
import java.util.UUID

/**
 * Merges the three coordinated opinions — PADRA's own local rule engine and the
 * remote providers (OpenAI, Gemini, PADRA-owned model) relayed by the gateway —
 * into ONE versioned, informational consensus signal with explicit take-profit
 * and stop-loss LEVELS (user requirement, handoff §18.1/§20.2).
 *
 * Hard guarantees (unchanged):
 *  - This output describes evidence; it never places orders and is never sent to
 *    any broker/trading endpoint.
 *  - When the local engine and the remote consensus disagree, the result degrades
 *    to WAIT/UNCERTAIN instead of picking a side (abstention honesty).
 *  - Levels are derived ONLY from the local engine's ATR14 and nearest
 *    support/resistance on closed candles. Remote models never provide prices:
 *    their bias is a vote, not a level source.
 */
data class AiProviderVoteView(
    val provider: AiProviderMode,
    val modelVersion: String,
    val bias: DirectionalBias,
    val confidence: Double,
    val summary: String,
    val limitations: List<String>
)

data class AiConsensusSignal(
    val contractVersion: Int,
    val instrument: Instrument,
    val timeframe: Timeframe,
    val generatedAtMillis: Long,
    val dataAsOfMillis: Long?,
    val availability: SignalAvailability,
    val direction: AnalysisDirection,
    val localBias: DirectionalBias,
    val consensusBias: DirectionalBias?,
    val agreementRatio: Double?,
    val acceptedProviders: List<AiProvider>,
    val votes: List<AiProviderVoteView>,
    val providerFailures: Map<AiProviderMode, String>,
    val referencePrice: Double?,
    val takeProfits: List<Double>,
    val stopLoss: Double?,
    val levelsBasis: String?,
    val rationale: String,
    val conflictingEvidence: List<String>,
    val abstentionReasons: List<String>,
    val disclaimer: String
) {
    fun validationErrors(): List<String> {
        val errors = mutableListOf<String>()
        if (contractVersion != CURRENT_CONTRACT_VERSION) errors += "نسخهٔ قرارداد سیگنال چندمدلی پشتیبانی نمی‌شود."
        if (generatedAtMillis < 0L) errors += "زمان تولید سیگنال نامعتبر است."
        if (rationale.isBlank()) errors += "توضیح جمع‌بندی لازم است."
        if (disclaimer.isBlank()) errors += "سلب مسئولیت لازم است."
        if (conflictingEvidence.any { it.isBlank() } || abstentionReasons.any { it.isBlank() }) {
            errors += "متن شواهد/دلایل نمی‌تواند خالی باشد."
        }
        if (availability == SignalAvailability.UNAVAILABLE) {
            if (direction != AnalysisDirection.UNAVAILABLE) errors += "سیگنال غیرقابل ارائه باید جهت UNAVAILABLE داشته باشد."
            if (abstentionReasons.isEmpty()) errors += "سیگنال غیرقابل ارائه باید دلیل صرف‌نظر داشته باشد."
        }
        if (availability != SignalAvailability.UNAVAILABLE && direction == AnalysisDirection.UNAVAILABLE) {
            errors += "جهت UNAVAILABLE فقط برای سیگنال غیرقابل ارائه مجاز است."
        }
        val close = referencePrice
        if (direction == AnalysisDirection.BUY && close != null) {
            if (takeProfits.isEmpty() || stopLoss == null) errors += "سناریوی خرید باید سطوح TP و SL داشته باشد."
            if (takeProfits.any { it <= close } || (stopLoss != null && stopLoss >= close)) {
                errors += "سطوح خرید باید مرتب و معتبر باشند (SL < قیمت مرجع < TP)."
            }
        }
        if (direction == AnalysisDirection.SELL && close != null) {
            if (takeProfits.isEmpty() || stopLoss == null) errors += "سناریوی فروش باید سطوح TP و SL داشته باشد."
            if (takeProfits.any { it >= close } || (stopLoss != null && stopLoss <= close)) {
                errors += "سطوح فروش باید مرتب و معتبر باشند (TP < قیمت مرجع < SL)."
            }
        }
        return errors
    }

    val isValid: Boolean get() = validationErrors().isEmpty()

    fun deduplicationKey(): String =
        listOf(
            "ai-signal-v$contractVersion",
            instrument.name,
            timeframe.name,
            availability.name,
            direction.name
        ).joinToString("|")

    companion object {
        const val CURRENT_CONTRACT_VERSION = 1
    }
}

/** Maps the consensus-side provider identity to the response-side contract enum. */
fun AiProvider.toProviderMode(): AiProviderMode = when (this) {
    AiProvider.OPENAI -> AiProviderMode.OPENAI
    AiProvider.GEMINI -> AiProviderMode.GEMINI
    AiProvider.PADRA_LOCAL -> AiProviderMode.PADRA_LOCAL
}

object AiSignalIntegrator {
    private const val TP1_ATR_MULTIPLE = 1.5
    private const val TP2_ATR_MULTIPLE = 3.0
    private const val SL_ATR_MULTIPLE = 1.5
    private const val SL_MIN_ATR_MULTIPLE = 1.0
    private const val LEVEL_BUFFER_ATR_MULTIPLE = 0.1
    private const val SL_BUFFER_ATR_MULTIPLE = 0.25

    fun integrate(
        instrument: Instrument,
        timeframe: Timeframe,
        local: OfflineAnalysisResult?,
        consensus: AiConsensusResult?,
        providerResponses: List<AiAnalysisResponse>,
        providerFailures: Map<AiProviderMode, String>,
        nowMillis: Long
    ): AiConsensusSignal {
        val votes = providerResponses.map { response ->
            AiProviderVoteView(
                provider = response.provider,
                modelVersion = response.modelVersion,
                bias = response.bias,
                confidence = response.confidence,
                summary = response.summary,
                limitations = response.limitations
            )
        }
        val localAvailable = local?.isAvailable == true
        val localBias = when (local?.bias) {
            OfflineDirectionalBias.BULLISH -> DirectionalBias.BULLISH
            OfflineDirectionalBias.BEARISH -> DirectionalBias.BEARISH
            else -> DirectionalBias.NEUTRAL
        }
        val consensusBias = consensus?.bias
        val actionableConsensus = consensus?.takeIf { it.isActionableForResearch }

        val conflicts = mutableListOf<String>()
        val abstentions = mutableListOf<String>()
        if (!localAvailable && local != null) {
            abstentions += local.warnings.joinToString(" ").ifBlank { "موتور محلی وضعیت جهت‌دار ارائه نکرد." }
        }
        if (local == null) {
            abstentions += "خروجی موتور تحلیل محلی در دسترس نبود؛ جمع‌بندی فقط بر پایهٔ آرای ارائه‌دهندگان بیرونی است."
        }

        val resolvedBias = when {
            actionableConsensus != null && actionableConsensus.bias != localBias && localAvailable -> {
                conflicts += "اتفاق آرای مدل‌های بیرونی با برداشت موتور محلی در تضاد است؛ تا هم‌سویی، جهت‌دهی متوقف می‌شود."
                DirectionalBias.NEUTRAL
            }
            actionableConsensus != null -> actionableConsensus.bias
            localAvailable -> localBias
            else -> {
                abstentions += "هیچ منبع مستقلی جهت‌دار نبود؛ سیگنال غیرقابل ارائه شد."
                DirectionalBias.NEUTRAL
            }
        }

        val close = local?.latestClose
        val atr = local?.atr14
        var availability = when {
            conflicts.isNotEmpty() -> SignalAvailability.UNCERTAIN
            resolvedBias == DirectionalBias.NEUTRAL && !localAvailable && actionableConsensus == null ->
                SignalAvailability.UNAVAILABLE
            else -> SignalAvailability.AVAILABLE
        }
        var direction = when (resolvedBias) {
            DirectionalBias.BULLISH -> AnalysisDirection.BUY
            DirectionalBias.BEARISH -> AnalysisDirection.SELL
            else -> AnalysisDirection.WAIT
        }

        var takeProfits = emptyList<Double>()
        var stopLoss: Double? = null
        var levelsBasis: String? = null
        if (direction == AnalysisDirection.BUY || direction == AnalysisDirection.SELL) {
            if (close == null || atr == null || atr <= 0.0) {
                direction = AnalysisDirection.WAIT
                availability = SignalAvailability.UNCERTAIN
                abstentions += "قیمت مرجع یا ATR14 برای محاسبهٔ سطوح TP/SL موجود نیست؛ سطحی ساخته نشد."
            } else {
                if (direction == AnalysisDirection.BUY) {
                    takeProfits = buyTakeProfits(close, atr, local.nearestResistance)
                    stopLoss = buyStopLoss(close, atr, local.nearestSupport)
                } else {
                    takeProfits = sellTakeProfits(close, atr, local.nearestSupport)
                    stopLoss = sellStopLoss(close, atr, local.nearestResistance)
                }
                levelsBasis = "سطوح TP/SL فقط از ATR14 و نزدیک‌ترین حمایت/مقاومت موتور محلی روی کندل‌های بسته‌شده ساخته شده‌اند " +
                    "(TP1 ≈ ${TP1_ATR_MULTIPLE}×ATR، TP2 ≈ ${TP2_ATR_MULTIPLE}×ATR، SL حداکثر ${SL_ATR_MULTIPLE}×ATR با احترام به ساختار بازار)؛ " +
                    "این سطوح اطلاع‌رسانی آموزشی هستند و هیچ سفارشی ثبت نمی‌شود."
            }
        }

        val rationale = buildString {
            consensus?.rationale?.takeIf { it.isNotBlank() }?.let { append(it).append(' ') }
            if (consensus == null) append("درگاه مدل‌های بیرونی پیکربندی نشده بود؛ جمع‌بندی فقط از موتور محلی گرفته شد. ")
            if (providerFailures.isNotEmpty()) {
                append("پاسخ ${providerFailures.size} ارائه‌دهنده ناموفق یا نامعتبر بود و از جمع‌بندی کنار گذاشته شد. ")
            }
            local?.evidence?.take(3)?.forEach { append(it).append(' ') }
        }.trim().ifBlank { "جمع‌بندی بدون متن توضیحی — وضعیت باید بازبینی شود." }

        return AiConsensusSignal(
            contractVersion = AiConsensusSignal.CURRENT_CONTRACT_VERSION,
            instrument = instrument,
            timeframe = timeframe,
            generatedAtMillis = nowMillis,
            dataAsOfMillis = local?.dataAsOfMillis,
            availability = availability,
            direction = if (availability == SignalAvailability.UNAVAILABLE) AnalysisDirection.UNAVAILABLE else direction,
            localBias = localBias,
            consensusBias = consensusBias,
            agreementRatio = consensus?.agreementRatio,
            acceptedProviders = consensus?.acceptedProviders ?: emptyList(),
            votes = votes,
            providerFailures = providerFailures,
            referencePrice = close,
            takeProfits = takeProfits,
            stopLoss = stopLoss,
            levelsBasis = levelsBasis,
            rationale = rationale,
            conflictingEvidence = conflicts,
            abstentionReasons = abstentions.distinct(),
            disclaimer = DISCLAIMER
        )
    }

    internal fun buyTakeProfits(close: Double, atr: Double, nearestResistance: Double?): List<Double> {
        // Cap each ATR target just under resistance; a distant resistance never
        // inflates a target and a target that reaches the ceiling collapses to it.
        val resistanceCap = nearestResistance?.takeIf { it > close }?.let { it - LEVEL_BUFFER_ATR_MULTIPLE * atr }
        val first = close + TP1_ATR_MULTIPLE * atr
        val second = close + TP2_ATR_MULTIPLE * atr
        val capped = if (resistanceCap != null && resistanceCap > close) {
            listOf(minOf(first, resistanceCap), minOf(second, resistanceCap))
        } else listOf(first, second)
        return capped.filter { it > close }.distinct().sorted()
    }

    internal fun buyStopLoss(close: Double, atr: Double, nearestSupport: Double?): Double {
        val supportFloor = nearestSupport?.takeIf { it < close }?.let { it - SL_BUFFER_ATR_MULTIPLE * atr }
        val fallback = close - SL_ATR_MULTIPLE * atr
        val level = if (supportFloor != null) minOf(supportFloor, close - SL_MIN_ATR_MULTIPLE * atr) else fallback
        return level.takeIf { it > 0.0 && it < close } ?: fallback
    }

    internal fun sellTakeProfits(close: Double, atr: Double, nearestSupport: Double?): List<Double> {
        // Mirror of the buy rule: floor each ATR target just above support; a far
        // support never pushes a target deeper, and both targets can collapse to it.
        val supportFloor = nearestSupport?.takeIf { it < close }?.let { it + LEVEL_BUFFER_ATR_MULTIPLE * atr }
        val first = close - TP1_ATR_MULTIPLE * atr
        val second = close - TP2_ATR_MULTIPLE * atr
        val floored = if (supportFloor != null && supportFloor < close) {
            listOf(maxOf(first, supportFloor), maxOf(second, supportFloor))
        } else listOf(first, second)
        return floored.filter { it > 0.0 && it < close }.distinct().sortedDescending()
    }

    internal fun sellStopLoss(close: Double, atr: Double, nearestResistance: Double?): Double {
        val resistanceCeil = nearestResistance?.takeIf { it > close }?.let { it + SL_BUFFER_ATR_MULTIPLE * atr }
        val fallback = close + SL_ATR_MULTIPLE * atr
        return if (resistanceCeil != null) maxOf(resistanceCeil, close + SL_MIN_ATR_MULTIPLE * atr) else fallback
    }

    fun directionLabel(direction: AnalysisDirection): String = when (direction) {
        AnalysisDirection.BUY -> "خرید (توصیفی، با سطوح اطلاع‌رسانی)"
        AnalysisDirection.SELL -> "فروش (توصیفی، با سطوح اطلاع‌رسانی)"
        AnalysisDirection.WAIT -> "انتظار / بدون برتری روشن"
        AnalysisDirection.UNAVAILABLE -> "غیرقابل ارائه"
    }

    fun biasLabel(bias: DirectionalBias): String = when (bias) {
        DirectionalBias.BULLISH -> "صعودی"
        DirectionalBias.BEARISH -> "نزولی"
        DirectionalBias.NEUTRAL -> "خنثی"
        DirectionalBias.ABSTAIN -> "امتناع"
    }

    fun providerLabel(provider: AiProviderMode): String = when (provider) {
        AiProviderMode.OPENAI -> "OpenAI"
        AiProviderMode.GEMINI -> "Gemini"
        AiProviderMode.PADRA_LOCAL -> "موتور اختصاصی PADRA"
    }

    const val DISCLAIMER =
        "خروجی سه‌منبعی صرفاً تحلیل اطلاع‌رسانی و آموزشی است؛ نه سیگنال اجرایی و نه توصیهٔ مالی. " +
            "هیچ سفارشی به هیچ صرافی یا کارگزاری ارسال نمی‌شود و صحت آیندهٔ قیمت تضمین نمی‌شود."
}

/**
 * Builds the paired gateway + contract request from closed candles and the local
 * indicator snapshot. Returns null (with a fail-closed contract) when the data
 * does not satisfy the gateway's validated envelope (instrument/timeframe allow
 * list, 50..500 candles, sufficient indicators).
 */
object AiResearchRequestFactory {

    data class Built(val input: GatewayAnalysisInput, val request: AiAnalysisRequest)

    private val gatewayInstruments = mapOf(
        Instrument.XAU_USD to "XAUUSD",
        Instrument.GOLD_18K_IRAN to "GOLD18_IR",
        Instrument.MELTED_GOLD_IRAN to "MELTED_GOLD_IR"
    )

    private val gatewayTimeframes = setOf(
        Timeframe.M1, Timeframe.M5, Timeframe.M10, Timeframe.M15, Timeframe.M30, Timeframe.H1, Timeframe.H2
    )

    fun build(
        closedCandles: List<Candle>,
        timeframe: Timeframe,
        instrument: Instrument,
        source: String,
        nowMillis: Long,
        requestId: String = UUID.randomUUID().toString(),
        userNote: String? = null
    ): Built? {
        val instrumentCode = gatewayInstruments[instrument] ?: return null
        if (timeframe !in gatewayTimeframes) return null
        if (closedCandles.size !in 50..500) return null
        if (closedCandles.zipWithNext().any { (a, b) -> b.timestampMillis <= a.timestampMillis }) return null
        if (closedCandles.any { !it.isValid() }) return null
        val asOfMillis = closedCandles.last().timestampMillis
        if (asOfMillis > nowMillis) return null

        val indicators = IndicatorEngine.analyze(closedCandles)
        if (!indicators.isSufficient) return null
        val indicatorMap = mapOf(
            "ema20" to indicators.ema20!!,
            "ema50" to indicators.ema50!!,
            "rsi14" to indicators.rsi14!!,
            "atr14" to indicators.atr14!!
        )

        val input = GatewayAnalysisInput(
            instrument = instrumentCode,
            timeframe = timeframe.name,
            asOfMillis = asOfMillis,
            source = source,
            candles = closedCandles,
            allCandlesConfirmedClosed = true,
            indicators = indicatorMap,
            note = userNote,
            requestId = requestId
        )
        if (input.validationError() != null) return null

        val request = AiAnalysisRequest(
            requestId = requestId,
            task = AiTask.MARKET_CONTEXT_REVIEW,
            instrument = instrumentCode,
            timeframe = timeframe.name,
            createdAtMillis = nowMillis,
            dataAsOfMillis = asOfMillis,
            evidence = listOf(
                AiEvidenceInput(
                    id = "dataset",
                    description = "مجموعهٔ ${closedCandles.size} کندل بسته‌شدهٔ ${instrument.displayName} با اندیکاتورهای EMA20/EMA50/RSI14/ATR14.",
                    source = source,
                    observedAtMillis = asOfMillis
                )
            )
        )
        if (request.validationError() != null) return null
        return Built(input, request)
    }
}
