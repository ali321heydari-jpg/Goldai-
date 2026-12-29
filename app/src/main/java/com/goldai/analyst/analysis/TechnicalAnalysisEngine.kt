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

            advanced.macdLine?.let { line ->
                val signal = advanced.macdSignal
                val histogram = advanced.macdHistogram
                if (signal != null && histogram != null) supporting += EvidenceItem(
                    "momentum-macd-12-26-9", EvidencePolarity.NEUTRAL,
                    "MACD(12,26,9): خط %.6f، سیگنال %.6f، هیستوگرام %.6f؛ این مقادیر مومنتوم را توصیف می‌کنند."
                        .format(java.util.Locale.US, line, signal, histogram),
                    instrument, timeframe.displayName, dataAsOf ?: generatedAtMillis, source, 0.45
                )
            }
            advanced.stochasticRsiK?.let { k ->
                val d = advanced.stochasticRsiD
                if (d != null) supporting += EvidenceItem(
                    "momentum-stochastic-rsi", EvidencePolarity.NEUTRAL,
                    "Stochastic RSI: K=%.2f و D=%.2f؛ نواحی افراطی به‌تنهایی برگشت قطعی نیستند."
                        .format(java.util.Locale.US, k, d),
                    instrument, timeframe.displayName, dataAsOf ?: generatedAtMillis, source, 0.40
                )
            }
            advanced.mfi14?.let { mfi ->
                supporting += EvidenceItem(
                    "volume-money-flow-index", EvidencePolarity.NEUTRAL,
                    "MFI14 برابر %.2f است؛ اعتبار آن به کیفیت حجم ورودی وابسته است."
                        .format(java.util.Locale.US, mfi),
                    instrument, timeframe.displayName, dataAsOf ?: generatedAtMillis, source, 0.40
                )
            }
            advanced.relativeVolumeRatio?.let { ratio ->
                supporting += EvidenceItem(
                    "volume-relative-20", EvidencePolarity.NEUTRAL,
                    "حجم کندل آخر %.2f برابر میانگین ۱۴ کندل قبلی است؛ حجم به‌تنهایی جهت را مشخص نمی‌کند."
                        .format(java.util.Locale.US, ratio),
                    instrument, timeframe.displayName, dataAsOf ?: generatedAtMillis, source, 0.40
                )
            }

            advanced.mixVolumePressure?.let { mix ->
                supporting += EvidenceItem(
                    "volume-mix-pressure-v1", EvidencePolarity.NEUTRAL,
                    "MIX Volume Pressure v1 برابر %.1f از بازه ۱۰۰- تا ۱۰۰+ است؛ ترکیبی توصیفی از فشار MFI، حجم جهت‌دار OBV و مشارکت حجم نسبی است و سیگنال خرید/فروش یا احتمال موفقیت نیست."
                        .format(java.util.Locale.US, mix),
                    instrument, timeframe.displayName, dataAsOf ?: generatedAtMillis, source, 0.35
                )
            }

            // One validated, chronological, closed-candle prefix is shared by structure
            // and lifecycle calculations. This prevents provisional/future candles leaking in.
            val usableClosedCandles = usableClosedCandlesForAdvanced(
                closedCandles, dataAsOf, generatedAtMillis
            )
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
                val detectedZones = structure.swingHighs + structure.swingLows +
                    structure.fairValueGaps + structure.supplyDemandZones
                val lifecycle = detectedZones.map { ZoneLifecycleEngine.evaluate(it, usableClosedCandles) }
                val fresh = lifecycle.count { it.status == ZoneLifecycleStatus.FRESH }
                val tested = lifecycle.count { it.status == ZoneLifecycleStatus.TESTED }
                val invalidated = lifecycle.count { it.status == ZoneLifecycleStatus.INVALIDATED }
                val touches = lifecycle.sumOf { it.touchCount }
                if (detectedZones.isNotEmpty()) {
                    supporting += EvidenceItem(
                        "market-structure-zone-lifecycle",
                        EvidencePolarity.NEUTRAL,
                        "چرخه عمر نواحی شناسایی‌شده: $fresh تازه، $tested آزموده‌شده، $invalidated ابطال‌شده؛ مجموع برخوردهای تخمینی $touches. وضعیت‌ها صرفاً از OHLC کندل‌های بسته‌شده و پس از زمان تأیید/تشکیل ناحیه محاسبه شده‌اند؛ این آمار احتمال واکنش آینده را نشان نمی‌دهد.",
                        instrument, timeframe.displayName, usableClosedCandles.last().timestampMillis, source, 0.35
                    )
                    supporting += EvidenceItem(
                        "market-structure-zones",
                        EvidencePolarity.NEUTRAL,
                        "${structure.fairValueGaps.size} ناحیه FVG، ${structure.supplyDemandZones.size} ناحیه عرضه/تقاضای تقریبی، ${structure.swingHighs.size} سقف پیوت و ${structure.swingLows.size} کف پیوت شناسایی شد؛ قواعد تقریبی‌اند و Order Block نهادی یا سفارش‌های واقعی را اثبات نمی‌کنند.",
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
