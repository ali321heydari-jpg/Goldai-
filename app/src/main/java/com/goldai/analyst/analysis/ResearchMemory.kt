package com.goldai.analyst.analysis

/**
 * Append-only local research history for replay and development fixtures.
 * This in-memory implementation is deliberately not a production persistence layer.
 */
enum class ResearchRecordKind {
    MARKET_SNAPSHOT,
    FEATURE_SNAPSHOT,
    REGIME_ASSESSMENT,
    PROVIDER_ASSESSMENT,
    ADJUDICATION,
    OUTCOME,
    EVALUATION_RUN
}

data class ResearchMemoryRecord(
    val recordId: String,
    val schemaVersion: Int,
    val kind: ResearchRecordKind,
    val createdAtMillis: Long,
    val subjectRef: String,
    val payload: String,
    val supersedesRecordId: String? = null
) {
    fun validationError(): String? {
        if (recordId.isBlank()) return "شناسه رکورد خالی است."
        if (schemaVersion != CURRENT_SCHEMA_VERSION) return "نسخه رکورد پشتیبانی نمی‌شود."
        if (createdAtMillis < 0L) return "زمان ثبت رکورد معتبر نیست."
        if (subjectRef.isBlank()) return "ارجاع موضوع رکورد خالی است."
        if (payload.isBlank()) return "محتوای رکورد خالی است."
        if (supersedesRecordId == recordId) return "رکورد نمی‌تواند خودش را جایگزین کند."
        return null
    }

    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

sealed interface ResearchMemoryAppendResult {
    data class Appended(val record: ResearchMemoryRecord) : ResearchMemoryAppendResult
    data class Rejected(val reason: String) : ResearchMemoryAppendResult
}

/**
 * Minimal append-only port. Corrections are new records that point to the prior record;
 * existing records are never updated or deleted through this interface.
 */
interface ResearchMemory {
    fun append(record: ResearchMemoryRecord): ResearchMemoryAppendResult
    fun find(recordId: String): ResearchMemoryRecord?
    fun recordsFor(subjectRef: String): List<ResearchMemoryRecord>
    fun all(): List<ResearchMemoryRecord>
}

class InMemoryResearchMemory : ResearchMemory {
    private val lock = Any()
    private val records = mutableListOf<ResearchMemoryRecord>()
    private val ids = mutableSetOf<String>()

    override fun append(record: ResearchMemoryRecord): ResearchMemoryAppendResult = synchronized(lock) {
        val validationError = record.validationError()
        if (validationError != null) return@synchronized ResearchMemoryAppendResult.Rejected(validationError)
        if (record.recordId in ids) {
            return@synchronized ResearchMemoryAppendResult.Rejected("شناسه رکورد قبلاً ثبت شده است.")
        }
        val superseded = record.supersedesRecordId
        if (superseded != null) {
            val original = records.firstOrNull { it.recordId == superseded }
                ?: return@synchronized ResearchMemoryAppendResult.Rejected("رکورد مرجع برای اصلاح پیدا نشد.")
            if (original.subjectRef != record.subjectRef || original.kind != record.kind) {
                return@synchronized ResearchMemoryAppendResult.Rejected("رکورد اصلاحی باید به همان موضوع و نوع رکورد تعلق داشته باشد.")
            }
        }
        records += record.copy()
        ids += record.recordId
        ResearchMemoryAppendResult.Appended(record)
    }

    override fun find(recordId: String): ResearchMemoryRecord? = synchronized(lock) {
        records.firstOrNull { it.recordId == recordId }?.copy()
    }

    override fun recordsFor(subjectRef: String): List<ResearchMemoryRecord> = synchronized(lock) {
        records.filter { it.subjectRef == subjectRef }.map { it.copy() }
    }

    override fun all(): List<ResearchMemoryRecord> = synchronized(lock) {
        records.map { it.copy() }
    }
}
