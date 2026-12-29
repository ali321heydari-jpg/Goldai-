package com.goldai.analyst.analysis

/**
 * Versioned, model-facing contract for PADRA's independent on-device ML component.
 *
 * This is a tensor/data contract, not a trained model or inference implementation.
 * Feature ordering and normalization are frozen by schemaVersion.
 */
object PadraNativeAiModelContract {
    const val SCHEMA_VERSION = 1
    const val INPUT_TENSOR_NAME = "chart_features"
    const val OUTPUT_TENSOR_NAME = "market_regime"
    const val INPUT_FEATURE_COUNT = 12
    const val OUTPUT_CLASS_COUNT = 4

    val featureNames = listOf(
        "return_1", "return_5", "return_20",
        "normalized_range", "candle_body_ratio", "upper_wick_ratio",
        "lower_wick_ratio", "realized_volatility_20",
        "ema_spread_atr", "rsi_centered",
        "atr_percent", "volume_zscore"
    )

    val outputClasses = listOf(
        MarketRegime.TRENDING,
        MarketRegime.RANGING,
        MarketRegime.HIGH_VOLATILITY,
        MarketRegime.UNCERTAIN
    )
}

enum class MarketRegime { TRENDING, RANGING, HIGH_VOLATILITY, UNCERTAIN }

/** Values must already be normalized using statistics stored with the model artifact. */
data class PadraNativeAiFeatureVector(
    val schemaVersion: Int,
    val values: List<Float>,
    val dataAsOfMillis: Long
) {
    fun validationError(): String? {
        if (schemaVersion != PadraNativeAiModelContract.SCHEMA_VERSION) {
            return "نسخه ویژگی‌های ورودی با مدل سازگار نیست."
        }
        if (values.size != PadraNativeAiModelContract.INPUT_FEATURE_COUNT) {
            return "تعداد ویژگی‌های ورودی مدل PADRA معتبر نیست."
        }
        if (values.any { !it.isFinite() || it !in -10f..10f }) {
            return "ویژگی ورودی خارج از محدوده معتبر یا غیرعددی است."
        }
        if (dataAsOfMillis < 0L) return "زمان داده ورودی معتبر نیست."
        return null
    }
}

/** Probabilities are descriptive model outputs, never trade instructions. */
data class PadraNativeAiModelOutput(
    val schemaVersion: Int,
    val probabilities: List<Float>,
    val dataAsOfMillis: Long
) {
    fun validationError(expectedDataAsOfMillis: Long): String? {
        if (schemaVersion != PadraNativeAiModelContract.SCHEMA_VERSION) {
            return "نسخه خروجی مدل پشتیبانی نمی‌شود."
        }
        if (probabilities.size != PadraNativeAiModelContract.OUTPUT_CLASS_COUNT) {
            return "تعداد کلاس‌های خروجی مدل معتبر نیست."
        }
        if (probabilities.any { !it.isFinite() || it !in 0f..1f }) {
            return "احتمال خروجی مدل معتبر نیست."
        }
        if (kotlin.math.abs(probabilities.sum() - 1f) > 0.001f) {
            return "مجموع احتمال‌های خروجی باید برابر یک باشد."
        }
        if (dataAsOfMillis != expectedDataAsOfMillis || dataAsOfMillis < 0L) {
            return "خروجی مدل به نسخه زمانی داده ورودی متصل نیست."
        }
        return null
    }

    fun mostLikelyRegime(): MarketRegime? {
        if (validationError(dataAsOfMillis) != null) return null
        val index = probabilities.indices.maxByOrNull { probabilities[it] } ?: return null
        return PadraNativeAiModelContract.outputClasses[index]
    }
}
