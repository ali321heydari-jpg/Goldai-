package com.goldai.analyst.analysis

/**
 * A timestamped, human/research-reviewed target paired with a classifier output.
 * The target must be defined independently of future returns.
 */
data class RegimeEvaluationSample(
    val asOfMillis: Long,
    val expectedLabels: Set<RegimeFeatureLabel>,
    val predictedLabels: Set<RegimeFeatureLabel>
)

data class ChronologicalRegimeSplit(
    val training: List<RegimeEvaluationSample>,
    val validation: List<RegimeEvaluationSample>,
    val test: List<RegimeEvaluationSample>,
    val embargoedCount: Int
) {
    val isDisjoint: Boolean
        get() {
            val ids = training.map { it.asOfMillis } + validation.map { it.asOfMillis } + test.map { it.asOfMillis }
            return ids.size == ids.toSet().size
        }
}

/**
 * Deterministic chronological split. Samples are never shuffled.
 * Embargo rows are removed between partitions to reduce overlap leakage.
 */
object ChronologicalRegimeSplitter {
    fun split(
        samples: List<RegimeEvaluationSample>,
        trainingFraction: Double = 0.6,
        validationFraction: Double = 0.2,
        embargoSamples: Int = 0
    ): ChronologicalRegimeSplit? {
        if (samples.size < 5 || embargoSamples < 0) return null
        if (!trainingFraction.isFinite() || !validationFraction.isFinite() ||
            trainingFraction <= 0.0 || validationFraction <= 0.0 ||
            trainingFraction + validationFraction >= 1.0
        ) return null
        if (samples.any { it.asOfMillis < 0L || it.expectedLabels.isEmpty() || it.predictedLabels.isEmpty() }) return null
        if (samples.zipWithNext().any { (a, b) -> b.asOfMillis <= a.asOfMillis }) return null

        val trainEnd = (samples.size * trainingFraction).toInt()
        val validationEnd = (samples.size * (trainingFraction + validationFraction)).toInt()
        val validationStart = trainEnd + embargoSamples
        val testStart = validationEnd + embargoSamples
        if (trainEnd < 1 || validationStart >= validationEnd || testStart >= samples.size) return null

        return ChronologicalRegimeSplit(
            training = samples.subList(0, trainEnd).toList(),
            validation = samples.subList(validationStart, validationEnd).toList(),
            test = samples.subList(testStart, samples.size).toList(),
            embargoedCount = (validationStart - trainEnd) + (testStart - validationEnd)
        )
    }
}

data class RegimeClassMetrics(
    val label: RegimeFeatureLabel,
    val precision: Double,
    val recall: Double,
    val f1: Double,
    val support: Int
)

data class RegimeEvaluationMetrics(
    val sampleCount: Int,
    val exactSetAccuracy: Double,
    val coverage: Double,
    val macroF1: Double,
    val perLabel: List<RegimeClassMetrics>
)

/** Multi-label metrics; UNCLASSIFIED is retained as a real abstention label. */
object RegimeEvaluationMetricsCalculator {
    fun calculate(samples: List<RegimeEvaluationSample>): RegimeEvaluationMetrics? {
        if (samples.isEmpty() || samples.any { it.expectedLabels.isEmpty() || it.predictedLabels.isEmpty() }) return null
        // Macro-F1 is averaged over labels observed in ground truth or predictions.
        // Absent labels are not treated as zero-performing classes.
        val labels = samples
            .flatMap { it.expectedLabels + it.predictedLabels }
            .toSet()
            .sortedBy { it.ordinal }
        val perLabel = labels.map { label ->
            val tp = samples.count { label in it.expectedLabels && label in it.predictedLabels }
            val fp = samples.count { label !in it.expectedLabels && label in it.predictedLabels }
            val fn = samples.count { label in it.expectedLabels && label !in it.predictedLabels }
            val precision = if (tp + fp == 0) 0.0 else tp.toDouble() / (tp + fp)
            val recall = if (tp + fn == 0) 0.0 else tp.toDouble() / (tp + fn)
            val f1 = if (precision + recall == 0.0) 0.0 else 2.0 * precision * recall / (precision + recall)
            RegimeClassMetrics(label, precision, recall, f1, tp + fn)
        }
        return RegimeEvaluationMetrics(
            sampleCount = samples.size,
            exactSetAccuracy = samples.count { it.expectedLabels == it.predictedLabels }.toDouble() / samples.size,
            coverage = samples.count { it.predictedLabels != setOf(RegimeFeatureLabel.UNCLASSIFIED) }.toDouble() / samples.size,
            macroF1 = perLabel.map { it.f1 }.average(),
            perLabel = perLabel
        )
    }
}
