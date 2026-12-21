package com.goldai.analyst.media

import android.util.Base64
import com.goldai.analyst.analysis.GatewayAccessTokenProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/** One-image adapter for the backend's currently supported /v1/analyze-image contract. */
data class PadraImageInput(
    val bytes: ByteArray,
    val mimeType: String,
    val instrument: String,
    val timeframe: String,
    val note: String? = null,
    val requestId: String = UUID.randomUUID().toString()
) {
    fun validationError(): String? {
        if (bytes.isEmpty() || bytes.size > MAX_IMAGE_BYTES) return "حجم تصویر باید حداکثر ۲ مگابایت باشد."
        if (mimeType !in SUPPORTED_MIME) return "فقط تصویر JPEG، PNG یا WebP پشتیبانی می‌شود."
        if (!hasMatchingSignature(bytes, mimeType)) return "محتوای فایل با نوع تصویر اعلام‌شده مطابقت ندارد."
        if (instrument !in SUPPORTED_INSTRUMENTS) return "نماد تصویر معتبر نیست."
        if (timeframe !in SUPPORTED_TIMEFRAMES) return "تایم‌فریم تصویر معتبر نیست."
        if (requestId.isBlank() || requestId.length > 128) return "شناسه درخواست معتبر نیست."
        if (note != null && note.length > 1_000) return "یادداشت بیش از حد مجاز طولانی است."
        return null
    }

    companion object {
        const val MAX_IMAGE_BYTES = 2 * 1024 * 1024
        val SUPPORTED_MIME = setOf("image/jpeg", "image/png", "image/webp")
        val SUPPORTED_INSTRUMENTS = setOf("XAUUSD", "GOLD18_IR", "MELTED_GOLD_IR", "UNKNOWN")
        val SUPPORTED_TIMEFRAMES = setOf("M1", "M5", "M10", "M15", "M30", "H1", "H2", "UNKNOWN")

        private fun hasMatchingSignature(data: ByteArray, mime: String): Boolean = when (mime) {
            "image/jpeg" -> data.size >= 3 && data[0] == 0xff.toByte() && data[1] == 0xd8.toByte() && data[2] == 0xff.toByte()
            "image/png" -> data.size >= 8 && data.sliceArray(0..7).contentEquals(
                byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a)
            )
            "image/webp" -> data.size >= 12 &&
                String(data, 0, 4, Charsets.US_ASCII) == "RIFF" &&
                String(data, 8, 4, Charsets.US_ASCII) == "WEBP"
            else -> false
        }
    }
}

data class PadraImageProviderAssessment(
    val provider: String,
    val modelVersion: String?,
    val error: String?,
    val assessment: JSONObject?
)

data class PadraImageAnalysisResponse(
    val requestId: String,
    val generatedAtMillis: Long,
    val providers: List<PadraImageProviderAssessment>,
    val note: String
) {
    fun isValidFor(input: PadraImageInput): Boolean =
        requestId == input.requestId && generatedAtMillis > 0L &&
            providers.size == 2 && providers.map { it.provider }.toSet() == setOf("OPENAI", "GEMINI") &&
            providers.all { it.error != null || (it.modelVersion != null && it.assessment != null) }
}

sealed interface PadraImageGatewayResult {
    data class Success(val response: PadraImageAnalysisResponse) : PadraImageGatewayResult
    data class Failure(val message: String, val httpStatus: Int? = null) : PadraImageGatewayResult
}

/**
 * HTTPS-only, authenticated image transport. It never embeds provider credentials.
 * The app must obtain a short-lived user session token from a separately deployed issuer.
 */
