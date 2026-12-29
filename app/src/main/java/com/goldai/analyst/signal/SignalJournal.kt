package com.goldai.analyst.signal

import com.goldai.analyst.analysis.Candle
import org.json.JSONArray
import org.json.JSONObject

/**
 * The self-improvement ledger (user requirement 2026-12-29: "روز به روز بهتر بشه، اشتباهاتش رو
 * بفهمه و تکرار نکنه"). Every produced signal — live-candle consensus (§23) AND media
 * synthesis (§28) — is appended here with its evidence, providers and levels; later closed
 * candles resolve each actionable entry to TP1-first or SL-first; [SelfImprovementEngine]
 * turns resolved outcomes into named strategies' stats, Persian lessons and stricter
 * agreement gates, so recurring mistakes change behaviour instead of repeating.
 *
 * Design notes:
 *  - Pure Kotlin (Android-free, JVM-tested). Persistence across app restarts uses the JSON
 *    codec over SharedPreferences today; the Room upgrade (approved decision C) replaces the
 *    store implementation without touching this layer.
 *  - Resolution semantics mirror the §24.3 backtest precedent: ambiguous touch (one candle
 *    hits both SL and TP) counts as SL — never optimistic.
 *  - No look-ahead: only candles with timestampMillis strictly after the entry creation are
 *    examined.
 *  - Raw outcome counts are NOT calibrated scores (approved decision 3): every display of
 *    stats carries the not-calibrated label; weights injection stays an offline, versioned,
 *    out-of-sample step.
 *  - HARD BOUNDARY UNCHANGED: this is analysis bookkeeping only — no orders, no trading
 *    socket, no account access.
 */
object SignalJournalContracts {

    const val CURRENT_SCHEMA_VERSION = 1

    /** Default evaluation horizon: an actionable entry unresolved after this expires. */
    const val DEFAULT_HORIZON_MILLIS: Long = 72L * 60L * 60L * 1000L

    /** The label that must accompany any raw-stat display (approved decision 3). */
    const val NOT_CALIBRATED_LABEL: String =
        "این آمار خام است و هنوز کالیبره نشده؛ پس از کالیبراسیون خارج‌ازنمونه، به‌صورت وزن نسخه‌دار تزریق می‌شود."

    enum class JournalSource { LIVE_CANDLES, MEDIA_IMAGE, MEDIA_VIDEO }

    enum class JournalDirection { BUY, SELL, WAIT, UNAVAILABLE }

    enum class JournalStatus { OPEN, RESOLVED_TP1, RESOLVED_SL, EXPIRED, OBSERVATION, UNRESOLVABLE }
}

/** Facade constants + digit helpers shared by the journal layer. */
object SignalJournal {
    /** ASCII digits → Persian digits inside user-facing strings. */
    fun persianDigits(value: String): String = buildString {
        value.forEach { ch -> append(if (ch in '0'..'9') ('۰' + (ch - '0')) else ch) }
    }
}

