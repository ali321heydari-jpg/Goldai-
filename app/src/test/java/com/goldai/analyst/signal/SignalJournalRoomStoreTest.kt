package com.goldai.analyst.signal

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.goldai.analyst.analysis.Candle
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * REAL database tests for the Room-backed journal store (approved decision C), running on the
 * JVM through Robolectric. Complements the pure-layer tests (SignalJournalTest) which cover
 * resolver/codec logic against the in-memory store.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SignalJournalRoomStoreTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun newStore(): RoomSignalJournalStore = RoomSignalJournalStore(context)

    private fun buyEntry(
        id: String,
        createdAt: Long = 1_000L,
        ref: Double = 2_350.0,
        status: SignalJournalContracts.JournalStatus = SignalJournalContracts.JournalStatus.OPEN
    ) = SignalJournalEntry(
        journalId = id,
        source = SignalJournalContracts.JournalSource.MEDIA_IMAGE,
        instrument = "XAUUSD",
        timeframe = "M15",
        createdAtMillis = createdAt,
        direction = SignalJournalContracts.JournalDirection.BUY,
        strategyLabel = "برگشت از لبهٔ محدوده",
        referencePrice = ref,
        stopLoss = ref - 10.0,
        takeProfit1 = ref + 15.0,
        takeProfit2 = ref + 30.0,
        riskRewardRatio = 1.5,
        providers = listOf("OPENAI", "GEMINI"),
        providerSummary = "OpenAI: صعودی • Gemini: صعودی",
        evidence = listOf("کندل برگشتی روی حمایت"),
        abstentionReasons = emptyList(),
        conflictingEvidence = emptyList(),
        status = status
    )

    private fun candle(ts: Long, low: Double, high: Double, close: Double) =
        Candle(timestampMillis = ts, open = low + 1.0, high = high, low = low, close = close)

    // ---------- storage semantics ----------

    @Test
    fun `append inserts, dedupes by id, and round-trips every field`() {
        val store = newStore()
        store.clear()
        assertTrue(store.append(buyEntry("j-1")))
        assertFalse(store.append(buyEntry("j-1")))
        val loaded = store.entry("j-1")
        assertNotNull(loaded)
        loaded!!.let {
            assertEquals(SignalJournalContracts.JournalSource.MEDIA_IMAGE, it.source)
            assertEquals("XAUUSD", it.instrument)
            assertEquals("M15", it.timeframe)
            assertEquals(1_000L, it.createdAtMillis)
            assertEquals(SignalJournalContracts.JournalDirection.BUY, it.direction)
            assertEquals("برگشت از لبهٔ محدوده", it.strategyLabel)
            assertEquals(2350.0, it.referencePrice!!, 1e-9)
            assertEquals(2340.0, it.stopLoss!!, 1e-9)
            assertEquals(2365.0, it.takeProfit1!!, 1e-9)
            assertEquals(2380.0, it.takeProfit2!!, 1e-9)
            assertEquals(1.5, it.riskRewardRatio!!, 1e-9)
            assertEquals(listOf("OPENAI", "GEMINI"), it.providers)
            assertEquals("OpenAI: صعودی • Gemini: صعودی", it.providerSummary)
            assertEquals(listOf("کندل برگشتی روی حمایت"), it.evidence)
            assertEquals(SignalJournalContracts.JournalStatus.OPEN, it.status)
            assertNull(it.resolvedAtMillis)
        }
    }

    @Test
    fun `entries are ordered by creation time`() {
        val store = newStore()
        store.clear()
        store.append(buyEntry("j-b", createdAt = 2_000L))
        store.append(buyEntry("j-a", createdAt = 1_000L))
        assertEquals(listOf("j-a", "j-b"), store.entries().map { it.journalId })
    }

    @Test
    fun `update mutates status and resolution fields`() {
        val store = newStore()
        store.clear()
        store.append(buyEntry("j-1"))
        val resolved = store.entry("j-1")!!.copy(
            status = SignalJournalContracts.JournalStatus.RESOLVED_SL,
            resolvedAtMillis = 2_500L,
            resolvedPrice = 2_340.0,
            resolutionNote = "کندل به حد ضرر (پایین) رسید."
        )
        assertTrue(store.update(resolved))
        val reloaded = store.entry("j-1")!!
        assertEquals(SignalJournalContracts.JournalStatus.RESOLVED_SL, reloaded.status)
        assertEquals(2_500L, reloaded.resolvedAtMillis!!)
        assertEquals(2_340.0, reloaded.resolvedPrice!!, 1e-9)
        assertEquals("کندل به حد ضرر (پایین) رسید.", reloaded.resolutionNote)
        assertFalse(store.update(resolved.copy(journalId = "missing")))
    }

    @Test
    fun `update on unknown id fails`() {
        val store = newStore()
        store.clear()
        assertFalse(store.update(buyEntry("j-missing")))
    }

    @Test
    fun `data survives a reopen of the same database file`() {
        val first = newStore()
        first.clear()
        first.append(buyEntry("j-durable", createdAt = 7_000L))
        val second = RoomSignalJournalStore(context)
        val reloaded = second.entry("j-durable")
        assertNotNull(reloaded)
        assertEquals(7_000L, reloaded!!.createdAtMillis)
    }

    // ---------- manager integration over Room ----------

    @Test
    fun `manager records into Room and resolves against closed candles`() {
        val store = newStore()
        store.clear()
        val manager = SignalJournalManager(store, { 1_000L })
        val recorded = manager.record(buyEntry(""))
        assertNotNull(recorded)
        assertTrue(recorded!!.journalId.isNotBlank())

        // TP1 touch strictly after creation → RESOLVED_TP1 (no look-ahead: earlier candle ignored).
        val candles = listOf(
            candle(ts = 900L, low = 2_300.0, high = 2_500.0, close = 2_450.0),
            candle(ts = 1_500L, low = 2_360.0, high = 2_368.0, close = 2_366.0)
        )
        val newlyResolved = manager.resolveWith(candles, "XAUUSD")
        assertEquals(1, newlyResolved.size)
        assertEquals(SignalJournalContracts.JournalStatus.RESOLVED_TP1, newlyResolved[0].status)
        assertEquals(1_500L, newlyResolved[0].resolvedAtMillis)
        assertEquals(2_365.0, newlyResolved[0].resolvedPrice!!, 1e-9)
    }

    @Test
    fun `restoreFrom imports codec JSON rows into Room`() {
        val store = newStore()
        store.clear()
        val manager = SignalJournalManager(store, { 0L })
        val json = JSONArray()
            .put(SignalJournalCodec.toJson(buyEntry("j-import-1")))
            .put(SignalJournalCodec.toJson(buyEntry("j-import-2", createdAt = 2_000L)))
        assertEquals(2, manager.restoreFrom(json.toString()))
        assertEquals(setOf("j-import-1", "j-import-2"), manager.entries().map { it.journalId }.toSet())
        assertEquals(0, manager.restoreFrom("not-json"))
    }

    @Test
    fun `agreement floor default stays 0_5 on an empty Room store`() {
        val store = newStore()
        store.clear()
        val manager = SignalJournalManager(store, { 0L })
        assertEquals(0.5, manager.currentAgreementFloor(), 1e-9)
    }
}
