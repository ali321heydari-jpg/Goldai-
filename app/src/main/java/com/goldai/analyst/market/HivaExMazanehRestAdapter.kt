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
 * Read-only HivaEx mazaneh market-data adapter. Contract verified LIVE with a real
 * authenticated session on 2026-12-26 (probe log: handoff doc §22):
 *
 *   GET {base}/api/mazaneh-bars/?resolution={R}&from={unix-sec}&to={unix-sec}
 *    - HTTP 200 verified for: "1" (~2-second tick bars), "5", "15", "30", "60", "240" (4h), "1D".
 *    - HTTP 400 "Unsupported resolution." verified for: "120", "180", "1S" (they appear in the
 *      SPA configuration but the API rejects them) — therefore H2 is resampled from 1h bars,
 *      M1 is aggregated from the tick stream, and M10 is resampled from 5m bars.
 *    - Response: bare JSON array of {time, open, high, low, close} objects; `time` is unix
 *      SECONDS; no volume field is provided; the newest bar may still be forming and is
 *      dropped by elapsed-period arithmetic; responses honor from/to but hold at most ~300 bars.
 *    - Auth: `Authorization: Bearer <access JWT>`; 401 without/expired token.
 *    - Unit: values are Toman per gram (live مظنه ≈ 56,980 matches the user's dashboard).
 *
 * STRICTLY READ-ONLY BY USER REQUIREMENT: this adapter only ever issues GET requests to
 * bars endpoints. HivaEx order/portfolio/user endpoints are never called, so the user's
 * account cannot be modified or flagged for trading activity. No credentials are stored
 * in the repository or the APK; tokens are supplied at runtime from app secure storage.
 *
 * The HTTP fetch is injectable so provider responses can be unit-tested without network.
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

        /** Provider resolution "1" is a ~2-second tick stream (live-verified 2026-12-26). */
        private const val TICK_RESOLUTION = "1"
        private const val TICK_PERIOD_MILLIS = 2_000L

        /** The bars endpoint holds at most ~300 bars per request (live-verified). */
        private const val PROVIDER_BAR_CAP = 300
    }

    /** How one target timeframe is obtained from the live-verified provider surface. */
    private data class FetchPlan(
        val resolution: String,
        val sourcePeriodMillis: Long,
        val resampleFrom: Timeframe?,
        val resampleTo: Timeframe?,
        val providerBarLimit: Int
    )

    @Volatile
    private var cachedAccessToken: String? = null

    private val clockMillis: () -> Long = injectedClockMillis ?: { System.currentTimeMillis() }

    private val fetchBody: (address: String, headers: Map<String, String>) -> String =
        injectedFetchBody ?: { address, headers -> fetchBodyOverHttp(address, headers) }

    /**
     * Live-verified source plans (2026-12-26). Direct resolutions: 5m/15m/30m/1h/1d.
     * H2 resamples 1h bars (provider rejects 120). M1 aggregates the 2-second tick
     * stream (resolution "1" is not a 1-minute feed). M10 resamples 5m bars.
     */
    private fun fetchPlanFor(timeframe: Timeframe, limit: Int): FetchPlan = when (timeframe) {
        Timeframe.M1 -> FetchPlan(
            resolution = TICK_RESOLUTION,
            sourcePeriodMillis = TICK_PERIOD_MILLIS,
            resampleFrom = null,
            resampleTo = null,
            providerBarLimit = (limit * (Timeframe.M1.durationMillis / TICK_PERIOD_MILLIS).toInt())
                .coerceIn(1, PROVIDER_BAR_CAP)
        )
        Timeframe.M5 -> FetchPlan("5", Timeframe.M5.durationMillis, null, null, limit)
        Timeframe.M15 -> FetchPlan("15", Timeframe.M15.durationMillis, null, null, limit)
        Timeframe.M30 -> FetchPlan("30", Timeframe.M30.durationMillis, null, null, limit)
        Timeframe.H1 -> FetchPlan("60", Timeframe.H1.durationMillis, null, null, limit)
        Timeframe.H2 -> FetchPlan(
            resolution = "60",
            sourcePeriodMillis = Timeframe.H1.durationMillis,
            resampleFrom = Timeframe.H1,
            resampleTo = Timeframe.H2,
            providerBarLimit = limit * 2
        )
        Timeframe.D1 -> FetchPlan("1D", Timeframe.D1.durationMillis, null, null, limit)
        Timeframe.M10 -> FetchPlan(
            resolution = "5",
            sourcePeriodMillis = Timeframe.M5.durationMillis,
            resampleFrom = Timeframe.M5,
            resampleTo = Timeframe.M10,
            providerBarLimit = limit * 2
        )
    }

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

        val plan = fetchPlanFor(timeframe, limit)
        val nowMillis = clockMillis()
        val nowSec = nowMillis / 1_000L
        val fromSec = nowSec - plan.providerBarLimit * (plan.sourcePeriodMillis / 1_000L)
        val address = "$BASE_URL/api/$SYMBOL_CODE-bars/" +
            "?resolution=${plan.resolution}&from=$fromSec&to=$nowSec"

        val body = fetchWithSingleReAuth(address)
        val providerCandles = parseBars(body)
            .mapNotNull { bar ->
                val timestampMillis = bar.getLong("time") * 1_000L
                // A bar whose period has not fully elapsed at fetch time is by definition
                // still forming; it is dropped, never analyzed.
                val isStillForming = timestampMillis + plan.sourcePeriodMillis > nowMillis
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

        val normalized = when {
            plan.resampleFrom != null && plan.resampleTo != null ->
                CandleTimeframeResampler.resample(providerCandles, plan.resampleFrom, plan.resampleTo)
            timeframe == Timeframe.M1 -> aggregateMinuteBars(providerCandles, nowMillis)
            else -> providerCandles
        }
        return normalized.takeLast(limit)
    }

    /**
     * Aggregates the provider's ~2-second tick bars into one-minute candles.
     * A minute candle is emitted only when:
     *  1. the minute has fully elapsed at fetch time, and
     *  2. the opening tick of that minute was actually observed — i.e. the bucket was not
     *     truncated by the request window.
     * OHLC is computed strictly from the ticks observed inside the minute; nothing is
     * invented and no missing interval is filled.
     */
    private fun aggregateMinuteBars(ticks: List<Candle>, nowMillis: Long): List<Candle> =
        ticks.groupBy {
            Math.floorDiv(it.timestampMillis, Timeframe.M1.durationMillis) * Timeframe.M1.durationMillis
        }
            .toSortedMap()
            .mapNotNull { (bucketStartMillis, bucket) ->
                if (bucketStartMillis + Timeframe.M1.durationMillis > nowMillis) return@mapNotNull null
                val ordered = bucket.sortedBy { it.timestampMillis }
                if (ordered.first().timestampMillis != bucketStartMillis) return@mapNotNull null
                val volumes = ordered.map { it.volume }
                Candle(
                    timestampMillis = bucketStartMillis,
                    open = ordered.first().open,
                    high = ordered.maxOf { it.high },
                    low = ordered.minOf { it.low },
                    close = ordered.last().close,
                    volume = if (volumes.all { it != null }) volumes.sumOf { it!! } else null
                )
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
     * Accepts both live-verified shapes: a bare JSON array of {time, open, high, low, close}
     * bar objects (the shape the API actually returns today), or the TradingView UDF history
     * object with parallel t/o/h/l/c(/v) arrays and s:"ok". Anything else fails closed.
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
