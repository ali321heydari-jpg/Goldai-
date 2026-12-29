package com.goldai.analyst.media

/**
 * Pure, Android-free orchestration of the image payload preparation ladder.
 *
 * The Android caller supplies the actual JPEG encoder as a lambda (e.g. Bitmap.compress on a
 * ByteArrayOutputStream); this class owns the QUALITY LADDER, the honest size contract and the
 * Persian-UI-label to backend-code mapping. It never emits an oversized payload: if no quality
 * fits within the byte budget the result is null (honest failure), never an oversized request.
 * Encoder exceptions are tolerated per step (that quality is skipped, the ladder continues).
 */
object ImagePayloadPreparer {

    /** UI-visible instrument labels accepted by the media analysis flow (MainActivity market labels). */
    val SUPPORTED_INSTRUMENTS: Set<String> = setOf(
        "اونس جهانی XAU/USD",
        "مظنه آب‌شده",
        "طلای ۱۸ عیار"
    )

    /** UI-visible timeframe labels accepted by the media analysis flow (MainActivity timeframe labels). */
    val SUPPORTED_TIMEFRAMES: Set<String> = setOf(
        "۱ دقیقه",
        "۵ دقیقه",
        "۱۰ دقیقه",
        "۱۵ دقیقه",
        "۳۰ دقیقه",
        "۱ ساعت",
        "۲ ساعت"
    )

    /** Hard byte budget for one encoded image — identical to [PadraImageInput.MAX_IMAGE_BYTES]. */
    const val MAX_IMAGE_PAYLOAD_BYTES: Int = 2 * 1024 * 1024

    /** At most three images are sent to the gateway in one analysis run. */
    const val MAX_IMAGES_PER_RUN: Int = 3

    /** JPEG quality ladder, high to low; the first step that fits wins. */
    val qualityLadder: List<Int> = listOf(90, 80, 70, 60, 50, 40, 30, 20)

    /**
     * Encodes through the quality ladder and returns the FIRST output that fits [maxBytes],
     * or null when no quality fits (honest failure — the caller must not send anything).
     * The [encoder] receives the quality and returns the encoded bytes; an exception it throws
     * is tolerated per step and simply skips that quality.
     */
    fun encodeToFit(
        encoder: (Int) -> ByteArray,
        maxBytes: Int = MAX_IMAGE_PAYLOAD_BYTES,
        qualities: List<Int> = qualityLadder
    ): ByteArray? {
        qualities.forEach { quality ->
            val bytes = runCatching { encoder(quality) }.getOrNull() ?: return@forEach
            if (bytes.isNotEmpty() && bytes.size <= maxBytes) return bytes
        }
        return null
    }

    /** Persian UI instrument label → backend /v1/analyze-image instrument code (UNKNOWN fallback). */
    fun instrumentCode(label: String): String = when (label.trim()) {
        "اونس جهانی XAU/USD" -> "XAUUSD"
        "مظنه آب‌شده" -> "MELTED_GOLD_IR"
        "طلای ۱۸ عیار" -> "GOLD18_IR"
        else -> "UNKNOWN"
    }

    /** Persian UI timeframe label → backend /v1/analyze-image timeframe code (UNKNOWN fallback). */
    fun timeframeCode(label: String): String = when (label.trim()) {
        "۱ دقیقه" -> "M1"
        "۵ دقیقه" -> "M5"
        "۱۰ دقیقه" -> "M10"
        "۱۵ دقیقه" -> "M15"
        "۳۰ دقیقه" -> "M30"
        "۱ ساعت" -> "H1"
        "۲ ساعت" -> "H2"
        else -> "UNKNOWN"
    }
}
