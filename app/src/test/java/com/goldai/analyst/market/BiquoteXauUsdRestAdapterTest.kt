package com.goldai.analyst.market

import com.goldai.analyst.analysis.Candle
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for the Biquote adapter using an injected JSON fetcher.
 * No real network access happens in these tests.
 */
class BiquoteXauUsdRestAdapterTest {

    private class CannedFetcher(private val responses: Map<String, String>) {
        val requestedUrls = mutableListOf<String>()
        fun fetch(address: String): JSONObject {
            requestedUrls += address
            val body = responses[address]
                ?: throw AssertionError("Unexpected URL requested: $address")
            return JSONObject(body)
        }
    }

    private fun quotePayload(
        mid: Double = 2_600.50,
        stale: Boolean = false,
        marketState: String? = "open",
        quoteAgeSeconds: Long? = 5L
    ): String {
        val payload = JSONObject()
            .put("symbol", "XAUUSD")
            .put("mid", mid)
            .put("timestamp", "2026-12-21T10:00:00Z")
            .put("source", "ScoreCM.com")
            .put("stale", stale)
        if (marketState != null) payload.put("marketState", marketState)
        if (quoteAgeSeconds != null) payload.put("quoteAgeSeconds", quoteAgeSeconds)
        return payload.toString()
    }

    private fun bar(openTime: String, open: Double, close: Double, isOpen: Boolean = false): JSONObject =
        JSONObject()
            .put("openTime", openTime)
            .put("open", open)
            .put("high", maxOf(open, close) + 1.0)
            .put("low", minOf(open, close) - 1.0)
            .put("close", close)
            .put("volume", 0)
            .put("isOpen", isOpen)

    private fun ohlcPayload(bars: List<JSONObject>): String =
        JSONObject().put("symbol", "XAUUSD").put("interval", "5m").put("bars", JSONArray(bars)).toString()

    private fun m5Bars(count: Int, startEpochSecond: Long = 0L): List<JSONObject> =
        (0 until count).map { index ->
            val epoch = startEpochSecond + index * 300L
            val stamp = java.time.Instant.ofEpochSecond(epoch).toString()
            bar(stamp, 2_600.0 + index, 2_600.5 + index)
        }

    @Test fun quoteParsesValueSourceAndOpenSession() = runBlocking {
        val fetcher = CannedFetcher(mapOf("https://biquote.io/api/XAUUSD" to quotePayload()))
        val adapter = BiquoteXauUsdRestAdapter(injectedFetchJson = fetcher::fetch)

        val quote = adapter.latestQuote(Instrument.XAU_USD)

        assertNotNull(quote)
        assertEquals(2_600.50, quote!!.value, 0.0001)
        assertEquals("ScoreCM.com", quote.source)
        assertEquals(PriceUnit.USD_PER_TROY_OUNCE, quote.unit)
        assertEquals(MarketSessionState.OPEN, adapter.lastQuoteFeedContext.sessionState)
        assertFalse(adapter.lastQuoteFeedContext.providerFlaggedStale)
        assertEquals(5L, adapter.lastQuoteFeedContext.quoteAgeSeconds)
    }

    @Test fun staleQuoteIsSuppressedWhileSessionContextIsKept() = runBlocking {
        val fetcher = CannedFetcher(
            mapOf("https://biquote.io/api/XAUUSD" to quotePayload(stale = true, marketState = "closed", quoteAgeSeconds = 29_188L))
        )
        val adapter = BiquoteXauUsdRestAdapter(injectedFetchJson = fetcher::fetch)

        val quote = adapter.latestQuote(Instrument.XAU_USD)

        assertNull(quote)
        assertEquals(MarketSessionState.CLOSED, adapter.lastQuoteFeedContext.sessionState)
        assertTrue(adapter.lastQuoteFeedContext.providerFlaggedStale)
        assertEquals(29_188L, adapter.lastQuoteFeedContext.quoteAgeSeconds)
    }

    @Test fun missingMarketStateFieldsMapToUnknownSession() = runBlocking {
        val fetcher = CannedFetcher(
            mapOf("https://biquote.io/api/XAUUSD" to quotePayload(marketState = null, quoteAgeSeconds = null))
        )
        val adapter = BiquoteXauUsdRestAdapter(injectedFetchJson = fetcher::fetch)

        val quote = adapter.latestQuote(Instrument.XAU_USD)

        assertNotNull(quote)
        assertEquals(MarketSessionState.UNKNOWN, adapter.lastQuoteFeedContext.sessionState)
        assertNull(adapter.lastQuoteFeedContext.quoteAgeSeconds)
        assertFalse(adapter.lastQuoteFeedContext.providerFlaggedStale)
    }

