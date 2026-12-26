package com.goldai.analyst.analysis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiConsensusEngineTest {
    private fun assessment(provider: AiProvider, bias: DirectionalBias, dataAt: Long = 9_000L) =
        AiAssessment(provider, "test-model", bias, 9_500L, dataAt, 0.99, listOf("fixture:chart-1"))

    @Test fun twoOfThreeMatchingVotesProduceResearchBias() {
        val result = AiConsensusEngine.evaluate(
            listOf(
                assessment(AiProvider.OPENAI, DirectionalBias.BULLISH),
                assessment(AiProvider.GEMINI, DirectionalBias.BULLISH),
                assessment(AiProvider.PADRA_LOCAL, DirectionalBias.BEARISH)
            ), nowMillis = 10_000L, maxDataAgeMillis = 2_000L
        )
        assertEquals(DirectionalBias.BULLISH, result.bias)
        assertEquals(2.0 / 3.0, result.agreementRatio, 0.0001)
        assertTrue(result.isActionableForResearch)
    }

    @Test fun twoConflictingVotesAbstain() {
        val result = AiConsensusEngine.evaluate(
            listOf(
                assessment(AiProvider.OPENAI, DirectionalBias.BULLISH),
                assessment(AiProvider.GEMINI, DirectionalBias.BEARISH)
            ), 10_000L, 2_000L
        )
        assertEquals(DirectionalBias.ABSTAIN, result.bias)
        assertFalse(result.isActionableForResearch)
    }

    @Test fun staleAssessmentIsRejected() {
        val result = AiConsensusEngine.evaluate(
            listOf(
                assessment(AiProvider.OPENAI, DirectionalBias.BULLISH, dataAt = 1_000L),
                assessment(AiProvider.GEMINI, DirectionalBias.BULLISH)
            ), 10_000L, 2_000L
        )
        assertEquals(DirectionalBias.ABSTAIN, result.bias)
        assertTrue(result.rejectedReasons.containsKey(AiProvider.OPENAI))
    }

    @Test fun oneProviderCannotCreateConsensus() {
        val result = AiConsensusEngine.evaluate(
            listOf(assessment(AiProvider.OPENAI, DirectionalBias.BULLISH)),
            10_000L, 2_000L
        )
        assertEquals(DirectionalBias.ABSTAIN, result.bias)
    }

    @Test fun modelConfidenceDoesNotOverrideMajority() {
        val result = AiConsensusEngine.evaluate(
            listOf(
                assessment(AiProvider.OPENAI, DirectionalBias.BULLISH),
                assessment(AiProvider.GEMINI, DirectionalBias.BEARISH),
                assessment(AiProvider.PADRA_LOCAL, DirectionalBias.BEARISH).copy(confidence = 0.01)
            ), 10_000L, 2_000L
        )
        assertEquals(DirectionalBias.BEARISH, result.bias)
    }

    @Test fun unanimousBullishProvidersProduceResearchBias() {
        val result = AiConsensusEngine.evaluate(
            listOf(
                assessment(AiProvider.OPENAI, DirectionalBias.BULLISH),
                assessment(AiProvider.GEMINI, DirectionalBias.BULLISH)
            ), 10_000L, 2_000L
        )
        assertEquals(DirectionalBias.BULLISH, result.bias)
        assertEquals(1.0, result.agreementRatio, 0.0001)
    }

    @Test fun bullishAndNeutralProvidersMustAbstain() {
        val result = AiConsensusEngine.evaluate(
            listOf(
                assessment(AiProvider.OPENAI, DirectionalBias.BULLISH),
                assessment(AiProvider.GEMINI, DirectionalBias.NEUTRAL)
            ), 10_000L, 2_000L
        )
        assertEquals(DirectionalBias.ABSTAIN, result.bias)
        assertEquals(0.5, result.agreementRatio, 0.0001)
    }

    @Test fun duplicateProviderCannotIncreaseConsensusCoverage() {
        val result = AiConsensusEngine.evaluate(
            listOf(
                assessment(AiProvider.OPENAI, DirectionalBias.BULLISH),
                assessment(AiProvider.OPENAI, DirectionalBias.BULLISH),
                assessment(AiProvider.GEMINI, DirectionalBias.BEARISH)
            ), 10_000L, 2_000L
        )
        assertEquals(DirectionalBias.ABSTAIN, result.bias)
        assertTrue(result.rejectedReasons.containsKey(AiProvider.OPENAI))
    }
}
