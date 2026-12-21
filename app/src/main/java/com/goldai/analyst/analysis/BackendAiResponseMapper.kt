package com.goldai.analyst.analysis

/**
 * Wire DTOs for the normalized /v1/analyze response.
 * Keep these independent from JSON libraries so the transport adapter can decode them
 * with the application's chosen serializer without leaking transport concerns inward.
 */
data class BackendAiEnvelope(
    val contractVersion: Int,
    val requestId: String,
    val generatedAtMillis: Long,
    val dataAsOfMillis: Long,
    val providers: List<BackendAiProviderResult>,
    val consensus: BackendAiConsensus
)

data class BackendAiProviderResult(
    val requestId: String?,
    val provider: String,
    val modelVersion: String?,
    val bias: String?,
    val summary: String?,
    val evidenceIds: List<String>?,
    val limitations: List<String>?,
    val generatedAtMillis: Long?,
    val dataAsOfMillis: Long?,
    val confidence: Double?,
    val error: String? = null
)

data class BackendAiConsensus(
    val bias: String,
    val acceptedProviders: List<String>,
    val agreementRatio: Double,
    val rationale: String
)

data class BackendAiMappingResult(
    val responses: List<AiAnalysisResponse>,
    val failedProviders: Map<AiProviderMode, String>,
    val envelopeError: String? = null
)

/**
 * Maps only validated provider assessments. The backend's consensus is informational:
 * Android recomputes consensus from individually validated provider responses.
 */
object BackendAiResponseMapper {
    fun map(
        envelope: BackendAiEnvelope,
        request: AiAnalysisRequest,
        nowMillis: Long
    ): BackendAiMappingResult {
        if (envelope.contractVersion != 1) return invalid("نسخه پاسخ بک‌اند پشتیبانی نمی‌شود.")
        if (envelope.requestId != request.requestId) return invalid("شناسه پاسخ بک‌اند با درخواست مطابقت ندارد.")
        if (envelope.dataAsOfMillis != request.dataAsOfMillis) return invalid("زمان داده پاسخ بک‌اند با درخواست مطابقت ندارد.")
        if (envelope.generatedAtMillis < 0L || envelope.generatedAtMillis > nowMillis ||
            envelope.dataAsOfMillis > envelope.generatedAtMillis) {
            return invalid("زمان‌بندی پاسخ بک‌اند معتبر نیست.")
        }
        if (!envelope.consensus.agreementRatio.isFinite() ||
            envelope.consensus.agreementRatio !in 0.0..1.0) {
            return invalid("نسبت توافق بک‌اند معتبر نیست.")
        }

        val responses = mutableListOf<AiAnalysisResponse>()
        val failures = linkedMapOf<AiProviderMode, String>()
        val seen = mutableSetOf<AiProviderMode>()
        envelope.providers.forEach { item ->
            val provider = when (item.provider) {
                "OPENAI" -> AiProviderMode.OPENAI
                "GEMINI" -> AiProviderMode.GEMINI
                "PADRA_LOCAL" -> AiProviderMode.PADRA_LOCAL
                "FAILED" -> null
                else -> return invalid("ارائه‌دهنده ناشناخته در پاسخ بک‌اند.")
            }
            if (provider == null) return@forEach
            if (!seen.add(provider)) {
                failures[provider] = "پاسخ تکراری از یک ارائه‌دهنده دریافت شد."
                responses.removeAll { it.provider == provider }
                return@forEach
            }
            if (item.error != null) {
                failures[provider] = item.error
                return@forEach
            }
            val bias = when (item.bias) {
                "BULLISH" -> DirectionalBias.BULLISH
                "BEARISH" -> DirectionalBias.BEARISH
                "NEUTRAL" -> DirectionalBias.NEUTRAL
                "ABSTAIN" -> DirectionalBias.ABSTAIN
                else -> null
            }
            if (bias == null) {
                failures[provider] = "سوگیری پاسخ ارائه‌دهنده نامعتبر است."
                return@forEach
            }
            val response = AiAnalysisResponse(
                requestId = item.requestId.orEmpty(),
                provider = provider,
                modelVersion = item.modelVersion.orEmpty(),
                bias = bias,
                summary = item.summary.orEmpty(),
                evidenceIds = item.evidenceIds.orEmpty(),
                limitations = item.limitations.orEmpty(),
                generatedAtMillis = item.generatedAtMillis ?: -1L,
                dataAsOfMillis = item.dataAsOfMillis ?: -1L,
                confidence = item.confidence ?: Double.NaN
            )
            val error = response.validationError(request, nowMillis)
            if (error != null) failures[provider] = error else responses += response
        }
        return BackendAiMappingResult(responses, failures)
    }

    private fun invalid(message: String) = BackendAiMappingResult(
        responses = emptyList(),
        failedProviders = emptyMap(),
        envelopeError = message
    )
}
