package com.goldai.analyst.signal

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import org.json.JSONArray

/**
 * Room-backed persistence for the self-improvement ledger (approved decision C of §27).
 * Implements the SAME [SignalJournalStore] port the pure layer already uses, so the journal,
 * the outcome resolver and [SelfImprovementEngine] behave identically — only storage changes:
 * JSON-over-SharedPreferences (previous sessions) → real SQLite via Room (this file).
 *
 * Design notes:
 *  - Enum/list fields persist as TEXT columns (enum names / JSON arrays) to keep the schema
 *    boring, versionable and debuggable with plain sqlite3.
 *  - Synchronous DAO access mirrors the synchronous [SignalJournalStore] port; the DB builder
 *    enables main-thread queries because journal rows are tiny and the UI already calls the
 *    manager synchronously inside its existing flows.
 *  - HARD BOUNDARY UNCHANGED: bookkeeping only — no orders, no trading socket, no account data.
 */
@Entity(
    tableName = "signal_journal_entries",
    indices = [
        Index(value = ["instrument"]),
        Index(value = ["status"]),
        Index(value = ["createdAtMillis"])
    ]
)
data class SignalJournalEntryEntity(
    @PrimaryKey val journalId: String,
    val schemaVersion: Int,
    val source: String,
    val instrument: String,
    val timeframe: String,
    val createdAtMillis: Long,
    val direction: String,
    val strategyLabel: String,
    val referencePrice: Double?,
    val stopLoss: Double?,
    val takeProfit1: Double?,
    val takeProfit2: Double?,
    val riskRewardRatio: Double?,
    val horizonMillis: Long,
    val providersJson: String,
    val providerSummary: String,
    val evidenceJson: String,
    val abstentionReasonsJson: String,
    val conflictingEvidenceJson: String,
    val status: String,
    val resolvedAtMillis: Long?,
    val resolvedPrice: Double?,
    val resolutionNote: String?
)

@Dao
interface SignalJournalDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun insert(entry: SignalJournalEntryEntity): Long

    @Query("SELECT * FROM signal_journal_entries WHERE journalId = :journalId LIMIT 1")
    fun byId(journalId: String): SignalJournalEntryEntity?

    @Query("SELECT * FROM signal_journal_entries ORDER BY createdAtMillis ASC, journalId ASC")
    fun allOrdered(): List<SignalJournalEntryEntity>

    @Update
    fun update(entry: SignalJournalEntryEntity): Int

    @Query("DELETE FROM signal_journal_entries")
    fun clearAll()

    @Query("SELECT COUNT(*) FROM signal_journal_entries")
    fun count(): Int
}

@Database(
    entities = [SignalJournalEntryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class PadraSignalJournalDatabase : RoomDatabase() {
    abstract fun signalJournalDao(): SignalJournalDao
}

internal fun SignalJournalEntry.toEntity(): SignalJournalEntryEntity = SignalJournalEntryEntity(
    journalId = journalId,
    schemaVersion = schemaVersion,
    source = source.name,
    instrument = instrument,
    timeframe = timeframe,
    createdAtMillis = createdAtMillis,
    direction = direction.name,
    strategyLabel = strategyLabel,
    referencePrice = referencePrice,
    stopLoss = stopLoss,
    takeProfit1 = takeProfit1,
    takeProfit2 = takeProfit2,
    riskRewardRatio = riskRewardRatio,
    horizonMillis = horizonMillis,
    providersJson = jsonText(providers),
    providerSummary = providerSummary,
    evidenceJson = jsonText(evidence),
    abstentionReasonsJson = jsonText(abstentionReasons),
    conflictingEvidenceJson = jsonText(conflictingEvidence),
    status = status.name,
    resolvedAtMillis = resolvedAtMillis,
    resolvedPrice = resolvedPrice,
    resolutionNote = resolutionNote
)

internal fun SignalJournalEntryEntity.toEntry(): SignalJournalEntry = SignalJournalEntry(
    journalId = journalId,
    schemaVersion = schemaVersion,
    source = enumOr(source, SignalJournalContracts.JournalSource.LIVE_CANDLES),
    instrument = instrument,
    timeframe = timeframe,
    createdAtMillis = createdAtMillis,
    direction = enumOr(direction, SignalJournalContracts.JournalDirection.UNAVAILABLE),
    strategyLabel = strategyLabel,
    referencePrice = referencePrice,
    stopLoss = stopLoss,
    takeProfit1 = takeProfit1,
    takeProfit2 = takeProfit2,
    riskRewardRatio = riskRewardRatio,
    horizonMillis = horizonMillis,
    providers = listFrom(providersJson),
    providerSummary = providerSummary,
    evidence = listFrom(evidenceJson),
    abstentionReasons = listFrom(abstentionReasonsJson),
    conflictingEvidence = listFrom(conflictingEvidenceJson),
    status = enumOr(status, SignalJournalContracts.JournalStatus.OBSERVATION),
    resolvedAtMillis = resolvedAtMillis,
    resolvedPrice = resolvedPrice,
    resolutionNote = resolutionNote
)

private fun jsonText(values: List<String>): String =
    JSONArray().apply { values.forEach { put(it) } }.toString()

private fun listFrom(json: String): List<String> = runCatching {
    val array = JSONArray(json)
    (0 until array.length()).mapNotNull { index ->
        array.optString(index).takeIf { it.isNotBlank() }
    }
}.getOrDefault(emptyList())

private inline fun <reified T : Enum<T>> enumOr(name: String, fallback: T): T =
    runCatching { enumValueOf<T>(name) }.getOrDefault(fallback)

class RoomSignalJournalStore(context: Context) : SignalJournalStore {

    private val lock = Any()
    private val database: PadraSignalJournalDatabase = Room.databaseBuilder(
        context.applicationContext,
        PadraSignalJournalDatabase::class.java,
        "padra_signal_journal.db"
    )
        .allowMainThreadQueries()
        .fallbackToDestructiveMigration()
        .build()
    private val dao = database.signalJournalDao()

    /** True when the Room tables hold no rows (used for the one-time JSON import on upgrade). */
    fun isEmpty(): Boolean = synchronized(lock) { dao.count() == 0 }

    override fun append(entry: SignalJournalEntry): Boolean = synchronized(lock) {
        dao.insert(entry.toEntity()) != -1L
    }

    override fun entry(journalId: String): SignalJournalEntry? = synchronized(lock) {
        dao.byId(journalId)?.toEntry()
    }

    override fun entries(): List<SignalJournalEntry> = synchronized(lock) {
        dao.allOrdered().map { it.toEntry() }
    }

    override fun update(entry: SignalJournalEntry): Boolean = synchronized(lock) {
        entry.journalId.isNotEmpty() && dao.update(entry.toEntity()) > 0
    }

    override fun clear() = synchronized(lock) { dao.clearAll() }
}
