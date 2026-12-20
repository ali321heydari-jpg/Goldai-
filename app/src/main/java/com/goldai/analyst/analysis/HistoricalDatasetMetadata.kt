package com.goldai.analyst.analysis

import com.goldai.analyst.market.Instrument
import com.goldai.analyst.market.PriceUnit
import com.goldai.analyst.market.Timeframe

/**
 * Optional semantic declarations supplied alongside a historical dataset.
 * These values are assertions by the importer/user, never independently verified facts.
 */
enum class MetadataAssertionSource {
    USER_DECLARED,
    PROVIDER_DOCUMENTATION
}

enum class DatasetVolumeMeaning {
    TRADED_UNITS,
    CONTRACTS,
    TICK_COUNT,
    UNKNOWN
}

enum class DatasetTimestampBasis {
    UTC,
    EXPLICIT_OFFSET,
    EXCHANGE_LOCAL,
    UNKNOWN
}

data class HistoricalDatasetMetadata(
    val instrument: Instrument,
    val timeframe: Timeframe,
    val priceUnit: PriceUnit,
    val volumeMeaning: DatasetVolumeMeaning = DatasetVolumeMeaning.UNKNOWN,
    val timestampBasis: DatasetTimestampBasis = DatasetTimestampBasis.UNKNOWN,
    val sourceLabel: String,
    val assertionSource: MetadataAssertionSource = MetadataAssertionSource.USER_DECLARED
) {
    fun validationErrors(): List<String> = buildList {
        if (sourceLabel.isBlank()) add("برچسب منبع داده نباید خالی باشد.")
        val expectedUnit = when (instrument) {
            Instrument.GOLD_18K_IRAN -> PriceUnit.IRR_PER_GRAM
            Instrument.MELTED_GOLD_IRAN -> PriceUnit.IRR_PER_MITHQAL
            Instrument.XAU_USD -> PriceUnit.USD_PER_TROY_OUNCE
            Instrument.USD_IRR -> PriceUnit.IRR_PER_USD
        }
        if (priceUnit != expectedUnit) {
            add("واحد قیمت با نماد انتخاب‌شده سازگار نیست؛ واحد اعلام‌شده را بازبینی کن.")
        }
    }

    val isValid: Boolean get() = validationErrors().isEmpty()

    /** Explicit wording for UI/reporting; no assertion is promoted to verified status. */
    val trustLabel: String
        get() = when (assertionSource) {
            MetadataAssertionSource.USER_DECLARED -> "اعلام‌شده توسط کاربر؛ مستقلاً تأیید نشده"
            MetadataAssertionSource.PROVIDER_DOCUMENTATION -> "برگرفته از مستندات منبع؛ مستقلاً تأیید نشده"
        }
}
