import { validateImageAnalysisInput } from "./image-input.ts";

export interface Env {
  OPENAI_API_KEY: string;
  GEMINI_API_KEY: string;
  PADRA_JWT_SECRET: string;
  PADRA_JWT_ISSUER: string;
  PADRA_JWT_AUDIENCE: string;
  ALLOWED_ORIGIN?: string;
  OPENAI_MODEL?: string;
  GEMINI_MODEL?: string;
  PADRA_AI_ENDPOINT?: string;
  PADRA_AI_API_KEY?: string;
  PADRA_AI_MODEL?: string;
}

type AnalysisInput = {
  requestId: string;
  instrument: "XAUUSD" | "GOLD18_IR" | "MELTED_GOLD_IR";
  timeframe: "M1" | "M5" | "M10" | "M15" | "M30" | "H1" | "H2";
  asOfMillis: number;
  source: string;
  candles: Array<{ t: number; o: number; h: number; l: number; c: number; v?: number }>;
  indicators?: { ema20?: number; ema50?: number; rsi14?: number; atr14?: number };
  note?: string;
};

const json = (body: unknown, status = 200, extraHeaders?: Headers) => {
  const headers = new Headers(extraHeaders);
  headers.set("content-type", "application/json; charset=utf-8");
  headers.set("cache-control", "no-store");
  return new Response(JSON.stringify(body), { status, headers });
};

function validInput(x: any): x is AnalysisInput {
  if (!x || typeof x.requestId !== "string" || !x.requestId.trim() || x.requestId.length > 128 || !["XAUUSD", "GOLD18_IR", "MELTED_GOLD_IR"].includes(x.instrument)) return false;
  if (!["M1", "M5", "M10", "M15", "M30", "H1", "H2"].includes(x.timeframe)) return false;
  if (!Number.isSafeInteger(x.asOfMillis) || x.asOfMillis <= 0) return false;
  if (typeof x.source !== "string" || !x.source.trim() || Array.isArray(x.candles) === false) return false;
  if (x.candles.length < 50 || x.candles.length > 500) return false;
  let previous = -1;
  for (const c of x.candles) {
    if (!c || !Number.isSafeInteger(c.t) || c.t <= previous) return false;
    previous = c.t;
    const values = [c.o, c.h, c.l, c.c];
    if (!values.every((v) => typeof v === "number" && Number.isFinite(v) && v > 0)) return false;
    if (c.h < Math.max(c.o, c.c, c.l) || c.l > Math.min(c.o, c.c, c.h)) return false;
    if (c.v !== undefined && (!Number.isFinite(c.v) || c.v < 0)) return false;
  }
  if (previous > x.asOfMillis) return false;
  if (x.source.length > 160) return false;
  if (x.note !== undefined && (typeof x.note !== "string" || x.note.length > 2_000)) return false;
  if (x.indicators !== undefined) {
    if (!x.indicators || typeof x.indicators !== "object") return false;
    const entries = Object.entries(x.indicators);
    if (entries.some(([key, value]) =>
      !["ema20", "ema50", "rsi14", "atr14"].includes(key) ||
      typeof value !== "number" || !Number.isFinite(value) || value <= 0
    )) return false;
    if (x.indicators.rsi14 !== undefined && x.indicators.rsi14 > 100) return false;
  }
  return true;
}

