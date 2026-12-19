package com.goldai.analyst.analysis

import com.goldai.analyst.market.MarketDataQualityResult
import com.goldai.analyst.market.MarketDataQualityStatus
import com.goldai.analyst.market.Timeframe

/**
 * Converts validated indicator snapshots into an auditable educational report.
 * It deliberately emits WAIT scenarios only; it is not a trading-signal engine.
 */
object TechnicalAnalysisEngine {
    fun buildReport(
        reportId: String,
        instrument: String,
        timeframe: Timeframe,
        source: String,
        generatedAtMillis: Long,
        latestClose: Double,
        indicators: IndicatorSnapshot,
        quality: MarketDataQualityResult,
        volumeProfile: FixedRangeVolumeProfile? = null,
        closedCandles: List<Candle> = emptyList()
    ): AnalysisReport {
        require(reportId.isNotBlank())
        require(instrument.isNotBlank())
        require(source.isNotBlank())
        require(generatedAtMillis >= 0L)
        require(latestClose.isFinite() && latestClose > 0.0)

        val dataAsOf = quality.latestCandleAtMillis
        val usableVolumeProfile = volumeProfile?.takeIf { profile ->
            profile.isValid() &&
                profile.rangeEndMillis <= generatedAtMillis &&
                (dataAsOf == null || profile.rangeEndMillis <= dataAsOf)
        }
        val reasons = buildList {
            addAll(quality.reasons)
            addAll(indicators.warnings)
            if (quality.status == MarketDataQualityStatus.BLOCKED) {
                add("دروازه کیفیت داده، تحلیل را مسدود کرده است.")
            }
            if (!indicators.isSufficient) add("مقادیر کامل اندیکاتورها در دسترس نیست.")
        }

        val unavailable = quality.status == MarketDataQualityStatus.BLOCKED ||
            !indicators.isSufficient ||
            indicators.ema20 == null || indicators.ema50 == null ||
            indicators.rsi14 == null || indicators.atr14 == null

        val supporting = mutableListOf<EvidenceItem>()
        val contradicting = mutableListOf<EvidenceItem>()
        var regime = MarketRegime.UNKNOWN
        var confidence = 0.0

        if (!unavailable) {
            val fast = indicators.ema20!!
            val slow = indicators.ema50!!
            val bullish = latestClose > fast && fast > slow
            val bearish = latestClose < fast && fast < slow
            regime = when {
                bullish -> MarketRegime.BULLISH
                bearish -> MarketRegime.BEARISH
                else -> MarketRegime.RANGE
            }
            val trendPolarity = when (regime) {
                MarketRegime.BULLISH -> EvidencePolarity.SUPPORTS
                MarketRegime.BEARISH -> EvidencePolarity.SUPPORTS
                else -> EvidencePolarity.NEUTRAL
            }
            val trendText = when (regime) {
                MarketRegime.BULLISH -> "قیمت بالاتر از EMA20 و EMA20 بالاتر از EMA50 است."
                MarketRegime.BEARISH -> "قیمت پایین‌تر از EMA20 و EMA20 پایین‌تر از EMA50 است."
                MarketRegime.UNKNOWN -> "وضعیت روند نامشخص است."
                else -> "چیدمان قیمت و میانگین‌ها روند هم‌جهت و روشنی نشان نمی‌دهد."
            }
            val trend = EvidenceItem(
                "trend-ema20-ema50", trendPolarity, trendText, instrument,
                timeframe.displayName, dataAsOf ?: generatedAtMillis, source, 0.65
            )
            if (trendPolarity == EvidencePolarity.SUPPORTS) supporting += trend
            else supporting += trend.copy(polarity = EvidencePolarity.NEUTRAL)

            val rsi = indicators.rsi14!!
            val rsiItem = EvidenceItem(
                "momentum-rsi14",
                if (rsi >= 70.0 || rsi <= 30.0) EvidencePolarity.CONTRADICTS else EvidencePolarity.NEUTRAL,
                "RSI14 برابر %.2f است؛ این مقدار به‌تنهایی جهت بازار را تعیین نمی‌کند.".format(java.util.Locale.US, rsi),
                instrument, timeframe.displayName, dataAsOf ?: generatedAtMillis, source, 0.5
            )
            if (rsiItem.polarity == EvidencePolarity.CONTRADICTS) contradicting += rsiItem
            else supporting += rsiItem

            val atr = indicators.atr14!!
            val atrPercent = atr / latestClose * 100.0
            supporting += EvidenceItem(
                "volatility-atr14",
                EvidencePolarity.NEUTRAL,
                "ATR14 برابر %.6f و معادل %.3f%% قیمت است؛ این شاخص شدت نوسان را توصیف می‌کند، نه جهت حرکت را."
                    .format(java.util.Locale.US, atr, atrPercent),
                instrument, timeframe.displayName, dataAsOf ?: generatedAtMillis, source, 0.70
            )

            usableVolumeProfile?.let { profile ->
                supporting += EvidenceItem(
                    id = "volume-profile-fixed-range",
                    polarity = EvidencePolarity.NEUTRAL,
                    summary = "پروفایل حجم تقریبی بر پایه OHLCV: POC=%.6f، VAL=%.6f، VAH=%.6f؛ ناحیه ارزش %.0f%% حجم انتخاب‌شده را پوشش می‌دهد. توزیع حجم در بازه High-Low هر کندل یکنواخت فرض شده و داده واقعی معاملات در هر قیمت نیست."
                        .format(
                            java.util.Locale.US,
                            profile.pointOfControl,
                            profile.valueAreaLow,
                            profile.valueAreaHigh,
                            profile.valueAreaPercent * 100.0
                        ),
                    instrument = instrument,
                    timeframe = timeframe.displayName,
                    observedAtMillis = profile.rangeEndMillis,
                    source = source,
                    confidence = 0.40
                )
            }
            // Advanced indicators are calculated only from the validated closed-candle prefix.
            val advanced = AdvancedIndicatorEngine.analyze(usableClosedCandlesForAdvanced(closedCandles, dataAsOf, generatedAtMillis))
            advanced.adx14?.let { adx ->
                supporting += EvidenceItem(
                    "trend-strength-adx14", EvidencePolarity.NEUTRAL,
                    "ADX14 برابر %.2f است؛ این شاخص قدرت روند را توصیف می‌کند، نه جهت صعودی یا نزولی آن."
                        .format(java.util.Locale.US, adx),
                    instrument, timeframe.displayName, dataAsOf ?: generatedAtMillis, source, 0.55
                )
            }
            advanced.anchoredVwap?.let { vwap ->
                supporting += EvidenceItem(
                    "volume-anchored-vwap", EvidencePolarity.NEUTRAL,
                    "Anchored VWAP از زمان شروع مشخص‌شده %.6f است؛ این محاسبه به حجم ورودی وابسته است و مرز سشن را خودکار حدس نمی‌زند."
                        .format(java.util.Locale.US, vwap),
                    instrument, timeframe.displayName, dataAsOf ?: generatedAtMillis, source, 0.45
                )
            }
            advanced.bollingerBandwidthPercent?.let { bandwidth ->
                supporting += EvidenceItem(
                    "volatility-bollinger-bandwidth", EvidencePolarity.NEUTRAL,
                    "پهنای باند بولینگر برابر %.3f%% است؛ برای مقایسه فشردگی/گسترش نوسان در همان ابزار و تایم‌فریم استفاده می‌شود."
                        .format(java.util.Locale.US, bandwidth),
                    instrument, timeframe.displayName, dataAsOf ?: generatedAtMillis, source, 0.45
                )
            }
            advanced.obv?.let { obv ->
                supporting += EvidenceItem(
                    "volume-obv", EvidencePolarity.NEUTRAL,
                    "مقدار تجمعی OBV برابر %.3f است؛ مقدار مطلق آن به نقطه شروع تاریخچه وابسته است و حجم منبع باید معتبر باشد."
                        .format(java.util.Locale.US, obv),
                    instrument, timeframe.displayName, dataAsOf ?: generatedAtMillis, source, 0.35
                )
            }
            reasons.addAll(advanced.warnings)

            // Structure is calculated only from the caller-designated closed candles.
            // Never mix a provisional live candle into swing/BOS/FVG evidence.
            val usableClosedCandles = closedCandles.takeIf { candles ->
                candles.isNotEmpty() &&
                    candles.all { it.isValid() } &&
                    candles.zipWithNext().all { (a, b) -> b.timestampMillis > a.timestampMillis } &&
                    candles.last().timestampMillis <= (dataAsOf ?: generatedAtMillis)
            }.orEmpty()
            if (usableClosedCandles.isNotEmpty()) {
                val structure = MarketStructureEngine.analyze(usableClosedCandles)
                when (structure.latestBreak) {
                    StructureBreak.BULLISH_BOS -> supporting += EvidenceItem(
                        "market-structure-bullish-bos", EvidencePolarity.NEUTRAL,
                        "ساختار کندل‌های بسته‌شده، شکست صعودی آخرین پیوت تأییدشده (BOS) را نشان می‌دهد؛ این مشاهده به‌تنهایی سیگنال ورود نیست.",
                        instrument, timeframe.displayName, usableClosedCandles.last().timestampMillis, source, 0.45
                    )
                    StructureBreak.BEARISH_BOS -> supporting += EvidenceItem(
                        "market-structure-bearish-bos", EvidencePolarity.NEUTRAL,
                        "ساختار کندل‌های بسته‌شده، شکست نزولی آخرین پیوت تأییدشده (BOS) را نشان می‌دهد؛ این مشاهده به‌تنهایی سیگنال ورود نیست.",
                        instrument, timeframe.displayName, usableClosedCandles.last().timestampMillis, source, 0.45
                    )
                    StructureBreak.NONE -> Unit
                }
                val zoneCount = structure.supplyDemandZones.size
                val gapCount = structure.fairValueGaps.size
                if (zoneCount + gapCount > 0) {
                    supporting += EvidenceItem(
                        "market-structure-zones",
                        EvidencePolarity.NEUTRAL,
                        "$gapCount شکاف ارزش منصفانه (FVG) و $zoneCount ناحیه عرضه/تقاضای تقریبی شناسایی شد؛ این نواحی نیازمند بازبینی و اعتبارسنجی‌اند.",
                        instrument, timeframe.displayName, usableClosedCandles.last().timestampMillis, source, 0.35
                    )
                }
            }
            confidence = if (regime == MarketRegime.RANGE) 0.45 else 0.60
        }

        val scenario = AnalysisScenario(
            direction = if (unavailable) AnalysisDirection.UNAVAILABLE else AnalysisDirection.WAIT,
            rationale = if (unavailable)
                "به‌دلیل کیفیت ناکافی داده یا ناقص بودن اندیکاتورها، نتیجه‌گیری انجام نمی‌شود."
            else
                "این گزارش فقط وضعیت و شواهد فنی را توصیف می‌کند؛ برای تصمیم معاملاتی طراحی نشده است.",
            invalidationCondition = null
        )

        return AnalysisReport(
            contractVersion = AnalysisReport.CURRENT_CONTRACT_VERSION,
            reportId = reportId,
            mode = AnalysisMode.EDUCATIONAL,
            instrument = instrument,
            generatedAtMillis = generatedAtMillis,
            dataAsOfMillis = dataAsOf,
            regime = regime,
            scenario = scenario,
            supportingEvidence = supporting,
            contradictingEvidence = contradicting,
            abstentionReasons = if (unavailable) reasons.ifEmpty { listOf("شواهد کافی نیست.") } else emptyList(),
            confidence = confidence
        )
    }

    private fun usableClosedCandlesForAdvanced(
        candles: List<Candle>,
        dataAsOfMillis: Long?,
        generatedAtMillis: Long
    ): List<Candle> {
        if (candles.isEmpty()) return emptyList()
        val cutoff = dataAsOfMillis ?: generatedAtMillis
        return candles.takeIf { input ->
            input.all { it.isValid() && it.timestampMillis <= cutoff } &&
                input.zipWithNext().all { (a, b) -> b.timestampMillis > a.timestampMillis }
        }.orEmpty()
    }
}
