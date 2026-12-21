package com.goldai.analyst.analysis

import com.goldai.analyst.market.Instrument
import com.goldai.analyst.market.MarketDataQualityGate
import com.goldai.analyst.market.Timeframe

/**
 * End-to-end, offline pipeline for explicitly user-labelled historical CSV candles.
 * Instrument/timeframe are user declarations, not facts verified by the CSV parser.
 */
data class HistoricalDatasetAnalysis(
    val instrument: Instrument,
    val timeframe: Timeframe,
    val sourceLabel: String,
    val diagnostics: CandleDatasetDiagnostics,
    val indicators: IndicatorSnapshot,
    val report: AnalysisReport,
    val controlRoom: AnalysisControlRoomResult,
    val notes: List<String>,
    val datasetFingerprintSha256: String,
    val metadata: HistoricalDatasetMetadata?
)

object HistoricalCsvAnalysisPipeline {
    fun analyze(
        candles: List<Candle>,
        instrument: Instrument,
        timeframe: Timeframe,
        generatedAtMillis: Long,
        sourceLabel: String = "CSV محلی کاربر (تاریخی)",
        allCandlesConfirmedClosed: Boolean = false,
        metadata: HistoricalDatasetMetadata? = null
    ): HistoricalDatasetAnalysis? {
        if (!allCandlesConfirmedClosed) return null
        if (metadata != null && (!metadata.isValid || metadata.instrument != instrument || metadata.timeframe != timeframe)) return null
        if (candles.isEmpty() || generatedAtMillis < 0L || sourceLabel.isBlank()) return null
        val diagnostics = CandleDatasetDiagnosticsEngine.inspect(candles) ?: return null
        val latest = diagnostics.lastTimestampMillis
        if (latest > generatedAtMillis) return null

        val cadenceIssue = diagnostics.medianIntervalMillis?.let { observed ->
            val expected = timeframe.durationMillis
            val deviation = kotlin.math.abs(observed.toDouble() - expected.toDouble()) / expected.toDouble()
            if (deviation > 0.20) CandleDatasetIssue(
                DatasetIssueType.TIMEFRAME_MISMATCH,
                diagnostics.firstTimestampMillis,
                diagnostics.lastTimestampMillis,
                observed,
                expected,
                "فاصله میانه کندل‌ها با تایم‌فریم انتخاب‌شده بیش از ۲۰٪ اختلاف دارد؛ انتخاب تایم‌فریم یا داده را بازبینی کن."
            ) else null
        }
        val auditedDiagnostics = if (cadenceIssue == null) diagnostics else diagnostics.copy(
            warnings = diagnostics.warnings + cadenceIssue.detail,
            issues = diagnostics.issues + cadenceIssue
        )

        val fingerprint = DatasetFingerprintEngine.sha256(candles) ?: return null
        val indicators = IndicatorEngine.analyze(candles)
        // Anchor the quality gate to the last historical observation. This intentionally
        // disables live-freshness semantics while preserving chronology and gap checks.
        val quality = MarketDataQualityGate.evaluate(
            candles = candles,
            timeframe = timeframe,
            nowMillis = latest,
            maxLatestCandleAgeMillis = 0L
        )
        val volumeProfile = FixedRangeVolumeProfileCalculator.calculate(
            candles = candles,
            rangeStartMillis = candles.first().timestampMillis,
            rangeEndMillis = latest,
            numberOfRows = 24,
            valueAreaPercent = 0.70
        )
        val report = TechnicalAnalysisEngine.buildReport(
            reportId = "historical-csv-$latest",
            instrument = instrument.name,
            timeframe = timeframe,
            source = sourceLabel,
            generatedAtMillis = generatedAtMillis,
            latestClose = candles.last().close,
            indicators = indicators,
            quality = quality,
            volumeProfile = volumeProfile,
            closedCandles = candles
        )
        val controlRoom = AnalysisControlRoomEngine.review(report, auditedDiagnostics)
        val notes = buildList {
            add("این گزارش فقط از تاریخچه CSV محلی ساخته شده و قیمت زنده نیست.")
            add("نماد و تایم‌فریم بر اساس انتخاب کاربر ثبت شده‌اند؛ از خود فایل CSV قابل اثبات نیستند.")
            if (metadata == null) {
                add("واحد قیمت، ارز، معنای حجم و مبنای زمانی از CSV عمومی قابل استنتاج قطعی نیستند؛ فراداده معنایی اعلام نشده است.")
            } else {
                add("فراداده معنایی: ${metadata.trustLabel}. واحد قیمت: ${metadata.priceUnit}; معنای حجم: ${metadata.volumeMeaning}; مبنای زمان: ${metadata.timestampBasis}.")
            }
            add("اثر انگشت SHA-256 روی مقادیر کندل‌های پارس‌شده محاسبه شده است؛ این هش، هش بایت‌های فایل CSV اصلی نیست.")
            add("کاربر تأیید کرده تمام کندل‌های فایل بسته شده‌اند؛ این تأیید از OHLCV قابل اثبات خودکار نیست.")
            if (indicators.candleCount < 50) {
                add("برای تحلیل کامل حداقل ۵۰ کندل لازم است.")
            }
        }
        return HistoricalDatasetAnalysis(
            instrument, timeframe, sourceLabel, auditedDiagnostics, indicators,
            report, controlRoom, notes, fingerprint, metadata
        )
    }
}
