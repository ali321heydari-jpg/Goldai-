package com.goldai.analyst.analysis

import org.junit.Assert.*
import org.junit.Test

class MarketRegimeEvaluationTest {
    private fun samples(count: Int) = (0 until count).map { i ->
        val label = if (i % 2 == 0) RegimeFeatureLabel.TRENDING else RegimeFeatureLabel.RANGING
        RegimeEvaluationSample(i.toLong(), setOf(label), setOf(label))
    }

    @Test fun chronologicalSplitPreservesOrderAndAppliesEmbargo() {
        val result = ChronologicalRegimeSplitter.split(samples(100), 0.6, 0.2, 3)!!
        assertEquals(60, result.training.size)
        assertEquals(17, result.validation.size)
        assertEquals(17, result.test.size)
        assertEquals(6, result.embargoedCount)
        assertTrue(result.isDisjoint)
        assertTrue(result.training.last().asOfMillis < result.validation.first().asOfMillis)
        assertTrue(result.validation.last().asOfMillis < result.test.first().asOfMillis)
    }

    @Test fun splitterRejectsUnorderedAndInvalidFractions() {
        assertNull(ChronologicalRegimeSplitter.split(samples(20).reversed()))
        assertNull(ChronologicalRegimeSplitter.split(samples(20), 0.8, 0.3))
        assertNull(ChronologicalRegimeSplitter.split(samples(20), embargoSamples = 100))
    }

    @Test fun metricsReportPerfectMultiLabelClassificationAndCoverage() {
        val input = listOf(
            RegimeEvaluationSample(1, setOf(RegimeFeatureLabel.TRENDING, RegimeFeatureLabel.HIGH_VOLATILITY),
                setOf(RegimeFeatureLabel.TRENDING, RegimeFeatureLabel.HIGH_VOLATILITY)),
            RegimeEvaluationSample(2, setOf(RegimeFeatureLabel.RANGING),
                setOf(RegimeFeatureLabel.RANGING)),
            RegimeEvaluationSample(3, setOf(RegimeFeatureLabel.UNCLASSIFIED),
                setOf(RegimeFeatureLabel.UNCLASSIFIED))
        )
        val result = RegimeEvaluationMetricsCalculator.calculate(input)!!
        assertEquals(1.0, result.exactSetAccuracy, 0.0)
        assertEquals(2.0 / 3.0, result.coverage, 0.000001)
        assertEquals(1.0, result.macroF1, 0.0)
    }

    @Test fun metricsRejectEmptyDataset() {
        assertNull(RegimeEvaluationMetricsCalculator.calculate(emptyList()))
    }
}
