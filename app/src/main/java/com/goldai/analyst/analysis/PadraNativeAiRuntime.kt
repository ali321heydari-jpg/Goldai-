package com.goldai.analyst.analysis

/**
 * PADRA Native AI is a separately versioned component, not the deterministic
 * TechnicalAnalysisEngine. A real runtime must implement this contract.
 *
 * This file intentionally provides contracts only: it does not pretend that
 * model weights, training, or a production inference runtime already exist.
 */
data class PadraNativeAiMetadata(
    val modelId: String,
    val modelVersion: String,
    val runtimeVersion: String,
    val artifactDigest: String?,
    val trainedAtMillis: Long?,
    val supportedTasks: Set<AiTask>,
    val isLocallyExecutable: Boolean
) {
    fun validationError(): String? {
        if (modelId.isBlank() || modelVersion.isBlank() || runtimeVersion.isBlank()) {
            return "مشخصات مدل PADRA AI ناقص است."
        }
        if (trainedAtMillis != null && trainedAtMillis < 0L) {
            return "زمان آموزش مدل معتبر نیست."
        }
        if (artifactDigest != null && !artifactDigest.matches(Regex("[a-fA-F0-9]{64}"))) {
            return "هش فایل مدل معتبر نیست."
        }
        if (supportedTasks.isEmpty()) return "وظیفه پشتیبانی‌شده‌ای برای مدل ثبت نشده است."
        return null
    }
}

enum class PadraNativeAiAvailability {
    NOT_INSTALLED,
    MODEL_ARTIFACT_MISSING,
    RUNTIME_UNAVAILABLE,
    READY,
    ERROR
}

data class PadraNativeAiHealth(
    val availability: PadraNativeAiAvailability,
    val metadata: PadraNativeAiMetadata?,
    val detail: String?,
    val checkedAtMillis: Long
)

/**
 * Implementations must run inference locally and must not require vendor API keys.
 * The model returns an educational explanation tied to the exact evidence snapshot.
 */
interface PadraNativeAiRuntime {
    suspend fun healthCheck(nowMillis: Long): PadraNativeAiHealth
    suspend fun analyze(request: AiAnalysisRequest): AiAnalysisResponse
}
