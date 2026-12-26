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


function makeToken(overrides = {}) {
  const encode = (value) => Buffer.from(JSON.stringify(value)).toString("base64url");
  const now = Math.floor(Date.now() / 1_000);
  const header = encode({ alg: "HS256", typ: "JWT" });
  const payload = encode({
    iss: env.PADRA_JWT_ISSUER,
    aud: env.PADRA_JWT_AUDIENCE,
    sub: "user-fixture-1",
    iat: now,
    nbf: now - 1,
    exp: now + 300,
    scope: "analysis:write",
    ...overrides,
  });
  const signature = createHmac("sha256", env.PADRA_JWT_SECRET)
    .update(header + "." + payload).digest("base64url");
  return "Bearer " + header + "." + payload + "." + signature;
}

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

test("rejects analysis without a valid bearer session", async () => {
  const response = await worker.fetch(request(JSON.stringify(makeInput())), env);
  assert.equal(response.status, 401);
  assert.deepEqual(await response.json(), { error: "unauthorized" });
});


test("rejects expired JWT sessions", async () => {
  const response = await worker.fetch(
    request(JSON.stringify(makeInput()), { authorization: makeToken({ exp: Math.floor(Date.now() / 1_000) - 1 }) }),
    env,
  );
  assert.equal(response.status, 401);
});

test("rejects JWT sessions without the analysis scope", async () => {
  const response = await worker.fetch(
    request(JSON.stringify(makeInput()), { authorization: makeToken({ scope: "profile:read" }) }),
    env,
  );
  assert.equal(response.status, 401);
});


test("rejects excessively long-lived JWT sessions", async () => {
  const now = Math.floor(Date.now() / 1_000);
  const response = await worker.fetch(
    request(JSON.stringify(makeInput()), { authorization: makeToken({ iat: now, exp: now + 3_600 }) }),
    env,
  );
  assert.equal(response.status, 401);
});


test("rejects a JWT with an invalid signature", async () => {
  const valid = makeToken();
  const parts = valid.split(".");
  const signature = parts[2];
  parts[2] = (signature.startsWith("a") ? "b" : "a") + signature.slice(1);
  const tampered = parts.join(".");
  const response = await worker.fetch(
    request(JSON.stringify(makeInput()), { authorization: tampered }),
    env,
  );
  assert.equal(response.status, 401);
});

test("rejects a JWT from an untrusted issuer", async () => {
  const response = await worker.fetch(
    request(JSON.stringify(makeInput()), { authorization: makeToken({ iss: "https://untrusted.example" }) }),
    env,
  );
  assert.equal(response.status, 401);
});

test("rejects JWT sessions with the wrong audience", async () => {
  const response = await worker.fetch(
    request(JSON.stringify(makeInput()), { authorization: makeToken({ aud: "other-service" }) }),
    env,
  );
  assert.equal(response.status, 401);
});

test("rejects unapproved browser origin before provider calls", async () => {
  const response = await worker.fetch(
    request(JSON.stringify(makeInput()), { authorization: makeToken(), origin: "https://evil.example" }),
    env,
  );
  assert.equal(response.status, 403);
});

test("rejects malformed or undersized candle input", async () => {
  const input = makeInput();
  input.candles.pop();
  const response = await worker.fetch(
    request(JSON.stringify(input), { authorization: makeToken() }),
    env,
  );
  assert.equal(response.status, 422);
});

test("enforces body limit even without content-length header", async () => {
  const response = await worker.fetch(
    request(JSON.stringify({ note: "x".repeat(260_000) }), { authorization: makeToken() }),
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
    request(JSON.stringify(makeInput()), { authorization: makeToken() }),
    env,
  );
  assert.equal(response.status, 200);
  assert.equal(calls.length, 2);
  const gemini = calls.find((call) => call.url.includes("generativelanguage.googleapis.com"));
  assert.ok(gemini);
  assert.equal(new URL(gemini.url).searchParams.has("key"), false);
  assert.equal(gemini.headers.get("x-goog-api-key"), "gemini-test-secret");
  const payload = await response.json();
  assert.deepEqual(payload.providers.map((p) => p.provider).sort(), ["GEMINI", "OPENAI", "PADRA_LOCAL"], JSON.stringify(payload.providers));
  assert.equal(payload.contractVersion, 1);
  assert.equal(payload.requestId, "fixture-request-1");
  assert.equal(payload.consensus.bias, "ABSTAIN");
  assert.equal(payload.providers.every((p) => p.requestId === "fixture-request-1"), true);
  assert.match(payload.providers.find((p) => p.provider === "PADRA_LOCAL").error, /not configured/);
});


