package com.goldai.analyst.analysis

import com.goldai.analyst.market.Timeframe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/** A short-lived session credential supplied by an authenticated identity layer. */
fun interface GatewayAccessTokenProvider {
    suspend fun accessToken(): String?
}

data class GatewayAnalysisInput(
    val instrument: String,
    val timeframe: String,
    val asOfMillis: Long,
    val source: String,
    val candles: List<Candle>,
    val allCandlesConfirmedClosed: Boolean,
    val indicators: Map<String, Double> = emptyMap(),
    val note: String? = null,
    val requestId: String = UUID.randomUUID().toString()
) {
    fun validationError(): String? {
        if (instrument !in setOf("XAUUSD", "GOLD18_IR", "MELTED_GOLD_IR")) return "نماد درخواست معتبر نیست."
        if (timeframe !in setOf("M1", "M5", "M10", "M15", "M30", "H1", "H2")) return "تایم‌فریم درخواست معتبر نیست."
        if (requestId.isBlank() || requestId.length > 128) return "شناسه درخواست معتبر نیست."
        if (asOfMillis <= 0L || source.isBlank() || source.length > 160) return "زمان یا منبع داده معتبر نیست."
        if (!allCandlesConfirmedClosed) return "تا بسته بودن تمام کندل‌ها تأیید نشود، درخواست ارسال نمی‌شود."
        if (candles.size !in 50..500 || candles.any { !it.isValid() }) return "تعداد یا مقادیر کندل‌ها معتبر نیست."
        if (candles.zipWithNext().any { (a, b) -> b.timestampMillis <= a.timestampMillis }) return "ترتیب زمانی کندل‌ها معتبر نیست."
        if (candles.last().timestampMillis > asOfMillis) return "آخرین کندل پس از زمان مبنای داده قرار دارد."
        if (indicators.any { (key, value) -> key !in setOf("ema20", "ema50", "rsi14", "atr14") || !value.isFinite() || value <= 0.0 }) {
            return "مقادیر اندیکاتورها معتبر نیستند."
        }
        if ((indicators["rsi14"] ?: 0.0) > 100.0) return "مقدار RSI خارج از دامنه است."
        if (note != null && note.length > 2_000) return "یادداشت بیش از حد مجاز طولانی است."
        return null
    }
}

sealed interface GatewayAnalysisResult {
    data class Success(val mapping: BackendAiMappingResult) : GatewayAnalysisResult
    data class Failure(val message: String, val httpStatus: Int? = null) : GatewayAnalysisResult
}

/**
 * HTTPS-only Android transport. It never contains vendor keys or a static gateway
 * secret; an external session layer must supply a short-lived access token.
 *
 * The current repository does not yet include a production identity/session issuer.
 * Until one exists, this client remains an integration seam and must not be shipped
 * with a hard-coded token.
 */