    @Test fun candlesSkipOpenBarsAndReturnAscendingClosedCandles() = runBlocking {
        val url = "https://biquote.io/api/XAUUSD/ohlc?interval=5m&limit=180"
        val bars = m5Bars(4) + listOf(bar("1970-01-01T00:20:00Z", 2_600.0, 2_600.5, isOpen = true))
        val fetcher = CannedFetcher(mapOf(url to ohlcPayload(bars)))
        val adapter = BiquoteXauUsdRestAdapter(injectedFetchJson = fetcher::fetch)

        val candles = adapter.candles(Instrument.XAU_USD, Timeframe.M5, 180)

        assertEquals(4, candles.size)
        assertEquals(listOf(0L, 300_000L, 600_000L, 900_000L), candles.map { it.timestampMillis })
        assertTrue(candles.all { it.volume == null })
        assertEquals(listOf(url), fetcher.requestedUrls)
    }

    @Test fun candlesRejectDuplicateUnorderedProviderTimestamps() = runBlocking {
        val url = "https://biquote.io/api/XAUUSD/ohlc?interval=5m&limit=180"
        val bars = listOf(bar("1970-01-01T00:00:00Z", 2_600.0, 2_600.5), bar("1970-01-01T00:00:00Z", 2_601.0, 2_601.5))
        val fetcher = CannedFetcher(mapOf(url to ohlcPayload(bars)))
        val adapter = BiquoteXauUsdRestAdapter(injectedFetchJson = fetcher::fetch)

        val error = runCatching { adapter.candles(Instrument.XAU_USD, Timeframe.M5, 180) }.exceptionOrNull()

        assertNotNull(error)
    }

    @Test fun candlesRejectInvalidProviderCandle() = runBlocking {
        val url = "https://biquote.io/api/XAUUSD/ohlc?interval=5m&limit=180"
        val broken = JSONObject()
            .put("openTime", "1970-01-01T00:00:00Z")
            .put("open", 2_600.0)
            .put("high", 2_590.0)
            .put("low", 2_595.0)
            .put("close", 2_600.5)
            .put("volume", 0)
            .put("isOpen", false)
        val fetcher = CannedFetcher(mapOf(url to ohlcPayload(listOf(broken))))
        val adapter = BiquoteXauUsdRestAdapter(injectedFetchJson = fetcher::fetch)

        val error = runCatching { adapter.candles(Instrument.XAU_USD, Timeframe.M5, 180) }.exceptionOrNull()

        assertNotNull(error)
    }

    @Test fun derivedM10RequestsM5IntervalAndKeepsCompleteBucketsOnly() = runBlocking {
        // Six complete M5 candles make three complete M10 buckets.
        val url = "https://biquote.io/api/XAUUSD/ohlc?interval=5m&limit=360"
        val bars = m5Bars(6)
        val fetcher = CannedFetcher(mapOf(url to ohlcPayload(bars)))
        val adapter = BiquoteXauUsdRestAdapter(injectedFetchJson = fetcher::fetch)

        val candles = adapter.candles(Instrument.XAU_USD, Timeframe.M10, 180)

        assertEquals(listOf(url), fetcher.requestedUrls)
        assertEquals(3, candles.size)
        assertEquals(0L, candles.first().timestampMillis)
        assertEquals(1_200_000L, candles.last().timestampMillis)
        assertEquals(bars.size, candles.size * 2)
    }

    @Test fun derivedH2RequestsH1IntervalAndKeepsCompleteBucketsOnly() = runBlocking {
        // Two complete H1 candles make one complete H2 bucket.
        val url = "https://biquote.io/api/XAUUSD/ohlc?interval=1h&limit=360"
        val bars = (0 until 2).map { index ->
            val epoch = index * 3_600L
            bar(java.time.Instant.ofEpochSecond(epoch).toString(), 2_600.0 + index, 2_600.5 + index)
        }
        val fetcher = CannedFetcher(mapOf(url to ohlcPayload(bars)))
        val adapter = BiquoteXauUsdRestAdapter(injectedFetchJson = fetcher::fetch)

        val candles = adapter.candles(Instrument.XAU_USD, Timeframe.H2, 180)

        assertEquals(listOf(url), fetcher.requestedUrls)
        assertEquals(1, candles.size)
        assertEquals(0L, candles.first().timestampMillis)
        assertEquals(2_600.0, candles.first().open, 0.0001)
        assertEquals(2_601.5, candles.first().close, 0.0001)
    }

    @Test fun quoteRequiresXauInstrument() {
        val adapter = BiquoteXauUsdRestAdapter(injectedFetchJson = { JSONObject() })

        val error = runCatching { runBlocking { adapter.latestQuote(Instrument.GOLD_18K_IRAN) } }.exceptionOrNull()

        assertNotNull(error)
    }
}
