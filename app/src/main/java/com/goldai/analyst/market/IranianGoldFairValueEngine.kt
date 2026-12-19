package com.goldai.analyst.market

import kotlin.math.abs

/**
 * Indicative Iranian 18k gold fair value derived from XAU/USD and IRR per USD.
 *
 * Formula:
 * (XAUUSD / troy-ounce-grams) * USD/IRR * 0.750
 *
 * This is a raw metal-value reference only. It excludes local premiums,
 * taxes, spreads, fees, workmanship, and venue-specific quote conventions.
 */
data class FairValueResult(
    val estimatedIrrPerGram18k: Double,
    val observedIrrPerGram18k: Double,
    val premiumPercent: Double,
    val xauObservedAtMillis: Long,
    val fxObservedAtMillis: Long,
    val localObservedAtMillis: Long
)

sealed interface FairValueOutcome {
    data class Available(val result: FairValueResult) : FairValueOutcome
    data class Unavailable(val reason: Reason) : FairValueOutcome

    enum class Reason {
        INVALID_QUOTE,
        WRONG_INSTRUMENT_OR_UNIT,
        STALE_QUOTE,
        QUOTES_TOO_FAR_APART_IN_TIME,
        INVALID_CONFIGURATION
    }
}

object IranianGoldFairValueEngine {
    const val TROY_OUNCE_GRAMS = 31.1034768
    const val GOLD_18K_PURITY = 0.750

    /**
     * All three quotes must be independently sourced, valid, and fresh enough.
     * maxObservationSkewMillis prevents combining materially asynchronous prices.
     */
    fun calculate(
        xauUsd: Quote,
        usdIrr: Quote,
        local18k: Quote,
        nowMillis: Long,
        freshForMillis: Long = 120_000L,
        staleAfterMillis: Long = 300_000L,
        maxObservationSkewMillis: Long = 120_000L
    ): FairValueOutcome {
        if (nowMillis < 0L || freshForMillis < 0L ||
            staleAfterMillis < freshForMillis || maxObservationSkewMillis < 0L
        ) return FairValueOutcome.Unavailable(FairValueOutcome.Reason.INVALID_CONFIGURATION)

        if (!xauUsd.isValid() || !usdIrr.isValid() || !local18k.isValid()) {
            return FairValueOutcome.Unavailable(FairValueOutcome.Reason.INVALID_QUOTE)
        }

        if (xauUsd.instrument != Instrument.XAU_USD ||
            xauUsd.unit != PriceUnit.USD_PER_TROY_OUNCE ||
            usdIrr.instrument != Instrument.USD_IRR ||
            usdIrr.unit != PriceUnit.IRR_PER_USD ||
            local18k.instrument != Instrument.GOLD_18K_IRAN ||
            local18k.unit != PriceUnit.IRR_PER_GRAM
        ) return FairValueOutcome.Unavailable(FairValueOutcome.Reason.WRONG_INSTRUMENT_OR_UNIT)

        val freshness = listOf(xauUsd, usdIrr, local18k).map {
            it.freshnessAt(nowMillis, freshForMillis, staleAfterMillis)
        }
        if (freshness.any { it == QuoteFreshness.INVALID || it == QuoteFreshness.STALE }) {
            return FairValueOutcome.Unavailable(FairValueOutcome.Reason.STALE_QUOTE)
        }

        val timestamps = listOf(
            xauUsd.observedAtMillis,
            usdIrr.observedAtMillis,
            local18k.observedAtMillis
        )
        if (timestamps.maxOrNull()!! - timestamps.minOrNull()!! > maxObservationSkewMillis) {
            return FairValueOutcome.Unavailable(FairValueOutcome.Reason.QUOTES_TOO_FAR_APART_IN_TIME)
        }

        val fairValue = (xauUsd.value / TROY_OUNCE_GRAMS) *
            usdIrr.value * GOLD_18K_PURITY
        if (!fairValue.isFinite() || fairValue <= 0.0) {
            return FairValueOutcome.Unavailable(FairValueOutcome.Reason.INVALID_QUOTE)
        }

        val premium = ((local18k.value - fairValue) / fairValue) * 100.0
        if (!premium.isFinite()) {
            return FairValueOutcome.Unavailable(FairValueOutcome.Reason.INVALID_QUOTE)
        }

        return FairValueOutcome.Available(
            FairValueResult(
                estimatedIrrPerGram18k = fairValue,
                observedIrrPerGram18k = local18k.value,
                premiumPercent = premium,
                xauObservedAtMillis = xauUsd.observedAtMillis,
                fxObservedAtMillis = usdIrr.observedAtMillis,
                localObservedAtMillis = local18k.observedAtMillis
            )
        )
    }
}
