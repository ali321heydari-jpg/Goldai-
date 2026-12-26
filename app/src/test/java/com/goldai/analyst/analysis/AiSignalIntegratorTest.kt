package com.goldai.analyst.analysis

import com.goldai.analyst.market.Instrument
import com.goldai.analyst.market.Timeframe
import com.goldai.analyst.signal.SignalAvailability
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Deterministic JVM tests for the three-source consensus integration and the
 * informational TP/SL level construction (no network, no Android runtime).
 */
class AiSignalIntegratorTest {

    private fun candles(count: Int, startPrice: Double = 56_000.0, step: Double = 10.0): List<Candle> =
        (0 until count).map { index ->
            val base = startPrice + index * step
            Candle(
                timestampMillis = 1_700_000_000_000L + index * 300_000L,
                open = base,
                high = base + step,
                low = base - step,
                close = base + step / 2
            )
        }

    private fun availableLocal(
        bias: OfflineDirectionalBias = OfflineDirectionalBias.BULLISH,
        close: Double = 56_500.0,
        atr: Double = 120.0,
        support: Double? = 56_100.0,
        resistance: Double? = 56_740.0
    ) = OfflineAnalysisResult(
        status = OfflineAnalysisStatus.AVAILABLE,
        bias = bias,
        score = 3,
        ruleStrength = 0.6,
        latestClose = close,
        ema20 = close - 30.0,
        ema50 = close - 60.0,
        rsi14 = 58.0,
        atr14 = atr,
        latestBreak = StructureBreak.NONE,
        nearestSupport = support,
        nearestResistance = resistance,
        dataAsOfMillis = 1_700_000_000_000L,
        evidence = listOf("چیدمان EMA20 بالای EMA50 است."),
        warnings = emptyList()
    )

    private fun response(
        provider: AiProviderMode,
        bias: DirectionalBias,
        confidence: Double = 0.8
    ) = AiAnalysisResponse(
        requestId = "req-1",
        provider = provider,
        modelVersion = "model-x",
        bias = bias,
        summary = "خلاصهٔ آزمایشی",
        evidenceIds = listOf("dataset"),
        limitations = emptyList(),
        generatedAtMillis = 1_000L,
        dataAsOfMillis = 900L,
        confidence = confidence
    )

    private fun consensus(
        bias: DirectionalBias,
        accepted: List<AiProvider>,
        ratio: Double
    ) = AiConsensusResult(
        bias = bias,
        acceptedProviders = accepted,
        rejectedReasons = emptyMap(),
        agreementRatio = ratio,
        rationale = "اکثریت سخت مدل‌ها این سوگیری را ثبت کردند."
    )

    // --- consensus + local agree → BUY with ordered informational levels ---

    @Test
    fun `bullish consensus with bullish local produces buy signal with ordered levels`() {
        val local = availableLocal()
        val signal = AiSignalIntegrator.integrate(
            instrument = Instrument.MELTED_GOLD_IRAN,
            timeframe = Timeframe.M5,
            local = local,
            consensus = consensus(DirectionalBias.BULLISH, listOf(AiProvider.OPENAI, AiProvider.GEMINI), 1.0),
            providerResponses = listOf(
                response(AiProviderMode.OPENAI, DirectionalBias.BULLISH),
                response(AiProviderMode.GEMINI, DirectionalBias.BULLISH)
            ),
            providerFailures = emptyMap(),
            nowMillis = 2_000L
        )
        assertEquals(AnalysisDirection.BUY, signal.direction)
        assertEquals(SignalAvailability.AVAILABLE, signal.availability)
        assertEquals(DirectionalBias.BULLISH, signal.consensusBias)
        assertTrue(signal.isValid)
        assertEquals(2, signal.takeProfits.size)
        val close = local.latestClose!!
        val atr = local.atr14!!
        // TP1 = 1.5×ATR; TP2 capped just under the nearer resistance.
        assertEquals(close + 1.5 * atr, signal.takeProfits.first(), 1e-9)
        assertEquals(local.nearestResistance!! - 0.1 * atr, signal.takeProfits.last(), 1e-9)
        assertTrue(signal.takeProfits.last() > signal.takeProfits.first())
        val stop = signal.stopLoss!!
        assertTrue(stop < close)
        assertEquals(minOf(local.nearestSupport!! - 0.25 * atr, close - atr), stop, 1e-9)
        assertTrue(signal.levelsBasis!!.isNotBlank())
    }

