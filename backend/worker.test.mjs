import test from "node:test";
import assert from "node:assert/strict";
import worker from "./worker.ts";

const env = {
  OPENAI_API_KEY: "openai-test-secret",
  GEMINI_API_KEY: "gemini-test-secret",
  PADRA_GATEWAY_TOKEN: "gateway-test-token",
  ALLOWED_ORIGIN: "https://padra.example",
};

function makeInput() {
  return {
    requestId: "fixture-request-1",
    instrument: "XAUUSD",
    timeframe: "M5",
    asOfMillis: 50,
    source: "fixture",
    candles: Array.from({ length: 50 }, (_, i) => ({
      t: i + 1, o: 100, h: 102, l: 99, c: 101, v: 10,
    })),
  };
}

function request(body, headers = {}, url = "https://gateway.example/v1/analyze") {
  return new Request(url, {
    method: "POST",
    headers: { origin: "https://padra.example", "content-type": "application/json", ...headers },
    body,
  });
}

test("rejects analysis without gateway bearer token", async () => {
  const response = await worker.fetch(request(JSON.stringify(makeInput())), env);
  assert.equal(response.status, 401);
  assert.deepEqual(await response.json(), { error: "unauthorized" });
});

test("rejects unapproved browser origin before provider calls", async () => {
  const response = await worker.fetch(
    request(JSON.stringify(makeInput()), { authorization: "Bearer gateway-test-token", origin: "https://evil.example" }),
    env,
  );
  assert.equal(response.status, 403);
});

test("rejects malformed or undersized candle input", async () => {
  const input = makeInput();
  input.candles.pop();
  const response = await worker.fetch(
    request(JSON.stringify(input), { authorization: "Bearer gateway-test-token" }),
    env,
  );
  assert.equal(response.status, 422);
});

test("enforces body limit even without content-length header", async () => {
  const response = await worker.fetch(
    request(JSON.stringify({ note: "x".repeat(260_000) }), { authorization: "Bearer gateway-test-token" }),
    env,
  );
  assert.equal(response.status, 413);
});

test("queries both providers and keeps Gemini key out of URL", async (t) => {
  const originalFetch = globalThis.fetch;
  const calls = [];
  globalThis.fetch = async (url, init) => {
    calls.push({ url: String(url), headers: new Headers(init.headers) });
    if (String(url).includes("api.openai.com")) {
      return Response.json({ choices: [{ message: { content: JSON.stringify({
        bias: "NEUTRAL", confidence: 0.6, evidence: [{ id: "last-close", summary: "Fixture reference only", candleTimeMillis: 50 }], contradictions: [],
        invalidations: [], missingData: [],
      }) } }] });
    }
    return Response.json({ candidates: [{ content: { parts: [{ text: JSON.stringify({
      bias: "NEUTRAL", confidence: 0.6, evidence: [{ id: "last-close", summary: "Fixture reference only", candleTimeMillis: 50 }], contradictions: [],
      invalidations: [], missingData: [],
    }) }] } }] });
  };
  t.after(() => { globalThis.fetch = originalFetch; });

  const response = await worker.fetch(
    request(JSON.stringify(makeInput()), { authorization: "Bearer gateway-test-token" }),
    env,
  );
  assert.equal(response.status, 200);
  assert.equal(calls.length, 2);
  const gemini = calls.find((call) => call.url.includes("generativelanguage.googleapis.com"));
  assert.ok(gemini);
  assert.equal(new URL(gemini.url).searchParams.has("key"), false);
  assert.equal(gemini.headers.get("x-goog-api-key"), "gemini-test-secret");
  const payload = await response.json();
  assert.deepEqual(payload.providers.map((p) => p.provider).sort(), ["GEMINI", "OPENAI"], JSON.stringify(payload.providers));
  assert.equal(payload.contractVersion, 1);
  assert.equal(payload.requestId, "fixture-request-1");
  assert.equal(payload.consensus.bias, "ABSTAIN");
  assert.equal(payload.providers.every((p) => p.requestId === "fixture-request-1"), true);
});

test("rejects impossible RSI input before provider calls", async () => {
  const input = makeInput();
  input.indicators = { rsi14: 140 };
  const response = await worker.fetch(
    request(JSON.stringify(input), { authorization: "Bearer gateway-test-token" }),
    env,
  );
  assert.equal(response.status, 422);
});

