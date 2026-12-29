package com.goldai.analyst.market

import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for the read-only HivaEx mazaneh adapter, aligned with the LIVE-VERIFIED
 * contract of 2026-12-26: resolution "1" is a ~2-second tick stream, resolutions
 * 120/180 are rejected by the API (H2 is resampled from 1h bars), responses are bare
 * arrays of {time, open, high, low, close} with unix-second timestamps and no volume.
 * All HTTP is injected; no test touches the real network, and no real credential is used.
 */
class HivaExMazanehRestAdapterTest {

    private val fixedNowMillis = 1_798_249_304_000L // 2026-12-26T01:35:04Z (4 s past the minute)

    private val currentMinuteStartMillis = (fixedNowMillis / 60_000L) * 60_000L

    private fun barJson(timeSec: Long, open: Double, high: Double, low: Double, close: Double): JSONObject =
        JSONObject().put("time", timeSec).put("open", open).put("high", high)
            .put("low", low).put("close", close)

    private fun arrayOfBars(vararg bars: JSONObject): String =
        JSONArray().apply { bars.forEach { put(it) } }.toString()

    /** 2-second ticks for the [completeMinutes] minutes before the (still forming) current minute. */
    private fun closedMinuteTicks(completeMinutes: Int): List<JSONObject> =
        (1..completeMinutes).flatMap { minutesAgo ->
            val minuteStart = currentMinuteStartMillis - minutesAgo * 60_000L
            val price = 100.0 + (completeMinutes - minutesAgo)
            (0 until 30).map { k ->
                barJson((minuteStart + k * 2_000L) / 1_000L, price, price, price, price)
            }
        }

    /** Ticks inside the current (still forming) minute. */
    private fun formingMinuteTicks(tickCount: Int): List<JSONObject> =
        (0 until tickCount).map { k ->
            barJson((currentMinuteStartMillis + k * 2_000L) / 1_000L, 105.0, 105.0, 105.0, 105.0)
        }

    /**
     * Window-consistent tick payload for limit=3: the provider is asked for
     * from = nowSec - 180, so the oldest minute (M-3) arrives without its opening tick.
     */
    private fun windowTruncatedTickPayload(): String {
        val fromSec = fixedNowMillis / 1_000L - 180
        val lastSec = (currentMinuteStartMillis + 2_000L) / 1_000L
        val bars = mutableListOf<JSONObject>()
        var ts = fromSec
        while (ts <= lastSec) {
            val price = when {
                ts < currentMinuteStartMillis / 1_000L - 120 -> 100.0 // truncated minute M-3
                ts < currentMinuteStartMillis / 1_000L - 60 -> 101.0  // M-2
                ts < currentMinuteStartMillis / 1_000L -> 102.0       // M-1
                else -> 105.0                                         // forming M
            }
            bars.add(barJson(ts, price, price, price, price))
            ts += 2
        }
        return JSONArray().apply { bars.forEach { put(it) } }.toString()
    }

    /** Real response captured live on 2026-12-26 (last 8 bars of a resolution=5 request). */
    private val liveM5Sample =
        "[{\"time\":1798255800,\"open\":56980.0,\"high\":56983.0,\"low\":56980.0,\"close\":56983.0}," +
            "{\"time\":1798256100,\"open\":56983.0,\"high\":56983.0,\"low\":56980.0,\"close\":56980.0}," +
            "{\"time\":1798256400,\"open\":56980.0,\"high\":56983.0,\"low\":56980.0,\"close\":56980.0}," +
            "{\"time\":1798256700,\"open\":56983.0,\"high\":56983.0,\"low\":56980.0,\"close\":56980.0}," +
            "{\"time\":1798257000,\"open\":56980.0,\"high\":56983.0,\"low\":56980.0,\"close\":56980.0}," +
            "{\"time\":1798257300,\"open\":56980.0,\"high\":56983.0,\"low\":56980.0,\"close\":56983.0}," +
            "{\"time\":1798257600,\"open\":56983.0,\"high\":56983.0,\"low\":56980.0,\"close\":56980.0}," +
            "{\"time\":1798257900,\"open\":56980.0,\"high\":56983.0,\"low\":56980.0,\"close\":56980.0}]"

    private fun adapter(
        token: String? = "valid-token",
        onSessionExpired: (() -> String?)? = null,
        clockMillis: Long = fixedNowMillis,
        fetch: ((String, Map<String, String>) -> String)? = null
    ): HivaExMazanehRestAdapter = HivaExMazanehRestAdapter(
        accessTokenProvider = { token },
        onSessionExpired = onSessionExpired,
        injectedClockMillis = { clockMillis },
        injectedFetchBody = fetch ?: { _, _ -> arrayOfBars(*closedMinuteTicks(5).toTypedArray()) }
    )