test("queries PADRA-owned model endpoint as a third independent provider", async (t) => {
  const originalFetch = globalThis.fetch;
  const calls = [];
  globalThis.fetch = async (url, init) => {
    calls.push({ url: String(url), headers: new Headers(init.headers), body: JSON.parse(init.body) });
    const assessment = {
      bias: "NEUTRAL", confidence: 0.7,
      evidence: [{ id: "last-close", summary: "PADRA fixture evidence", candleTimeMillis: 50 }],
      contradictions: [], invalidations: [], missingData: [],
    };
    if (String(url).includes("api.openai.com")) {
      return Response.json({ choices: [{ message: { content: JSON.stringify(assessment) } }] });
    }
    if (String(url).includes("generativelanguage.googleapis.com")) {
      return Response.json({ candidates: [{ content: { parts: [{ text: JSON.stringify(assessment) }] } }] });
    }
    return Response.json({ modelVersion: "padra-gold-v1-test", assessment });
  };
  t.after(() => { globalThis.fetch = originalFetch; });
  const configured = { ...env, PADRA_AI_ENDPOINT: "https://ai.padra.test/v1/analyze",
    PADRA_AI_API_KEY: "padra-test-secret", PADRA_AI_MODEL: "padra-gold-v1-test" };
  const response = await worker.fetch(
    request(JSON.stringify(makeInput()), { authorization: makeToken() }), configured,
  );
  const payload = await response.json();
  assert.equal(response.status, 200);
  assert.deepEqual(payload.providers.map((p) => p.provider).sort(), ["GEMINI", "OPENAI", "PADRA_LOCAL"]);
  const padra = calls.find((call) => call.url === configured.PADRA_AI_ENDPOINT);
  assert.ok(padra);
  assert.equal(padra.headers.get("authorization"), "Bearer padra-test-secret");
  assert.equal(padra.body.model, "padra-gold-v1-test");
  assert.equal(padra.body.task, "GOLD_MARKET_EVIDENCE_REVIEW");
});

test("rejects impossible RSI input before provider calls", async () => {
  const input = makeInput();
  input.indicators = { rsi14: 140 };
  const response = await worker.fetch(
    request(JSON.stringify(input), { authorization: makeToken() }),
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
    request(JSON.stringify(makeInput()), { authorization: makeToken() }),
    env,
  );
  assert.equal(response.status, 200);
  const payload = await response.json();
  assert.deepEqual(payload.providers.map((p) => p.provider).sort(), ["GEMINI", "OPENAI", "PADRA_LOCAL"]);
  assert.equal(payload.providers.filter((p) => p.error?.includes("evidence")).length, 2);
  assert.match(payload.providers.find((p) => p.provider === "PADRA_LOCAL").error, /not configured/);
});


test("returns abstention when only one provider succeeds", async (t) => {
  const originalFetch = globalThis.fetch;
  globalThis.fetch = async (url) => {
    if (String(url).includes("api.openai.com")) return Response.json({ choices: [{ message: { content: JSON.stringify({ bias: "BULLISH", confidence: 0.8, evidence: [{ id: "last-close", summary: "Fixture evidence", candleTimeMillis: 50 }], contradictions: [], invalidations: [], missingData: [] }) } }] });
    return new Response("provider unavailable", { status: 503 });
  };
  t.after(() => { globalThis.fetch = originalFetch; });
  const response = await worker.fetch(request(JSON.stringify(makeInput()), { authorization: makeToken() }), env);
  const payload = await response.json();
  assert.equal(response.status, 200);
  assert.equal(payload.consensus.bias, "ABSTAIN");
  assert.equal(payload.consensus.acceptedProviders.length, 1);
  assert.equal(payload.providers.find((p) => p.error)?.provider, "GEMINI");
  assert.equal(payload.providers.find((p) => p.error)?.requestId, "fixture-request-1");
});

test("rejects missing request id before provider calls", async () => {
  const input = makeInput(); delete input.requestId;
  const response = await worker.fetch(request(JSON.stringify(input), { authorization: makeToken() }), env);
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
      request(JSON.stringify(makeInput()), { authorization: makeToken() }),
      env,
    );
    const payload = await response.json();
    assert.equal(response.status, 200, scenario.name);
    assert.equal(payload.consensus.bias, scenario.expected, scenario.name);
    assert.equal(payload.consensus.acceptedProviders.length, scenario.accepted, scenario.name);
  }
});


test("readiness endpoint reports missing integrations without leaking credentials", async () => {
  const response = await worker.fetch(new Request("https://gateway.example/health/ready"), env);
  const payload = await response.json();
  assert.equal(response.status, 200);
  assert.equal(payload.ready, true);
  assert.equal(payload.status, "ready");
  assert.equal(payload.checks.padraModelConfigured, false);
  assert.equal(JSON.stringify(payload).includes("test-secret"), false);
});

test("readiness endpoint fails closed when identity or provider configuration is missing", async () => {
  const incomplete = { ...env, PADRA_JWT_SECRET: "short", GEMINI_API_KEY: "" };
  const response = await worker.fetch(new Request("https://gateway.example/health/ready"), incomplete);
  const payload = await response.json();
  assert.equal(response.status, 503);
  assert.equal(payload.ready, false);
  assert.equal(payload.checks.jwtVerifierConfigured, false);
  assert.equal(payload.checks.geminiConfigured, false);
});

test("native clients without an Origin header are accepted (CORS is browser-only)", async () => {
  const rawRequest = new Request("https://gateway.example/v1/analyze", {
    method: "POST",
    headers: { "content-type": "application/json", authorization: makeToken() },
    body: JSON.stringify(makeInput()),
  });
  const response = await worker.fetch(rawRequest, env);
  assert.equal(response.status, 200);
});

test("browser origins other than ALLOWED_ORIGIN stay blocked", async () => {
  const response = await worker.fetch(
    request(JSON.stringify(makeInput()), { origin: "https://evil.example", authorization: makeToken() }),
    env,
  );
  assert.equal(response.status, 403);
  assert.equal((await response.json()).error, "origin_not_allowed");
});