data class SignalJournalEntry(
    val journalId: String,
    val schemaVersion: Int = SignalJournalContracts.CURRENT_SCHEMA_VERSION,
    val source: SignalJournalContracts.JournalSource,
    val instrument: String,
    val timeframe: String,
    val createdAtMillis: Long,
    val direction: SignalJournalContracts.JournalDirection,
    val strategyLabel: String,
    val referencePrice: Double?,
    val stopLoss: Double?,
    val takeProfit1: Double?,
    val takeProfit2: Double?,
    val riskRewardRatio: Double?,
    val horizonMillis: Long = SignalJournalContracts.DEFAULT_HORIZON_MILLIS,
    val providers: List<String> = emptyList(),
    val providerSummary: String = "",
    val evidence: List<String> = emptyList(),
    val abstentionReasons: List<String> = emptyList(),
    val conflictingEvidence: List<String> = emptyList(),
    val status: SignalJournalContracts.JournalStatus = SignalJournalContracts.JournalStatus.OPEN,
    val resolvedAtMillis: Long? = null,
    val resolvedPrice: Double? = null,
    val resolutionNote: String? = null
) {
    val isActionable: Boolean
        get() = direction == SignalJournalContracts.JournalDirection.BUY ||
            direction == SignalJournalContracts.JournalDirection.SELL

    fun validationError(): String? {
        if (journalId.isBlank()) return "شناسه ژورنال خالی است."
        if (schemaVersion != SignalJournalContracts.CURRENT_SCHEMA_VERSION) return "نسخهٔ قرارداد ژورنال پشتیبانی نمی‌شود."
        if (instrument.isBlank() || timeframe.isBlank()) return "نماد یا تایم‌فریم خالی است."
        if (createdAtMillis < 0L || horizonMillis <= 0L) return "زمان ثبت یا افق نامعتبر است."
        if (strategyLabel.isBlank()) return "برچسب استراتژی لازم است."
        when (direction) {
            SignalJournalContracts.JournalDirection.BUY, SignalJournalContracts.JournalDirection.SELL -> {
                val ref = referencePrice
                val sl = stopLoss
                val tp1 = takeProfit1
                val tp2 = takeProfit2
                if (ref == null || sl == null || tp1 == null || tp2 == null ||
                    listOf(ref, sl, tp1, tp2).any { !it.isFinite() || it <= 0 }
                ) return "ورود actionable باید مرجع و سطوح معتبر داشته باشد."
                if (direction == SignalJournalContracts.JournalDirection.BUY && !(sl < ref && ref < tp1 && tp1 <= tp2))
                    return "ترتیب سطوح خرید نامعتبر است (SL < مرجع < TP1 ≤ TP2)."
                if (direction == SignalJournalContracts.JournalDirection.SELL && !(sl > ref && ref > tp1 && tp1 >= tp2))
                    return "ترتیب سطوح فروش نامعتبر است (SL > مرجع > TP1 ≥ TP2)."
            }
            SignalJournalContracts.JournalDirection.WAIT, SignalJournalContracts.JournalDirection.UNAVAILABLE -> {
                if (abstentionReasons.isEmpty()) return "انتظار/ناموجود باید دلیل صرف‌نظر داشته باشد."
            }
        }
        if (status != SignalJournalContracts.JournalStatus.OPEN &&
            status != SignalJournalContracts.JournalStatus.OBSERVATION &&
            resolvedAtMillis == null
        ) return "وضعیت نهایی باید زمان حل داشته باشد."
        return null
    }
}

/** Storage port: in-memory today, Room-backed implementation later (same interface). */
interface SignalJournalStore {
    fun append(entry: SignalJournalEntry): Boolean
    fun entry(journalId: String): SignalJournalEntry?
    fun entries(): List<SignalJournalEntry>
    fun update(entry: SignalJournalEntry): Boolean
    fun clear()
}

class InMemorySignalJournalStore : SignalJournalStore {
    private val lock = Any()
    private val byId = LinkedHashMap<String, SignalJournalEntry>()

    override fun append(entry: SignalJournalEntry): Boolean = synchronized(lock) {
        if (entry.journalId in byId) return@synchronized false
        byId[entry.journalId] = entry
        true
    }

    override fun entry(journalId: String): SignalJournalEntry? = synchronized(lock) { byId[journalId] }

    override fun entries(): List<SignalJournalEntry> = synchronized(lock) {
        byId.values.sortedBy { it.createdAtMillis }.map { it }
    }

    override fun update(entry: SignalJournalEntry): Boolean = synchronized(lock) {
        if (entry.journalId !in byId) return@synchronized false
        byId[entry.journalId] = entry
        true
    }

    override fun clear() = synchronized(lock) { byId.clear() }
}

object SignalOutcomeResolver {

