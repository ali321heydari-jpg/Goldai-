package com.goldai.analyst.signal

import com.goldai.analyst.signal.SignalJournalContracts.JournalStatus
import com.goldai.analyst.signal.SignalJournalContracts.JournalSource

/**
 * The "learn from mistakes" engine (user requirement 2026-12-29). It consumes resolved
 * journal entries and produces, deterministically:
 *  - per-strategy and per-provider raw outcome stats (TP1-first vs SL-first),
 *  - Persian LESSONS for recurring failures ("تکرار نکنه"),
 *  - a stricter agreement floor so weak strategies demand stronger multi-source agreement
 *    before the app emits that verdict again ("خودشو ارتقا بده").
 *
 * Honest limits (approved decision 3): these are RAW, UNCALIBRATED statistics. They change
 * behaviour only through the conservative agreement gate; calibrated weights remain an
 * offline, versioned, out-of-sample step. Every display carries the not-calibrated label.
 */
object SelfImprovementEngine {

    const val DEFAULT_AGREEMENT_FLOOR: Double = 0.5
    const val WEAK_STRATEGY_FLOOR: Double = 0.67
    const val VERY_WEAK_STRATEGY_FLOOR: Double = 0.75

    private const val MIN_SAMPLES_STRATEGY = 6
    private const val MIN_SAMPLES_STRATEGY_SEVERE = 10
    private const val MIN_SAMPLES_PROVIDER = 6
    private const val MIN_WAIT_SAMPLES = 4

    data class StrategyOutcomeStats(
        val strategyLabel: String,
        val source: JournalSource,
        val resolvedCount: Int,
        val tpHits: Int,
        val slHits: Int,
        val expired: Int,
        val winRate: Double?,
        val avgPlannedRR: Double?
    )

    data class ProviderOutcomeStats(
        val provider: String,
        val resolvedCount: Int,
        val tpHits: Int,
        val slHits: Int,
        val winRate: Double?
    )

    data class Lesson(val id: String, val text: String)

    data class SelfImprovementReport(
        val strategyStats: List<StrategyOutcomeStats>,
        val providerStats: List<ProviderOutcomeStats>,
        val lessons: List<Lesson>,
        val agreementFloor: Double,
        val observationCount: Int,
        val openCount: Int,
        val notCalibratedLabel: String
    )

    private val resolved = listOf(JournalStatus.RESOLVED_TP1, JournalStatus.RESOLVED_SL, JournalStatus.EXPIRED)

    fun strategyStats(entries: List<SignalJournalEntry>): List<StrategyOutcomeStats> {
        return entries.filter { it.isActionable && it.status in resolved }
            .groupBy { it.strategyLabel to it.source }
            .map { (key, group) ->
                val tp = group.count { it.status == JournalStatus.RESOLVED_TP1 }
                val sl = group.count { it.status == JournalStatus.RESOLVED_SL }
                val expired = group.count { it.status == JournalStatus.EXPIRED }
                val decided = tp + sl
                val rrs = group.mapNotNull { it.riskRewardRatio }
                StrategyOutcomeStats(
                    strategyLabel = key.first,
                    source = key.second,
                    resolvedCount = group.size,
                    tpHits = tp,
                    slHits = sl,
                    expired = expired,
                    winRate = if (decided == 0) null else tp.toDouble() / decided,
                    avgPlannedRR = if (rrs.isEmpty()) null else rrs.sum() / rrs.size
                )
            }.sortedByDescending { it.resolvedCount }
    }

    fun providerStats(entries: List<SignalJournalEntry>): List<ProviderOutcomeStats> {
        val byProvider = entries.filter { it.isActionable && it.status in resolved }
            .flatMap { entry -> entry.providers.map { it to entry } }
            .groupBy({ it.first }, { it.second })
        return byProvider.map { (provider, group) ->
            val tp = group.count { it.status == JournalStatus.RESOLVED_TP1 }
            val sl = group.count { it.status == JournalStatus.RESOLVED_SL }
            val decided = tp + sl
            ProviderOutcomeStats(
                provider = provider,
                resolvedCount = group.size,
                tpHits = tp,
                slHits = sl,
                winRate = if (decided == 0) null else tp.toDouble() / decided
            )
        }.sortedByDescending { it.resolvedCount }
    }

