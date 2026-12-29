import test from "node:test";
import assert from "node:assert/strict";
import { createHmac } from "node:crypto";
import worker from "./worker.ts";

const env = {
  OPENAI_API_KEY: "openai-test-secret",
  GEMINI_API_KEY: "gemini-test-secret",
  PADRA_JWT_SECRET: "padra-test-jwt-secret-at-least-32-bytes-long",
  PADRA_JWT_ISSUER: "https://identity.padra.test",
  PADRA_JWT_AUDIENCE: "padra-ai-gateway",
  ALLOWED_ORIGIN: "https://padra.example",
};

function makeToken() {
  const encode = (value) => Buffer.from(JSON.stringify(value)).toString("base64url");
  const now = Math.floor(Date.now() / 1_000);
  const header = encode({ alg: "HS256", typ: "JWT" });
  const payload = encode({
    iss: env.PADRA_JWT_ISSUER, aud: env.PADRA_JWT_AUDIENCE,
    sub: "image-user-fixture", iat: now, nbf: now - 1, exp: now + 300,
    scope: "analysis:write",
  });
  const signature = createHmac("sha256", env.PADRA_JWT_SECRET)
    .update(header + "." + payload).digest("base64url");
  return "Bearer " + header + "." + payload + "." + signature;
}

const png = "iVBORw0KGgoAAAANSUhEUg==";
const assessment = {
  instrumentGuess: "XAUUSD", timeframeGuess: "M5", visiblePriceText: null, trend: "UNCLEAR",
  observations: ["Fixture visual observation"], possibleLevels: [],
  uncertainties: ["Fixture image is minimal"], missingContext: ["No live quote"],
};
function request(body, headers = {}) {
  return new Request("https://gateway.example/v1/analyze-image", {
    method: "POST",
    headers: { origin: "https://padra.example", "content-type": "application/json", ...headers },
    body,
  });
}

test("rejects image route without bearer authentication", async () => {
  const response = await worker.fetch(request(JSON.stringify({ requestId: "image-test-1", imageBase64: png, mimeType: "image/png" })), env);
  assert.equal(response.status, 401);
});

test("rejects mismatched image MIME before calling either provider", async (t) => {
  const originalFetch = globalThis.fetch;
  let calls = 0;
  globalThis.fetch = async () => { calls++; return Response.json({}); };
  t.after(() => { globalThis.fetch = originalFetch; });
  const response = await worker.fetch(request(JSON.stringify({ requestId: "image-test-2", imageBase64: png, mimeType: "image/jpeg" }), {
    authorization: makeToken(),
  }), env);
  assert.equal(response.status, 422);
  assert.equal(calls, 0);
});

test("sends a validated screenshot to both vision providers and validates their JSON", async (t) => {
  const originalFetch = globalThis.fetch;
  const calls = [];
  globalThis.fetch = async (url, init) => {
    calls.push({ url: String(url), headers: new Headers(init.headers), body: JSON.parse(init.body) });
    if (String(url).includes("api.openai.com")) {
      return Response.json({ choices: [{ message: { content: JSON.stringify(assessment) } }] });
    }
    return Response.json({ candidates: [{ content: { parts: [{ text: JSON.stringify(assessment) }] } }] });
  };
  t.after(() => { globalThis.fetch = originalFetch; });
  const response = await worker.fetch(request(JSON.stringify({
    requestId: "image-test-3", imageBase64: png, mimeType: "image/png", instrument: "XAUUSD", timeframe: "M5", note: "test",
  }), { authorization: makeToken() }), env);
  assert.equal(response.status, 200);
  assert.equal(calls.length, 2);
  assert.equal(calls.every((c) => c.headers.get("x-goog-api-key") === "gemini-test-secret" ||
    c.headers.get("authorization") === "Bearer openai-test-secret"), true);
  assert.equal(calls.some((c) => JSON.stringify(c.body).includes("data:image/png;base64,")), true);
  assert.equal(calls.some((c) => JSON.stringify(c.body).includes("inlineData")), true);
  const payload = await response.json();
  assert.equal(payload.contractVersion, 1);
  assert.equal(payload.requestId, "image-test-3");
  assert.equal(Number.isSafeInteger(payload.generatedAtMillis), true);
  assert.deepEqual(payload.providers.map((p) => p.provider).sort(), ["GEMINI", "OPENAI"]);
  assert.equal(payload.providers.every((p) => p.requestId === "image-test-3" &&
    p.modelVersion && Number.isSafeInteger(p.generatedAtMillis) && p.assessment.trend === "UNCLEAR"), true);
});