function validateAssessment(raw: any, input: AnalysisInput) {
  const biases = ["BULLISH", "BEARISH", "NEUTRAL", "ABSTAIN"];
  if (!raw || typeof raw !== "object" || !biases.includes(raw.bias)) throw new Error("Provider returned an invalid bias.");
  if (typeof raw.confidence !== "number" || !Number.isFinite(raw.confidence) || raw.confidence < 0 || raw.confidence > 1) {
    throw new Error("Provider returned invalid confidence.");
  }
  if (!Array.isArray(raw.evidence) || !Array.isArray(raw.contradictions) ||
      !Array.isArray(raw.invalidations) || !Array.isArray(raw.missingData)) throw new Error("Provider returned an invalid evidence schema.");
  const allowedTimes = new Set(input.candles.map((c) => c.t));
  for (const item of raw.evidence) {
    if (!item || typeof item.id !== "string" || !item.id.trim() || typeof item.summary !== "string" ||
        !item.summary.trim() || !Number.isSafeInteger(item.candleTimeMillis) || !allowedTimes.has(item.candleTimeMillis)) {
      throw new Error("Provider evidence does not reference a supplied candle.");
    }
  }
  if (raw.bias !== "ABSTAIN" && raw.evidence.length === 0) throw new Error("Directional provider opinion has no evidence reference.");
  for (const key of ["contradictions", "invalidations", "missingData"]) {
    if (raw[key].some((value: unknown) => typeof value !== "string" || value.length > 500)) throw new Error("Provider returned invalid text fields.");
  }
  return { bias: raw.bias, confidence: raw.confidence, evidence: raw.evidence,
    contradictions: raw.contradictions, invalidations: raw.invalidations, missingData: raw.missingData };
}


function decodeBase64Url(value: string): Uint8Array {
  const normalized = value.replace(/-/g, "+").replace(/_/g, "/");
  const padded = normalized + "=".repeat((4 - normalized.length % 4) % 4);
  return Uint8Array.from(atob(padded), (char) => char.charCodeAt(0));
}

async function verifySessionAuthorization(request: Request, env: Env): Promise<boolean> {
  const authorization = request.headers.get("authorization") || "";
  const token = authorization.startsWith("Bearer ") ? authorization.slice(7) : "";
  if (!token || token.length > 8_192 || !env.PADRA_JWT_SECRET ||
      new TextEncoder().encode(env.PADRA_JWT_SECRET).byteLength < 32 ||
      !env.PADRA_JWT_ISSUER || !env.PADRA_JWT_AUDIENCE) return false;

  const parts = token.split(".");
  if (parts.length !== 3) return false;
  try {
    const header = JSON.parse(new TextDecoder().decode(decodeBase64Url(parts[0])));
    const claims = JSON.parse(new TextDecoder().decode(decodeBase64Url(parts[1])));
    if (header.alg !== "HS256" || header.typ !== "JWT") return false;
    const key = await crypto.subtle.importKey(
      "raw", new TextEncoder().encode(env.PADRA_JWT_SECRET),
      { name: "HMAC", hash: "SHA-256" }, false, ["verify"]
    );
    const signed = new TextEncoder().encode(parts[0] + "." + parts[1]);
    const validSignature = await crypto.subtle.verify(
      "HMAC", key, decodeBase64Url(parts[2]), signed
    );
    if (!validSignature) return false;

    const nowSeconds = Math.floor(Date.now() / 1_000);
    const audience = claims.aud;
    const audienceMatches = audience === env.PADRA_JWT_AUDIENCE ||
      (Array.isArray(audience) && audience.includes(env.PADRA_JWT_AUDIENCE));
    const scopes = typeof claims.scope === "string" ? claims.scope.split(/\s+/) :
      Array.isArray(claims.scopes) ? claims.scopes : [];
    return validSignature &&
      claims.iss === env.PADRA_JWT_ISSUER &&
      audienceMatches &&
      typeof claims.sub === "string" && claims.sub.trim().length > 0 &&
      Number.isSafeInteger(claims.iat) && claims.iat <= nowSeconds + 60 &&
      Number.isSafeInteger(claims.exp) && claims.exp > nowSeconds &&
      claims.exp > claims.iat && claims.exp - claims.iat <= 900 &&
      (claims.nbf === undefined || (Number.isSafeInteger(claims.nbf) && claims.nbf <= nowSeconds)) &&
      scopes.includes("analysis:write");
  } catch {
    return false;
  }
}

