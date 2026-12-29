package com.goldai.analyst.analysis

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64

/** A short-lived session token issued by the PADRA identity worker for this device. */
data class GatewaySessionToken(
    val accessToken: String,
    val expiresAtMillis: Long,
    val issuedAtMillis: Long
) {
    fun isValidAt(nowMillis: Long): Boolean = nowMillis >= issuedAtMillis && nowMillis < expiresAtMillis
}

sealed interface GatewaySessionResult {
    data class Success(val token: GatewaySessionToken) : GatewaySessionResult
    data class Failure(val message: String, val httpStatus: Int? = null) : GatewaySessionResult
}

/**
 * Android transport for the PADRA identity issuer (POST /v1/session).
 *
 * The device key is a user-level credential the owner pastes once into app
 * settings and can rotate on the identity worker at any time. Vendor API keys
 * (OpenAI/Gemini) never reach this client or the device. HTTPS-only, injectable
 * clock and fetch for JVM tests, fail-closed on any contract mismatch.
 */
class IdentitySessionClient(
    private val endpoint: String,
    private val deviceKeyProvider: () -> String?,
    private val connectTimeoutMillis: Int = 8_000,
    private val readTimeoutMillis: Int = 15_000,
    injectedClockMillis: (() -> Long)? = null,
    private val injectedFetch: ((address: String, headers: Map<String, String>, body: String) -> Pair<Int, String>)? = null
) {
    private val clockMillis: () -> Long = injectedClockMillis ?: { System.currentTimeMillis() }

    suspend fun fetchSessionToken(nowMillis: Long): GatewaySessionResult {
        if (nowMillis < 0L) return GatewaySessionResult.Failure("زمان سیستم معتبر نیست.")
        val deviceKey = deviceKeyProvider()?.takeIf { it.isNotBlank() }
            ?: return GatewaySessionResult.Failure("کلید دستگاه برای سرویس نشست تنظیم نشده است.")
        if (deviceKey.length > 4_096) return GatewaySessionResult.Failure("کلید دستگاه معتبر نیست.")
        val url = runCatching { URL(endpoint) }.getOrNull()
            ?: return GatewaySessionResult.Failure("نشانی سرویس نشست معتبر نیست.")
        if (url.protocol != "https" || url.host.isBlank() || url.userInfo != null ||
            url.query != null || url.ref != null || url.path != "/v1/session"
        ) {
            return GatewaySessionResult.Failure("سرویس نشست فقط با نشانی HTTPS با مسیر /v1/session مجاز است.")
        }
        return withContext(Dispatchers.IO) { performRequest(url, deviceKey, nowMillis) }
    }

    private fun performRequest(url: URL, deviceKey: String, nowMillis: Long): GatewaySessionResult {
        val body = "{}"
        val headers = mapOf(
            "Authorization" to "Bearer $deviceKey",
            "Content-Type" to "application/json; charset=utf-8",
            "Accept" to "application/json"
        )
        return try {
            val (status, payload) = injectedFetch?.invoke(url.toString(), headers, body)
                ?: fetchOverHttp(url, headers, body)
            if (status !in 200..299) {
                val error = runCatching { JSONObject(payload).optString("error") }.getOrNull()
                    .takeIf { !it.isNullOrBlank() } ?: "identity_http_error"
                return GatewaySessionResult.Failure(error, status)
            }
            parseToken(payload, nowMillis)
        } catch (_: Exception) {
            GatewaySessionResult.Failure("دریافت نشست از سرویس هویت ناموفق بود.")
        }
    }

    private fun fetchOverHttp(
        url: URL,
        headers: Map<String, String>,
        body: String
    ): Pair<Int, String> {
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = connectTimeoutMillis
            connection.readTimeout = readTimeoutMillis
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            connection.doOutput = true
            for ((name, value) in headers) connection.setRequestProperty(name, value)
            connection.setFixedLengthStreamingMode(body.toByteArray(Charsets.UTF_8).size)
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            return status to text
        } finally {
            connection.disconnect()
        }
    }

    /** Validates the issued session JWT shape and lifetime before handing it to the gateway client. */
    internal fun parseToken(payload: String, nowMillis: Long): GatewaySessionResult {
        val json = runCatching { JSONObject(payload) }.getOrNull()
            ?: return GatewaySessionResult.Failure("پاسخ سرویس نشست معتبر نیست.")
        val accessToken = json.optString("accessToken").takeIf { it.isNotBlank() }
            ?: return GatewaySessionResult.Failure("توکن نشست در پاسخ نیست.")
        if (accessToken.length > 8_192) return GatewaySessionResult.Failure("توکن نشست غیرعادی طولانی است.")
        val segments = accessToken.split(".")
        if (segments.size != 3 || segments.any { it.isBlank() }) {
            return GatewaySessionResult.Failure("قالب توکن نشست معتبر نیست.")
        }
        val claims = runCatching {
            val decoded = Base64.getUrlDecoder().decode(segments[1])
            JSONObject(String(decoded, Charsets.UTF_8))
        }.getOrNull() ?: return GatewaySessionResult.Failure("بار توکن نشست خوانده نشد.")
        val expSeconds = claims.optLong("exp", -1L)
        val iatSeconds = claims.optLong("iat", -1L)
        if (expSeconds <= 0L || iatSeconds <= 0L || expSeconds <= iatSeconds) {
            return GatewaySessionResult.Failure("زمان‌بندی توکن نشست معتبر نیست.")
        }
        val expiresAtMillis = expSeconds * 1_000L
        if (expiresAtMillis <= nowMillis) return GatewaySessionResult.Failure("توکن نشست دریافت‌شده منقضی است.")
        if (expSeconds - iatSeconds > MAX_SESSION_LIFETIME_SECONDS) {
            return GatewaySessionResult.Failure("طول عمر توکن نشست بیش از سقف مجاز درگاه است.")
        }
        val scope = claims.optString("scope", "")
        if (!scope.split(" ").contains("analysis:write")) {
            return GatewaySessionResult.Failure("توکن نشست مجوز تحلیل ندارد.")
        }
        return GatewaySessionResult.Success(
            GatewaySessionToken(
                accessToken = accessToken,
                expiresAtMillis = expiresAtMillis,
                issuedAtMillis = iatSeconds * 1_000L
            )
        )
    }

    companion object {
        /** The gateway rejects session lifetimes longer than 900 s; fail closed on longer ones. */
        const val MAX_SESSION_LIFETIME_SECONDS = 900L
    }
}
