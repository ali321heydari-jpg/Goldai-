package com.goldai.analyst.market

import com.goldai.analyst.analysis.Candle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Thrown when HivaEx answers 401 so the adapter can attempt exactly one re-auth/retry cycle. */
class HivaExAuthException(val statusCode: Int, message: String) : IllegalStateException(message)

/**
 * Read-only HivaEx mazaneh market-data adapter (verified contract, 2026-12-26).
 *
 * Endpoint contract (extracted from the public HivaEx SPA bundle and probed live):
 *   GET {base}/api/mazaneh-bars/?resolution={R}&from={unix-sec}&to={unix-sec}
 *   - TradingView UDF bars shape (array of bars, or the {t,o,h,l,c,v} history shape).
 *   - Verified provider resolutions: 1S,5S,15S,30S,1,3,5,15,30,45,60,120,180,240,1D,1W,1M.
 *   - Requires `Authorization: Bearer <access_token>` from a HivaEx session (401 otherwise).
 *
 * STRICTLY READ-ONLY BY USER REQUIREMENT: this adapter only ever issues GET requests to
 * bars endpoints. HivaEx order/portfolio/user endpoints are never called, so the user's
 * account cannot be modified or flagged for trading activity. No credentials are stored
 * in the repository or the APK; tokens are supplied at runtime from app secure storage.
 *
 * The HTTP fetch is injectable so provider responses can be unit-tested without network.
 * Unit: the provider page declares its currency label as Toman; TOMAN_PER_GRAM is
 * declared explicitly so no engine can silently mix it with rial-denominated sources.
 */
