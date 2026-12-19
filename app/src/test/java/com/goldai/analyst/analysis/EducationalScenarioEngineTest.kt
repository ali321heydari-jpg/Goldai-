package com.goldai.analyst.analysis

import org.junit.Assert.*
import org.junit.Test

class EducationalScenarioEngineTest {
    private fun analysis(
        bias: OfflineDirectionalBias = OfflineDirectionalBias.BULLISH,
        ruleStrength: Double = 0.68,
        support: Double? = 98.0,
        resistance: Double? = 110.0
    ) = OfflineAnalysisResult(
        OfflineAnalysisStatus.AVAILABLE, bias, 4, ruleStrength,
        105.0, 104.0, 101.0, 60.0, 2.0, StructureBreak.BULLISH_BOS,
        support, resistance, 1_000L, listOf("test evidence"), emptyList()
    )

    @Test fun bullishScenarioHasExplicitEntryStopAndTwoTargets() {
        val result = EducationalScenarioEngine.build(analysis())
        assertEquals(ScenarioStatus.WAIT_FOR_TRIGGER, result.status)
        assertEquals(ScenarioSide.BUY, result.side)
        assertNotNull(result.entryZone)
        assertNotNull(result.stopLoss)
        assertNotNull(result.takeProfit1)
        assertNotNull(result.takeProfit2)
        assertTrue(result.stopLoss!! < result.entryZone!!.low)
        assertTrue(result.takeProfit1!! > result.entryZone!!.high)
        assertTrue(result.takeProfit2!! > result.takeProfit1!!)
        assertTrue(result.rewardRisk1!! >= 1.5)
        assertTrue(result.trigger.isNotBlank())
        assertTrue(result.invalidation.isNotBlank())
    }

    @Test fun bearishScenarioPlacesStopAboveAndTargetsBelowEntry() {
        val result = EducationalScenarioEngine.build(
            analysis(OfflineDirectionalBias.BEARISH, support = 100.0, resistance = 112.0)
        )
        assertEquals(ScenarioSide.SELL, result.side)
        assertTrue(result.stopLoss!! > result.entryZone!!.high)
        assertTrue(result.takeProfit1!! < result.entryZone!!.low)
    }

    @Test fun neutralOrWeakEvidenceDoesNotProduceTradePlan() {
        val neutral = EducationalScenarioEngine.build(analysis(OfflineDirectionalBias.NEUTRAL))
        assertEquals(ScenarioSide.NONE, neutral.side)
        val weak = EducationalScenarioEngine.build(analysis(ruleStrength = 0.45))
        assertEquals(ScenarioSide.NONE, weak.side)
    }

    @Test fun invalidRewardRiskConfigurationIsRejected() {
        val result = EducationalScenarioEngine.build(analysis(), minimumRewardRisk = 0.5)
        assertEquals(ScenarioStatus.INVALID_INPUT, result.status)
        assertNull(result.stopLoss)
    }
}
