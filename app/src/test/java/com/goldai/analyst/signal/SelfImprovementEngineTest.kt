package com.goldai.analyst.signal

import com.goldai.analyst.signal.SignalJournalContracts.JournalDirection
import com.goldai.analyst.signal.SignalJournalContracts.JournalSource
import com.goldai.analyst.signal.SignalJournalContracts.JournalStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SelfImprovementEngineTest {

    private fun resolvedEntry(
        id: String,
        status: JournalStatus,
        strategy: String = "ادامهٔ روند صعودی پس از اصلاح",
        source: JournalSource = JournalSource.LIVE_CANDLES,
        providers: List<String> = listOf("OPENAI"),
        rr: Double? = 1.5
    ) = SignalJournalEntry(
        journalId = id, source = source, instrument = "XAUUSD", timeframe = "M30",
        createdAtMillis = 1_000_000L + id.hashCode().toLong(), direction = JournalDirection.BUY,
        strategyLabel = strategy, referencePrice = 100.0, stopLoss = 95.0,
        takeProfit1 = 105.0, takeProfit2 = 110.0, riskRewardRatio = rr,
        providers = providers, status = status,
        resolvedAtMillis = 2_000_000L, resolvedPrice = 100.0
    )

    private fun observation(id: String, reason: String) = SignalJournalEntry(
        journalId = id, source = JournalSource.MEDIA_IMAGE, instrument = "XAUUSD",
        timeframe = "M30", createdAtMillis = 3_000_000L, direction = JournalDirection.WAIT,
        strategyLabel = "انتظار ساختار واضح‌تر", referencePrice = null, stopLoss = null,
        takeProfit1 = null, takeProfit2 = null, riskRewardRatio = null,
        abstentionReasons = listOf(reason), status = JournalStatus.OBSERVATION
    )

    // ---------- stats ----------

    @Test
    fun `strategy stats group by label and source with honest win rate`() {
        val entries = listOf(
            resolvedEntry("a", JournalStatus.RESOLVED_TP1),
            resolvedEntry("b", JournalStatus.RESOLVED_TP1),
            resolvedEntry("c", JournalStatus.RESOLVED_TP1),
            resolvedEntry("d", JournalStatus.RESOLVED_SL),
            resolvedEntry("e", JournalStatus.EXPIRED),
            resolvedEntry("f", JournalStatus.RESOLVED_SL, source = JournalSource.MEDIA_IMAGE),
            resolvedEntry("g", JournalStatus.EXPIRED, source = JournalSource.MEDIA_VIDEO)
        )
        val stats = SelfImprovementEngine.strategyStats(entries)
        assertEquals(3, stats.size)
        val live = stats.first { it.source == JournalSource.LIVE_CANDLES }
        assertEquals(5, live.resolvedCount)
        assertEquals(3, live.tpHits)
        assertEquals(1, live.slHits)
        assertEquals(1, live.expired)
        assertEquals(0.75, live.winRate!!, 1e-9)
        val media = stats.first { it.source == JournalSource.MEDIA_IMAGE }
        // One decided SL outcome → honest 0.0 win rate, not null.
        assertEquals(0.0, media.winRate!!, 1e-9)
        val video = stats.first { it.source == JournalSource.MEDIA_VIDEO }
        assertNull(video.winRate)
        assertEquals(1.5, live.avgPlannedRR!!, 1e-9)
    }

    @Test
    fun `provider stats credit every provider on the entry`() {
        val entries = listOf(
            resolvedEntry("a", JournalStatus.RESOLVED_TP1, providers = listOf("OPENAI", "GEMINI")),
            resolvedEntry("b", JournalStatus.RESOLVED_SL, providers = listOf("OPENAI")),
            resolvedEntry("c", JournalStatus.RESOLVED_SL, providers = listOf("GEMINI"))
        )
        val stats = SelfImprovementEngine.providerStats(entries)
        val openai = stats.first { it.provider == "OPENAI" }
        val gemini = stats.first { it.provider == "GEMINI" }
        assertEquals(2, openai.resolvedCount)
        assertEquals(0.5, openai.winRate!!, 1e-9)
        assertEquals(2, gemini.resolvedCount)
        assertEquals(0.5, gemini.winRate!!, 1e-9)
    }

    // ---------- lessons ----------

    @Test
    fun `weak strategy below six samples raises no lesson`() {
        val entries = (1..5).map { resolvedEntry("s$it", JournalStatus.RESOLVED_SL) }
        assertTrue(SelfImprovementEngine.lessons(entries).none { it.id.startsWith("strategy") })
        assertEquals(0.5, SelfImprovementEngine.globalAgreementFloor(entries), 1e-9)
    }

    @Test
    fun `six resolved with win rate under forty percent tightens the floor`() {
        val entries = (1..5).map { resolvedEntry("t$it", JournalStatus.RESOLVED_SL) } +
            resolvedEntry("t6", JournalStatus.RESOLVED_TP1)
        val lessons = SelfImprovementEngine.lessons(entries)
        assertTrue(lessons.any { it.id.startsWith("strategy-weak") })
        assertEquals(0.67, SelfImprovementEngine.globalAgreementFloor(entries), 1e-9)
    }

    @Test
    fun `eleven resolved with win rate under thirty percent escalates the floor`() {
        val tp = resolvedEntry("ok", JournalStatus.RESOLVED_TP1)
        val entries = (1..10).map { resolvedEntry("u$it", JournalStatus.RESOLVED_SL) } + tp
        val lessons = SelfImprovementEngine.lessons(entries)
        assertTrue(lessons.any { it.id.startsWith("strategy-very-weak") })
        assertEquals(0.75, SelfImprovementEngine.globalAgreementFloor(entries), 1e-9)
    }

    @Test
    fun `weak provider is named in a lesson`() {
        val entries = (1..5).map { resolvedEntry("p$it", JournalStatus.RESOLVED_SL, providers = listOf("WEAK")) } +
            resolvedEntry("p6", JournalStatus.RESOLVED_TP1, providers = listOf("WEAK"))
        val lessons = SelfImprovementEngine.lessons(entries)
        assertTrue(lessons.any { it.id == "provider-weak:WEAK" })
    }

    @Test
    fun `dominant abstention reason surfaces as a blocker lesson`() {
        val entries = (1..4).map { observation("o$it", "قیمت مرجع در تصویر خوانا نبود") }
        val lessons = SelfImprovementEngine.lessons(entries)
        assertTrue(lessons.any { it.id == "dominant-blocker" })
    }

    @Test
    fun `empty journal has no lessons and default floor`() {
        assertTrue(SelfImprovementEngine.lessons(emptyList()).isEmpty())
        assertEquals(0.5, SelfImprovementEngine.globalAgreementFloor(emptyList()), 1e-9)
        val report = SelfImprovementEngine.report(emptyList())
        assertEquals(0, report.strategyStats.size)
        assertEquals(0.5, report.agreementFloor, 1e-9)
    }

    // ---------- rendering ----------

    @Test
    fun `report lines carry header stats lessons and the not-calibrated label`() {
        val entries = (1..5).map { resolvedEntry("r$it", JournalStatus.RESOLVED_SL) } +
            resolvedEntry("r6", JournalStatus.RESOLVED_TP1) +
            observation("z1", "قیمت مرجع خوانا نبود")
        val lines = SelfImprovementEngine.renderReportLines(SelfImprovementEngine.report(entries))
        assertTrue(lines.contains("── یادگیری و ارتقای خودکار ──"))
        assertTrue(lines.any { it.startsWith("استراتژی «ادامهٔ روند صعودی پس از اصلاح»") })
        assertTrue(lines.any { it.startsWith("درس: استراتژی") })
        assertTrue(lines.contains(SignalJournalContracts.NOT_CALIBRATED_LABEL))
        assertTrue(lines.none { it.contains(Regex("""\d""")) })
    }

    @Test
    fun `report for an empty journal explains the cold start`() {
        val lines = SelfImprovementEngine.renderReportLines(SelfImprovementEngine.report(emptyList()))
        assertTrue(lines.any { it.contains("هنوز نتیجهٔ حل‌شده‌ای") })
        assertTrue(lines.contains(SignalJournalContracts.NOT_CALIBRATED_LABEL))
    }
}
