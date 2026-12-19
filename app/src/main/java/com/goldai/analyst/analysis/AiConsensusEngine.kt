package com.goldai.analyst.analysis

/**
 * Provider-neutral AI assessment contract. Provider adapters belong on a trusted
 * backend; Android must never hold vendor credentials. Model confidence is retained
 * for audit only and is deliberately not used as a vote weight.
 */
enum class AiProvider { OPENAI, GEMINI, PADRA_LOCAL }
enum class DirectionalBias { BULLISH, BEARISH, NEUTRAL, ABSTAIN }

data class AiAssessment(
    val provider: AiProvider,
    val modelVersion: String,
    val bias: DirectionalBias,
    val generatedAtMillis: Long,
    val dataAsOfMillis: Long,
    val confidence: Double,
    val evidenceReferences: List<String>,
    val limitations: List<String> = emptyList()
) {
    fun validationError(nowMillis: Long, maxDataAgeMillis: Long): String? {
        if (modelVersion.isBlank()) return "نسخه مدل مشخص نیست."
        if (generatedAtMillis < 0L || generatedAtMillis > nowMillis) return "زمان تولید پاسخ معتبر نیست."
        if (dataAsOfMillis < 0L || dataAsOfMillis > generatedAtMillis) return "زمان داده نامعتبر یا آینده‌نگر است."
        if (maxDataAgeMillis < 0L || nowMillis - dataAsOfMillis > maxDataAgeMillis) return "داده مورد استفاده مدل قدیمی است."
        if (!confidence.isFinite() || confidence !in 0.0..1.0) return "مقدار اطمینان مدل معتبر نیست."
        if (evidenceReferences.any { it.isBlank() }) return "ارجاع شواهد خالی است."
        if (bias != DirectionalBias.ABSTAIN && evidenceReferences.isEmpty()) return "نظر جهت‌دار باید ارجاع شواهد داشته باشد."
        return null
    }
}

data class AiConsensusResult(
    val bias: DirectionalBias,
    val acceptedProviders: List<AiProvider>,
    val rejectedReasons: Map<AiProvider, String>,
    val agreementRatio: Double,
    val rationale: String
) {
    val isActionableForResearch: Boolean
        get() = bias == DirectionalBias.BULLISH || bias == DirectionalBias.BEARISH
}

/**
 * Conservative research consensus: at least two distinct providers and a strict
 * majority of eligible directional votes are required. Disagreement, neutral votes,
 * stale data, or insufficient coverage produces ABSTAIN. This is not a trade signal.
 */
object AiConsensusEngine {
    fun evaluate(
        assessments: List<AiAssessment>,
        nowMillis: Long,
        maxDataAgeMillis: Long,
        minimumProviders: Int = 2
    ): AiConsensusResult {
        require(nowMillis >= 0L)
        require(maxDataAgeMillis >= 0L)
        require(minimumProviders in 2..AiProvider.entries.size)

        val rejected = linkedMapOf<AiProvider, String>()
        val unique = linkedMapOf<AiProvider, AiAssessment>()
        assessments.forEach { assessment ->
            if (unique.containsKey(assessment.provider)) {
                rejected[assessment.provider] = "پاسخ تکراری از یک ارائه‌دهنده نادیده گرفته شد."
            } else {
                val error = assessment.validationError(nowMillis, maxDataAgeMillis)
                if (error != null) rejected[assessment.provider] = error
                else unique[assessment.provider] = assessment
            }
        }

        val eligible = unique.values.filter { it.bias != DirectionalBias.ABSTAIN }
        if (eligible.size < minimumProviders) {
            return AiConsensusResult(
                DirectionalBias.ABSTAIN, eligible.map { it.provider }, rejected, 0.0,
                "تعداد پاسخ‌های معتبر و مستقل برای جمع‌بندی کافی نیست."
            )
        }

        val bullish = eligible.count { it.bias == DirectionalBias.BULLISH }
        val bearish = eligible.count { it.bias == DirectionalBias.BEARISH }
        val neutral = eligible.count { it.bias == DirectionalBias.NEUTRAL }
        val total = eligible.size
        val winningCount = maxOf(bullish, bearish, neutral)
        val ratio = winningCount.toDouble() / total.toDouble()
        val requiredVotes = total / 2 + 1

        val resultBias = when {
            bullish >= requiredVotes -> DirectionalBias.BULLISH
            bearish >= requiredVotes -> DirectionalBias.BEARISH
            else -> DirectionalBias.ABSTAIN
        }
        val reason = when (resultBias) {
            DirectionalBias.BULLISH -> "اکثریت سختِ مدل‌های معتبر سوگیری صعودی دارند؛ این نتیجه صرفاً پژوهشی است."
            DirectionalBias.BEARISH -> "اکثریت سختِ مدل‌های معتبر سوگیری نزولی دارند؛ این نتیجه صرفاً پژوهشی است."
            else -> "اختلاف نظر یا رأی خنثی مانع جمع‌بندی جهت‌دار شده است."
        }
        return AiConsensusResult(resultBias, eligible.map { it.provider }, rejected, ratio, reason)
    }
}