    @Test
    fun `tp1 is capped below nearest resistance only when the cap stays above price`() {
        val close = 56_500.0
        val atr = 120.0
        // Resistance 0.5 ATR above price → cap (resistance - 0.1 ATR) is above close, so it is used.
        val capped = AiSignalIntegrator.buyTakeProfits(close, atr, nearestResistance = close + 0.5 * atr)
        assertEquals(close + 0.4 * atr, capped.first(), 1e-9)
        // Resistance below price must never produce a TP under the reference price.
        val uncapped = AiSignalIntegrator.buyTakeProfits(close, atr, nearestResistance = close - 10.0)
        assertEquals(close + 1.5 * atr, uncapped.first(), 1e-9)
        // A distant resistance never inflates a target beyond its ATR multiple.
        val distant = AiSignalIntegrator.buyTakeProfits(close, atr, nearestResistance = close + 7.4 * atr)
        assertEquals(close + 1.5 * atr, distant.first(), 1e-9)
        assertEquals(close + 3.0 * atr, distant.last(), 1e-9)
        // Both targets collapse to the same ceiling when resistance sits between 1.5 and 3 ATR.
        val collapsed = AiSignalIntegrator.buyTakeProfits(close, atr, nearestResistance = close + 2.0 * atr)
        assertEquals(2, collapsed.size)
        assertEquals(close + 2.0 * atr - 0.1 * atr, collapsed.last(), 1e-9)
    }

    @Test
    fun `sell signal mirrors the buy level rules`() {
        val local = availableLocal(bias = OfflineDirectionalBias.BEARISH, support = 56_100.0, resistance = 57_400.0)
        val signal = AiSignalIntegrator.integrate(
            instrument = Instrument.MELTED_GOLD_IRAN,
            timeframe = Timeframe.M15,
            local = local,
            consensus = consensus(DirectionalBias.BEARISH, listOf(AiProvider.GEMINI, AiProvider.PADRA_LOCAL), 1.0),
            providerResponses = listOf(response(AiProviderMode.GEMINI, DirectionalBias.BEARISH)),
            providerFailures = emptyMap(),
            nowMillis = 2_000L
        )
        assertEquals(AnalysisDirection.SELL, signal.direction)
        assertTrue(signal.isValid)
        val close = local.latestClose!!
        val atr = local.atr14!!
        assertEquals(listOf(close - 1.5 * atr, close - 3.0 * atr), signal.takeProfits)
        assertEquals(maxOf(local.nearestResistance!! + 0.25 * atr, close + atr), signal.stopLoss!!, 1e-9)
        assertTrue(signal.stopLoss!! > close)
    }

    // --- conflict → honest WAIT ---

    @Test
    fun `consensus opposing the local engine degrades to uncertain wait without levels`() {
        val signal = AiSignalIntegrator.integrate(
            instrument = Instrument.MELTED_GOLD_IRAN,
            timeframe = Timeframe.M5,
            local = availableLocal(bias = OfflineDirectionalBias.BEARISH),
            consensus = consensus(DirectionalBias.BULLISH, listOf(AiProvider.OPENAI, AiProvider.GEMINI), 1.0),
            providerResponses = listOf(response(AiProviderMode.OPENAI, DirectionalBias.BULLISH)),
            providerFailures = emptyMap(),
            nowMillis = 2_000L
        )
        assertEquals(AnalysisDirection.WAIT, signal.direction)
        assertEquals(SignalAvailability.UNCERTAIN, signal.availability)
        assertTrue(signal.isValid)
        assertTrue(signal.takeProfits.isEmpty())
        assertNull(signal.stopLoss)
        assertTrue(signal.conflictingEvidence.isNotEmpty())
    }

    // --- gateway missing → local-only signal still works ---

    @Test
    fun `without gateway the local engine alone still produces the signal`() {
        val signal = AiSignalIntegrator.integrate(
            instrument = Instrument.MELTED_GOLD_IRAN,
            timeframe = Timeframe.M5,
            local = availableLocal(),
            consensus = null,
            providerResponses = emptyList(),
            providerFailures = emptyMap(),
            nowMillis = 2_000L
        )
        assertEquals(AnalysisDirection.BUY, signal.direction)
        assertEquals(SignalAvailability.AVAILABLE, signal.availability)
        assertNull(signal.consensusBias)
        assertTrue(signal.votes.isEmpty())
        assertTrue(signal.isValid)
        assertTrue(signal.rationale.contains("موتور محلی"))
    }

