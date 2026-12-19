package com.goldai.analyst.market

import org.junit.Assert.*
import org.junit.Test

class MarketDataContractsTest {
    private fun quote(
        observedAt: Long = 1_000L,
        receivedAt: Long = 1_100L,
        value: Double = 100.0,
        source: String = "test-provider"
    ) = Quote(
        instrument = Instrument.GOLD_18K_IRAN,
        value = value,
        currencyCode = "IRR",
        unit = PriceUnit.IRR_PER_GRAM,
        source = source,
        observedAtMillis = observedAt,
        receivedAtMillis = receivedAt
    )

    @Test fun validQuotePassesValidation() {
        assertTrue(quote().isValid())
    }

    @Test fun nonPositiveAndNonFinitePricesAreRejected() {
        assertFalse(quote(value = 0.0).isValid())
        assertFalse(quote(value = -1.0).isValid())
        assertFalse(quote(value = Double.NaN).isValid())
        assertFalse(quote(value = Double.POSITIVE_INFINITY).isValid())
    }

    @Test fun missingSourceAndInvalidCurrencyAreRejected() {
        assertFalse(quote(source = " ").isValid())
        assertFalse(quote().copy(currencyCode = "IR").isValid())
    }

    @Test fun receivedTimeCannotPrecedeObservationTime() {
        assertFalse(quote(observedAt = 2_000L, receivedAt = 1_000L).isValid())
    }

    @Test fun freshnessDistinguishesFreshDelayedAndStaleQuotes() {
        val q = quote()
        assertEquals(QuoteFreshness.FRESH, q.freshnessAt(1_500L, 1_000L, 5_000L))
        assertEquals(QuoteFreshness.DELAYED, q.freshnessAt(3_000L, 1_000L, 5_000L))
        assertEquals(QuoteFreshness.STALE, q.freshnessAt(7_000L, 1_000L, 5_000L))
    }

    @Test fun invalidFreshnessThresholdsAndFutureObservationAreRejected() {
        assertEquals(QuoteFreshness.INVALID, quote().freshnessAt(900L, 1_000L, 5_000L))
        assertEquals(QuoteFreshness.INVALID, quote().freshnessAt(2_000L, 5_000L, 1_000L))
    }

    @Test fun timeframeDurationsAreConsistent() {
        assertEquals(300_000L, Timeframe.M5.durationMillis)
        assertEquals(600_000L, Timeframe.M10.durationMillis)
        assertEquals(7_200_000L, Timeframe.H2.durationMillis)
        assertEquals(86_400_000L, Timeframe.D1.durationMillis)
    }
}