class HivaExMazanehRestAdapter(
    private val accessTokenProvider: () -> String?,
    private val onSessionExpired: (() -> String?)? = null,
    private val connectTimeoutMillis: Int = 8_000,
    private val readTimeoutMillis: Int = 8_000,
    private val injectedClockMillis: (() -> Long)? = null,
    private val injectedFetchBody: ((address: String, headers: Map<String, String>) -> String)? = null
) : MarketDataRepository {

    companion object {
        const val BASE_URL = "https://hivaex.ir/mazaneh"
        const val SYMBOL_CODE = "mazaneh"
        private const val USER_AGENT = "PADRA-Gold-AI-Analyst/0.1 (read-only market data)"
    }

    @Volatile
    private var cachedAccessToken: String? = null

    private val clockMillis: () -> Long = injectedClockMillis ?: { System.currentTimeMillis() }

    private val fetchBody: (address: String, headers: Map<String, String>) -> String =
        injectedFetchBody ?: { address, headers -> fetchBodyOverHttp(address, headers) }

    /** Provider resolutions verified against the SPA configuration. */
    private fun resolutionStringFor(timeframe: Timeframe): String = when (timeframe) {
        Timeframe.M1 -> "1"
        Timeframe.M5 -> "5"
        Timeframe.M15 -> "15"
        Timeframe.M30 -> "30"
        Timeframe.H1 -> "60"
        Timeframe.H2 -> "120"
        Timeframe.D1 -> "1D"
        else -> throw IllegalArgumentException(
            "HivaEx does not offer a direct ${timeframe.displayName} resolution."
        )
    }

    /** M10 is the only supported timeframe without a direct provider resolution (built from 5m). */
    private fun sourceTimeframeFor(timeframe: Timeframe): Timeframe =
        if (timeframe == Timeframe.M10) Timeframe.M5 else timeframe

    override suspend fun latestQuote(instrument: Instrument): Quote? {
        // A five-minute window keeps the newest CLOSED 1-minute bar available even when
        // the newest bar of the current minute is still forming (it is dropped).
        val candles = candles(instrument, Timeframe.M1, 5)
        val last = candles.lastOrNull() ?: return null
        return Quote(
            instrument = instrument,
            value = last.close,
            currencyCode = "IRT",
            unit = PriceUnit.TOMAN_PER_GRAM,
            source = "hivaex",
            observedAtMillis = last.timestampMillis + Timeframe.M1.durationMillis - 1,
            receivedAtMillis = System.currentTimeMillis()
        ).takeIf { it.isValid() }
    }

    override suspend fun candles(
        instrument: Instrument,
        timeframe: Timeframe,
        limit: Int
    ): List<Candle> {
        require(instrument == Instrument.MELTED_GOLD_IRAN) {
            "HivaEx adapter supports the mazaneh chart only."
        }
        require(limit in 1..500) { "Candle limit must be between 1 and 500." }

        val sourceTimeframe = sourceTimeframeFor(timeframe)
        val resolution = resolutionStringFor(sourceTimeframe)
        val aggregationFactor = (timeframe.durationMillis / sourceTimeframe.durationMillis).toInt()
        val providerLimit = (limit * aggregationFactor).coerceIn(1, 2_000)
        val nowSec = clockMillis() / 1_000L
        val fromSec = nowSec - providerLimit * (sourceTimeframe.durationMillis / 1_000L)
        val address = "$BASE_URL/api/$SYMBOL_CODE-bars/" +
            "?resolution=$resolution&from=$fromSec&to=$nowSec"

        val body = fetchWithSingleReAuth(address)
        val providerCandles = parseBars(body)
            .mapNotNull { bar ->
                val timestampMillis = bar.getLong("time") * 1_000L
                // A bar whose period has not fully elapsed at fetch time is by definition
                // still forming; it is dropped, never analyzed.
                val isStillForming = timestampMillis + sourceTimeframe.durationMillis > clockMillis()
                if (isStillForming) return@mapNotNull null
                val candle = Candle(
                    timestampMillis = timestampMillis,
                    open = bar.getDouble("open"),
                    high = bar.getDouble("high"),
                    low = bar.getDouble("low"),
                    close = bar.getDouble("close"),
                    volume = bar.optDouble("volume").takeUnless { it.isNaN() || it <= 0.0 }
                )
                require(candle.isValid()) { "Provider returned an invalid candle." }
                candle
            }
            .sortedBy { it.timestampMillis }

        require(providerCandles.zipWithNext().none { (a, b) -> b.timestampMillis <= a.timestampMillis }) {
            "Provider returned duplicate or unordered candle timestamps."
        }

        val normalized = if (sourceTimeframe == timeframe) providerCandles
        else CandleTimeframeResampler.resample(providerCandles, sourceTimeframe, timeframe)
        return normalized.takeLast(limit)
    }

    private suspend fun fetchWithSingleReAuth(address: String): String = withContext(Dispatchers.IO) {
        val token = requireSessionToken()
        try {
            fetchBody(address, authHeaders(token))
        } catch (first: HivaExAuthException) {
            val renewed = onSessionExpired?.invoke()?.takeIf { it.isNotBlank() } ?: throw first
            cachedAccessToken = renewed
            fetchBody(address, authHeaders(renewed))
        }
    }

    private fun requireSessionToken(): String =
        (accessTokenProvider() ?: cachedAccessToken)?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException(
                "HivaEx session token is missing; connect a HivaEx session in the app first."
            )

    private fun authHeaders(token: String): Map<String, String> = mapOf(
        "Accept" to "application/json",
        "User-Agent" to USER_AGENT,
        "Authorization" to "Bearer $token"
    )

    /**
     * Accepts both UDF shapes: a bare JSON array of bar objects, or the history object
     * with parallel t/o/h/l/c(/v) arrays and s:"ok". Anything else fails closed.
     */
    internal fun parseBars(body: String): List<JSONObject> {
        val trimmed = body.trim()
        require(trimmed.isNotEmpty()) { "Provider returned an empty body." }
        return if (trimmed.startsWith("[")) {
            val array = JSONArray(trimmed)
            buildList { for (i in 0 until array.length()) add(array.getJSONObject(i)) }
        } else {
            val payload = JSONObject(trimmed)
            require(payload.optString("s", "ok") == "ok") {
                "Provider reported status ${payload.optString("s")}."
            }
            val times = payload.getJSONArray("t")
            val opens = payload.getJSONArray("o")
            val highs = payload.getJSONArray("h")
            val lows = payload.getJSONArray("l")
            val closes = payload.getJSONArray("c")
            val volumes = payload.optJSONArray("v")
            buildList {
                for (i in 0 until times.length()) {
                    val bar = JSONObject()
                    bar.put("time", times.getLong(i))
                    bar.put("open", opens.getDouble(i))
                    bar.put("high", highs.getDouble(i))
                    bar.put("low", lows.getDouble(i))
                    bar.put("close", closes.getDouble(i))
                    if (volumes != null && !volumes.isNull(i)) bar.put("volume", volumes.getDouble(i))
                    add(bar)
                }
            }
        }
    }

    private fun fetchBodyOverHttp(address: String, headers: Map<String, String>): String {
        val connection = URL(address).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = connectTimeoutMillis
            connection.readTimeout = readTimeoutMillis
            for ((name, value) in headers) connection.setRequestProperty(name, value)
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status == 401) throw HivaExAuthException(401, "HivaEx rejected the session token (HTTP 401).")
            check(status in 200..299) { "HivaEx returned HTTP $status." }
            return body
        } finally {
            connection.disconnect()
        }
    }
}