test("rejects provider evidence that cites a candle absent from the request", async (t) => {
  const originalFetch = globalThis.fetch;
  globalThis.fetch = async (url) => {
    const assessment = {
      bias: "BULLISH", confidence: 0.9,
      evidence: [{ id: "fake", summary: "fabricated timestamp", candleTimeMillis: 999999 }],
      contradictions: [], invalidations: [], missingData: [],
    };
    if (String(url).includes("api.openai.com")) {
      return Response.json({ choices: [{ message: { content: JSON.stringify(assessment) } }] });
    }
    return Response.json({ candidates: [{ content: { parts: [{ text: JSON.stringify(assessment) }] } }] });
  };
  t.after(() => { globalThis.fetch = originalFetch; });
  const response = await worker.fetch(
    request(JSON.stringify(makeInput()), { authorization: "Bearer gateway-test-token" }),
    env,
  );
  assert.equal(response.status, 200);
  const payload = await response.json();
  assert.deepEqual(payload.providers.map((p) => p.provider).sort(), ["GEMINI", "OPENAI"]);
  assert.equal(payload.providers.every((p) => p.error.includes("evidence")), true);
});


test("returns abstention when only one provider succeeds", async (t) => {
  const originalFetch = globalThis.fetch;
  globalThis.fetch = async (url) => {
    if (String(url).includes("api.openai.com")) return Response.json({ choices: [{ message: { content: JSON.stringify({ bias: "BULLISH", confidence: 0.8, evidence: [{ id: "last-close", summary: "Fixture evidence", candleTimeMillis: 50 }], contradictions: [], invalidations: [], missingData: [] }) } }] });
    return new Response("provider unavailable", { status: 503 });
  };
  t.after(() => { globalThis.fetch = originalFetch; });
  const response = await worker.fetch(request(JSON.stringify(makeInput()), { authorization: "Bearer gateway-test-token" }), env);
  const payload = await response.json();
  assert.equal(response.status, 200);
  assert.equal(payload.consensus.bias, "ABSTAIN");
  assert.equal(payload.consensus.acceptedProviders.length, 1);
  assert.equal(payload.providers.find((p) => p.error)?.provider, "GEMINI");
  assert.equal(payload.providers.find((p) => p.error)?.requestId, "fixture-request-1");
});

test("rejects missing request id before provider calls", async () => {
  const input = makeInput(); delete input.requestId;
  const response = await worker.fetch(request(JSON.stringify(input), { authorization: "Bearer gateway-test-token" }), env);
  assert.equal(response.status, 422);
});


test("backend consensus matches Android neutral-vote and strict-majority rules", async (t) => {
  const originalFetch = globalThis.fetch;
  t.after(() => { globalThis.fetch = originalFetch; });
  const scenarios = [
    { name: "unanimous bullish", openai: "BULLISH", gemini: "BULLISH", expected: "BULLISH", accepted: 2 },
    { name: "bullish versus bearish conflict", openai: "BULLISH", gemini: "BEARISH", expected: "ABSTAIN", accepted: 2 },
    { name: "bullish plus neutral", openai: "BULLISH", gemini: "NEUTRAL", expected: "ABSTAIN", accepted: 2 },
  ];
  for (const scenario of scenarios) {
    globalThis.fetch = async (url) => {
      const bias = String(url).includes("api.openai.com") ? scenario.openai : scenario.gemini;
      const assessment = {
        bias, confidence: 0.99,
        evidence: [{ id: "last-close", summary: "Fixture evidence", candleTimeMillis: 50 }],
        contradictions: [], invalidations: [], missingData: [],
      };
      if (String(url).includes("api.openai.com")) {
        return Response.json({ choices: [{ message: { content: JSON.stringify(assessment) } }] });
      }
      return Response.json({ candidates: [{ content: { parts: [{ text: JSON.stringify(assessment) }] } }] });
    };
    const response = await worker.fetch(
      request(JSON.stringify(makeInput()), { authorization: "Bearer gateway-test-token" }),
      env,
    );
    const payload = await response.json();
    assert.equal(response.status, 200, scenario.name);
    assert.equal(payload.consensus.bias, scenario.expected, scenario.name);
    assert.equal(payload.consensus.acceptedProviders.length, scenario.accepted, scenario.name);
  }
});
