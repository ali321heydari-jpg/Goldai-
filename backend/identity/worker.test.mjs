import test from "node:test";
import assert from "node:assert/strict";
import { createHmac, createVerify } from "node:crypto";
import worker from "./worker.ts";

const env = {
  PADRA_DEVICE_KEY: "padra-device-key-fixture-0123456789abcdef",
  PADRA_JWT_SECRET: "padra-test-jwt-secret-at-least-32-bytes-long",
  PADRA_JWT_ISSUER: "https://identity.padra.test",
  PADRA_JWT_AUDIENCE: "padra-ai-gateway",
};

function sessionRequest(headers = {}, url = "https://identity.example/v1/session") {
  return new Request(url, { method: "POST", headers });
}

function decodeSegment(segment) {
  return JSON.parse(Buffer.from(segment, "base64url").toString("utf8"));
}

test("health endpoint responds ok", async () => {
  const response = await worker.fetch(new Request("https://identity.example/health"), env);
  assert.equal(response.status, 200);
  assert.equal((await response.json()).status, "ok");
});

test("unknown route or method is rejected", async () => {
  const wrongPath = await worker.fetch(
    new Request("https://identity.example/v1/other", { method: "POST" }), env);
  assert.equal(wrongPath.status, 404);
  const wrongMethod = await worker.fetch(
    new Request("https://identity.example/v1/session", { method: "GET" }), env);
  assert.equal(wrongMethod.status, 404);
});

test("unconfigured identity service fails closed", async () => {
  const response = await worker.fetch(sessionRequest(), {
    PADRA_DEVICE_KEY: "", PADRA_JWT_SECRET: "", PADRA_JWT_ISSUER: "", PADRA_JWT_AUDIENCE: "",
  });
  assert.equal(response.status, 503);
  assert.equal((await response.json()).error, "identity_not_configured");
});

test("wrong device key is rejected with 401", async () => {
  const response = await worker.fetch(
    sessionRequest({ authorization: "Bearer definitely-not-the-key-123456" }), env);
  assert.equal(response.status, 401);
  assert.equal((await response.json()).error, "invalid_device_key");
});

test("missing authorization header is rejected with 401", async () => {
  const response = await worker.fetch(sessionRequest({}), env);
  assert.equal(response.status, 401);
});

test("valid device key issues a gateway-compatible HS256 session JWT", async () => {
  const response = await worker.fetch(
    sessionRequest({ authorization: `Bearer ${env.PADRA_DEVICE_KEY}`, "cf-connecting-ip": "203.0.113.9" }), env);
  assert.equal(response.status, 200);
  const body = await response.json();
  assert.equal(body.tokenType, "Bearer");
  assert.equal(body.scope, "analysis:write");
  assert.ok(body.expiresInSeconds <= 900 && body.expiresInSeconds >= 60);

  const [header, payload, signature] = body.accessToken.split(".");
  assert.equal(header.split(".").length, 1);
  const headerClaims = decodeSegment(header);
  const claims = decodeSegment(payload);
  assert.equal(headerClaims.alg, "HS256");
  assert.equal(headerClaims.typ, "JWT");
  assert.equal(claims.iss, env.PADRA_JWT_ISSUER);
  assert.equal(claims.aud, env.PADRA_JWT_AUDIENCE);
  assert.equal(claims.sub, "padra-device-session");
  assert.equal(claims.scope, "analysis:write");
  assert.ok(claims.exp - claims.iat <= 900);
  assert.ok(Math.abs(claims.iat * 1000 - body.issuedAtMillis) < 2_000);

  const expected = createHmac("sha256", env.PADRA_JWT_SECRET)
    .update(`${header}.${payload}`).digest("base64url");
  assert.equal(signature, expected);
});

test("issued token verifies against the gateway's acceptance rules", async () => {
  const response = await worker.fetch(
    sessionRequest({ authorization: `Bearer ${env.PADRA_DEVICE_KEY}`, "cf-connecting-ip": "203.0.113.10" }), env);
  const { accessToken } = await response.json();
  const [header, payload, signature] = accessToken.split(".");
  const claims = decodeSegment(payload);
  const nowSeconds = Math.floor(Date.now() / 1_000);
  // Mirror backend/worker.ts verifySessionAuthorization requirements:
  assert.equal(decodeSegment(header).alg, "HS256");
  assert.ok(claims.exp > nowSeconds);
  assert.ok(claims.exp - claims.iat <= 900);
  assert.ok(claims.scope.split(" ").includes("analysis:write"));
  assert.ok(claims.sub.length > 0);
});

test("session lifetime honors the configured TTL but never exceeds 900 s", async () => {
  const response = await worker.fetch(
    sessionRequest({ authorization: `Bearer ${env.PADRA_DEVICE_KEY}`, "cf-connecting-ip": "203.0.113.11" }),
    { ...env, SESSION_TTL_SECONDS: "120" });
  const claims = decodeSegment((await response.json()).accessToken.split(".")[1]);
  assert.equal(claims.exp - claims.iat, 120);
});

test("per-IP rate limit blocks the 11th session request inside one minute", async () => {
  const ip = "198.51.100.77";
  let last;
  for (let i = 0; i < 11; i += 1) {
    last = await worker.fetch(
      sessionRequest({ authorization: `Bearer ${env.PADRA_DEVICE_KEY}`, "cf-connecting-ip": ip }), env);
  }
  assert.equal(last.status, 429);
  assert.equal((await last.json()).error, "too_many_requests");
});
