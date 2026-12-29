package com.goldai.analyst.analysis

import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

/** JVM tests for the identity/session client using an injected fetch (no network). */
class IdentitySessionClientTest {

    private val nowMillis = 1_700_000_000_000L

    private fun jwt(claims: JSONObject, secret: String = "k"): String {
        fun b64(value: String) = Base64.getUrlEncoder().withoutPadding()
            .encodeToString(value.toByteArray(Charsets.UTF_8))
        val header = b64("""{"alg":"HS256","typ":"JWT"}""")
        val payload = b64(claims.toString())
        val signature = b64("signature-not-verified-client-side")
        return "$header.$payload.$signature"
    }

    private fun tokenPayload(
        iatSeconds: Long = nowMillis / 1_000L,
        expSeconds: Long = iatSeconds + 900L,
        scope: String = "analysis:write"
    ) = JSONObject().put("iss", "https://identity.test").put("aud", "padra-gateway")
        .put("sub", "padra-device-session").put("iat", iatSeconds).put("exp", expSeconds)
        .put("scope", scope)

    private fun successBody(token: String, expiresInSeconds: Long = 900) = JSONObject()
        .put("accessToken", token)
        .put("tokenType", "Bearer")
        .put("expiresInSeconds", expiresInSeconds)
        .put("issuedAtMillis", nowMillis)
        .put("scope", "analysis:write")
        .toString()

    private fun fetchReturning(status: Int, body: String) =
        { _: String, _: Map<String, String>, _: String -> status to body }

    @Test
    fun `valid response yields a usable session token`() = runBlocking {
        val token = jwt(tokenPayload())
        val client = IdentitySessionClient(
            endpoint = "https://identity.example/v1/session",
            deviceKeyProvider = { "device-key" },
            injectedFetch = fetchReturning(200, successBody(token))
        )
        val result = client.fetchSessionToken(nowMillis)
        assertTrue(result is GatewaySessionResult.Success)
        val success = result as GatewaySessionResult.Success
        assertEquals(token, success.token.accessToken)
        assertEquals((nowMillis / 1_000L + 900L) * 1_000L, success.token.expiresAtMillis)
        assertTrue(success.token.isValidAt(nowMillis + 60_000))
        assertTrue(!success.token.isValidAt(nowMillis + 1_000_000L))
    }

    @Test
    fun `endpoint must be https with the exact session path`() = runBlocking {
        listOf(
            "http://identity.example/v1/session",
            "https://identity.example/v1/other",
            "https://identity.example/v1/session?x=1",
            "https://user:pass@identity.example/v1/session"
        ).forEach { endpoint ->
            val client = IdentitySessionClient(endpoint, { "device-key" })
            val result = client.fetchSessionToken(nowMillis)
            assertTrue(result is GatewaySessionResult.Failure)
            assertNull((result as GatewaySessionResult.Failure).httpStatus)
        }
    }

    @Test
    fun `missing device key fails closed`() = runBlocking {
        val client = IdentitySessionClient(
            "https://identity.example/v1/session", { null },
            injectedFetch = fetchReturning(200, successBody(jwt(tokenPayload())))
        )
        val result = client.fetchSessionToken(nowMillis)
        assertTrue(result is GatewaySessionResult.Failure)
        assertTrue((result as GatewaySessionResult.Failure).message.contains("کلید دستگاه"))
    }

    @Test
    fun `http errors surface the identity error code`() = runBlocking {
        val client = IdentitySessionClient(
            "https://identity.example/v1/session", { "device-key" },
            injectedFetch = fetchReturning(401, """{"error":"invalid_device_key"}""")
        )
        val result = client.fetchSessionToken(nowMillis)
        assertTrue(result is GatewaySessionResult.Failure)
        val failure = result as GatewaySessionResult.Failure
        assertEquals(401, failure.httpStatus)
        assertEquals("invalid_device_key", failure.message)
    }

    @Test
    fun `expired or over-long or scope-less tokens fail closed`() = runBlocking {
        val expired = jwt(tokenPayload(iatSeconds = nowMillis / 1_000L - 1_000, expSeconds = nowMillis / 1_000L - 10))
        val overLong = jwt(tokenPayload(expSeconds = nowMillis / 1_000L + 2_000))
        val wrongScope = jwt(tokenPayload(scope = "profile:read"))
        listOf(expired, overLong, wrongScope).forEach { token ->
            val client = IdentitySessionClient(
                "https://identity.example/v1/session", { "device-key" },
                injectedFetch = fetchReturning(200, successBody(token))
            )
            val result = client.fetchSessionToken(nowMillis)
            assertTrue(result is GatewaySessionResult.Failure)
        }
    }

    @Test
    fun `malformed json or malformed jwt fails closed`() = runBlocking {
        val notJson = "gateway down"
        val malformed = successBody("not.a-jwt")
        listOf(notJson, malformed).forEach { body ->
            val client = IdentitySessionClient(
                "https://identity.example/v1/session", { "device-key" },
                injectedFetch = fetchReturning(200, body)
            )
            val result = client.fetchSessionToken(nowMillis)
            assertTrue(result is GatewaySessionResult.Failure)
        }
    }
}