const systemPrompt = `You are a cautious market-research assistant, not an execution agent.
Analyze only supplied closed-candle data. Never invent prices, news, volume, indicators or timestamps.
Return JSON: bias (BULLISH|BEARISH|NEUTRAL|ABSTAIN), confidence (0..1),
evidence (array of {id, summary, candleTimeMillis}), contradictions, invalidations, missingData.
A directional bias is not an entry signal. If data is insufficient, stale, contradictory or ambiguous,
choose ABSTAIN. Do not output an entry, stop loss or take profit unless validated levels and a tested strategy are supplied.
Clearly distinguish calculated facts from interpretation.`;

const imagePrompt = `Inspect this user-provided financial chart screenshot as visual evidence only.
Return JSON with keys: instrumentGuess, timeframeGuess, visiblePriceText, trend (UP|DOWN|RANGE|UNCLEAR),
observations (array of short strings), possibleLevels (array of {label, priceText, confidence}),
uncertainties (array of strings), missingContext (array of strings).
Do not invent unreadable numbers. Use null for unknown guesses and empty arrays when not visible.
Do not issue BUY/SELL instructions, entries, stop-loss or take-profit. State that screenshot interpretation
cannot verify live prices, candle finality, volume-at-price or macro/news context.`;

function validateImageAssessment(raw: any) {
  if (!raw || typeof raw !== "object" ||
      ![null, "XAUUSD", "GOLD18_IR", "MELTED_GOLD_IR", "UNKNOWN"].includes(raw.instrumentGuess) ||
      ![null, "M1", "M5", "M10", "M15", "M30", "H1", "H2", "UNKNOWN"].includes(raw.timeframeGuess) ||
      ![ "UP", "DOWN", "RANGE", "UNCLEAR" ].includes(raw.trend) ||
      (raw.visiblePriceText !== null && typeof raw.visiblePriceText !== "string") ||
      !Array.isArray(raw.observations) || !Array.isArray(raw.possibleLevels) ||
      !Array.isArray(raw.uncertainties) || !Array.isArray(raw.missingContext)) throw new Error("Invalid image assessment schema.");
  for (const key of ["observations", "uncertainties", "missingContext"]) {
    if (raw[key].length > 30 || raw[key].some((v: unknown) => typeof v !== "string" || v.length > 500)) {
      throw new Error("Invalid image assessment text.");
    }
  }
  if (raw.possibleLevels.length > 20 || raw.possibleLevels.some((v: any) =>
    !v || typeof v.label !== "string" || v.label.length > 100 ||
    (v.priceText !== null && typeof v.priceText !== "string") ||
    typeof v.confidence !== "number" || !Number.isFinite(v.confidence) || v.confidence < 0 || v.confidence > 1
  )) throw new Error("Invalid image level schema.");
  return raw;
}

async function askOpenAI(env: Env, input: AnalysisInput) {
  const response = await fetch("https://api.openai.com/v1/chat/completions", {
    method: "POST",
    headers: { authorization: `Bearer ${env.OPENAI_API_KEY}`, "content-type": "application/json" },
    body: JSON.stringify({ model: env.OPENAI_MODEL || "gpt-4o-mini", temperature: 0.1,
      response_format: { type: "json_object" },
      messages: [{ role: "system", content: systemPrompt }, { role: "user", content: JSON.stringify(input) }] }),
  });
  if (!response.ok) throw new Error(`OpenAI provider HTTP ${response.status}`);
  const body: any = await response.json();
  const content = body.choices?.[0]?.message?.content;
  if (typeof content !== "string") throw new Error("OpenAI returned no structured content");
  return { provider: "OPENAI", modelVersion: env.OPENAI_MODEL || "gpt-4o-mini", assessment: validateAssessment(JSON.parse(content), input) };
}