    /** Deterministic lessons from recurring failure patterns. */
    fun lessons(entries: List<SignalJournalEntry>): List<Lesson> {
        val lessons = mutableListOf<Lesson>()
        strategyStats(entries).forEach { stat ->
            val rate = stat.winRate ?: return@forEach
            if (stat.resolvedCount >= MIN_SAMPLES_STRATEGY_SEVERE && rate < 0.3) {
                lessons.add(
                    Lesson(
                        id = "strategy-very-weak:${stat.strategyLabel}:${stat.source}",
                        text = persian("استراتژی «${stat.strategyLabel}» در آخرین ") +
                            persian(stat.resolvedCount.toString()) +
                            " نتیجه فقط " + persian(stat.tpHits.toString()) + " موفقیت داشت (" +
                            percent(rate) + "). سیگنال‌های این استراتژی فقط با هم‌خوانی دوسوم منابع ارائه می‌شود؛ در تکرار شکست ارائه‌اش متوقف خواهد شد."
                    )
                )
            } else if (stat.resolvedCount >= MIN_SAMPLES_STRATEGY && rate < 0.4) {
                lessons.add(
                    Lesson(
                        id = "strategy-weak:${stat.strategyLabel}:${stat.source}",
                        text = persian("استراتژی «${stat.strategyLabel}» در آخرین ") +
                            persian(stat.resolvedCount.toString()) +
                            " نتیجه فقط " + persian(stat.tpHits.toString()) + " موفقیت داشت (" +
                            percent(rate) + "). تا بهبود عملکرد، سیگنال‌هایش به تأیید اکثریت قوی‌تر منابع نیاز دارند."
                    )
                )
            }
        }
        providerStats(entries).forEach { stat ->
            val rate = stat.winRate ?: return@forEach
            if (stat.resolvedCount >= MIN_SAMPLES_PROVIDER && rate < 0.35) {
                lessons.add(
                    Lesson(
                        id = "provider-weak:${stat.provider}",
                        text = persian("منبع «${stat.provider}» در آخرین ") +
                            persian(stat.resolvedCount.toString()) + " نتیجه فقط " + persian(stat.tpHits.toString()) +
                            " موفقیت داشت (" + percent(rate) + "). رأی این منبع در ارزیابی‌های بعدی کم‌اثرتر لحاظ می‌شود و آمارش جداگانه رصد می‌شود."
                    )
                )
            }
        }
        val observations = entries.filter {
            !it.isActionable && it.abstentionReasons.isNotEmpty()
        }
        if (observations.size >= MIN_WAIT_SAMPLES) {
            val topReason = observations
                .flatMap { it.abstentionReasons }
                .groupingBy { it }.eachCount()
                .maxWithOrNull(compareBy({ it.value }, { it.key }))
            if (topReason != null && topReason.value * 2 >= observations.size) {
                lessons.add(
                    Lesson(
                        id = "dominant-blocker",
                        text = "پرتکرارترین دلیل صرف‌نظر (" + persian(topReason.value.toString()) +
                            " بار از " + persian(observations.size.toString()) + " مورد): «" + topReason.key +
                            "». کاهش این مانع اولویت بهبود بعدی است."
                    )
                )
            }
        }
        return lessons
    }

    /** Per-strategy agreement floors implied by weak performance. */
    fun strategyAgreementFloors(entries: List<SignalJournalEntry>): Map<String, Double> {
        val floors = mutableMapOf<String, Double>()
        strategyStats(entries).forEach { stat ->
            val rate = stat.winRate ?: return@forEach
            if (stat.resolvedCount >= MIN_SAMPLES_STRATEGY_SEVERE && rate < 0.3) {
                floors[stat.strategyLabel] = VERY_WEAK_STRATEGY_FLOOR
            } else if (stat.resolvedCount >= MIN_SAMPLES_STRATEGY && rate < 0.4) {
                floors[stat.strategyLabel] = maxOf(floors[stat.strategyLabel] ?: 0.0, WEAK_STRATEGY_FLOOR)
            }
        }
        return floors
    }

    /** The single global floor applied to the next synthesis: the strictest weak-strategy floor. */
    fun globalAgreementFloor(entries: List<SignalJournalEntry>): Double =
        maxOf(DEFAULT_AGREEMENT_FLOOR, strategyAgreementFloors(entries).values.maxOrNull() ?: 0.0)

    fun report(entries: List<SignalJournalEntry>): SelfImprovementReport = SelfImprovementReport(
        strategyStats = strategyStats(entries),
        providerStats = providerStats(entries),
        lessons = lessons(entries),
        agreementFloor = globalAgreementFloor(entries),
        observationCount = entries.count { !it.isActionable },
        openCount = entries.count { it.status == JournalStatus.OPEN },
        notCalibratedLabel = SignalJournalContracts.NOT_CALIBRATED_LABEL
    )

    /** Persian render lines for the learning panel (MainActivity). */
    fun renderReportLines(report: SelfImprovementReport): List<String> {
        val lines = mutableListOf<String>()
        lines.add("── یادگیری و ارتقای خودکار ──")
        lines.add("باز: " + persian(report.openCount.toString()) +
            " — مشاهده/صرف‌نظر ثبت‌شده: " + persian(report.observationCount.toString()))
        if (report.strategyStats.isEmpty()) {
            lines.add("هنوز نتیجهٔ حل‌شده‌ای ثبت نشده؛ با پیشرفت کندل‌های بعدی، سیگنال‌ها ارزیابی و درس‌ها ساخته می‌شوند.")
        } else {
            report.strategyStats.forEach { stat ->
                val rate = stat.winRate?.let { percent(it) } ?: "—"
                lines.add(
                    "استراتژی «" + stat.strategyLabel + "» [" + sourceLabel(stat.source) + "]: " +
                        persian(stat.resolvedCount.toString()) + " نتیجه — حد سود: " +
                        persian(stat.tpHits.toString()) + "، حد ضرر: " + persian(stat.slHits.toString()) +
                        "، منقضی: " + persian(stat.expired.toString()) + " — نرخ: " + rate
                )
            }
        }
        if (report.agreementFloor > DEFAULT_AGREEMENT_FLOOR) {
            lines.add("پس‌گرفتن درس: آستانهٔ هم‌خوانی سیگنال به " + percent(report.agreementFloor) + " سخت‌گیرانه شد.")
        }
        report.lessons.forEach { lines.add("درس: " + it.text) }
        lines.add(report.notCalibratedLabel)
        return lines
    }

    fun sourceLabel(source: JournalSource): String = when (source) {
        JournalSource.LIVE_CANDLES -> "چارت زنده"
        JournalSource.MEDIA_IMAGE -> "عکس"
        JournalSource.MEDIA_VIDEO -> "ویدئو"
    }

    private fun percent(value: Double): String =
        persian(String.format(java.util.Locale.US, "%.0f", value * 100)) + "٪"

    private fun persian(value: String): String = SignalJournal.persianDigits(value)
}
