package com.goldai.analyst.media

import com.goldai.analyst.market.Timeframe

/** Media contracts are provider- and Android-independent. URI/content access stays in adapters. */
enum class MediaKind { IMAGE, VIDEO }

enum class ObservationConfidence { LOW, MEDIUM, HIGH }

data class FrameTimestamp(val offsetMillis: Long) {
    fun isValid(): Boolean = offsetMillis >= 0L
}

data class MediaAsset(
    val id: String,
    val kind: MediaKind,
    val mimeType: String,
    val sizeBytes: Long,
    /** Optional per-asset timeframe; null inherits the request default. */
    val timeframe: Timeframe? = null,
    val durationMillis: Long? = null,
    val frameTimestamps: List<FrameTimestamp> = emptyList()
) {
    fun validationError(
        maxImageBytes: Long = 20L * 1024 * 1024,
        maxVideoBytes: Long = 150L * 1024 * 1024,
        maxFrames: Int = 12
    ): String? {
        if (id.isBlank()) return "شناسه رسانه خالی است."
        if (sizeBytes <= 0L) return "اندازه رسانه معتبر نیست."
        if (mimeType.isBlank()) return "نوع رسانه مشخص نیست."
        if (kind == MediaKind.IMAGE && !mimeType.startsWith("image/")) return "قالب فایل با تصویر سازگار نیست."
        if (kind == MediaKind.VIDEO && !mimeType.startsWith("video/")) return "قالب فایل با ویدئو سازگار نیست."
        val limit = if (kind == MediaKind.IMAGE) maxImageBytes else maxVideoBytes
        if (sizeBytes > limit) return "حجم رسانه از سقف مجاز بیشتر است."
        if (kind == MediaKind.IMAGE && (durationMillis != null || frameTimestamps.isNotEmpty())) return "تصویر نباید مدت یا فریم ویدئویی داشته باشد."
        if (kind == MediaKind.VIDEO && (durationMillis == null || durationMillis <= 0L)) return "مدت ویدئو معتبر نیست."
        if (frameTimestamps.size > maxFrames) return "تعداد فریم‌ها از سقف مجاز بیشتر است."
        if (frameTimestamps.any { !it.isValid() || it.offsetMillis > (durationMillis ?: 0L) }) return "زمان یکی از فریم‌ها معتبر نیست."
        if (frameTimestamps.zipWithNext().any { (a, b) -> b.offsetMillis <= a.offsetMillis }) return "ترتیب زمانی فریم‌ها معتبر نیست."
        return null
    }
}

data class MediaAnalysisRequest(
    val requestId: String,
    val assets: List<MediaAsset>,
    val instrumentLabel: String,
    val timeframe: Timeframe,
    val userNote: String? = null,
    val contractVersion: Int = 1
) {
    fun validationError(): String? {
        if (requestId.isBlank()) return "شناسه درخواست خالی است."
        if (contractVersion != 1) return "نسخه قرارداد درخواست پشتیبانی نمی‌شود."
        if (assets.isEmpty()) return "هیچ رسانه‌ای برای تحلیل انتخاب نشده است."
        if (assets.size > 12) return "حداکثر دوازده رسانه در هر پرونده تحلیل مجاز است."
        if (instrumentLabel.isBlank()) return "نماد بازار مشخص نشده است."
        if (assets.map { it.id }.distinct().size != assets.size) return "شناسه رسانه‌ها باید یکتا باشد."
        if (assets.sumOf { it.sizeBytes.coerceAtLeast(0L) } > 300L * 1024 * 1024) return "حجم مجموع رسانه‌ها از سقف ۳۰۰ مگابایت بیشتر است."
        if (assets.sumOf { it.frameTimestamps.size } > 48) return "در مجموع حداکثر ۴۸ فریم ویدئویی قابل بررسی است."
        return assets.firstNotNullOfOrNull { it.validationError() }
    }
}

/** Only observations backed by a source asset and a valid time reference can be returned. */
data class MediaObservation(
    val assetId: String,
    val frameOffsetMillis: Long?,
    val description: String,
    val confidence: ObservationConfidence,
    val evidenceLabel: String
) {
    fun isValid(assets: List<MediaAsset>): Boolean {
        val asset = assets.firstOrNull { it.id == assetId } ?: return false
        if (description.isBlank() || evidenceLabel.isBlank()) return false
        if (frameOffsetMillis == null) return asset.kind == MediaKind.IMAGE
        return asset.kind == MediaKind.VIDEO &&
            frameOffsetMillis >= 0L &&
            frameOffsetMillis <= (asset.durationMillis ?: -1L) &&
            asset.frameTimestamps.any { it.offsetMillis == frameOffsetMillis }
    }
}

data class MediaAnalysisResult(
    val requestId: String,
    val observations: List<MediaObservation>,
    val warnings: List<String>,
    val provider: String,
    val modelVersion: String
) {
    fun isValidFor(request: MediaAnalysisRequest): Boolean =
        requestId == request.requestId &&
            provider.isNotBlank() && modelVersion.isNotBlank() &&
            observations.all { it.isValid(request.assets) }
}

interface MediaAnalysisGateway {
    suspend fun analyze(request: MediaAnalysisRequest): MediaAnalysisResult
}
