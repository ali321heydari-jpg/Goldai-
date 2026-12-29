package com.goldai.analyst.analysis

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

class PadraAiGatewayClientTest {
    private fun candles(): List<Candle> = (0 until 50).map { index ->
        val price = 2_000.0 + index
        Candle(
            timestampMillis = 1_000_000L + index * 300_000L,
            open = price,
            high = price + 2.0,
            low = price - 1.0,
            close = price + 1.0,
            volume = 10.0
        )
    }

    private fun input(
        timeframe: String = "M5",
        candles: List<Candle> = candles()
    ) = GatewayAnalysisInput(
        instrument = "GOLD18_IR",
        timeframe = timeframe,
        asOfMillis = candles.last().timestampMillis,
        source = "historical-fixture",
        candles = candles,
        allCandlesConfirmedClosed = true,
        requestId = "gateway-test-1"
    )

    @Test fun acceptsSupportedWellFormedHistoricalRequest() {
        assertTrue(input().validationError() == null)
    }

    @Test fun rejectsUnsupportedDailyTimeframeUntilBackendSupportsIt() {
        assertTrue(input(timeframe = "D1").validationError() != null)
    }

    @Test fun rejectsTooFewCandlesAndInvalidOrder() {
        assertTrue(input(candles = candles().take(49)).validationError() != null)
        val unordered = candles().toMutableList().also { it[10] = it[9] }
        assertTrue(input(candles = unordered).validationError() != null)
    }

    @Test fun rejectsRsiAboveOneHundred() {
        assertTrue(input().copy(indicators = mapOf("rsi14" to 101.0)).validationError() != null)
    }

    @Test fun mismatchedAndroidRequestFailsBeforeNetworkOrCredentialAccess() = runBlocking {
        var tokenRequested = false
        val client = PadraAiGatewayClient(
            endpoint = "http://not-https.invalid/v1/analyze",
            tokenProvider = GatewayAccessTokenProvider {
                tokenRequested = true
                null
            }
        )
        val input = input()
        val request = AiAnalysisRequest(
            requestId = "different-request",
            task = AiTask.MARKET_CONTEXT_REVIEW,
            instrument = input.instrument,
            timeframe = input.timeframe,
            createdAtMillis = input.asOfMillis,
            dataAsOfMillis = input.asOfMillis,
            evidence = listOf(AiEvidenceInput("fixture:candle", "historical candle fixture", "test", input.asOfMillis))
        )
        val result = client.analyze(input, request, input.asOfMillis + 1_000L)
        assertTrue(result is GatewayAnalysisResult.Failure)
        assertTrue(!tokenRequested)
    }

    @Test fun missingSessionCredentialFailsClosed() = runBlocking {
        val client = PadraAiGatewayClient(
            endpoint = "https://gateway.example.invalid/v1/analyze",
            tokenProvider = GatewayAccessTokenProvider { null }
        )
        val input = input()
        val request = AiAnalysisRequest(
            requestId = input.requestId,
            task = AiTask.MARKET_CONTEXT_REVIEW,
            instrument = input.instrument,
            timeframe = input.timeframe,
            createdAtMillis = input.asOfMillis,
            dataAsOfMillis = input.asOfMillis,
            evidence = listOf(AiEvidenceInput("fixture:candle", "historical candle fixture", "test", input.asOfMillis))
        )
        val result = client.analyze(input, request, input.asOfMillis + 1_000L)
        assertTrue(result is GatewayAnalysisResult.Failure)
    }

    @Test fun refusesUnconfirmedOpenCandles() {
        assertTrue(input().copy(allCandlesConfirmedClosed = false).validationError() != null)
    }
}
