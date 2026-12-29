package com.goldai.analyst.analysis

/** Provenance record required before PADRA Native AI training is accepted. */
data class PadraTrainingDatasetManifest(
    val datasetId: String, val version: String, val sourceDescription: String,
    val sourcePermission: String, val instrument: String, val timeframe: String,
    val timestampBasis: String, val firstTimestampMillis: Long, val lastTimestampMillis: Long,
    val candleCount: Int, val missingDataPolicy: String, val labelPolicy: String,
    val collectionRevision: String, val trainCount: Int, val validationCount: Int,
    val heldOutTestCount: Int, val embargoCount: Int
) {
    fun validationErrors(): List<String> = buildList {
        if (datasetId.isBlank() || version.isBlank()) add("شناسه و نسخه مجموعه‌داده الزامی است.")
        if (sourceDescription.isBlank()) add("شرح منبع داده ثبت نشده است.")
        if (sourcePermission.isBlank()) add("مجوز یا مبنای مجاز استفاده از داده مشخص نیست.")
        if (instrument.isBlank() || timeframe.isBlank()) add("نماد و تایم‌فریم مجموعه‌داده مشخص نیست.")
        if (timestampBasis.isBlank()) add("مبنای زمانی داده مشخص نیست.")
        if (firstTimestampMillis < 0L || lastTimestampMillis <= firstTimestampMillis) add("بازه زمانی مجموعه‌داده نامعتبر است.")
        if (candleCount < 1) add("تعداد کندل‌ها معتبر نیست.")
        if (missingDataPolicy.isBlank() || labelPolicy.isBlank()) add("سیاست داده‌های گمشده یا برچسب‌گذاری ثبت نشده است.")
        if (collectionRevision.isBlank()) add("نسخه کد گردآوری داده ثبت نشده است.")
        if (trainCount < 1 || validationCount < 1 || heldOutTestCount < 1 || embargoCount < 0) add("تقسیم زمانی آموزش، اعتبارسنجی و آزمون مستقل کامل نیست.")
        if (trainCount + validationCount + heldOutTestCount + embargoCount > candleCount) add("جمع بخش‌های تقسیم‌شده از تعداد نمونه‌های مجموعه‌داده بیشتر است.")
    }
    val isTrainingEligible: Boolean get() = validationErrors().isEmpty()
}

data class PadraNativeAiReleaseEvidence(
    val modelArtifactSha256: String?, val normalizationArtifactSha256: String?,
    val runtimeVersion: String?, val onDeviceInferencePassed: Boolean,
    val heldOutEvaluationPassed: Boolean, val datasetManifest: PadraTrainingDatasetManifest?
) {
    fun readinessErrors(): List<String> = buildList {
        if (modelArtifactSha256?.matches(Regex("[a-fA-F0-9]{64}")) != true) add("فایل مدل معتبر و هش SHA-256 ثبت‌شده وجود ندارد.")
        if (normalizationArtifactSha256?.matches(Regex("[a-fA-F0-9]{64}")) != true) add("فایل نرمال‌سازی نسخه‌بندی‌شده وجود ندارد.")
        if (runtimeVersion.isNullOrBlank()) add("نسخه runtime استنتاج ثبت نشده است.")
        if (!onDeviceInferencePassed) add("آزمون استنتاج واقعی روی دستگاه موفق نشده است.")
        if (!heldOutEvaluationPassed) add("ارزیابی مستقل روی داده آزمون زمانی تأیید نشده است.")
        if (datasetManifest == null || !datasetManifest.isTrainingEligible) add("مانیفست معتبر مجموعه‌داده آموزشی موجود نیست.")
    }
    val isReady: Boolean get() = readinessErrors().isEmpty()
}
