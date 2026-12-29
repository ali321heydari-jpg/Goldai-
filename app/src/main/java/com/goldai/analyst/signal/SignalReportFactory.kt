package com.goldai.analyst.signal

import com.goldai.analyst.analysis.AnalysisDirection
import com.goldai.analyst.analysis.OfflineAnalysisResult
import com.goldai.analyst.analysis.OfflineAnalysisStatus
import com.goldai.analyst.analysis.OfflineDirectionalBias
import com.goldai.analyst.market.MarketDataQualityResult
import com.goldai.analyst.market.MarketDataQualityStatus
import com.goldai.analyst.market.Instrument
import com.goldai.analyst.market.Timeframe

/**
 * Deterministic mapping from the local analysis engine + data-quality gate to
 * the versioned signal contract. No new market interpretation happens here:
 * every condition is derived only from fields the engine actually produced.
 */
object SignalReportFactory {

    fun build(
        instrument: Instrument,
        timeframe: Timeframe,
        analysis: OfflineAnalysisResult?,
        quality: MarketDataQualityResult?,
        datasetSource: String,
        datasetObservedAtMillis: Long?,
        nowMillis: Long
    ): SignalReport {
        val availability = when {
            analysis == null || quality == null -> SignalAvailability.UNAVAILABLE
            quality.status == MarketDataQualityStatus.BLOCKED -> SignalAvailability.UNAVAILABLE
            analysis.status != OfflineAnalysisStatus.AVAILABLE -> SignalAvailability.UNAVAILABLE
            quality.status == MarketDataQualityStatus.WARNING -> SignalAvailability.UNCERTAIN
            else -> SignalAvailability.AVAILABLE
        }

        val generatedAt = if (nowMillis >= 0L) nowMillis else 0L
        val dataAgeSeconds = analysis?.dataAsOfMillis
            ?.takeIf { nowMillis >= it }
            ?.let { (nowMillis - it) / 1000L }
        val snapshotId = "$datasetSource@${datasetObservedAtMillis ?: "nodata"}"

        if (availability == SignalAvailability.UNAVAILABLE) {
            val reasons = buildList {
                analysis?.warnings?.forEach { add(it) }
                quality?.reasons?.forEach { add(it) }
                if (analysis == null) add("خروجی موتور تحلیل محلی در دسترس نیست.")
                if (quality == null) add("ارزیابی گیت کیفیت داده انجام نشده است.")
            }.let { if (it.isEmpty()) listOf("ورودی تحلیل معتبر و کافی نیست.") else it }.distinct()
            return SignalReport(
                contractVersion = SignalReport.CURRENT_CONTRACT_VERSION,
                signalId = signalId(instrument, timeframe, availability, AnalysisDirection.UNAVAILABLE, datasetObservedAtMillis),
                instrument = instrument,
                timeframe = timeframe,
                datasetSnapshotId = snapshotId,
                generatedAtMillis = generatedAt,
                dataAsOfMillis = analysis?.dataAsOfMillis,
                dataAgeSeconds = dataAgeSeconds,
                availability = SignalAvailability.UNAVAILABLE,
                direction = AnalysisDirection.UNAVAILABLE,
                strength = 0.0,
                evidenceSummary = emptyList(),
                contradictoryEvidence = emptyList(),
                confirmConditions = emptyList(),
                weakenConditions = emptyList(),
                invalidateConditions = emptyList(),
                abstentionReasons = reasons
            )
        }

        val analysisNonNull = requireNotNull(analysis)
        val qualityNonNull = requireNotNull(quality)
        val direction = when (analysisNonNull.bias) {
            OfflineDirectionalBias.BULLISH -> AnalysisDirection.BUY
            OfflineDirectionalBias.BEARISH -> AnalysisDirection.SELL
            OfflineDirectionalBias.NEUTRAL -> AnalysisDirection.WAIT
        }

        val contradictory = buildList {
            analysisNonNull.warnings.forEach { add(it) }
            qualityNonNull.reasons.forEach { add(it) }
        }.distinct()

        val confirm = mutableListOf<String>()
        val weaken = mutableListOf<String>()
        val invalidate = mutableListOf<String>()

        when (direction) {
            AnalysisDirection.BUY -> {
                confirm += "تداوم بالابودن قیمت از EMA20 و بالابودن EMA20 از EMA50 در کندل‌های بستهٔ بعدی."
                confirm += "ماندن RSI14 در باند موومنتوم صعودی بدون ورود به اشباع."
                if (analysisNonNull.latestBreak.name == "BULLISH_BOS") {
                    confirm += "باقی‌ماندن قیمت بالای ساختار شکسته‌شده (BOS صعودی شناسایی‌شده)."
                }
                analysisNonNull.nearestSupport?.let {
                    invalidate += "بسته‌شدن یک کندل زیر نزدیک‌ترین حمایت تقریبی (${"%.4f".format(it)})."
                }
                invalidate += "معکوس‌شدن پایدار چیدمان EMA20/EMA50 در کندل‌های بسته."
            }
            AnalysisDirection.SELL -> {
                confirm += "تداوم پایین‌بودن قیمت از EMA20 و پایین‌بودن EMA20 از EMA50 در کندل‌های بستهٔ بعدی."
                confirm += "ماندن RSI14 در باند موومنتوم نزولی بدون ورود به اشباع."
                if (analysisNonNull.latestBreak.name == "BEARISH_BOS") {
                    confirm += "باقی‌ماندن قیمت زیر ساختار شکسته‌شده (BOS نزولی شناسایی‌شده)."
                }
                analysisNonNull.nearestResistance?.let {
                    invalidate += "بسته‌شدن یک کندل بالای نزدیک‌ترین مقاومت تقریبی (${"%.4f".format(it)})."
                }
                invalidate += "معکوس‌شدن پایدار چیدمان EMA20/EMA50 در کندل‌های بسته."
            }
            AnalysisDirection.WAIT -> {
                confirm += "هم‌جهت‌شدن چیدمان EMA20/EMA50 همراه با موومنتوم RSI هم‌سو و رسیدن امتیاز قواعد داخلی به آستانهٔ جهت‌دار."
                confirm += "شناسایی یک شکست ساختاری تأییدشده در یک جهت مشخص."
                invalidate += "قدیمی‌شدن یا نامعتبرشدن دادهٔ ورودی؛ این وضعیت فقط تا زمان اعتبار داده معنا دارد."
            }
            AnalysisDirection.UNAVAILABLE -> {
                // unreachable: UNAVAILABLE was returned above.
            }
        }
        weaken += "کاهش امتیاز قواعد داخلی زیر آستانهٔ جهت‌دار در ارزیابی بعدی."
        weaken += "نقص اعتبار دادهٔ ورودی (کندل نامعتبر، ترتیب زمانی شکسته یا مسدودشدن گیت کیفیت)."
        if (qualityNonNull.status == MarketDataQualityStatus.WARNING) {
            qualityNonNull.reasons.forEach { weaken += it }
        }

        return SignalReport(
            contractVersion = SignalReport.CURRENT_CONTRACT_VERSION,
            signalId = signalId(instrument, timeframe, availability, direction, datasetObservedAtMillis),
            instrument = instrument,
            timeframe = timeframe,
            datasetSnapshotId = snapshotId,
            generatedAtMillis = generatedAt,
            dataAsOfMillis = analysisNonNull.dataAsOfMillis,
            dataAgeSeconds = dataAgeSeconds,
            availability = availability,
            direction = direction,
            strength = analysisNonNull.ruleStrength.coerceIn(0.0, 1.0),
            evidenceSummary = analysisNonNull.evidence.filter { it.isNotBlank() },
            contradictoryEvidence = contradictory,
            confirmConditions = confirm,
            weakenConditions = weaken,
            invalidateConditions = invalidate,
            abstentionReasons = emptyList()
        )
    }

    private fun signalId(
        instrument: Instrument,
        timeframe: Timeframe,
        availability: SignalAvailability,
        direction: AnalysisDirection,
        dataAsOfMillis: Long?
    ): String = "signal-v1|" + instrument.name + "|" + timeframe.name + "|" + availability.name + "|" +
        direction.name + "|" + (dataAsOfMillis?.toString() ?: "nodata")

    fun directionLabel(direction: AnalysisDirection): String = when (direction) {
        AnalysisDirection.BUY -> "خرید (توصیفی)"
        AnalysisDirection.SELL -> "فروش (توصیفی)"
        AnalysisDirection.WAIT -> "انتظار / خنثی"
        AnalysisDirection.UNAVAILABLE -> "غیرقابل ارائه"
    }

    fun availabilityLabel(availability: SignalAvailability): String = when (availability) {
        SignalAvailability.AVAILABLE -> "قابل ارائه"
        SignalAvailability.UNCERTAIN -> "قابل ارائه با اطمینان کم"
        SignalAvailability.UNAVAILABLE -> "غیرقابل ارائه"
    }
}
