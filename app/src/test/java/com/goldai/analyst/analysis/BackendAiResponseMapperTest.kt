package com.goldai.analyst.analysis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackendAiResponseMapperTest {
    private fun request() = AiAnalysisRequest(
        "req-1", AiTask.REPORT_CRITIQUE, "XAU/USD", "5m", 20_000L, 19_000L,
        listOf(AiEvidenceInput("ema", "EMA20 بالاتر از EMA50", "market-feed", 19_000L))
    )

    private fun provider(
        name: String = "OPENAI",
        bias: String = "NEUTRAL",
        requestId: String = "req-1",
        dataAsOf: Long = 19_000L,
        evidenceIds: List<String> = listOf("ema")
    ) = BackendAiProviderResult(
        requestId, name, "model-test", bias, "ارزیابی آزمایشی", evidenceIds,
        emptyList(), 19_500L, dataAsOf, 0.7
    )

    private fun envelope(vararg providers: BackendAiProviderResult) = BackendAiEnvelope(
        1, "req-1", 19_700L, 19_000L, providers.toList(),
        BackendAiConsensus("ABSTAIN", emptyList(), 0.0, "test")
    )

    @Test fun mapsValidProviderAndPreservesNeutralBias() {
        val result = BackendAiResponseMapper.map(envelope(provider()), request(), 20_000L)
        assertNull(result.envelopeError)
        assertEquals(1, result.responses.size)
        assertEquals(DirectionalBias.NEUTRAL, result.responses.single().bias)
        assertEquals(AiProviderMode.OPENAI, result.responses.single().provider)
    }

    @Test fun rejectsEnvelopeForDifferentRequest() {
        val result = BackendAiResponseMapper.map(
            envelope(provider()), request().copy(requestId = "other"), 20_000L
        )
        assertTrue(result.responses.isEmpty())
        assertEquals("شناسه پاسخ بک‌اند با درخواست مطابقت ندارد.", result.envelopeError)
    }

    @Test fun rejectsProviderEvidenceNotInRequest() {
        val result = BackendAiResponseMapper.map(
            envelope(provider(evidenceIds = listOf("invented"))), request(), 20_000L
        )
        assertTrue(result.responses.isEmpty())
        assertTrue(result.failedProviders.containsKey(AiProviderMode.OPENAI))
    }

    @Test fun rejectsProviderWithMismatchedDataTimestamp() {
        val result = BackendAiResponseMapper.map(
            envelope(provider(dataAsOf = 18_000L)), request(), 20_000L
        )
        assertTrue(result.responses.isEmpty())
        assertTrue(result.failedProviders.containsKey(AiProviderMode.OPENAI))
    }

    @Test fun rejectsDuplicateProviderResponses() {
        val result = BackendAiResponseMapper.map(
            envelope(provider(), provider()), request(), 20_000L
        )
        assertTrue(result.responses.isEmpty())
        assertTrue(result.failedProviders.containsKey(AiProviderMode.OPENAI))
    }

    @Test fun recordsExplicitProviderFailureWithoutInventingAResponse() {
        val failed = BackendAiProviderResult(
            requestId = null, provider = "GEMINI", modelVersion = null, bias = null,
            summary = null, evidenceIds = null, limitations = null,
            generatedAtMillis = null, dataAsOfMillis = null, confidence = null,
            error = "provider unavailable"
        )
        val result = BackendAiResponseMapper.map(envelope(failed), request(), 20_000L)
        assertTrue(result.responses.isEmpty())
        assertEquals("provider unavailable", result.failedProviders[AiProviderMode.GEMINI])
    }

    @Test fun mapsOneProviderFailureWithoutLosingTheOtherProvider() {
        val failed = BackendAiProviderResult(
            requestId = "req-1", provider = "GEMINI", modelVersion = null, bias = null,
            summary = null, evidenceIds = null, limitations = null,
            generatedAtMillis = null, dataAsOfMillis = null, confidence = null,
            error = "provider unavailable"
        )
        val result = BackendAiResponseMapper.map(
            envelope(provider("OPENAI", "BULLISH"), failed), request(), 20_000L
        )
        assertNull(result.envelopeError)
        assertEquals(1, result.responses.size)
        assertEquals(AiProviderMode.OPENAI, result.responses.single().provider)
        assertEquals("provider unavailable", result.failedProviders[AiProviderMode.GEMINI])
    }

    @Test fun rejectsAnonymousFailedProviderIdentity() {
        val anonymous = BackendAiProviderResult(
            requestId = null, provider = "FAILED", modelVersion = null, bias = null,
            summary = null, evidenceIds = null, limitations = null,
            generatedAtMillis = null, dataAsOfMillis = null, confidence = null,
            error = "provider unavailable"
        )
        val result = BackendAiResponseMapper.map(envelope(anonymous), request(), 20_000L)
        assertTrue(result.responses.isEmpty())
        assertEquals("ارائه‌دهنده ناشناخته در پاسخ بک‌اند.", result.envelopeError)
    }
}
