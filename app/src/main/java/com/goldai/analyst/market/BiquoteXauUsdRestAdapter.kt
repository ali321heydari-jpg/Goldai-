package com.goldai.analyst.market

import com.goldai.analyst.analysis.Candle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant

/**
 * Read-only XAU/USD market-data adapter.
 * Quotes are indicative MT5/CFD prices, not exchange-official spot prices.
 * Provider volume is not traded volume, so Candle.volume remains null.
 *
 * The HTTP fetch is injectable so provider responses can be unit-tested
 * without a real network connection.
 */
class BiquoteXauUsdRestAdapter(
    private val connectTimeoutMillis: Int = 8_000,
    private val readTimeoutMillis: Int = 8_000,
    private val injectedFetchJson: ((String) -> JSONObject)? = null
) : MarketDataRepository {

    private val fetchJson: (String) -> JSONObject =
        injectedFetchJson ?: { address -> fetchJsonOverHttp(address) }

    /**
     * Session/staleness context reported by the provider during the most recent
     * quote poll. It is only set from provider-declared fields and is never guessed.
     */
    @Volatile
    var lastQuoteFeedContext: QuoteFeedContext =
        QuoteFeedContext(MarketSessionState.UNKNOWN, providerFlaggedStale = false, quoteAgeSeconds = null)
        private set

    override suspend fun latestQuote(instrument: Instrument): Quote? {
        require(instrument == Instrument.XAU_USD) { "Biquote adapter supports XAU/USD only." }
        return withContext(Dispatchers.IO) {
            val payload = fetchJson("https://biquote.io/api/XAUUSD")
            lastQuoteFeedContext = parseFeedContext(payload)
            val timestamp = Instant.parse(payload.getString("timestamp")).toEpochMilli()
            Quote(
                instrument = Instrument.XAU_USD,
                value = payload.getDouble("mid"),
                currencyCode = "USD",
                unit = PriceUnit.USD_PER_TROY_OUNCE,
                source = payload.optString("source", "biquote").ifBlank { "biquote" },
                observedAtMillis = timestamp,
                receivedAtMillis = System.currentTimeMillis()
            ).takeIf { it.isValid() && !payload.optBoolean("stale", false) }
        }
    }

    override suspend fun candles(
        instrument: Instrument,
        timeframe: Timeframe,
        limit: Int
    ): List<Candle> {
        require(instrument == Instrument.XAU_USD) { "Biquote adapter supports XAU/USD only." }
        require(limit in 1..500) { "Candle limit must be between 1 and 500." }
        // Biquote documents M1/M5/M15/M30/H1/D1. Build M10 and H2
        // only by aggregating complete, contiguous provider candles.
        val sourceTimeframe = when (timeframe) {
            Timeframe.M10 -> Timeframe.M5
            Timeframe.H2 -> Timeframe.H1
            else -> timeframe
        }
        val interval = when (sourceTimeframe) {
            Timeframe.M1 -> "1m"
            Timeframe.M5 -> "5m"
            Timeframe.M15 -> "15m"
            Timeframe.M30 -> "30m"
            Timeframe.H1 -> "1h"
            Timeframe.D1 -> "1d"
            else -> throw IllegalArgumentException(
                "The provider does not document " + sourceTimeframe.displayName + " candles."
            )
        }
        val aggregationFactor = (timeframe.durationMillis / sourceTimeframe.durationMillis).toInt()
        val providerLimit = (limit * aggregationFactor).coerceAtMost(1_000)

        return withContext(Dispatchers.IO) {
            val payload = fetchJson(
                "https://biquote.io/api/XAUUSD/ohlc?interval=$interval&limit=$providerLimit"
            )
            val bars = payload.getJSONArray("bars")
            val providerCandles = buildList {
                for (index in 0 until bars.length()) {
                    val bar = bars.getJSONObject(index)
                    if (bar.optBoolean("isOpen", false)) continue
                    val candle = Candle(
                        timestampMillis = Instant.parse(bar.getString("openTime")).toEpochMilli(),
                        open = bar.getDouble("open"),
                        high = bar.getDouble("high"),
                        low = bar.getDouble("low"),
                        close = bar.getDouble("close"),
                        volume = null
                    )
                    require(candle.isValid()) { "Provider returned an invalid candle." }
                    add(candle)
                }
            }.sortedBy { it.timestampMillis }
                .also { result ->
                    require(result.zipWithNext().none { (a, b) ->
                        b.timestampMillis <= a.timestampMillis
                    }) { "Provider returned duplicate or unordered candle timestamps." }
                }

            val normalized = if (sourceTimeframe == timeframe) providerCandles
            else CandleTimeframeResampler.resample(providerCandles, sourceTimeframe, timeframe)
            normalized.takeLast(limit)
        }
    }

    private fun parseFeedContext(payload: JSONObject): QuoteFeedContext = QuoteFeedContext(
        sessionState = when (payload.optString("marketState", "").trim().lowercase()) {
            "open" -> MarketSessionState.OPEN
            "closed" -> MarketSessionState.CLOSED
            else -> MarketSessionState.UNKNOWN
        },
        providerFlaggedStale = payload.optBoolean("stale", false),
        quoteAgeSeconds = payload.optLong("quoteAgeSeconds", -1L).takeIf { it >= 0L }
    )

    private fun fetchJsonOverHttp(address: String): JSONObject {
        val connection = URL(address).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = connectTimeoutMillis
            connection.readTimeout = readTimeoutMillis
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("User-Agent", "PADRA-Gold-AI-Analyst/0.1")
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            check(status in 200..299) { "Market-data provider returned HTTP $status." }
            return JSONObject(body)
        } finally {
            connection.disconnect()
        }
    }
}