    /**
     * Resolves ONE actionable entry against subsequent CLOSED candles (chronological, same
     * instrument). Returns the updated entry when a resolution fired, null when still open.
     * SL wins ambiguous touches; expiry after [SignalJournalEntry.horizonMillis].
     */
    fun resolve(entry: SignalJournalEntry, candles: List<Candle>, nowMillis: Long): SignalJournalEntry? {
        if (!entry.isActionable || entry.status != SignalJournalContracts.JournalStatus.OPEN) return null
        val ref = entry.referencePrice
        val sl = entry.stopLoss
        val tp1 = entry.takeProfit1
        if (ref == null || sl == null || tp1 == null) return null
        val afterCreation = candles.filter { it.timestampMillis > entry.createdAtMillis }
        for (candle in afterCreation) {
            if (!candle.isValid()) continue
            val slTouched = if (entry.direction == SignalJournalContracts.JournalDirection.BUY)
                candle.low <= sl else candle.high >= sl
            val tpTouched = if (entry.direction == SignalJournalContracts.JournalDirection.BUY)
                candle.high >= tp1 else candle.low <= tp1
            if (slTouched && tpTouched) {
                return resolved(
                    entry, sl, candle.timestampMillis, SignalJournalContracts.JournalStatus.RESOLVED_SL,
                    "نوسان مبهم در یک کندل هر دو سطح را لمس کرد؛ بر پایهٔ قاعدهٔ محافظه‌کارانه، حد ضرر ملاک شد."
                )
            }
            if (slTouched) {
                return resolved(
                    entry, sl, candle.timestampMillis, SignalJournalContracts.JournalStatus.RESOLVED_SL,
                    if (entry.direction == SignalJournalContracts.JournalDirection.BUY)
                        "کندل به حد ضرر (پایین) رسید."
                    else "کندل به حد ضرر (بالا) رسید."
                )
            }
            if (tpTouched) {
                return resolved(
                    entry, tp1, candle.timestampMillis, SignalJournalContracts.JournalStatus.RESOLVED_TP1,
                    if (entry.direction == SignalJournalContracts.JournalDirection.BUY)
                        "کندل به حد سود اول (بالا) رسید."
                    else "کندل به حد سود اول (پایین) رسید."
                )
            }
        }
        val horizonEnd = entry.createdAtMillis + entry.horizonMillis
        val lastClose = afterCreation.lastOrNull()
            ?.takeIf { it.timestampMillis <= nowMillis && it.timestampMillis >= horizonEnd }
        if (lastClose != null && nowMillis >= horizonEnd) {
            val endedUp = lastClose.close > ref
            return entry.copy(
                status = SignalJournalContracts.JournalStatus.EXPIRED,
                resolvedAtMillis = lastClose.timestampMillis,
                resolvedPrice = lastClose.close,
                resolutionNote = "تا پایان افق " +
                    SignalJournal.persianDigits((entry.horizonMillis / (60L * 60L * 1000L)).toString()) + " ساعته هیچ سطحی لمس نشد؛ " +
                    (if (endedUp) "قیمت بالاتر از مرجع بسته شد." else "قیمت پایین‌تر از مرجع بسته شد.")
            )
        }
        return null
    }

    private fun resolved(
        entry: SignalJournalEntry,
        price: Double,
        atMillis: Long,
        status: SignalJournalContracts.JournalStatus,
        note: String
    ) = entry.copy(
        status = status,
        resolvedAtMillis = atMillis,
        resolvedPrice = price,
        resolutionNote = note
    )
}

/** JSON round-trip for persistence across restarts (SharedPreferences today, Room later). */
object SignalJournalCodec {

    fun toJson(entry: SignalJournalEntry): JSONObject {
        val json = JSONObject()
            .put("journalId", entry.journalId)
            .put("schemaVersion", entry.schemaVersion)
            .put("source", entry.source.name)
            .put("instrument", entry.instrument)
            .put("timeframe", entry.timeframe)
            .put("createdAtMillis", entry.createdAtMillis)
            .put("direction", entry.direction.name)
            .put("strategyLabel", entry.strategyLabel)
            .put("horizonMillis", entry.horizonMillis)
            .put("status", entry.status.name)
        nullable("referencePrice", entry.referencePrice, json)
        nullable("stopLoss", entry.stopLoss, json)
        nullable("takeProfit1", entry.takeProfit1, json)
        nullable("takeProfit2", entry.takeProfit2, json)
        nullable("riskRewardRatio", entry.riskRewardRatio, json)
        nullable("resolvedAtMillis", entry.resolvedAtMillis, json)
        nullable("resolvedPrice", entry.resolvedPrice, json)
        entry.resolutionNote?.let { json.put("resolutionNote", it) }
        entry.providerSummary.takeIf { it.isNotBlank() }?.let { json.put("providerSummary", it) }
        json.put("providers", stringArray(entry.providers))
        json.put("evidence", stringArray(entry.evidence))
        json.put("abstentionReasons", stringArray(entry.abstentionReasons))
        json.put("conflictingEvidence", stringArray(entry.conflictingEvidence))
        return json
    }

