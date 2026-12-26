package com.goldai.analyst.market

import com.goldai.analyst.analysis.Candle

/** Canonical instruments understood by the product, independent of provider symbols. */
enum class Instrument(val displayName: String) {
    GOLD_18K_IRAN("طلای ۱۸ عیار"),
    MELTED_GOLD_IRAN("مظنه آب‌شده"),
    XAU_USD("اونس جهانی XAU/USD"),
    USD_IRR("دلار به ریال")
}

/** Timeframe identity; provider-specific interval strings belong in adapters. */
enum class Timeframe(val durationMillis: Long, val displayName: String) {
    M1(60_000L, "1m"),
    M5(5 * 60_000L, "5m"),
    M10(10 * 60_000L, "10m"),
    M15(15 * 60_000L, "15m"),
    M30(30 * 60_000L, "30m"),
    H1(60 * 60_000L, "1h"),
    H2(2 * 60 * 60_000L, "2h"),
    D1(24 * 60 * 60_000L, "1d")
}

enum class PriceUnit {
    IRR_PER_GRAM,
    IRR_PER_MITHQAL,
    USD_PER_TROY_OUNCE,
    IRR_PER_USD,
    /** HivaEx mazaneh chart declares its currency label as Toman (تومان); numeric semantics pending first authenticated end-to-end response. */
    TOMAN_PER_GRAM
}

/** A normalized quote. Raw provider payloads must never cross this boundary. */
data class Quote(
    val instrument: Instrument,
    val value: Double,
    val currencyCode: String,
    val unit: PriceUnit,
    val source: String,
    val observedAtMillis: Long,
    val receivedAtMillis: Long
) {
    fun isValid(): Boolean =
        value.isFinite() && value > 0.0 &&
            currencyCode.matches(Regex("[A-Z]{3}")) &&
            source.isNotBlank() &&
            observedAtMillis >= 0L &&
            receivedAtMillis >= observedAtMillis
}

enum class QuoteFreshness {
    FRESH,
    DELAYED,
    STALE,
    INVALID
}

/**
 * Trading-session state exactly as the provider reports it.
 * It is never inferred from data silence or from the app's own clock.
 */
enum class MarketSessionState {
    OPEN,
    CLOSED,
    UNKNOWN
}

/**
 * Provider-reported feed context accompanying a quote poll.
 * It only carries provider-declared fields; the app never guesses a session state.
 */
data class QuoteFeedContext(
    val sessionState: MarketSessionState,
    val providerFlaggedStale: Boolean,
    val quoteAgeSeconds: Long?
)

/** Freshness is explicit and calculated by the caller using a documented threshold. */
fun Quote.freshnessAt(
    nowMillis: Long,
    freshForMillis: Long,
    staleAfterMillis: Long
): QuoteFreshness {
    if (!isValid() || nowMillis < observedAtMillis ||
        freshForMillis < 0L || staleAfterMillis < freshForMillis
    ) return QuoteFreshness.INVALID

    val age = nowMillis - observedAtMillis
    return when {
        age <= freshForMillis -> QuoteFreshness.FRESH
        age <= staleAfterMillis -> QuoteFreshness.DELAYED
        else -> QuoteFreshness.STALE
    }
}

/**
 * Domain-facing port. Implementations map provider DTOs to these normalized types.
 * Implementations must not return synthetic values as market data.
 */
interface MarketDataRepository {
    suspend fun latestQuote(instrument: Instrument): Quote?
    suspend fun candles(instrument: Instrument, timeframe: Timeframe, limit: Int): List<Candle>
}
