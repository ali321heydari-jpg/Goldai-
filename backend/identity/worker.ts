/**
 * PADRA identity/session issuer (the "separately operated identity provider"
 * documented in backend/DEPLOYMENT.md). The AI gateway worker never issues
 * tokens; this worker is the issuer. It holds NO vendor (OpenAI/Gemini) keys —
 * only the session signing secret (whose VALUE is shared with the gateway via
 * each worker's own secret store) and a long-lived device credential the user
 * configures once in the app settings. The device key can be rotated at any
 * time to revoke app access.
 *
 * Contract:
 *   POST /v1/session   header: Authorization: Bearer <device key>
 *     -> 200 { accessToken, tokenType: "Bearer", expiresInSeconds, issuedAtMillis, scope }
 *   GET /health        -> 200 { status: "ok" }
 *
 * Issued session JWTs are HS256, lifetime <= 900 s, scope "analysis:write",
 * iss/aud matching the gateway configuration — exactly what the gateway's
 * verifySessionAuthorization accepts.
 */

export interface Env {
  PADRA_DEVICE_KEY: string;
  PADRA_JWT_SECRET: string;
  PADRA_JWT_ISSUER: string;
  PADRA_JWT_AUDIENCE: string;
  SESSION_TTL_SECONDS?: string;
}

const MAX_SESSION_TTL_SECONDS = 900;
const MIN_SESSION_TTL_SECONDS = 60;
const MIN_DEVICE_KEY_BYTES = 16;
const MIN_JWT_SECRET_BYTES = 32;
/** Sliding-window per-IP rate limit (per isolate; defense in depth, not the only control). */
const RATE_LIMIT_MAX = 10;
const RATE_LIMIT_WINDOW_MILLIS = 60_000;

const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), {
    status,
    headers: {
      "content-type": "application/json; charset=utf-8",
      "cache-control": "no-store",
    },
  });

function base64UrlEncode(bytes: Uint8Array): string {
  let binary = "";
  for (let i = 0; i < bytes.length; i += 1) binary += String.fromCharCode(bytes[i]);
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

function utf8(value: string): Uint8Array {
  return new TextEncoder().encode(value);
}

/** Length-independent constant-time byte comparison (no early exit on content mismatch). */
function constantTimeEquals(a: Uint8Array, b: Uint8Array): boolean {
  if (a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i += 1) diff |= a[i] ^ b[i];
  return diff === 0;
}

async function signHs256(data: string, secret: string): Promise<string> {
  const key = await crypto.subtle.importKey(
    "raw", utf8(secret), { name: "HMAC", hash: "SHA-256" }, false, ["sign"],
  );
  const signature = await crypto.subtle.sign("HMAC", key, utf8(data));
  return base64UrlEncode(new Uint8Array(signature));
}

const rateBuckets = new Map<string, number[]>();

function rateLimited(clientIp: string, nowMillis: number): boolean {
  const windowStart = nowMillis - RATE_LIMIT_WINDOW_MILLIS;
  const hits = (rateBuckets.get(clientIp) || []).filter((t) => t >= windowStart);
  hits.push(nowMillis);
  rateBuckets.set(clientIp, hits);
  if (rateBuckets.size > 10_000) {
    for (const [ip, times] of rateBuckets) {
      if (times.every((t) => t < windowStart)) rateBuckets.delete(ip);
    }
  }
  return hits.length > RATE_LIMIT_MAX;
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    const url = new URL(request.url);
    if (url.pathname === "/health" && request.method === "GET") {
      return json({ status: "ok" });
    }
    if (url.pathname !== "/v1/session" || request.method !== "POST") {
      return json({ error: "not_found" }, 404);
    }
    const nowMillis = Date.now();
    const clientIp = request.headers.get("cf-connecting-ip") || "unknown";
    if (rateLimited(clientIp, nowMillis)) return json({ error: "too_many_requests" }, 429);

    const configuredKey = env.PADRA_DEVICE_KEY || "";
    const jwtSecret = env.PADRA_JWT_SECRET || "";
    if (
      !configuredKey || utf8(configuredKey).length < MIN_DEVICE_KEY_BYTES ||
      !jwtSecret || utf8(jwtSecret).length < MIN_JWT_SECRET_BYTES ||
      !env.PADRA_JWT_ISSUER || !env.PADRA_JWT_AUDIENCE
    ) {
      return json({ error: "identity_not_configured" }, 503);
    }

    const authorization = request.headers.get("authorization") || "";
    const suppliedKey = authorization.startsWith("Bearer ") ? authorization.slice(7) : "";
    const keyMatches =
      suppliedKey.length > 0 && suppliedKey.length <= 4_096 &&
      constantTimeEquals(utf8(suppliedKey), utf8(configuredKey));
    if (!keyMatches) return json({ error: "invalid_device_key" }, 401);

    const requestedTtl = Number(env.SESSION_TTL_SECONDS || MAX_SESSION_TTL_SECONDS);
    const ttlSeconds = Math.floor(
      Math.min(Math.max(Number.isFinite(requestedTtl) ? requestedTtl : MAX_SESSION_TTL_SECONDS,
        MIN_SESSION_TTL_SECONDS), MAX_SESSION_TTL_SECONDS),
    );
    const issuedAtSeconds = Math.floor(nowMillis / 1_000);
    const expiresAtSeconds = issuedAtSeconds + ttlSeconds;
    const header = base64UrlEncode(utf8(JSON.stringify({ alg: "HS256", typ: "JWT" })));
    const payload = base64UrlEncode(utf8(JSON.stringify({
      iss: env.PADRA_JWT_ISSUER,
      aud: env.PADRA_JWT_AUDIENCE,
      sub: "padra-device-session",
      iat: issuedAtSeconds,
      exp: expiresAtSeconds,
      scope: "analysis:write",
    })));
    const signature = await signHs256(`${header}.${payload}`, jwtSecret);

    return json({
      accessToken: `${header}.${payload}.${signature}`,
      tokenType: "Bearer",
      expiresInSeconds: ttlSeconds,
      issuedAtMillis: nowMillis,
      scope: "analysis:write",
    });
  },
};