    @Test
    fun `neutral local without consensus stays available wait`() {
        val signal = AiSignalIntegrator.integrate(
            instrument = Instrument.XAU_USD,
            timeframe = Timeframe.H1,
            local = availableLocal(bias = OfflineDirectionalBias.NEUTRAL),
            consensus = consensus(DirectionalBias.ABSTAIN, emptyList(), 0.0),
            providerResponses = emptyList(),
            providerFailures = mapOf(AiProviderMode.OPENAI to "OpenAI provider HTTP 500"),
            nowMillis = 2_000L
        )
        assertEquals(AnalysisDirection.WAIT, signal.direction)
        assertEquals(SignalAvailability.AVAILABLE, signal.availability)
        assertEquals(DirectionalBias.ABSTAIN, signal.consensusBias)
        assertEquals("OpenAI provider HTTP 500", signal.providerFailures[AiProviderMode.OPENAI])
        assertTrue(signal.isValid)
    }

    @Test
    fun `no local output and no consensus is unavailable with abstention reasons`() {
        val signal = AiSignalIntegrator.integrate(
            instrument = Instrument.MELTED_GOLD_IRAN,
            timeframe = Timeframe.M5,
            local = null,
            consensus = null,
            providerResponses = emptyList(),
            providerFailures = emptyMap(),
            nowMillis = 2_000L
        )
        assertEquals(SignalAvailability.UNAVAILABLE, signal.availability)
        assertEquals(AnalysisDirection.UNAVAILABLE, signal.direction)
        assertTrue(signal.isValid)
        assertTrue(signal.abstentionReasons.isNotEmpty())
    }

    @Test
    fun `directional signal without computable levels falls back to wait`() {
        val local = availableLocal().copy(atr14 = null)
        val signal = AiSignalIntegrator.integrate(
            instrument = Instrument.MELTED_GOLD_IRAN,
            timeframe = Timeframe.M5,
            local = local,
            consensus = null,
            providerResponses = emptyList(),
            providerFailures = emptyMap(),
            nowMillis = 2_000L
        )
        assertEquals(AnalysisDirection.WAIT, signal.direction)
        assertEquals(SignalAvailability.UNCERTAIN, signal.availability)
        assertTrue(signal.abstentionReasons.any { it.contains("ATR") })
        assertTrue(signal.isValid)
    }

    @Test
    fun `stop loss keeps at least one atr distance even when support is inside it`() {
        val close = 56_500.0
        val atr = 120.0
        // Support very close to price: the ATR floor (close - 1 ATR) must win.
        val stop = AiSignalIntegrator.buyStopLoss(close, atr, nearestSupport = close - 0.2 * atr)
        assertEquals(close - atr, stop, 1e-9)
        // Support far below: SL goes under support with a 0.25 ATR buffer.
        val deep = AiSignalIntegrator.buyStopLoss(close, atr, nearestSupport = close - 4 * atr)
        assertEquals(close - 4 * atr - 0.25 * atr, deep, 1e-9)
    }

    // --- request factory ---

    @Test
    fun `request factory builds a valid paired gateway input and request`() {
        val candles = candles(120)
        val built = AiResearchRequestFactory.build(
            closedCandles = candles,
            timeframe = Timeframe.M5,
            instrument = Instrument.MELTED_GOLD_IRAN,
            source = "hivaex",
            nowMillis = candles.last().timestampMillis + 1_000L
        )
        assertTrue(built != null)
        built!!
        assertEquals("MELTED_GOLD_IR", built.input.instrument)
        assertEquals("M5", built.input.timeframe)
        assertEquals(candles.last().timestampMillis, built.input.asOfMillis)
        assertTrue(built.input.allCandlesConfirmedClosed)
        assertEquals(setOf("ema20", "ema50", "rsi14", "atr14"), built.input.indicators.keys)
        assertEquals(AiTask.MARKET_CONTEXT_REVIEW, built.request.task)
        assertEquals(built.input.requestId, built.request.requestId)
        assertEquals(built.input.asOfMillis, built.request.dataAsOfMillis)
        assertNull(built.input.validationError())
        assertNull(built.request.validationError())
    }

    @Test
    fun `request factory fails closed on unsupported instrument timeframe or short data`() {
        val candles = candles(120)
        assertNull(
            AiResearchRequestFactory.build(candles, Timeframe.D1, Instrument.MELTED_GOLD_IRAN, "hivaex", 10L)
        )
        assertNull(
            AiResearchRequestFactory.build(candles, Timeframe.M5, Instrument.USD_IRR, "hivaex", 10L)
        )
        assertNull(
            AiResearchRequestFactory.build(candles.take(40), Timeframe.M5, Instrument.MELTED_GOLD_IRAN, "hivaex", 10L)
        )
    }
}
