package com.goldai.analyst.analysis

import org.junit.Assert.*
import org.junit.Test

class ForecastEvaluatorTest {
    private fun forecast(
        predicted: ForecastClass = ForecastClass.UP,
        created: Long = 1_000L,
        horizon: Long = 60_000L
    ) = DirectionalForecast(
        forecastId = "forecast-1",
        instrument = "XAUUSD",
        createdAtMillis = created,
        horizonMillis = horizon,
        referencePrice = 2_000.0,
        predictedClass = predicted,
        flatThresholdFraction = 0.001,
        modelVersion = "research-0.1",
        dataSnapshotId = "snapshot-1"
    )

    private fun observation(at: Long = 61_000L, close: Double = 2_010.0) =
        RealizedObservation("XAUUSD", at, close, "test-source")

    @Test fun matchingDirectionIsScoredCorrectly() {
        val result = ForecastEvaluator.evaluate(forecast(), observation(), 62_000L)
        assertEquals(EvaluationStatus.SCORED, result.status)
        assertEquals(ForecastClass.UP, result.realizedClass)
        assertEquals(true, result.isCorrect)
    }

    @Test fun oppositeDirectionIsScoredIncorrectly() {
        val result = ForecastEvaluator.evaluate(forecast(), observation(close = 1_990.0), 62_000L)
        assertEquals(false, result.isCorrect)
    }

    @Test fun incompleteHorizonRemainsPending() {
        val result = ForecastEvaluator.evaluate(forecast(), observation(at = 60_999L), 61_000L)
        assertEquals(EvaluationStatus.PENDING, result.status)
        assertNull(result.isCorrect)
    }

    @Test fun abstentionIsPreservedAndNotCountedAsCorrect() {
        val result = ForecastEvaluator.evaluate(
            forecast(ForecastClass.ABSTAIN), observation(), 62_000L
        )
        assertEquals(ForecastClass.ABSTAIN, result.predictedClass)
        assertEquals(false, result.isCorrect)
        val metrics = ForecastMetricsCalculator.calculate(listOf(result))
        assertEquals(1, metrics.abstainedRecords)
        assertNull(metrics.directionalAccuracy)
        assertEquals(0.0, metrics.coverage!!, 0.0)
    }

    @Test fun mismatchedInstrumentIsInvalid() {
        val result = ForecastEvaluator.evaluate(
            forecast(), RealizedObservation("BTCUSD", 61_000L, 2_010.0, "test"), 62_000L
        )
        assertEquals(EvaluationStatus.INVALID, result.status)
    }


    @Test fun rejectsForecastThatUsesMarketDataFromAfterItsCreationTime() {
        val leaked = forecast().copy(dataAsOfMillis = 1_001L)
        val result = ForecastEvaluator.evaluate(leaked, observation(), 62_000L)
        assertEquals(EvaluationStatus.INVALID, result.status)
        assertTrue(result.reason.orEmpty().contains("نشت اطلاعات آینده"))
    }

    @Test fun acceptsHistoricalSnapshotAtOrBeforeForecastCreation() {
        val historical = forecast().copy(dataAsOfMillis = 900L)
        val result = ForecastEvaluator.evaluate(historical, observation(), 62_000L)
        assertEquals(EvaluationStatus.SCORED, result.status)
        assertEquals(true, result.isCorrect)
    }

    @Test fun invalidPriceIsRejected() {
        val result = ForecastEvaluator.evaluate(
            forecast(), observation(close = Double.NaN), 62_000L
        )
        assertEquals(EvaluationStatus.INVALID, result.status)
    }

    @Test fun metricsKeepPendingInvalidAndAbstainedCountsVisible() {
        val scored = ForecastEvaluator.evaluate(forecast(), observation(), 62_000L)
        val pending = ForecastEvaluator.evaluate(forecast().copy(forecastId = "pending"), observation(60_999L), 61_000L)
        val invalid = ForecastEvaluator.evaluate(forecast().copy(forecastId = "bad", referencePrice = -1.0), observation(), 62_000L)
        val metrics = ForecastMetricsCalculator.calculate(listOf(scored, pending, invalid))
        assertEquals(3, metrics.totalRecords)
        assertEquals(1, metrics.scoredRecords)
        assertEquals(1, metrics.pendingRecords)
        assertEquals(1, metrics.invalidRecords)
        assertEquals(1.0, metrics.directionalAccuracy!!, 0.0)
    }
}