async function askGemini(env: Env, input: AnalysisInput) {
  const model = env.GEMINI_MODEL || "gemini-2.0-flash";
  const response = await fetch(`https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent`, {
    method: "POST", headers: { "content-type": "application/json", "x-goog-api-key": env.GEMINI_API_KEY },
    body: JSON.stringify({ systemInstruction: { parts: [{ text: systemPrompt }] },
      contents: [{ role: "user", parts: [{ text: JSON.stringify(input) }] }],
      generationConfig: { temperature: 0.1, responseMimeType: "application/json" } }),
  });
  if (!response.ok) throw new Error(`Gemini provider HTTP ${response.status}`);
  const body: any = await response.json();
  const content = body.candidates?.[0]?.content?.parts?.map((p: any) => p.text || "").join("");
  if (!content) throw new Error("Gemini returned no structured content");
  return { provider: "GEMINI", modelVersion: model, assessment: validateAssessment(JSON.parse(content), input) };
}

async function askOpenAIImage(env: Env, input: any) {
  const dataUrl = `data:${input.mimeType};base64,${input.imageBase64}`;
  const response = await fetch("https://api.openai.com/v1/chat/completions", {
    method: "POST", headers: { authorization: `Bearer ${env.OPENAI_API_KEY}`, "content-type": "application/json" },
    body: JSON.stringify({ model: env.OPENAI_MODEL || "gpt-4o-mini", temperature: 0.1,
      response_format: { type: "json_object" }, messages: [
        { role: "system", content: imagePrompt },
        { role: "user", content: [
          { type: "text", text: JSON.stringify({ instrument: input.instrument, timeframe: input.timeframe, note: input.note }) },
          { type: "image_url", image_url: { url: dataUrl, detail: "high" } },
        ] },
      ] }),
  });
  if (!response.ok) throw new Error(`OpenAI image provider HTTP ${response.status}`);
  const body: any = await response.json();
  const content = body.choices?.[0]?.message?.content;
  if (typeof content !== "string") throw new Error("OpenAI returned no image assessment");
  return { provider: "OPENAI", modelVersion: env.OPENAI_MODEL || "gpt-4o-mini", assessment: validateImageAssessment(JSON.parse(content)) };
}

async function askGeminiImage(env: Env, input: any, bytes: Uint8Array) {
  const model = env.GEMINI_MODEL || "gemini-2.0-flash";
  let binary = "";
  for (let i = 0; i < bytes.length; i += 8192) binary += String.fromCharCode(...bytes.subarray(i, Math.min(i + 8192, bytes.length)));
  const response = await fetch(`https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent`, {
    method: "POST", headers: { "content-type": "application/json", "x-goog-api-key": env.GEMINI_API_KEY },
    body: JSON.stringify({ systemInstruction: { parts: [{ text: imagePrompt }] },
      contents: [{ role: "user", parts: [
        { text: JSON.stringify({ instrument: input.instrument, timeframe: input.timeframe, note: input.note }) },
        { inlineData: { mimeType: input.mimeType, data: btoa(binary) } },
      ] }],
      generationConfig: { temperature: 0.1, responseMimeType: "application/json" } }),
  });
  if (!response.ok) throw new Error(`Gemini image provider HTTP ${response.status}`);
  const body: any = await response.json();
  const content = body.candidates?.[0]?.content?.parts?.map((p: any) => p.text || "").join("");
  if (!content) throw new Error("Gemini returned no image assessment");
  return { provider: "GEMINI", modelVersion: model, assessment: validateImageAssessment(JSON.parse(content)) };
}


/**
 * PADRA-owned model gateway adapter. The endpoint must be operated by PADRA and
 * host a separately versioned/tuned model; this is not an alias for either vendor.
 * Missing endpoint/credential is reported as an unavailable third provider.
 */
