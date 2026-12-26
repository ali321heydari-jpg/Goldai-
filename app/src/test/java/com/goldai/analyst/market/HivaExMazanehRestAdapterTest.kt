package com.goldai.analyst.market

import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for the read-only HivaEx mazaneh adapter. All HTTP is injected;
 * no test touches the real network, and no real credential is ever used.
 */
class HivaExMazanehRestAdapterTest {

    private val fixedNowMillis = 1_798_249_304_000L // 2026-12-26T01:35:04Z

    private fun barJson(timeSec: Long, open: Double, high: Double, low: Double, close: Double): JSONObject =
        JSONObject().put("time", timeSec).put("open", open).put("high", high)
            .put("low", low).put("close", close)

    private fun arrayOfBars(vararg bars: JSONObject): String =
        JSONArray().apply { bars.forEach { put(it) } }.toString()

    /** 5 one-minute bars spaced 60 s, all closed relative to fixedNow (last closes exactly at fixedNow). */
    private fun fiveClosedMinuteBars(): List<JSONObject> {
        val startSec = fixedNowMillis / 1_000L - 300
        return (0 until 5).map { i ->
            barJson(startSec + i * 60L, 100.0 + i, 101.0 + i, 99.0 + i, 100.5 + i)
        }
    }

    private fun adapter(
        token: String? = "valid-token",
        onSessionExpired: (() -> String?)? = null,
        fetch: ((String, Map<String, String>) -> String)? = null
    ): HivaExMazanehRestAdapter = HivaExMazanehRestAdapter(
        accessTokenProvider = { token },
        onSessionExpired = onSessionExpired,
        injectedClockMillis = { fixedNowMillis },
        injectedFetchBody = fetch ?: { _, _ -> arrayOfBars(*fiveClosedMinuteBars().toTypedArray()) }
    )

    // --- parsing & normalization ---

    @Test
    fun `parses udf bar array into closed sorted candles and drops the forming newest bar`() = runBlocking {
        val bars = fiveClosedMinuteBars().toMutableList()
        // A bar whose period has NOT elapsed at fixedNow: starts at fixedNow/1000 (closes 1 min later).
        bars.add(barJson(fixedNowMillis / 1_000L, 105.0, 106.0, 104.0, 105.5))
        val adapter = adapter(fetch = { _, _ -> arrayOfBars(*bars.toTypedArray()) })

        val candles = adapter.candles(Instrument.MELTED_GOLD_IRAN, Timeframe.M1, 50)

        assertEquals(5, candles.size)
        assertEquals(fixedNowMillis - 300_000L, candles.first().timestampMillis)
        assertEquals(fixedNowMillis - 60_000L, candles.last().timestampMillis)
        assertEquals(100.0, candles.first().open, 1e-9)
        assertEquals(104.5, candles.last().close, 1e-9)
        assertTrue(candles.all { it.volume == null })
    }

    @Test
    fun `includes the newest bar once its period has fully elapsed`() = runBlocking {
        // The same payload: the bar starting at fixedNow is forming under clock=fixedNow
        // (it closes 60 s later) and closed once the injected clock passes its close time.
        val bars = fiveClosedMinuteBars() + barJson(fixedNowMillis / 1_000L, 105.0, 106.0, 104.0, 105.5)
        val fetch: (String, Map<String, String>) -> String = { _, _ -> arrayOfBars(*bars.toTypedArray()) }

        val before = HivaExMazanehRestAdapter(
            accessTokenProvider = { "valid-token" },
            injectedClockMillis = { fixedNowMillis },
            injectedFetchBody = fetch
        ).candles(Instrument.MELTED_GOLD_IRAN, Timeframe.M1, 50)
        val after = HivaExMazanehRestAdapter(
            accessTokenProvider = { "valid-token" },
            injectedClockMillis = { fixedNowMillis + 61_000L },
            injectedFetchBody = fetch
        ).candles(Instrument.MELTED_GOLD_IRAN, Timeframe.M1, 50)

        assertEquals(5, before.size)
        assertEquals(6, after.size)
    }

