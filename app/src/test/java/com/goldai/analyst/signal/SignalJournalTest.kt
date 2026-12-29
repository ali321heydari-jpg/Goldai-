package com.goldai.analyst.signal

import com.goldai.analyst.analysis.Candle
import com.goldai.analyst.signal.SignalJournalContracts.JournalDirection
import com.goldai.analyst.signal.SignalJournalContracts.JournalSource
import com.goldai.analyst.signal.SignalJournalContracts.JournalStatus
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SignalJournalTest {

    private fun buyEntry(
        id: String = "j1",
        createdAt: Long = 1_000_000L,
        ref: Double = 100.0,
        sl: Double = 95.0,
        tp1: Double = 105.0,
        tp2: Double = 110.0,
        instrument: String = "XAUUSD",
        status: JournalStatus = JournalStatus.OPEN
    ) = SignalJournalEntry(
        journalId = id, source = JournalSource.LIVE_CANDLES, instrument = instrument,
        timeframe = "M30", createdAtMillis = createdAt, direction = JournalDirection.BUY,
        strategyLabel = "ادامهٔ روند صعودی پس از اصلاح", referencePrice = ref, stopLoss = sl,
        takeProfit1 = tp1, takeProfit2 = tp2, riskRewardRatio = 1.0,
        providers = listOf("OPENAI", "GEMINI"), providerSummary = "خرید: ۲ منبع",
        evidence = listOf("رأی روند: صعودی"), status = status,
        resolvedAtMillis = if (status == JournalStatus.OPEN) null else createdAt + 1,
        resolvedPrice = if (status == JournalStatus.OPEN) null else ref
    )

    private fun waitEntry(id: String = "w1", reason: String = "قیمت مرجع خوانا نبود.") =
        SignalJournalEntry(
            journalId = id, source = JournalSource.MEDIA_IMAGE, instrument = "XAUUSD",
            timeframe = "M30", createdAtMillis = 2_000_000L, direction = JournalDirection.WAIT,
            strategyLabel = "انتظار ساختار واضح‌تر", referencePrice = null, stopLoss = null,
            takeProfit1 = null, takeProfit2 = null, riskRewardRatio = null,
            abstentionReasons = listOf(reason), status = JournalStatus.OBSERVATION
        )

    private fun candle(ts: Long, low: Double, high: Double, close: Double = (low + high) / 2.0) =
        Candle(timestampMillis = ts, open = low + 1.0, high = high, low = low, close = close)

    // ---------- recording + validation ----------

    @Test
    fun `record appends and dedupes by id`() {
        val manager = SignalJournalManager(InMemorySignalJournalStore(), { 0L })
        val first = manager.record(buyEntry())
        val second = manager.record(buyEntry())
        assertNotNull(first)
        assertEquals(first?.journalId, second?.journalId)
        assertEquals(1, manager.entries().size)
    }

    @Test
    fun `invalid entries are rejected`() {
        val manager = SignalJournalManager(InMemorySignalJournalStore(), { 0L })
        // BUY with SL above the reference must be rejected.
        assertNull(manager.record(buyEntry(sl = 101.0)))
        // WAIT without an abstention reason must be rejected.
        val brokenWait = waitEntry().copy(abstentionReasons = emptyList())
        assertNull(manager.record(brokenWait))
        assertEquals(0, manager.entries().size)
    }

    // ---------- outcome resolution ----------

    @Test
    fun `buy resolves tp1 when the candle reaches the target first`() {
        val entry = buyEntry(createdAt = 1_000_000L)
        val candles = listOf(candle(1_800_000L, low = 100.5, high = 103.0), candle(2_600_000L, low = 104.0, high = 106.0))
        val resolved = SignalOutcomeResolver.resolve(entry, candles, nowMillis = 3_000_000L)
        assertNotNull(resolved)
        assertEquals(JournalStatus.RESOLVED_TP1, resolved?.status)
        assertEquals(105.0, resolved?.resolvedPrice!!, 1e-9)
        assertEquals(2_600_000L, resolved?.resolvedAtMillis!!)
    }

    @Test
    fun `sell mirrors sl resolution exactly`() {
        val entry = buyEntry().copy(
            direction = JournalDirection.SELL, referencePrice = 100.0, stopLoss = 105.0,
            takeProfit1 = 95.0, takeProfit2 = 90.0
        )
        val candles = listOf(candle(2_000_000L, low = 94.0, high = 101.0))
        val resolved = SignalOutcomeResolver.resolve(entry, candles, nowMillis = 3_000_000L)
        assertEquals(JournalStatus.RESOLVED_TP1, resolved?.status)
        assertEquals(95.0, resolved?.resolvedPrice!!, 1e-9)
    }

    @Test
    fun `ambiguous touch in one candle counts as stop loss conservatively`() {
        val entry = buyEntry()
        val candles = listOf(candle(2_000_000L, low = 94.0, high = 106.0))
        val resolved = SignalOutcomeResolver.resolve(entry, candles, nowMillis = 3_000_000L)
        assertEquals(JournalStatus.RESOLVED_SL, resolved?.status)
        assertEquals(95.0, resolved?.resolvedPrice!!, 1e-9)
        assertTrue(resolved?.resolutionNote!!.contains("محافظه‌کارانه"))
    }

    @Test
    fun `no look ahead candles before creation are ignored`() {
        val entry = buyEntry(createdAt = 5_000_000L)
        val candles = listOf(candle(2_000_000L, low = 94.0, high = 106.0))
        assertNull(SignalOutcomeResolver.resolve(entry, candles, nowMillis = 9_000_000L))
    }

    @Test
    fun `entry expires after the horizon without any touch`() {
        val horizon = SignalJournalContracts.DEFAULT_HORIZON_MILLIS
        val createdAt = 0L
        val entry = buyEntry(createdAt = createdAt).copy(horizonMillis = horizon)
        val horizonEnd = createdAt + horizon
        val candles = listOf(candle(2_000_000L, low = 99.0, high = 101.0), candle(horizonEnd, low = 99.5, high = 100.8, close = 100.6))
        val resolved = SignalOutcomeResolver.resolve(entry, candles, nowMillis = horizonEnd + 1000)
        assertEquals(JournalStatus.EXPIRED, resolved?.status)
        assertEquals(100.6, resolved?.resolvedPrice!!, 1e-9)
        assertTrue(resolved?.resolutionNote!!.contains("هیچ سطحی"))
    }

    @Test
    fun `entry stays open before the horizon completes`() {
        val entry = buyEntry(createdAt = 0L)
        val candles = listOf(candle(2_000_000L, low = 99.0, high = 101.0))
        assertNull(SignalOutcomeResolver.resolve(entry, candles, nowMillis = 2_100_000L))
    }

    @Test
    fun `resolved and observation entries are never re-resolved`() {
        val done = buyEntry(status = JournalStatus.RESOLVED_SL)
        assertNull(SignalOutcomeResolver.resolve(done, listOf(candle(9_000_000L, low = 94.0, high = 106.0)), 10_000_000L))
        val observation = waitEntry()
        assertNull(SignalOutcomeResolver.resolve(observation, listOf(candle(9_000_000L, low = 94.0, high = 106.0)), 10_000_000L))
    }

    // ---------- manager + instrument filter ----------

    @Test
    fun `resolveWith updates only matching instrument and persists status`() {
        val manager = SignalJournalManager(InMemorySignalJournalStore(), { 9_000_000L })
        manager.record(buyEntry(id = "a", instrument = "XAUUSD", createdAt = 1_000_000L))
        manager.record(buyEntry(id = "b", instrument = "MELTED_GOLD_IR", createdAt = 1_000_000L))
        manager.record(waitEntry())
        val resolvedList = manager.resolveWith(
            listOf(candle(2_000_000L, low = 94.0, high = 106.0)), instrument = "XAUUSD"
        )
        assertEquals(1, resolvedList.size)
        assertEquals("a", resolvedList.first().journalId)
        assertEquals(JournalStatus.RESOLVED_SL, manager.entry("a")?.status)
        assertEquals(JournalStatus.OPEN, manager.entry("b")?.status)
        assertEquals(1, manager.report().observationCount)
    }

    // ---------- JSON codec + persistence ----------

    @Test
    fun `codec round-trips a fully populated actionable entry`() {
        val entry = buyEntry(status = JournalStatus.RESOLVED_SL).copy(
            resolvedPrice = 95.0, resolutionNote = "کندل به حد ضرر رسید."
        )
        val restored = SignalJournalCodec.fromJson(SignalJournalCodec.toJson(entry))
        assertNotNull(restored)
        assertEquals(entry, restored)
    }

    @Test
    fun `codec round-trips observation entry with null levels`() {
        val restored = SignalJournalCodec.fromJson(SignalJournalCodec.toJson(waitEntry()))
        assertNotNull(restored)
        assertEquals(waitEntry(), restored)
        assertNull(restored?.stopLoss)
    }

    @Test
    fun `codec rejects malformed rows and restores valid ones via manager`() {
        val manager = SignalJournalManager(InMemorySignalJournalStore(), { 0L })
        val good = SignalJournalCodec.toJson(buyEntry(id = "g1"))
        val bad = JSONObject().put("journalId", "bad").put("schemaVersion", 99)
        val array = JSONArray().put(good).put(bad).put("not-an-object")
        val loaded = manager.restoreFrom(array.toString())
        assertEquals(1, loaded)
        assertEquals("g1", manager.entries().single().journalId)
    }

    @Test
    fun `manager toJson restore round-trips the whole journal`() {
        val original = SignalJournalManager(InMemorySignalJournalStore(), { 0L })
        original.record(buyEntry(id = "j1"))
        original.record(waitEntry(id = "w1"))
        val restored = SignalJournalManager(InMemorySignalJournalStore(), { 0L })
        assertEquals(2, restored.restoreFrom(original.toJson()))
        assertEquals(original.entries(), restored.entries())
    }

    @Test
    fun `restoreFrom tolerates blank and garbage payloads`() {
        val manager = SignalJournalManager(InMemorySignalJournalStore(), { 0L })
        assertEquals(0, manager.restoreFrom(""))
        assertEquals(0, manager.restoreFrom("garbage{{{"))
    }
}