async function askPadraAI(env: Env, input: AnalysisInput) {
  const endpoint = env.PADRA_AI_ENDPOINT || "";
  const key = env.PADRA_AI_API_KEY || "";
  if (!endpoint || !key) throw new Error("PADRA local AI service is not configured.");
  const url = new URL(endpoint);
  if (url.protocol !== "https:" || url.username || url.password || url.search || url.hash) {
    throw new Error("PADRA AI endpoint must be a clean HTTPS URL.");
  }
  const model = env.PADRA_AI_MODEL || "padra-gold-research-v1";
  const response = await fetch(url.toString(), {
    method: "POST",
    headers: { authorization: `Bearer ${key}`, "content-type": "application/json", accept: "application/json" },
    body: JSON.stringify({ model, task: "GOLD_MARKET_EVIDENCE_REVIEW", input, responseFormat: "padra-assessment-v1" }),
  });
  if (!response.ok) throw new Error(`PADRA AI service HTTP ${response.status}`);
  const body: any = await response.json();
  const assessment = validateAssessment(body.assessment ?? body, input);
  return { provider: "PADRA_LOCAL" as const, modelVersion: String(body.modelVersion || model), assessment };
}

type ProviderResult = { provider: "OPENAI" | "GEMINI" | "PADRA_LOCAL"; modelVersion: string; assessment: ReturnType<typeof validateAssessment> };

function buildResearchConsensus(results: PromiseSettledResult<ProviderResult>[], input: AnalysisInput, generatedAtMillis: number) {
  const providerNames = ["OPENAI", "GEMINI", "PADRA_LOCAL"] as const;
  const providers = results.map((result, index) => {
    if (result.status === "rejected") return {
      requestId: input.requestId,
      provider: providerNames[index] ?? "UNKNOWN",
      error: result.reason instanceof Error ? result.reason.message : "provider_error"
    };
    const { provider, modelVersion, assessment } = result.value;
    return { requestId: input.requestId, provider, modelVersion, bias: assessment.bias,
      summary: assessment.evidence.map((item: any) => item.summary).join(" ") || "ارزیابی بدون شواهد جهت‌دار.",
      evidenceIds: assessment.evidence.map((item: any) => item.id),
      limitations: [...assessment.contradictions, ...assessment.invalidations, ...assessment.missingData],
      generatedAtMillis, dataAsOfMillis: input.asOfMillis, confidence: assessment.confidence, evidence: assessment.evidence };
  });
  // Match Android AiConsensusEngine: neutral assessments count toward coverage
  // and agreement, but can never create a directional consensus.
  const eligible = providers.filter((p: any) => ["BULLISH", "BEARISH", "NEUTRAL"].includes(p.bias));
  const bullish = eligible.filter((p: any) => p.bias === "BULLISH").length;
  const bearish = eligible.filter((p: any) => p.bias === "BEARISH").length;
  const neutral = eligible.filter((p: any) => p.bias === "NEUTRAL").length;
  const total = eligible.length;
  const agreementRatio = total === 0 ? 0 : Math.max(bullish, bearish, neutral) / total;
  const bias = total >= 2 && bullish > total / 2 ? "BULLISH" : total >= 2 && bearish > total / 2 ? "BEARISH" : "ABSTAIN";
  return { contractVersion: 1, requestId: input.requestId, generatedAtMillis, dataAsOfMillis: input.asOfMillis, providers,
    consensus: { bias, acceptedProviders: eligible.map((p: any) => p.provider), agreementRatio,
      rationale: bias === "ABSTAIN" ? "برای جمع‌بندی پژوهشی حداقل دو نظر جهت‌دار معتبر و همسو لازم است؛ اختلاف یا کمبود پاسخ به امتناع منجر می‌شود." : "نظر اکثریت سختِ ارائه‌دهندگان معتبر ثبت شد؛ این نتیجه صرفاً پژوهشی است." },
    note: "این خروجی پژوهشی است، نه سیگنال یا دستور معامله. پاسخ مدل‌ها تا بررسی مستقل شواهد و زمان، غیرقابل‌اعتماد است." };
}