    @Test
    fun `parses the parallel-array udf history shape`() = runBlocking {
        val t1 = fixedNowMillis / 1_000L - 120
        val t2 = fixedNowMillis / 1_000L - 119
        val payload = JSONObject()
            .put("s", "ok")
            .put("t", JSONArray(listOf(t1, t2)))
            .put("o", JSONArray(listOf(1.0, 2.0)))
            .put("h", JSONArray(listOf(1.5, 2.5)))
            .put("l", JSONArray(listOf(0.5, 1.5)))
            .put("c", JSONArray(listOf(1.2, 2.2)))
        val adapter = adapter(fetch = { _, _ -> payload.toString() })

        val candles = adapter.candles(Instrument.MELTED_GOLD_IRAN, Timeframe.M1, 50)

        assertEquals(2, candles.size)
        assertEquals(1.2, candles[0].close, 1e-9)
        assertEquals(2.2, candles[1].close, 1e-9)
    }

    @Test
    fun `parses provider volume only when present and positive`() = runBlocking {
        val bar = barJson(fixedNowMillis / 1_000L - 60, 1.0, 2.0, 0.5, 1.5).put("volume", 1234.0)
        val adapter = adapter(fetch = { _, _ -> arrayOfBars(bar) })

        val candles = adapter.candles(Instrument.MELTED_GOLD_IRAN, Timeframe.M1, 1)

        assertEquals(1234.0, candles.single().volume!!, 1e-9)
    }

    // --- request construction ---

    @Test
    fun `sends bearer authorization header to the verified bars endpoint`() = runBlocking {
        val captured = mutableListOf<Pair<String, Map<String, String>>>()
        val adapter = adapter(
            token = "abc.def.ghi",
            fetch = { address, headers -> captured += address to headers; "[]" }
        )

        adapter.candles(Instrument.MELTED_GOLD_IRAN, Timeframe.M5, 10)

        val (address, headers) = captured.single()
        assertTrue(address.startsWith("https://hivaex.ir/mazaneh/api/mazaneh-bars/?resolution=5&from="))
        assertTrue(headers["Authorization"] == "Bearer abc.def.ghi")
        assertTrue(headers["Accept"] == "application/json")
    }

    @Test
    fun `uses verified provider resolutions including direct h2 and d1`() = runBlocking {
        val captured = mutableListOf<String>()
        val adapter = adapter(fetch = { address, _ -> captured += address; "[]" })

        adapter.candles(Instrument.MELTED_GOLD_IRAN, Timeframe.H2, 5)
        adapter.candles(Instrument.MELTED_GOLD_IRAN, Timeframe.D1, 5)

        assertTrue(captured[0].contains("resolution=120"))
        assertTrue(captured[1].contains("resolution=1D"))
    }

    @Test
    fun `builds the from-to window from limit and timeframe arithmetic`() = runBlocking {
        val captured = mutableListOf<String>()
        val adapter = adapter(fetch = { address, _ -> captured += address; "[]" })

        adapter.candles(Instrument.MELTED_GOLD_IRAN, Timeframe.M30, 4)

        val expectedFrom = fixedNowMillis / 1_000L - 4 * 1_800L
        assertTrue(captured.single().endsWith("&from=$expectedFrom&to=${fixedNowMillis / 1_000L}"))
    }

    @Test
    fun `resamples m10 from provider five-minute bars`() = runBlocking {
        // 10 provider 5-minute bars aligned to 10-minute buckets => 5 closed M10 candles expected.
        val startSec = (fixedNowMillis / 1_000L - 3000L) / 600L * 600L
        val bars = (0 until 10).map { i ->
            barJson(startSec + i * 300L, 10.0 + i, 11.0 + i, 9.0 + i, 10.5 + i)
        }
        val adapter = adapter(fetch = { _, _ -> arrayOfBars(*bars.toTypedArray()) })

        val candles = adapter.candles(Instrument.MELTED_GOLD_IRAN, Timeframe.M10, 5)

        assertEquals(5, candles.size)
        val first = candles.first()
        assertEquals(startSec * 1_000L, first.timestampMillis)
        assertEquals(10.0, first.open, 1e-9)
        // The second bar of the first M10 candle closes at 10.5 + 1 => close = 11.5.
        assertEquals(11.5, first.close, 1e-9)
    }

    // --- auth & fail-closed behavior ---

