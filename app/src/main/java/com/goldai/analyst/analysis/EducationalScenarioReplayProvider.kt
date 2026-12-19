package com.goldai.analyst.analysis

import com.goldai.analyst.market.Timeframe

/**
 * Connects the deterministic offline analysis + educational scenario builder to chronological
 * replay. Historical timestamps are used as the as-of clock; no wall-clock freshness check is
 * applied to old candles. Replay itself enforces that only the history prefix is visible.
 */
class EducationalScenarioReplayProvider(
    private val timeframe: Timeframe,
    private val minimumRewardRisk: Double = 1.5,
    private val maxDataAgeMillis: Long = 0L
) : ReplaySignalProvider {
    override fun signalAfterClose(historyThroughSignalCandle: List<Candle>): ReplayPlan? {
        val asOf = historyThroughSignalCandle.lastOrNull()?.timestampMillis ?: return null
        val analysis = OfflineTechnicalAnalysisEngine.analyze(
            closedCandles = historyThroughSignalCandle,
            timeframe = timeframe,
            nowMillis = asOf,
            dataAsOfMillis = asOf,
            maxDataAgeMillis = maxDataAgeMillis
        )
        if (!analysis.isAvailable) return null
        val scenario = EducationalScenarioEngine.build(
            analysis = analysis,
            minimumRewardRisk = minimumRewardRisk
        )
        if (scenario.status != ScenarioStatus.WAIT_FOR_TRIGGER ||
            scenario.entryZone == null || scenario.stopLoss == null || scenario.takeProfit1 == null
        ) return null

        val side = when (scenario.side) {
            ScenarioSide.BUY -> ReplaySide.LONG
            ScenarioSide.SELL -> ReplaySide.SHORT
            ScenarioSide.NONE -> return null
        }
        return ReplayPlan(
            side = side,
            stopLoss = scenario.stopLoss,
            takeProfit = scenario.takeProfit1,
            entryZoneLow = scenario.entryZone.low,
            entryZoneHigh = scenario.entryZone.high
        )
    }
}