    // --- parsing & normalization ---

    @Test
    fun `aggregates two-second ticks into closed minute candles and never invents a truncated minute`() = runBlocking {
        val adapter = adapter(fetch = { _, _ -> windowTruncatedTickPayload() })

        val candles = adapter.candles(Instrument.MELTED_GOLD_IRAN, Timeframe.M1, 3)

        // M-3 lost its opening tick to the request window => dropped, never synthesized.
        assertEquals(2, candles.size)
        assertEquals(currentMinuteStartMillis - 120_000L, candles.first().timestampMillis)
        assertEquals(101.0, candles.first().open, 1e-9)
        assertEquals(currentMinuteStartMillis - 60_000L, candles.last().timestampMillis)
        assertEquals(102.0, candles.last().close, 1e-9)
        // The still-forming current minute (ticks at 105.0) is excluded.
        assertTrue(candles.none { it.close == 105.0 })
        assertTrue(candles.all { it.volume == null })
    }

    @Test
    fun `emits the current minute candle once it fully elapses`() = runBlocking {
        val payload = windowTruncatedTickPayload()

        val before = adapter(clockMillis = fixedNowMillis, fetch = { _, _ -> payload })
            .candles(Instrument.MELTED_GOLD_IRAN, Timeframe.M1, 3)
        val after = adapter(clockMillis = fixedNowMillis + 59_000L, fetch = { _, _ -> payload })
            .candles(Instrument.MELTED_GOLD_IRAN, Timeframe.M1, 3)

        assertEquals(2, before.size)
        assertEquals(3, after.size)
        assertEquals(currentMinuteStartMillis, after.last().timestampMillis)
        assertEquals(105.0, after.last().close, 1e-9)
    }

    @Test
    fun `parses the parallel-array udf history shape`() {
        val t1 = fixedNowMillis / 1_000L - 120
        val t2 = fixedNowMillis / 1_000L - 118
        val payload = JSONObject()
            .put("s", "ok")
            .put("t", JSONArray(listOf(t1, t2)))
            .put("o", JSONArray(listOf(1.0, 2.0)))
            .put("h", JSONArray(listOf(1.5, 2.5)))
            .put("l", JSONArray(listOf(0.5, 1.5)))
            .put("c", JSONArray(listOf(1.2, 2.2)))
        val adapter = adapter()

        val bars = adapter.parseBars(payload.toString())

        assertEquals(2, bars.size)
        assertEquals(t1, bars[0].getLong("time"))
        assertEquals(1.2, bars[0].getDouble("close"), 1e-9)
        assertEquals(2.5, bars[1].getDouble("high"), 1e-9)
    }

    @Test
    fun `parses provider volume only when present and positive`() = runBlocking {
        val bar = barJson((currentMinuteStartMillis - 60_000L) / 1_000L, 1.0, 2.0, 0.5, 1.5)
            .put("volume", 1234.0)
        val adapter = adapter(fetch = { _, _ -> arrayOfBars(bar) })

        val candles = adapter.candles(Instrument.MELTED_GOLD_IRAN, Timeframe.M1, 1)

        assertEquals(1234.0, candles.single().volume!!, 1e-9)
    }