class PadraAiGatewayClient(
    private val endpoint: String,
    private val tokenProvider: GatewayAccessTokenProvider,
    private val connectTimeoutMillis: Int = 8_000,
    private val readTimeoutMillis: Int = 20_000
) {
    suspend fun analyze(input: GatewayAnalysisInput, request: AiAnalysisRequest, nowMillis: Long): GatewayAnalysisResult {
        input.validationError()?.let { return GatewayAnalysisResult.Failure(it) }
        request.validationError()?.let { return GatewayAnalysisResult.Failure(it) }
        if (request.requestId != input.requestId || request.dataAsOfMillis != input.asOfMillis || request.createdAtMillis > nowMillis) {
            return GatewayAnalysisResult.Failure("قرارداد درخواست اندروید با داده ارسالی هم‌خوان نیست.")
        }
        val token = tokenProvider.accessToken()?.takeIf { it.isNotBlank() }
            ?: return GatewayAnalysisResult.Failure("نشست معتبر برای اتصال به درگاه وجود ندارد.")
        if (token.length > 4_096) return GatewayAnalysisResult.Failure("اعتبارنامه نشست معتبر نیست.")
        val url = runCatching { URL(endpoint) }.getOrNull()
            ?: return GatewayAnalysisResult.Failure("نشانی درگاه معتبر نیست.")
        if (url.protocol != "https" || url.host.isBlank() || url.userInfo != null ||
            url.query != null || url.fragment != null || url.path != "/v1/analyze") {
            return GatewayAnalysisResult.Failure("اتصال درگاه فقط با نشانی HTTPS معتبر مجاز است.")
        }
        return withContext(Dispatchers.IO) {
            performRequest(url, token, input, request, nowMillis)
        }
    }

    private fun performRequest(
        url: URL,
        token: String,
        input: GatewayAnalysisInput,
        request: AiAnalysisRequest,
        nowMillis: Long
    ): GatewayAnalysisResult {
        var connection: HttpURLConnection? = null
        return try {
            val payload = encodeRequest(input).toString()
            if (payload.toByteArray(Charsets.UTF_8).size > MAX_REQUEST_BYTES) {
                return GatewayAnalysisResult.Failure("حجم درخواست از سقف مجاز بیشتر است.")
            }
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = connectTimeoutMillis
                readTimeout = readTimeoutMillis
                instanceFollowRedirects = false
                useCaches = false
                doInput = true
                doOutput = true
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
                setFixedLengthStreamingMode(payload.toByteArray(Charsets.UTF_8).size)
            }
            connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.use { readBounded(it, MAX_RESPONSE_BYTES) }
                ?: return GatewayAnalysisResult.Failure("درگاه پاسخ خالی برگرداند.", status)
            val root = JSONObject(body)
            if (status !in 200..299) {
                val error = root.optString("error").takeIf { it.isNotBlank() } ?: "gateway_http_error"
                return GatewayAnalysisResult.Failure(error, status)
            }
            val envelope = decodeEnvelope(root)
                ?: return GatewayAnalysisResult.Failure("ساختار پاسخ درگاه معتبر نیست.", status)
            GatewayAnalysisResult.Success(BackendAiResponseMapper.map(envelope, request, nowMillis))
        } catch (_: ResponseTooLargeException) {
            GatewayAnalysisResult.Failure("حجم پاسخ درگاه از سقف مجاز بیشتر است.")
        } catch (_: Exception) {
            GatewayAnalysisResult.Failure("ارتباط با درگاه یا رمزگشایی پاسخ ناموفق بود.")
        } finally {
            connection?.disconnect()
        }
    }

    private fun encodeRequest(input: GatewayAnalysisInput): JSONObject {
        val candles = JSONArray()
        input.candles.forEach { candle ->
            candles.put(JSONObject().apply {
                put("t", candle.timestampMillis)
                put("o", candle.open)
                put("h", candle.high)
                put("l", candle.low)
                put("c", candle.close)
                candle.volume?.let { put("v", it) }
            })
        }
        val indicators = JSONObject()
        input.indicators.forEach { (key, value) -> indicators.put(key, value) }
        return JSONObject().apply {
            put("requestId", input.requestId)
            put("instrument", input.instrument)
            put("timeframe", input.timeframe)
            put("asOfMillis", input.asOfMillis)
            put("source", input.source)
            put("candles", candles)
            put("indicators", indicators)
            input.note?.let { put("note", it) }
        }
    }

    private fun decodeEnvelope(root: JSONObject): BackendAiEnvelope? = runCatching {
        val providerArray = root.getJSONArray("providers")
        val providers = (0 until providerArray.length()).map { index ->
            val item = providerArray.getJSONObject(index)
            BackendAiProviderResult(
                requestId = item.optString("requestId").takeIf { it.isNotBlank() },
                provider = item.getString("provider"),
                modelVersion = item.optString("modelVersion").takeIf { it.isNotBlank() },
                bias = item.optString("bias").takeIf { it.isNotBlank() },
                summary = item.optString("summary").takeIf { it.isNotBlank() },
                evidenceIds = item.optJSONArray("evidenceIds").toStringListOrNull(),
                limitations = item.optJSONArray("limitations").toStringListOrNull(),
                generatedAtMillis = item.optionalLong("generatedAtMillis"),
                dataAsOfMillis = item.optionalLong("dataAsOfMillis"),
                confidence = item.optionalDouble("confidence"),
                error = item.optString("error").takeIf { it.isNotBlank() }
            )
        }
        val consensus = root.getJSONObject("consensus")
        BackendAiEnvelope(
            contractVersion = root.getInt("contractVersion"),
            requestId = root.getString("requestId"),
            generatedAtMillis = root.getLong("generatedAtMillis"),
            dataAsOfMillis = root.getLong("dataAsOfMillis"),
            providers = providers,
            consensus = BackendAiConsensus(
                bias = consensus.getString("bias"),
                acceptedProviders = consensus.getJSONArray("acceptedProviders").toStringList(),
                agreementRatio = consensus.getDouble("agreementRatio"),
                rationale = consensus.getString("rationale")
            )
        )
    }.getOrNull()

    private fun JSONArray.toStringList(): List<String> =
        (0 until length()).map { getString(it) }

    private fun JSONArray?.toStringListOrNull(): List<String>? =
        this?.let { array -> (0 until array.length()).map { array.getString(it) } }

    private fun JSONObject.optionalLong(key: String): Long? =
        if (!has(key) || isNull(key)) null else getLong(key)

    private fun JSONObject.optionalDouble(key: String): Double? =
        if (!has(key) || isNull(key)) null else getDouble(key)

    private fun readBounded(stream: java.io.InputStream, maxBytes: Int): String {
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8_192)
        var total = 0
        while (true) {
            val read = stream.read(buffer)
            if (read < 0) break
            total += read
            if (total > maxBytes) throw ResponseTooLargeException()
            output.write(buffer, 0, read)
        }
        return output.toString(Charsets.UTF_8.name())
    }

    private class ResponseTooLargeException : Exception()

    companion object {
        private const val MAX_REQUEST_BYTES = 256 * 1_024
        private const val MAX_RESPONSE_BYTES = 1_024 * 1_024
    }
}
