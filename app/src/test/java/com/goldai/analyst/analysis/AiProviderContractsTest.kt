package com.goldai.analyst.analysis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AiProviderContractsTest {
    private fun request() = AiAnalysisRequest(
        "req-1", AiTask.REPORT_CRITIQUE, "XAU/USD", "5m", 20_000L, 19_000L,
        listOf(AiEvidenceInput("ema", "EMA20 بالاتر از EMA50", "market-feed", 19_000L))
    )

    @Test fun validRequestAndEvidenceAreAccepted() {
        assertNull(request().validationError())
    }

    @Test fun futureDataIsRejected() {
        assertEquals("زمان داده نامعتبر است.", request().copy(dataAsOfMillis = 21_000L).validationError())
    }

    @Test fun responseMustCiteEvidenceFromRequest() {
        val req = request()
        val response = AiAnalysisResponse(
            req.requestId, AiProviderMode.OPENAI, "test", DirectionalBias.BULLISH,
            "نمونه", listOf("invented-evidence"), emptyList(), 19_500L, req.dataAsOfMillis, 0.8
        )
        assertEquals("ارجاع شواهد پاسخ معتبر نیست.", response.validationError(req, 20_000L))
    }

    @Test fun responseCannotUseDifferentDataSnapshot() {
        val req = request()
        val response = AiAnalysisResponse(
            req.requestId, AiProviderMode.GEMINI, "test", DirectionalBias.NEUTRAL,
            "نمونه", listOf("ema"), emptyList(), 19_500L, 18_000L, 0.5
        )
        assertEquals("پاسخ به داده هم‌زمان با درخواست متصل نیست.", response.validationError(req, 20_000L))
    }
}
