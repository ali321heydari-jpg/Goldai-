package com.goldai.analyst.analysis

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiResearchCoordinatorTest {
    private fun candles(): List<Candle> = (0 until 50).map { index ->
        val price = 2_000.0 + index
        Candle(1_000_000L + index * 300_000L, price, price + 2.0, price - 1.0, price + 1.0, 10.0)
    }

    private fun input() = GatewayAnalysisInput(
        instrument = "XAUUSD",
        timeframe = "M5",
        asOfMillis = candles().last().timestampMillis,
        source = "historical-test-fixture",
        candles = candles(),
        allCandlesConfirmedClosed = true,
        requestId = "coordinator-1"
    )

    private fun request(dataAsOf: Long = input().asOfMillis, requestId: String = "coordinator-1") =
        AiAnalysisRequest(
            requestId = requestId,
            task = AiTask.MARKET_CONTEXT_REVIEW,
            instrument = "XAUUSD",
            timeframe = "M5",
            createdAtMillis = dataAsOf,
            dataAsOfMillis = dataAsOf,
            evidence = listOf(AiEvidenceInput("fixture:candles", "Historical closed-candle fixture", "test", dataAsOf))
        )

    @Test fun mismatchedRequestIsRejectedBeforeCredentialLookup() = runBlocking {
        var tokenRequested = false
        val client = PadraAiGatewayClient(
            "https://gateway.example.invalid/v1/analyze",
            GatewayAccessTokenProvider { tokenRequested = true; null }
        )
        val run = AiResearchCoordinator(client).analyze(input(), request(requestId = "other"), input().asOfMillis + 1_000L)
        assertFalse(run.isComplete)
        assertTrue(run.failure!!.contains("شناسه یا زمان داده"))
        assertFalse(tokenRequested)
        assertNull(run.consensus)
    }

    @Test fun missingSessionIsReportedAsAnOrchestrationFailure() = runBlocking {
        val client = PadraAiGatewayClient(
            "https://gateway.example.invalid/v1/analyze",
            GatewayAccessTokenProvider { null }
        )
        val run = AiResearchCoordinator(client).analyze(input(), request(), input().asOfMillis + 1_000L)
        assertFalse(run.isComplete)
        assertEquals("نشست معتبر برای اتصال به درگاه وجود ندارد.", run.failure)
        assertNull(run.consensus)
    }

    @Test fun unconfirmedCandlesNeverReachGateway() = runBlocking {
        var tokenRequested = false
        val client = PadraAiGatewayClient(
            "https://gateway.example.invalid/v1/analyze",
            GatewayAccessTokenProvider { tokenRequested = true; null }
        )
        val run = AiResearchCoordinator(client).analyze(
            input().copy(allCandlesConfirmedClosed = false), request(), input().asOfMillis + 1_000L
        )
        assertFalse(run.isComplete)
        assertFalse(tokenRequested)
        assertNull(run.consensus)
    }

    @Test fun rejectsNegativeFreshnessPolicy() = runBlocking {
        val client = PadraAiGatewayClient(
            "https://gateway.example.invalid/v1/analyze",
            GatewayAccessTokenProvider { null }
        )
        val run = AiResearchCoordinator(client, -1L).analyze(input(), request(), input().asOfMillis + 1_000L)
        assertFalse(run.isComplete)
        assertEquals("حداکثر سن داده معتبر نیست.", run.failure)
    }
}
