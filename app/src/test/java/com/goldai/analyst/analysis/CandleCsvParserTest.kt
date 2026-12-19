package com.goldai.analyst.analysis

import org.junit.Assert.*
import org.junit.Test

class CandleCsvParserTest {
    @Test fun parsesStandardHeaderAndEpochMilliseconds() {
        val result = CandleCsvParser.parse(
            "timestamp,open,high,low,close,volume\n1000,10,12,9,11,25\n2000,11,13,10,12,30"
        )
        assertTrue(result.errors.toString(), result.isSuccess)
        assertEquals(2, result.candles.size)
        assertEquals(1_000L, result.candles[0].timestampMillis)
        assertEquals(25.0, result.candles[0].volume!!, 0.0)
    }

    @Test fun parsesIso8601UtcAndOptionalVolume() {
        val result = CandleCsvParser.parse(
            "time,open,high,low,close\n2026-12-20T10:00:00Z,10,12,9,11"
        )
        assertTrue(result.errors.toString(), result.isSuccess)
        assertEquals(InstantMillis.value, result.candles.single().timestampMillis)
        assertNull(result.candles.single().volume)
    }

    @Test fun parsesSemicolonDelimiterAndHeaderAliases() {
        val result = CandleCsvParser.parse("time_ms;o;h;l;c;vol\n1000;10;12;9;11;5")
        assertTrue(result.errors.toString(), result.isSuccess)
        assertEquals(11.0, result.candles.single().close, 0.0)
    }

    @Test fun supportsQuotedFieldsAndUtf8Bom() {
        val result = CandleCsvParser.parse("\uFEFF\"timestamp\",\"open\",\"high\",\"low\",\"close\",\"volume\"\n1000,10,12,9,11,5")
        assertTrue(result.errors.toString(), result.isSuccess)
    }

    @Test fun rejectsDuplicateOrUnorderedTimestampsWithoutSorting() {
        val duplicate = CandleCsvParser.parse("timestamp,open,high,low,close\n1000,10,12,9,11\n1000,11,13,10,12")
        val unordered = CandleCsvParser.parse("timestamp,open,high,low,close\n2000,10,12,9,11\n1000,11,13,10,12")
        assertFalse(duplicate.isSuccess)
        assertFalse(unordered.isSuccess)
        assertTrue(duplicate.candles.isEmpty())
        assertTrue(unordered.candles.isEmpty())
    }

    @Test fun rejectsInvalidOhlcAndNonFiniteNumbers() {
        val invalidRange = CandleCsvParser.parse("timestamp,open,high,low,close\n1000,10,9,8,11")
        val infinite = CandleCsvParser.parse("timestamp,open,high,low,close\n1000,10,Infinity,8,11")
        assertFalse(invalidRange.isSuccess)
        assertFalse(infinite.isSuccess)
    }

    @Test fun rejectsMissingRequiredColumnsAndMalformedRows() {
        assertFalse(CandleCsvParser.parse("timestamp,open,close\n1000,10,11").isSuccess)
        assertFalse(CandleCsvParser.parse("timestamp,open,high,low,close\n1000,10,12,9").isSuccess)
    }

    @Test fun rejectsMalformedQuotedCsvAndInvalidLimits() {
        assertFalse(CandleCsvParser.parse("timestamp,open,high,low,close\n1000,\"10,12,9,11").isSuccess)
        assertFalse(CandleCsvParser.parse("timestamp,open,high,low,close\n1000,10,12,9,11", 0).isSuccess)
    }

    @Test fun rejectsNegativeTimestampAndNegativeVolume() {
        assertFalse(CandleCsvParser.parse("timestamp,open,high,low,close\n-1,10,12,9,11").isSuccess)
        assertFalse(CandleCsvParser.parse("timestamp,open,high,low,close,volume\n1000,10,12,9,11,-1").isSuccess)
    }

    @Test fun rejectsEmptyDataAndOversizedInput() {
        assertFalse(CandleCsvParser.parse("timestamp,open,high,low,close\n").isSuccess)
        assertFalse(CandleCsvParser.parse("x".repeat(25_000_001)).isSuccess)
    }

    private object InstantMillis {
        const val value = 1_797_760_800_000L
    }
}