    fun fromJson(json: JSONObject): SignalJournalEntry? = runCatching {
        val entry = SignalJournalEntry(
            journalId = json.optString("journalId"),
            schemaVersion = json.optInt("schemaVersion", -1),
            source = enumOr(json.optString("source"), SignalJournalContracts.JournalSource.LIVE_CANDLES),
            instrument = json.optString("instrument"),
            timeframe = json.optString("timeframe"),
            createdAtMillis = json.optLong("createdAtMillis", -1L),
            direction = enumOr(json.optString("direction"), SignalJournalContracts.JournalDirection.UNAVAILABLE),
            strategyLabel = json.optString("strategyLabel"),
            referencePrice = optDouble(json, "referencePrice"),
            stopLoss = optDouble(json, "stopLoss"),
            takeProfit1 = optDouble(json, "takeProfit1"),
            takeProfit2 = optDouble(json, "takeProfit2"),
            riskRewardRatio = optDouble(json, "riskRewardRatio"),
            horizonMillis = json.optLong("horizonMillis", SignalJournalContracts.DEFAULT_HORIZON_MILLIS),
            providers = stringList(json, "providers"),
            providerSummary = json.optString("providerSummary", ""),
            evidence = stringList(json, "evidence"),
            abstentionReasons = stringList(json, "abstentionReasons"),
            conflictingEvidence = stringList(json, "conflictingEvidence"),
            status = enumOr(json.optString("status"), SignalJournalContracts.JournalStatus.OBSERVATION),
            resolvedAtMillis = optLongOrNull(json, "resolvedAtMillis"),
            resolvedPrice = optDouble(json, "resolvedPrice"),
            resolutionNote = json.optString("resolutionNote", "").takeIf { it.isNotBlank() }
        )
        entry.takeIf { it.validationError() == null }
    }.getOrNull()

    fun entriesToJson(entries: List<SignalJournalEntry>): JSONArray =
        JSONArray().apply { entries.forEach { put(toJson(it)) } }

    fun entriesFromJson(array: JSONArray): List<SignalJournalEntry> =
        (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            fromJson(item)
        }

    private fun nullable(key: String, value: Double?, json: JSONObject) {
        value?.let { json.put(key, it) } ?: json.put(key, JSONObject.NULL)
    }

    private fun nullable(key: String, value: Long?, json: JSONObject) {
        value?.let { json.put(key, it) } ?: json.put(key, JSONObject.NULL)
    }

    private fun optDouble(json: JSONObject, key: String): Double? =
        if (json.has(key) && !json.isNull(key)) json.optDouble(key).takeIf { it.isFinite() } else null

    private fun optLongOrNull(json: JSONObject, key: String): Long? =
        if (json.has(key) && !json.isNull(key)) json.optLong(key) else null

    private fun stringArray(values: List<String>): JSONArray =
        JSONArray().apply { values.forEach { put(it) } }

    private fun stringList(json: JSONObject, key: String): List<String> {
        val array = json.optJSONArray(key) ?: return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            array.optString(index).takeIf { it.isNotBlank() }
        }
    }

    private inline fun <reified T : Enum<T>> enumOr(name: String, fallback: T): T =
        runCatching { enumValueOf<T>(name) }.getOrDefault(fallback)
}

class SignalJournalManager(
    private val store: SignalJournalStore,
    private val clock: () -> Long,
    private val idFactory: () -> String = { "sig-" + java.util.UUID.randomUUID().toString() }
) {
    fun record(entry: SignalJournalEntry): SignalJournalEntry? {
        val withId = if (entry.journalId.isBlank()) entry.copy(journalId = idFactory()) else entry
        if (withId.validationError() != null) return null
        return if (store.append(withId)) withId else store.entry(withId.journalId)
    }

    /** Resolves every open actionable entry of [instrument] against the given closed candles. */
    fun resolveWith(candles: List<Candle>, instrument: String): List<SignalJournalEntry> {
        if (candles.isEmpty()) return emptyList()
        val now = clock()
        val newlyResolved = mutableListOf<SignalJournalEntry>()
        store.entries().filter {
            it.status == SignalJournalContracts.JournalStatus.OPEN &&
                it.isActionable && it.instrument == instrument
        }.forEach { entry ->
            val updated = SignalOutcomeResolver.resolve(entry, candles, now) ?: return@forEach
            if (store.update(updated)) newlyResolved.add(updated)
        }
        return newlyResolved
    }

    fun entries(): List<SignalJournalEntry> = store.entries()

    fun entry(journalId: String): SignalJournalEntry? = store.entry(journalId)

    /** Current agreement floor from the self-improvement engine (default 0.5). */
    fun currentAgreementFloor(): Double =
        SelfImprovementEngine.globalAgreementFloor(store.entries())

    fun report(): SelfImprovementEngine.SelfImprovementReport = SelfImprovementEngine.report(store.entries())

    /** Serializes the whole journal for persistence; returns the JSON text. */
    fun toJson(): String = SignalJournalCodec.entriesToJson(store.entries()).toString()

    /** Restores entries from persisted JSON; invalid rows are skipped; returns count loaded. */
    fun restoreFrom(json: String): Int {
        if (json.isBlank()) return 0
        val array = runCatching { JSONArray(json) }.getOrNull() ?: return 0
        var loaded = 0
        SignalJournalCodec.entriesFromJson(array).forEach { entry ->
            if (store.append(entry)) loaded += 1
        }
        return loaded
    }
}
