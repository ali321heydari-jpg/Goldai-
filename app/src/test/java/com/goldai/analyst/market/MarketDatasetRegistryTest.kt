package com.goldai.analyst.market

import com.goldai.analyst.analysis.Candle
import org.junit.Assert.*
import org.junit.Test

class MarketDatasetRegistryTest {
    private val registry = MarketDatasetRegistry()
    private val mazaneh = MarketDatasetKey(Instrument.MELTED_GOLD_IRAN, Timeframe.M5)
    private val ounce = MarketDatasetKey(Instrument.XAU_USD, Timeframe.M5)

    private fun candles(start: Long = 1_000L) = listOf(
        Candle(start, 100.0, 102.0, 99.0, 101.0),
        Candle(start + 300_000L, 101.0, 103.0, 100.0, 102.0)
    )

    @Test fun datasetsAreIsolatedByInstrumentAndTimeframe() {
        assertTrue(registry.replace(mazaneh, candles(), "provider-a", 301_000L, 301_010L, 301_010L, true).accepted)
        assertTrue(registry.replace(ounce, candles(), "provider-b", 301_000L, 301_010L, 301_010L, true).accepted)
        assertEquals("provider-a", registry.get(mazaneh)?.source)
        assertEquals("provider-b", registry.get(ounce)?.source)
        assertEquals(2, registry.keys().size)
    }

    @Test fun rejectedUpdateDoesNotOverwriteLastAcceptedSnapshot() {
        val accepted = registry.replace(mazaneh, candles(), "provider-a", 301_000L, 301_010L, 301_010L, true)
        assertTrue(accepted.accepted)
        val rejected = registry.replace(mazaneh, emptyList(), "provider-a", 301_000L, 301_010L, 301_010L, true)
        assertEquals(DatasetWriteStatus.REJECTED_EMPTY, rejected.status)
        assertEquals(accepted.snapshot, registry.get(mazaneh))
    }

    @Test fun rejectsInvalidAndOutOfOrderCandles() {
        val invalid = candles().toMutableList().also { it[0] = it[0].copy(high = 1.0) }
        assertEquals(
            DatasetWriteStatus.REJECTED_INVALID_CANDLE,
            registry.replace(mazaneh, invalid, "provider-a", 301_000L, 301_010L, 301_010L, true).status
        )
        val unordered = listOf(candles()[1], candles()[0])
        assertEquals(
            DatasetWriteStatus.REJECTED_ORDER,
            registry.replace(mazaneh, unordered, "provider-a", 301_000L, 301_010L, 301_010L, true).status
        )
    }

    @Test fun rejectsFutureCandleAndInconsistentTimestamps() {
        assertEquals(
            DatasetWriteStatus.REJECTED_FUTURE_TIMESTAMP,
            registry.replace(mazaneh, candles(start = 400_000L), "provider-a", 301_000L, 301_010L, 500_000L, true).status
        )
        assertEquals(
            DatasetWriteStatus.REJECTED_METADATA,
            registry.replace(mazaneh, candles(), "provider-a", 301_000L, 301_020L, 301_010L, true).status
        )
    }

    @Test fun provisionalCandleStateIsPreserved() {
        val result = registry.replace(mazaneh, candles(), "provider-a", 301_000L, 301_010L, 301_010L, false)
        assertTrue(result.accepted)
        assertFalse(result.snapshot!!.allCandlesClosed)
    }

    @Test fun removeOnlyRemovesRequestedDataset() {
        registry.replace(mazaneh, candles(), "provider-a", 301_000L, 301_010L, 301_010L, true)
        registry.replace(ounce, candles(), "provider-b", 301_000L, 301_010L, 301_010L, true)
        assertNotNull(registry.remove(mazaneh))
        assertNull(registry.get(mazaneh))
        assertNotNull(registry.get(ounce))
    }
}
