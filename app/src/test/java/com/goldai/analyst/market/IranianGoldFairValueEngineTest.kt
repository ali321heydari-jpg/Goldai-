package com.goldai.analyst.market

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IranianGoldFairValueEngineTest {
    private fun quote(
        instrument: Instrument,
        value: Double,
        unit: PriceUnit,
        observedAt: Long = 1_000_000L
    ) = Quote(
        instrument = instrument,
        value = value,
        currencyCode = if (unit == PriceUnit.USD_PER_TROY_OUNCE) "USD" else "IRR",
        unit = unit,
        source = "test-feed",
        observedAtMillis = observedAt,
        receivedAtMillis = observedAt + 100L
    )

    private fun inputs(local: Double = 3_000_000.0) = Triple(
        quote(Instrument.XAU_USD, 2_000.0, PriceUnit.USD_PER_TROY_OUNCE),
        quote(Instrument.USD_IRR, 500_000.0, PriceUnit.IRR_PER_USD),
        quote(Instrument.GOLD_18K_IRAN, local, PriceUnit.IRR_PER_GRAM)
    )

    @Test
    fun calculatesRaw18kMetalValueAndLocalPremium() {
        val (xau, fx, local) = inputs()
        val result = IranianGoldFairValueEngine.calculate(xau, fx, local, 1_000_500L)
        assertTrue(result is FairValueOutcome.Available)
        val value = (result as FairValueOutcome.Available).result
        val expected = (2_000.0 / 31.1034768) * 500_000.0 * 0.75
        assertEquals(expected, value.estimatedIrrPerGram18k, 0.001)
        assertEquals(((3_000_000.0 - expected) / expected) * 100.0, value.premiumPercent, 0.000001)
    }

    @Test
    fun rejectsWrongUnitInsteadOfMixingQuoteConventions() {
        val (xau, fx, local) = inputs()
        val wrong = local.copy(unit = PriceUnit.IRR_PER_MITHQAL)
        val result = IranianGoldFairValueEngine.calculate(xau, fx, wrong, 1_000_500L)
        assertEquals(
            FairValueOutcome.Reason.WRONG_INSTRUMENT_OR_UNIT,
            (result as FairValueOutcome.Unavailable).reason
        )
    }

    @Test
    fun rejectsStaleInput() {
        val (xau, fx, local) = inputs()
        val stale = xau.copy(observedAtMillis = 100_000L, receivedAtMillis = 100_100L)
        val result = IranianGoldFairValueEngine.calculate(stale, fx, local, 1_000_500L)
        assertEquals(
            FairValueOutcome.Reason.STALE_QUOTE,
            (result as FairValueOutcome.Unavailable).reason
        )
    }

    @Test
    fun rejectsQuotesWithExcessiveTimestampSkew() {
        val (_, _, local) = inputs()
        // Keep every quote within the stale threshold while making the cross-market
        // observation skew exceed the stricter synchronization threshold.
        val xau = quote(Instrument.XAU_USD, 2_000.0, PriceUnit.USD_PER_TROY_OUNCE, 1_300_000L)
        val fx = quote(Instrument.USD_IRR, 500_000.0, PriceUnit.IRR_PER_USD, 1_500_000L)
        val lateLocal = local.copy(observedAtMillis = 1_500_000L, receivedAtMillis = 1_500_100L)
        val result = IranianGoldFairValueEngine.calculate(
            xau, fx, lateLocal, 1_500_500L, maxObservationSkewMillis = 120_000L
        )
        assertEquals(
            FairValueOutcome.Reason.QUOTES_TOO_FAR_APART_IN_TIME,
            (result as FairValueOutcome.Unavailable).reason
        )
    }

    @Test
    fun rejectsInvalidConfiguration() {
        val (xau, fx, local) = inputs()
        val result = IranianGoldFairValueEngine.calculate(
            xau, fx, local, 1_000_500L, freshForMillis = 300_000L, staleAfterMillis = 100_000L
        )
        assertEquals(
            FairValueOutcome.Reason.INVALID_CONFIGURATION,
            (result as FairValueOutcome.Unavailable).reason
        )
    }
}
