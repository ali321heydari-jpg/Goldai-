package com.goldai.analyst.analysis

/**
 * Transport-neutral contract for a trusted backend to call remote or local models.
 * Implementations must live server-side; never embed OpenAI/Gemini secrets in Android.
 */
enum class AiTask { CHART_IMAGE_REVIEW, MARKET_CONTEXT_REVIEW, REPORT_CRITIQUE }
enum class AiProviderMode { OPENAI, GEMINI, PADRA_LOCAL }

data class AiEvidenceInput(
    val id: String,
    val description: String,
    val source: String,
    val observedAtMillis: Long
) {
    fun isValid(): Boolean = id.isNotBlank() && description.isNotBlank() &&
        source.isNotBlank() && observedAtMillis >= 0L
}

data class AiAnalysisRequest(
    val requestId: String,
    val task: AiTask,
    val instrument: String,
    val timeframe: String,
    val createdAtMillis: Long,
    val dataAsOfMillis: Long,
    val evidence: List<AiEvidenceInput>,
    val userQuestion: String? = null,
    val contractVersion: Int = 1
) {
    fun validationError(): String? {
        if (requestId.isBlank()) return "شناسه درخواست خالی است."
        if (instrument.isBlank() || timeframe.isBlank()) return "نماد یا تایم‌فریم مشخص نیست."
        if (createdAtMillis < 0L || dataAsOfMillis < 0L || dataAsOfMillis > createdAtMillis) return "زمان داده نامعتبر است."
        if (contractVersion != 1) return "نسخه قرارداد پشتیبانی نمی‌شود."
        if (evidence.isEmpty() || evidence.any { !it.isValid() }) return "شواهد معتبر برای تحلیل وجود ندارد."
        return null
    }
}

data class AiAnalysisResponse(
    val requestId: String,
    val provider: AiProviderMode,
    val modelVersion: String,
    val bias: DirectionalBias,
    val summary: String,
    val evidenceIds: List<String>,
    val limitations: List<String>,
    val generatedAtMillis: Long,
    val dataAsOfMillis: Long,
    val confidence: Double
) {
    fun validationError(request: AiAnalysisRequest, nowMillis: Long): String? {
        if (requestId != request.requestId) return "شناسه پاسخ با درخواست مطابقت ندارد."
        if (modelVersion.isBlank() || summary.isBlank()) return "نسخه مدل یا خلاصه تحلیل خالی است."
        if (generatedAtMillis < 0L || generatedAtMillis > nowMillis) return "زمان پاسخ معتبر نیست."
        if (dataAsOfMillis != request.dataAsOfMillis || dataAsOfMillis > generatedAtMillis) return "پاسخ به داده هم‌زمان با درخواست متصل نیست."
        if (!confidence.isFinite() || confidence !in 0.0..1.0) return "مقدار اطمینان معتبر نیست."
        val allowedIds = request.evidence.map { it.id }.toSet()
        if (evidenceIds.isEmpty() || evidenceIds.any { it !in allowedIds }) return "ارجاع شواهد پاسخ معتبر نیست."
        if (limitations.any { it.isBlank() }) return "محدودیت‌های پاسخ نامعتبرند."
        return null
    }
}

/** Backend implementations: OpenAI, Gemini, and PADRA's local model use the same contract. */
interface AiProviderAdapter {
    val provider: AiProviderMode
    suspend fun analyze(request: AiAnalysisRequest): AiAnalysisResponse
}

/** Router intentionally has no default provider: unavailable providers must be explicit. */
interface AiProviderRouter {
    suspend fun analyze(request: AiAnalysisRequest, providers: Set<AiProviderMode>): List<AiAnalysisResponse>
}
