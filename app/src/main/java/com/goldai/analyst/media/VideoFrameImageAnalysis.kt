package com.goldai.analyst.media

import com.goldai.analyst.market.Timeframe

/**
 * Video frames reach the backend through the currently supported single-image
 * contract (/v1/analyze-image): every extracted frame becomes one validated
 * image request. This coordinator is pure Kotlin — the caller compresses frames
 * to JPEG/PNG/WebP bytes and supplies the gateway transport, so no Android or
 * network dependency is introduced here and the whole flow stays testable.
 *
 * Policy (mirrors the project's fail-closed rules):
 *  - Nothing is sent unless the caller supplies a session-backed gateway.
 *  - Requests are strictly sequential, never a burst.
 *  - One failing or invalid frame never aborts the remaining frames.
 *  - Frames beyond the run cap are dropped and reported, never hidden.
 */
data class VideoFramePayload(
    val assetId: String,
    val frameOffsetMillis: Long,
    val imageBytes: ByteArray,
    val mimeType: String = "image/jpeg"
)

class VideoFrameImageAnalysis(
    private val gateway: VideoFrameImageGateway,
    private val instrument: String,
    private val timeframe: String,
    private val note: String? = null,
    private val maxFrames: Int = DEFAULT_MAX_FRAMES_PER_RUN
) {

    /** Narrow transport abstraction so tests can inject behaviour without Android. */
    fun interface VideoFrameImageGateway {
        suspend fun analyzeImage(input: PadraImageInput): PadraImageGatewayResult
    }

    data class FrameOutcome(
        val assetId: String,
        val frameOffsetMillis: Long,
        val result: PadraImageGatewayResult?,
        val skipped: Boolean,
        val validationMessage: String?
    )

    data class Outcome(
        val requestedFrames: Int,
        val droppedFrames: Int,
        val gatewayCalls: Int,
        val succeeded: Int,
        val failed: Int,
        val skipped: Int,
        val frames: List<FrameOutcome>
    ) {
        fun summaryFa(): String = when {
            requestedFrames == 0 -> "هیچ فریمی برای ارسال وجود نداشت."
            else -> buildString {
                append(requestedFrames).append(" فریم پردازش شد: ")
                append(succeeded).append(" موفق، ").append(failed).append(" ناموفق")
                if (skipped > 0) append("، ").append(skipped).append(" پیش از ارسال رد شد")
                append(".")
                if (droppedFrames > 0) append(" ").append(droppedFrames)
                    .append(" فریم از سقف مجاز کنار گذاشته شد.")
            }
        }
    }

    /** Honest pre-flight report; the caller can show this before any upload. */
    fun preFlightErrors(frames: List<VideoFramePayload>): List<String> = buildList {
        if (frames.isEmpty()) add("هیچ فریمی برای تحلیل استخراج نشده است؛ ویدئو را دوباره انتخاب کن.")
        if (frames.size > maxFrames) {
            add("تعداد فریم‌ها از سقف $maxFrames در هر اجرا بیشتر است؛ فقط $maxFrames فریم اول ارسال می‌شود.")
        }
        if (instrument !in PadraImageInput.SUPPORTED_INSTRUMENTS) add("نماد برای درگاه تصویر پشتیبانی نمی‌شود.")
        if (timeframe !in PadraImageInput.SUPPORTED_TIMEFRAMES) add("تایم‌فریم برای درگاه تصویر پشتیبانی نمی‌شود.")
        frames.take(maxFrames).forEachIndexed { index, frame ->
            if (frame.imageBytes.isEmpty()) add("فریم " + (index + 1) + " خالی است.")
            if (frame.mimeType !in PadraImageInput.SUPPORTED_MIME) {
                add("قالب فریم " + (index + 1) + " پشتیبانی نمی‌شود (فقط JPEG، PNG، WebP).")
            }
            if (frame.frameOffsetMillis < 0L) add("زمان فریم " + (index + 1) + " معتبر نیست.")
        }
    }

    suspend fun analyze(frames: List<VideoFramePayload>, requestIdSeed: String): Outcome {
        val usable = if (maxFrames <= 0) emptyList() else frames.take(maxFrames)
        val outcomes = mutableListOf<FrameOutcome>()
        usable.forEachIndexed { index, frame ->
            val noteText = buildString {
                append("frame_offset_ms=").append(frame.frameOffsetMillis)
                append("; asset=").append(frame.assetId)
                note?.takeIf { it.isNotBlank() }?.let { append("; ").append(it.take(400)) }
            }
            val input = PadraImageInput(
                bytes = frame.imageBytes,
                mimeType = frame.mimeType,
                instrument = instrument,
                timeframe = timeframe,
                note = noteText.takeIf { it.length <= 1_000 },
                requestId = requestIdSeed.take(100) + "-f" + index
            )
            val validation = input.validationError()
            if (validation != null) {
                outcomes += FrameOutcome(
                    assetId = frame.assetId,
                    frameOffsetMillis = frame.frameOffsetMillis,
                    result = null,
                    skipped = true,
                    validationMessage = validation
                )
                return@forEachIndexed
            }
            val result = gateway.analyzeImage(input)
            outcomes += FrameOutcome(
                assetId = frame.assetId,
                frameOffsetMillis = frame.frameOffsetMillis,
                result = result,
                skipped = false,
                validationMessage = null
            )
        }
        return Outcome(
            requestedFrames = usable.size,
            droppedFrames = (frames.size - usable.size).coerceAtLeast(0),
            gatewayCalls = outcomes.count { !it.skipped },
            succeeded = outcomes.count { it.result is PadraImageGatewayResult.Success },
            failed = outcomes.count { !it.skipped && it.result is PadraImageGatewayResult.Failure },
            skipped = outcomes.count { it.skipped },
            frames = outcomes
        )
    }

    companion object {
        /** Each frame is a full 2 MB-class upload; keep a per-run cap on data volume. */
        const val DEFAULT_MAX_FRAMES_PER_RUN = 12

        fun backendInstrumentFor(marketLabel: String): String = when (marketLabel) {
            "طلای ۱۸ عیار" -> "GOLD18_IR"
            "مظنه آب‌شده" -> "MELTED_GOLD_IR"
            "اونس جهانی XAU/USD" -> "XAUUSD"
            else -> "UNKNOWN"
        }

        fun backendTimeframeCode(timeframe: Timeframe): String = when (timeframe) {
            Timeframe.M1 -> "M1"
            Timeframe.M5 -> "M5"
            Timeframe.M10 -> "M10"
            Timeframe.M15 -> "M15"
            Timeframe.M30 -> "M30"
            Timeframe.H1 -> "H1"
            Timeframe.H2 -> "H2"
            else -> "UNKNOWN"
        }
    }
}
