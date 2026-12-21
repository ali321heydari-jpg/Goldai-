package com.goldai.analyst.analysis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InMemoryResearchMemoryTest {
    private fun record(
        id: String,
        subject: String = "snapshot:gold18:5m:001",
        supersedes: String? = null
    ) = ResearchMemoryRecord(
        recordId = id,
        schemaVersion = 1,
        kind = ResearchRecordKind.PROVIDER_ASSESSMENT,
        createdAtMillis = 10_000L,
        subjectRef = subject,
        payload = """{"provider":"OPENAI","bias":"NEUTRAL"}""",
        supersedesRecordId = supersedes
    )

    @Test fun appendsAndReadsRecordsInInsertionOrder() {
        val memory = InMemoryResearchMemory()
        assertTrue(memory.append(record("r1")) is ResearchMemoryAppendResult.Appended)
        assertTrue(memory.append(record("r2")) is ResearchMemoryAppendResult.Appended)
        assertEquals(listOf("r1", "r2"), memory.recordsFor("snapshot:gold18:5m:001").map { it.recordId })
    }

    @Test fun rejectsDuplicateIdsWithoutChangingHistory() {
        val memory = InMemoryResearchMemory()
        memory.append(record("r1"))
        assertTrue(memory.append(record("r1")) is ResearchMemoryAppendResult.Rejected)
        assertEquals(listOf("r1"), memory.all().map { it.recordId })
    }

    @Test fun correctionsAppendNewRecordAndPreserveOriginal() {
        val memory = InMemoryResearchMemory()
        memory.append(record("r1"))
        memory.append(record("r2", supersedes = "r1"))
        assertEquals("r1", memory.find("r1")?.recordId)
        assertEquals("r1", memory.find("r2")?.supersedesRecordId)
        assertEquals(2, memory.all().size)
    }

    @Test fun rejectsCorrectionToUnknownRecord() {
        val memory = InMemoryResearchMemory()
        val result = memory.append(record("r2", supersedes = "missing"))
        assertTrue(result is ResearchMemoryAppendResult.Rejected)
        assertTrue(memory.all().isEmpty())
    }

    @Test fun rejectsUnsupportedSchemaAndEmptyPayload() {
        val memory = InMemoryResearchMemory()
        val wrongVersion = record("r1").copy(schemaVersion = 2)
        val emptyPayload = record("r2").copy(payload = " ")
        assertTrue(memory.append(wrongVersion) is ResearchMemoryAppendResult.Rejected)
        assertTrue(memory.append(emptyPayload) is ResearchMemoryAppendResult.Rejected)
        assertFalse(memory.all().isNotEmpty())
    }

    @Test fun rejectsCorrectionAcrossDifferentSubjects() {
        val memory = InMemoryResearchMemory()
        memory.append(record("r1", subject = "snapshot:A"))
        val unrelated = record("r2", subject = "snapshot:B", supersedes = "r1")
        assertTrue(memory.append(unrelated) is ResearchMemoryAppendResult.Rejected)
        assertEquals(listOf("r1"), memory.all().map { it.recordId })
    }

    @Test fun rejectsCorrectionAcrossDifferentRecordKinds() {
        val memory = InMemoryResearchMemory()
        memory.append(record("r1"))
        val unrelatedKind = record("r2", supersedes = "r1").copy(kind = ResearchRecordKind.OUTCOME)
        assertTrue(memory.append(unrelatedKind) is ResearchMemoryAppendResult.Rejected)
        assertEquals(listOf("r1"), memory.all().map { it.recordId })
    }
}
