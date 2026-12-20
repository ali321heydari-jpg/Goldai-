package com.goldai.analyst.analysis

import org.junit.Assert.*
import org.junit.Test

class DatasetFingerprintEngineTest {
    private fun candles() = listOf(
        Candle(1_000L, 10.0, 12.0, 9.0, 11.0, 5.0),
        Candle(2_000L, 11.0, 13.0, 10.0, 12.0, null)
    )

    @Test fun fingerprintIsDeterministicAndSha256Sized() {
        val first = DatasetFingerprintEngine.sha256(candles())
        assertNotNull(first)
        assertEquals(64, first!!.length)
        assertEquals(first, DatasetFingerprintEngine.sha256(candles()))
    }

    @Test fun fingerprintChangesWhenAnyCandleValueChanges() {
        val original = candles()
        val changed = original.toMutableList().also {
            it[1] = it[1].copy(close = 12.25)
        }
        assertNotEquals(DatasetFingerprintEngine.sha256(original), DatasetFingerprintEngine.sha256(changed))
    }

    @Test fun fingerprintPreservesRowOrderAndMissingVolumeState() {
        val original = candles()
        assertNotEquals(DatasetFingerprintEngine.sha256(original), DatasetFingerprintEngine.sha256(original.reversed()))
        val withVolume = original.toMutableList().also { it[1] = it[1].copy(volume = 0.0) }
        assertNotEquals(DatasetFingerprintEngine.sha256(original), DatasetFingerprintEngine.sha256(withVolume))
    }

    @Test fun rejectsInvalidOrUnorderedInput() {
        assertNull(DatasetFingerprintEngine.sha256(emptyList()))
        assertNull(DatasetFingerprintEngine.sha256(candles().reversed()))
    }
}
