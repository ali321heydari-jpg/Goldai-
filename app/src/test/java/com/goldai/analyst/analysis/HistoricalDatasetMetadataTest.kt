package com.goldai.analyst.analysis

import com.goldai.analyst.market.Instrument
import com.goldai.analyst.market.PriceUnit
import com.goldai.analyst.market.Timeframe
import org.junit.Assert.*
import org.junit.Test

class HistoricalDatasetMetadataTest {
    @Test fun acceptsMatchingInstrumentAndPriceUnit() {
        val metadata = HistoricalDatasetMetadata(
            Instrument.GOLD_18K_IRAN, Timeframe.M5, PriceUnit.IRR_PER_GRAM,
            DatasetVolumeMeaning.UNKNOWN, DatasetTimestampBasis.EXPLICIT_OFFSET,
            "Export local"
        )
        assertTrue(metadata.isValid)
        assertTrue(metadata.validationErrors().isEmpty())
    }

    @Test fun rejectsMismatchedPriceUnitForEveryInstrumentFamily() {
        val cases = listOf(
            Instrument.GOLD_18K_IRAN to PriceUnit.USD_PER_TROY_OUNCE,
            Instrument.MELTED_GOLD_IRAN to PriceUnit.IRR_PER_GRAM,
            Instrument.XAU_USD to PriceUnit.IRR_PER_MITHQAL,
            Instrument.USD_IRR to PriceUnit.USD_PER_TROY_OUNCE
        )
        cases.forEach { (instrument, unit) ->
            val metadata = HistoricalDatasetMetadata(
                instrument, Timeframe.M1, unit, sourceLabel = "test"
            )
            assertFalse("$instrument should reject $unit", metadata.isValid)
        }
    }

    @Test fun rejectsBlankSourceAndDoesNotOverstateAssertionTrust() {
        val metadata = HistoricalDatasetMetadata(
            Instrument.XAU_USD, Timeframe.H1, PriceUnit.USD_PER_TROY_OUNCE,
            sourceLabel = " "
        )
        assertFalse(metadata.isValid)
        assertTrue(metadata.trustLabel.contains("مستقلاً تأیید نشده"))
    }

    @Test fun providerDocumentationIsStillNotClaimedAsIndependentlyVerified() {
        val metadata = HistoricalDatasetMetadata(
            Instrument.XAU_USD, Timeframe.H1, PriceUnit.USD_PER_TROY_OUNCE,
            sourceLabel = "Provider export",
            assertionSource = MetadataAssertionSource.PROVIDER_DOCUMENTATION
        )
        assertTrue(metadata.isValid)
        assertTrue(metadata.trustLabel.contains("مستقلاً تأیید نشده"))
    }
}