    @Test
    fun `parses the live-verified real mazaneh-bars response`() = runBlocking {
        // 2026-12-26T04:26:40Z: every fixture bar has fully elapsed by then.
        val liveClockMillis = 1_798_258_400_000L
        val adapter = HivaExMazanehRestAdapter(
            accessTokenProvider = { "valid-token" },
            injectedClockMillis = { liveClockMillis },
            injectedFetchBody = { _, _ -> liveM5Sample }
        )

        val candles = adapter.candles(Instrument.MELTED_GOLD_IRAN, Timeframe.M5, 8)

        assertEquals(8, candles.size)
        assertEquals(1_798_255_800_000L, candles.first().timestampMillis)
        assertEquals(1_798_257_900_000L, candles.last().timestampMillis)
        assertEquals(56_980.0, candles.last().close, 1e-9)
        assertTrue(candles.all { it.volume == null })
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
    fun `uses the live-verified resolution map and never requests rejected resolutions`() = runBlocking {
        val captured = mutableListOf<String>()
        val adapter = adapter(fetch = { address, _ -> captured += address; "[]" })

        adapter.candles(Instrument.MELTED_GOLD_IRAN, Timeframe.H2, 5)
        adapter.candles(Instrument.MELTED_GOLD_IRAN, Timeframe.D1, 5)
        adapter.candles(Instrument.MELTED_GOLD_IRAN, Timeframe.M15, 5)
        adapter.candles(Instrument.MELTED_GOLD_IRAN, Timeframe.M1, 5)

        assertTrue(captured[0].contains("resolution=60"))
        assertTrue(!captured[0].contains("resolution=120"))
        assertTrue(captured[1].contains("resolution=1D"))
        assertTrue(captured[2].contains("resolution=15"))
        assertTrue(captured[3].contains("resolution=1"))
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
    fun `builds the m1 tick window from the two-second source period with the provider cap`() = runBlocking {
        val captured = mutableListOf<String>()
        val adapter = adapter(fetch = { address, _ -> captured += address; "[]" })

        adapter.candles(Instrument.MELTED_GOLD_IRAN, Timeframe.M1, 5)
        adapter.candles(Instrument.MELTED_GOLD_IRAN, Timeframe.M1, 500)

        // 5 minutes x 30 ticks each => from = now - 300 s.
        assertTrue(captured[0].endsWith("&from=${fixedNowMillis / 1_000L - 300}&to=${fixedNowMillis / 1_000L}"))
        // The 2-second stream is capped at ~300 bars per response (live-verified).
        assertTrue(captured[1].endsWith("&from=${fixedNowMillis / 1_000L - 600}&to=${fixedNowMillis / 1_000L}"))
    }

    @Test
    fun `builds the h2 window from hourly source bars`() = runBlocking {
        val captured = mutableListOf<String>()
        val adapter = adapter(fetch = { address, _ -> captured += address; "[]" })

        adapter.candles(Instrument.MELTED_GOLD_IRAN, Timeframe.H2, 5)

        val expectedFrom = fixedNowMillis / 1_000L - 10 * 3_600L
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

    @Test
    fun `resamples h2 from provider hourly bars and drops the forming hour`() = runBlocking {
        val bucketNowSec = Math.floorDiv(fixedNowMillis / 1_000L, 7_200L) * 7_200L
        val h0 = bucketNowSec - 6 * 3_600L
        val bars = (0 until 6).map { i ->
            barJson(h0 + i * 3_600L, 10.0 + i, 11.0 + i, 9.0 + i, 10.5 + i)
        } + barJson(Math.floorDiv(fixedNowMillis / 1_000L, 3_600L) * 3_600L, 99.0, 99.0, 99.0, 99.0)
        val adapter = adapter(fetch = { _, _ -> arrayOfBars(*bars.toTypedArray()) })

        val candles = adapter.candles(Instrument.MELTED_GOLD_IRAN, Timeframe.H2, 5)

        assertEquals(3, candles.size)
        assertEquals(h0 * 1_000L, candles.first().timestampMillis)
        assertEquals(10.0, candles.first().open, 1e-9)
        assertEquals(11.5, candles.first().close, 1e-9)
        assertTrue(candles.none { it.close == 99.0 })
    }

    @Test
    fun `h2 resample drops buckets whose source hour is missing`() = runBlocking {
        val bucketNowSec = Math.floorDiv(fixedNowMillis / 1_000L, 7_200L) * 7_200L
        val h0 = bucketNowSec - 6 * 3_600L
        val bars = listOf(0L, 1L, 3L, 4L, 5L).map { i ->
            barJson(h0 + i * 3_600L, 10.0 + i, 11.0 + i, 9.0 + i, 10.5 + i)
        }
        val adapter = adapter(fetch = { _, _ -> arrayOfBars(*bars.toTypedArray()) })

        val candles = adapter.candles(Instrument.MELTED_GOLD_IRAN, Timeframe.H2, 5)

        // The bucket covering h0+2h..h0+4h has only one source hour => dropped, not invented.
        assertEquals(2, candles.size)
        assertEquals(h0 * 1_000L, candles[0].timestampMillis)
        assertEquals((h0 + 4 * 3_600L) * 1_000L, candles[1].timestampMillis)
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
                arrayOfBars(*closedMinuteTicks(5).toTypedArray())
            }
        )

        val candles = adapter.candles(Instrument.MELTED_GOLD_IRAN, Timeframe.M1, 6)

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
        assertEquals(104.0, quote!!.value, 1e-9)
        assertEquals("IRT", quote.currencyCode)
        assertEquals(PriceUnit.TOMAN_PER_GRAM, quote.unit)
        assertEquals("hivaex", quote.source)
        assertEquals(currentMinuteStartMillis - 60_000L + 59_999L, quote.observedAtMillis)
    }

    @Test
    fun `quote is null when no closed candle exists in the window`() = runBlocking {
        // Only a still-forming current-minute tick exists => after the forming drop, none remain.
        val forming = barJson(fixedNowMillis / 1_000L, 100.0, 101.0, 99.0, 100.5)
        val adapter = adapter(fetch = { _, _ -> arrayOfBars(forming) })

        assertNull(adapter.latestQuote(Instrument.MELTED_GOLD_IRAN))
    }
}
