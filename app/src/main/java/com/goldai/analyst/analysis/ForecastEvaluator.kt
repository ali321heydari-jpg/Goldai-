package com.goldai.analyst.analysis

/**
 * Offline evaluation primitives for research and simulation only.
 * These records classify a forecast against a later observed market move;
 * they are not trade instructions and never produce entry/exit levels.
 */
enum class ForecastClass { UP, DOWN, FLAT, ABSTAIN }
enum class EvaluationStatus { PENDING, SCORED, INVALID }

data class DirectionalForecast(
    val forecastId: String,
    val instrument: String,
    val createdAtMillis: Long,
    val horizonMillis: Long,
    val referencePrice: Double,
    val predictedClass: ForecastClass,
    val flatThresholdFraction: Double,
    val modelVersion: String,
    val dataSnapshotId: String,
    /** Latest market-data timestamp visible to the forecaster; must not exceed creation time. */
    val dataAsOfMillis: Long = createdAtMillis
) {
    fun validationErrors(): List<String> {
        val errors = mutableListOf<String>()
        if (forecastId.isBlank()) errors += "شناسه پیش‌بینی الزامی است."
        if (instrument.isBlank()) errors += "نماد ابزار الزامی است."
        if (createdAtMillis < 0L || horizonMillis <= 0L) errors += "زمان یا افق پیش‌بینی نامعتبر است."
        if (!referencePrice.isFinite() || referencePrice <= 0.0) errors += "قیمت مرجع نامعتبر است."
        if (!flatThresholdFraction.isFinite() || flatThresholdFraction < 0.0 || flatThresholdFraction >= 1.0) {
            errors += "آستانه حرکت خنثی نامعتبر است."
        }
        if (modelVersion.isBlank() || dataSnapshotId.isBlank()) errors += "نسخه مدل و شناسه داده الزامی است."
        if (dataAsOfMillis < 0L || dataAsOfMillis > createdAtMillis) {
            errors += "زمان داده ورودی نمی‌تواند بعد از زمان تولید پیش‌بینی باشد؛ احتمال نشت اطلاعات آینده وجود دارد."
        }
        return errors
    }
}

data class RealizedObservation(
    val instrument: String,
    val observedAtMillis: Long,
    val close: Double,
    val source: String
) {
    fun isValid(): Boolean =
        instrument.isNotBlank() && observedAtMillis >= 0L &&
            close.isFinite() && close > 0.0 && source.isNotBlank()
}

data class ForecastEvaluation(
    val forecastId: String,
    val status: EvaluationStatus,
    val predictedClass: ForecastClass,
    val realizedClass: ForecastClass?,
    val referencePrice: Double,
    val realizedPrice: Double?,
    val absoluteReturnFraction: Double?,
    val isCorrect: Boolean?,
    val evaluatedAtMillis: Long?,
    val reason: String?
)

object ForecastEvaluator {
    fun evaluate(
        forecast: DirectionalForecast,
        observation: RealizedObservation,
        evaluatedAtMillis: Long
    ): ForecastEvaluation {
        val errors = forecast.validationErrors()
        if (errors.isNotEmpty()) return invalid(forecast, errors.joinToString(" "))
        if (!observation.isValid()) return invalid(forecast, "مشاهده واقعی نامعتبر است.")
        if (observation.instrument != forecast.instrument) return invalid(forecast, "نماد مشاهده با پیش‌بینی یکسان نیست.")
        if (evaluatedAtMillis < 0L || observation.observedAtMillis > evaluatedAtMillis) {
            return invalid(forecast, "زمان ارزیابی نامعتبر است.")
        }
        val dueAt = forecast.createdAtMillis + forecast.horizonMillis
        if (dueAt < forecast.createdAtMillis || observation.observedAtMillis < dueAt) {
            return ForecastEvaluation(
                forecast.forecastId, EvaluationStatus.PENDING, forecast.predictedClass,
                null, forecast.referencePrice, null, null, null, null,
                "افق زمانی پیش‌بینی هنوز کامل نشده است."
            )
        }
        if (evaluatedAtMillis < observation.observedAtMillis) {
            return invalid(forecast, "زمان ارزیابی پیش از مشاهده واقعی است.")
        }

        val change = (observation.close - forecast.referencePrice) / forecast.referencePrice
        val threshold = forecast.flatThresholdFraction
        val realized = when {
            change > threshold -> ForecastClass.UP
            change < -threshold -> ForecastClass.DOWN
            else -> ForecastClass.FLAT
        }
        val correct = forecast.predictedClass != ForecastClass.ABSTAIN &&
            forecast.predictedClass == realized
        return ForecastEvaluation(
            forecast.forecastId, EvaluationStatus.SCORED, forecast.predictedClass,
            realized, forecast.referencePrice, observation.close, kotlin.math.abs(change),
            correct, evaluatedAtMillis, null
        )
    }

    private fun invalid(forecast: DirectionalForecast, reason: String) =
        ForecastEvaluation(
            forecast.forecastId, EvaluationStatus.INVALID, forecast.predictedClass,
            null, forecast.referencePrice, null, null, null, null, reason
        )
}

/** Aggregates classification quality without hiding abstentions or pending records. */
data class ForecastMetrics(
    val totalRecords: Int,
    val scoredRecords: Int,
    val pendingRecords: Int,
    val invalidRecords: Int,
    val abstainedRecords: Int,
    val correctScoredRecords: Int,
    val directionalAccuracy: Double?,
    val coverage: Double?
)

object ForecastMetricsCalculator {
    fun calculate(records: List<ForecastEvaluation>): ForecastMetrics {
        val scored = records.filter { it.status == EvaluationStatus.SCORED }
        val directional = scored.filter { it.predictedClass != ForecastClass.ABSTAIN }
        val correct = directional.count { it.isCorrect == true }
        return ForecastMetrics(
            totalRecords = records.size,
            scoredRecords = scored.size,
            pendingRecords = records.count { it.status == EvaluationStatus.PENDING },
            invalidRecords = records.count { it.status == EvaluationStatus.INVALID },
            abstainedRecords = records.count { it.predictedClass == ForecastClass.ABSTAIN },
            correctScoredRecords = correct,
            directionalAccuracy = if (directional.isEmpty()) null else correct.toDouble() / directional.size,
            coverage = if (scored.isEmpty()) null else directional.size.toDouble() / scored.size
        )
    }
}