    @Test
    fun `fails closed without a session token and never calls the network`() = runBlocking {
        var networkCalled = false
        val adapter = adapter(token = null, fetch = { _, _ -> networkCalled = true; "[]" })

        val error = runCatching {
            adapter.candles(Instrument.MELTED_GOLD_IRAN, Timeframe.M1, 5)
        }.exceptionOrNull()

        assertTrue(error is IllegalStateException)
        assertTrue("missing" in (error!!.message ?: ""))
        assertTrue(!networkCalled)
    }

    @Test
    fun `re-authenticates exactly once on 401 and retries with the renewed token`() = runBlocking {
        val captured = mutableListOf<String>()
        var reAuthCalls = 0
        val adapter = HivaExMazanehRestAdapter(
            accessTokenProvider = { "expired-token" },
            onSessionExpired = { reAuthCalls++; "fresh-token" },
            injectedClockMillis = { fixedNowMillis },
            injectedFetchBody = { address, headers ->
                captured += headers["Authorization"] ?: ""
                if (captured.size == 1) throw HivaExAuthException(401, "401")
                arrayOfBars(*fiveClosedMinuteBars().toTypedArray())
            }
        )

        val candles = adapter.candles(Instrument.MELTED_GOLD_IRAN, Timeframe.M1, 5)

        assertEquals(5, candles.size)
        assertEquals(2, captured.size)
        assertEquals("Bearer expired-token", captured[0])
        assertEquals("Bearer fresh-token", captured[1])
        assertEquals(1, reAuthCalls)
    }

    @Test
    fun `propagates the auth failure when re-auth is unavailable or returns nothing`() = runBlocking {
        var fetchCalls = 0
        val adapterNoReAuth = HivaExMazanehRestAdapter(
            accessTokenProvider = { "expired-token" },
            onSessionExpired = null,
            injectedClockMillis = { fixedNowMillis },
            injectedFetchBody = { _, _ -> fetchCalls++; throw HivaExAuthException(401, "401") }
        )
        val error = runCatching {
            adapterNoReAuth.candles(Instrument.MELTED_GOLD_IRAN, Timeframe.M1, 5)
        }.exceptionOrNull()
        assertTrue(error is HivaExAuthException)
        assertEquals(1, fetchCalls)

        var fetchCalls2 = 0
        val adapterBlankReAuth = HivaExMazanehRestAdapter(
            accessTokenProvider = { "expired-token" },
            onSessionExpired = { "" },
            injectedClockMillis = { fixedNowMillis },
            injectedFetchBody = { _, _ -> fetchCalls2++; throw HivaExAuthException(401, "401") }
        )
        val error2 = runCatching {
            adapterBlankReAuth.candles(Instrument.MELTED_GOLD_IRAN, Timeframe.M1, 5)
        }.exceptionOrNull()
        assertTrue(error2 is HivaExAuthException)
        assertEquals(1, fetchCalls2)
    }

    // --- instrument & quote contracts ---

    @Test
    fun `rejects instruments other than the mazaneh chart`() = runBlocking {
        val adapter = adapter()
        for (instrument in listOf(Instrument.XAU_USD, Instrument.GOLD_18K_IRAN, Instrument.USD_IRR)) {
            val error = runCatching {
                adapter.candles(instrument, Timeframe.M1, 5)
            }.exceptionOrNull()
            assertTrue(error is IllegalArgumentException)
        }
    }

    @Test
    fun `quote is derived from the newest closed candle with toman unit`() = runBlocking {
        val adapter = adapter()
        val quote = adapter.latestQuote(Instrument.MELTED_GOLD_IRAN)

        assertTrue(quote != null)
        assertEquals(104.5, quote!!.value, 1e-9)
        assertEquals("IRT", quote.currencyCode)
        assertEquals(PriceUnit.TOMAN_PER_GRAM, quote.unit)
        assertEquals("hivaex", quote.source)
    }

    @Test
    fun `quote is null when no closed candle exists in the window`() = runBlocking {
        // Only a still-forming current-minute bar exists => after the forming-bar drop, none remain.
        val forming = barJson(fixedNowMillis / 1_000L, 100.0, 101.0, 99.0, 100.5)
        val adapter = adapter(fetch = { _, _ -> arrayOfBars(forming) })

        assertNull(adapter.latestQuote(Instrument.MELTED_GOLD_IRAN))
    }
}