function cors(origin: string, allowed: string) {
  const headers = new Headers();
  if (allowed && origin === allowed) {
    headers.set("access-control-allow-origin", allowed); headers.set("vary", "Origin");
    headers.set("access-control-allow-headers", "content-type, authorization");
    headers.set("access-control-allow-methods", "POST, OPTIONS");
  }
  return headers;
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    const origin = request.headers.get("origin") || "";
    const headers = cors(origin, env.ALLOWED_ORIGIN || "");
    if (request.method === "OPTIONS") return new Response(null, { status: 204, headers });
    const url = new URL(request.url);
    if (url.pathname === "/health" && request.method === "GET") return json({ status: "ok" }, 200, headers);
    if (url.pathname === "/health/ready" && request.method === "GET") {
      const checks = {
        jwtVerifierConfigured: Boolean(env.PADRA_JWT_SECRET && new TextEncoder().encode(env.PADRA_JWT_SECRET).byteLength >= 32 && env.PADRA_JWT_ISSUER && env.PADRA_JWT_AUDIENCE),
        openAiConfigured: Boolean(env.OPENAI_API_KEY),
        geminiConfigured: Boolean(env.GEMINI_API_KEY),
        padraModelConfigured: Boolean(env.PADRA_AI_ENDPOINT && env.PADRA_AI_API_KEY),
      };
      const ready = checks.jwtVerifierConfigured && checks.openAiConfigured && checks.geminiConfigured;
      return json({ status: ready ? "ready" : "not_ready", ready, checks }, ready ? 200 : 503, headers);
    }
    if (!["/v1/analyze", "/v1/analyze-image"].includes(url.pathname) || request.method !== "POST") return json({ error: "not_found" }, 404, headers);
    // CORS is a browser-only mechanism: browsers always attach an Origin header on
    // cross-origin requests, so requests WITHOUT an Origin are native clients
    // (the Android app), which are authenticated by the session JWT below anyway.
    if (env.ALLOWED_ORIGIN && origin !== "" && origin !== env.ALLOWED_ORIGIN) return json({ error: "origin_not_allowed" }, 403, headers);
    if (!(await verifySessionAuthorization(request, env))) return json({ error: "unauthorized" }, 401, headers);
    if (!env.OPENAI_API_KEY || !env.GEMINI_API_KEY) return json({ error: "provider_credentials_missing" }, 503, headers);
    const isImage = url.pathname === "/v1/analyze-image";
    const maxBody = isImage ? 2_900_000 : 256_000;
    const declaredLength = Number(request.headers.get("content-length") || "0");
    if (declaredLength > maxBody) return json({ error: "payload_too_large" }, 413, headers);
    let raw: string;
    try { raw = await request.text(); if (new TextEncoder().encode(raw).byteLength > maxBody) return json({ error: "payload_too_large" }, 413, headers); }
    catch { return json({ error: "invalid_body" }, 400, headers); }
    let input: any;
    try { input = JSON.parse(raw); } catch { return json({ error: "invalid_json" }, 400, headers); }
    if (isImage) {
      const validated = validateImageAnalysisInput(input);
      if (!validated.ok) return json({ error: validated.reason }, 422, headers);
      const results = await Promise.allSettled([
        askOpenAIImage(env, validated.input),
        askGeminiImage(env, validated.input, validated.bytes),
      ]);
      const providerNames = ["OPENAI", "GEMINI"] as const;
      const generatedAtMillis = Date.now();
      const providers = results.map((r, index) => r.status === "fulfilled" ? {
        requestId: validated.input.requestId,
        provider: r.value.provider,
        modelVersion: r.value.modelVersion,
        generatedAtMillis,
        assessment: r.value.assessment,
      } : {
        requestId: validated.input.requestId,
        provider: providerNames[index] ?? "UNKNOWN",
        error: r.reason instanceof Error ? r.reason.message : "provider_error",
      });
      return json({
        contractVersion: 1,
        requestId: validated.input.requestId,
        generatedAtMillis,
        providers,
        note: "Screenshot interpretation only; not a verified live market feed or trading signal. Provider output is untrusted until reviewed.",
      }, 200, headers);
    }
    if (!validInput(input)) return json({ error: "invalid_or_insufficient_market_data" }, 422, headers);
    const results = await Promise.allSettled([askOpenAI(env, input), askGemini(env, input), askPadraAI(env, input)]);
    return json(buildResearchConsensus(results, input, Date.now()), 200, headers);
  },
};
