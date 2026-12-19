import test from "node:test";
import assert from "node:assert/strict";
import worker from "./worker.ts";

const env = {
  OPENAI_API_KEY: "openai-test-secret",
  GEMINI_API_KEY: "gemini-test-secret",
  PADRA_GATEWAY_TOKEN: "gateway-test-token",
  ALLOWED_ORIGIN: "https://padra.example",
};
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
  const response = await worker.fetch(request(JSON.stringify({ imageBase64: png, mimeType: "image/png" })), env);
  assert.equal(response.status, 401);
});

test("rejects mismatched image MIME before calling either provider", async (t) => {
  const originalFetch = globalThis.fetch;
  let calls = 0;
  globalThis.fetch = async () => { calls++; return Response.json({}); };
  t.after(() => { globalThis.fetch = originalFetch; });
  const response = await worker.fetch(request(JSON.stringify({ imageBase64: png, mimeType: "image/jpeg" }), {
    authorization: "Bearer gateway-test-token",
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
    imageBase64: png, mimeType: "image/png", instrument: "XAUUSD", timeframe: "M5", note: "test",
  }), { authorization: "Bearer gateway-test-token" }), env);
  assert.equal(response.status, 200);
  assert.equal(calls.length, 2);
  assert.equal(calls.every((c) => c.headers.get("x-goog-api-key") === "gemini-test-secret" ||
    c.headers.get("authorization") === "Bearer openai-test-secret"), true);
  assert.equal(calls.some((c) => JSON.stringify(c.body).includes("data:image/png;base64,")), true);
  assert.equal(calls.some((c) => JSON.stringify(c.body).includes("inlineData")), true);
  const payload = await response.json();
  assert.deepEqual(payload.providers.map((p) => p.provider).sort(), ["GEMINI", "OPENAI"]);
  assert.equal(payload.providers.every((p) => p.assessment.trend === "UNCLEAR"), true);
});
