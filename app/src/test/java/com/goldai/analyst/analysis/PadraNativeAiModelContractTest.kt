package com.goldai.analyst.analysis

import org.junit.Assert.*
import org.junit.Test

class PadraNativeAiModelContractTest {
    @Test fun featureVectorAcceptsCorrectFiniteSchema() {
        val vector = PadraNativeAiFeatureVector(1, List(12) { 0.1f }, 100L)
        assertNull(vector.validationError())
    }

    @Test fun featureVectorRejectsWrongLength() {
        val vector = PadraNativeAiFeatureVector(1, List(11) { 0.1f }, 100L)
        assertNotNull(vector.validationError())
    }

    @Test fun featureVectorRejectsNanAndOutOfRange() {
        assertNotNull(PadraNativeAiFeatureVector(1, List(11) { 0.1f } + Float.NaN, 100L).validationError())
        assertNotNull(PadraNativeAiFeatureVector(1, List(11) { 0.1f } + 11f, 100L).validationError())
    }

    @Test fun featureVectorRejectsUnsupportedSchemaAndNegativeTime() {
        assertNotNull(PadraNativeAiFeatureVector(2, List(12) { 0f }, 100L).validationError())
        assertNotNull(PadraNativeAiFeatureVector(1, List(12) { 0f }, -1L).validationError())
    }

    @Test fun modelOutputAcceptsNormalizedProbabilities() {
        val output = PadraNativeAiModelOutput(1, listOf(0.1f, 0.7f, 0.1f, 0.1f), 100L)
        assertNull(output.validationError(100L))
        assertEquals(MarketRegime.RANGING, output.mostLikelyRegime())
    }

    @Test fun modelOutputRejectsInvalidProbabilityDistribution() {
        assertNotNull(PadraNativeAiModelOutput(1, listOf(0.1f, 0.7f, 0.1f, 0.2f), 100L).validationError(100L))
        assertNotNull(PadraNativeAiModelOutput(1, listOf(0.1f, 0.7f, Float.NaN, 0.2f), 100L).validationError(100L))
    }

    @Test fun modelOutputMustMatchInputTimestamp() {
        val output = PadraNativeAiModelOutput(1, listOf(0.25f, 0.25f, 0.25f, 0.25f), 99L)
        assertNotNull(output.validationError(100L))
    }
}