class PadraImageAnalysisGatewayClient(
    private val endpoint: String,
    private val tokenProvider: GatewayAccessTokenProvider,
    private val connectTimeoutMillis: Int = 8_000,
    private val readTimeoutMillis: Int = 45_000
) {
    suspend fun analyze(input: PadraImageInput): PadraImageGatewayResult {
        input.validationError()?.let { return PadraImageGatewayResult.Failure(it) }
        val token = tokenProvider.accessToken()?.takeIf { it.isNotBlank() }
            ?: return PadraImageGatewayResult.Failure("نشست معتبر برای اتصال به درگاه وجود ندارد.")
        if (token.length > 4_096) return PadraImageGatewayResult.Failure("اعتبارنامه نشست معتبر نیست.")
        val url = runCatching { URL(endpoint) }.getOrNull()
            ?: return PadraImageGatewayResult.Failure("نشانی درگاه معتبر نیست.")
        if (url.protocol != "https" || url.host.isBlank() || url.userInfo != null ||
            url.query != null || url.ref != null || url.path != "/v1/analyze-image") {
            return PadraImageGatewayResult.Failure("اتصال تصویر فقط با نشانی HTTPS معتبر مجاز است.")
        }
        return withContext(Dispatchers.IO) { performRequest(url, token, input) }
    }

    private fun performRequest(url: URL, token: String, input: PadraImageInput): PadraImageGatewayResult {
        var connection: HttpURLConnection? = null
        return try {
            val payload = JSONObject().apply {
                put("requestId", input.requestId)
                put("imageBase64", Base64.encodeToString(input.bytes, Base64.NO_WRAP))
                put("mimeType", input.mimeType)
                put("instrument", input.instrument)
                put("timeframe", input.timeframe)
                input.note?.let { put("note", it) }
            }.toString().toByteArray(Charsets.UTF_8)
            if (payload.size > MAX_REQUEST_BYTES) return PadraImageGatewayResult.Failure("حجم درخواست تصویر از سقف مجاز بیشتر است.")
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
                setFixedLengthStreamingMode(payload.size)
            }
            connection.outputStream.use { it.write(payload) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.use { readBounded(it, MAX_RESPONSE_BYTES) }
                ?: return PadraImageGatewayResult.Failure("درگاه پاسخ خالی برگرداند.", status)
            val root = JSONObject(body)
            if (status !in 200..299) {
                val error = root.optString("error").takeIf { it.isNotBlank() } ?: "gateway_http_error"
                return PadraImageGatewayResult.Failure(error, status)
            }
            val response = decodeResponse(root)
                ?: return PadraImageGatewayResult.Failure("ساختار پاسخ تحلیل تصویر معتبر نیست.", status)
            if (!response.isValidFor(input)) return PadraImageGatewayResult.Failure("شناسه یا ساختار ارائه‌دهندگان در پاسخ معتبر نیست.", status)
            PadraImageGatewayResult.Success(response)
        } catch (_: ResponseTooLargeException) {
            PadraImageGatewayResult.Failure("حجم پاسخ درگاه از سقف مجاز بیشتر است.")
        } catch (_: Exception) {
            PadraImageGatewayResult.Failure("ارتباط با درگاه یا رمزگشایی پاسخ تصویر ناموفق بود.")
        } finally {
            connection?.disconnect()
        }
    }

    private fun decodeResponse(root: JSONObject): PadraImageAnalysisResponse? = runCatching {
        if (root.getInt("contractVersion") != 1) return null
        val array = root.getJSONArray("providers")
        val providers = (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            PadraImageProviderAssessment(
                provider = item.getString("provider"),
                modelVersion = item.optString("modelVersion").takeIf { it.isNotBlank() },
                error = item.optString("error").takeIf { it.isNotBlank() },
                assessment = item.optJSONObject("assessment")
            )
        }
        PadraImageAnalysisResponse(
            requestId = root.getString("requestId"),
            generatedAtMillis = root.getLong("generatedAtMillis"),
            providers = providers,
            note = root.optString("note")
        )
    }.getOrNull()

    private fun readBounded(stream: java.io.InputStream, maxBytes: Int): String {
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8_192)
        var total = 0
        while (true) {
            val count = stream.read(buffer)
            if (count < 0) break
            total += count
            if (total > maxBytes) throw ResponseTooLargeException()
            output.write(buffer, 0, count)
        }
        return output.toString(Charsets.UTF_8.name())
    }

    private class ResponseTooLargeException : Exception()

    companion object {
        private const val MAX_REQUEST_BYTES = 2_900_000
        private const val MAX_RESPONSE_BYTES = 512 * 1_024
    }
}
