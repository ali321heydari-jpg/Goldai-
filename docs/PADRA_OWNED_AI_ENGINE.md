# PADRA-owned AI engine — architecture and delivery plan

Updated: 2026-12-21

## Decision

PADRA AI is a first-party intelligence system owned by PADRA, not a renamed call to OpenAI or Gemini. External foundation models may be optional reasoning/vision providers, but PADRA owns the domain data model, feature pipeline, deterministic calculations, evidence graph, evaluation datasets, routing, policy, calibration, audit trail, and user experience.

The current repository contains useful foundations:
- Android contracts for provider-neutral AI requests and responses.
- An AI consensus validator with evidence and timestamp checks.
- A server-side gateway template that can call OpenAI and Gemini concurrently.
- Deterministic indicator, market-structure, volume-profile, fair-value, data-quality, consistency, and replay components.

These are not yet a trained PADRA model and do not constitute a connected production AI service. The gateway is not deployed; the Android app has no authenticated transport to it; provider tests use mocks. Do not describe this as a live AI connection.

## Product definition: three intelligence layers

### 1. PADRA Domain Engine (first-party, deterministic)
PADRA-owned code converts canonical market observations into reproducible features and evidence:
- Candle integrity, timeframe/session alignment and finality.
- EMA, RSI, ATR, volume/profile and market-structure features.
- Support/resistance and zone lifecycle features.
- Cross-timeframe context and fair-value inputs with explicit units and timestamps.
- Evidence provenance, counter-evidence, missing-data and invalidation records.

This layer is the source of calculated facts. An LLM must not overwrite raw prices or deterministic calculations.

### 2. PADRA Intelligence Orchestrator (first-party)
A server-side service owns:
- Task routing (market-context review, chart-image review, report critique).
- Prompt and schema versioning.
- Provider adapters and optional local-model adapter.
- Output normalization and strict schema/evidence validation.
- Independent-provider comparison, disagreement reporting and abstention.
- Model/data/prompt version audit records.
- Privacy, retention, rate limits, access control and cost budgets.

OpenAI/Gemini are replaceable adapters. Their outputs are untrusted proposals, never authoritative market data.

### 3. PADRA Model (owned model weights, staged)
A PADRA-owned model is a separate deliverable, not something created by adding a PADRA_LOCAL enum:
- Start with a clearly versioned, licensed research corpus and synthetic/historical fixtures.
- Define supervised labels and evaluation horizons before training.
- Build leakage-safe train/validation/test splits by time and instrument.
- Establish simple deterministic and statistical baselines.
- Train or fine-tune a compact model for a narrow task (for example regime classification or evidence ranking) only after sufficient lawful data exists.
- Evaluate calibration, class-wise precision/recall, false positives/negatives, regime stability, drift, latency and cost.
- Package a local inference adapter only if model size, licence, hardware and measured quality justify it.
- Promote a model only after out-of-sample tests, human review, versioning, staged rollout and rollback support.

Do not claim PADRA has trained its own foundation model until model weights, training provenance, evaluation reports and reproducible inference are present.

## End-to-end request flow

1. A trusted, validated ChartSnapshot is created from a named source with instrument, unit, timeframe, timestamps and candle finality.
2. The deterministic PADRA Domain Engine calculates features and evidence references.
3. The orchestrator creates a versioned AiAnalysisRequest containing only the minimum required data.
4. Available adapters run under server-side credentials. Provider failure is represented explicitly; no hidden fallback is allowed.
5. The validator rejects malformed, stale, future-dated, ungrounded or mismatched output.
6. The consensus layer compares independent assessments and records disagreements; it never treats model confidence as a calibrated probability by default.
7. The report UI displays calculated facts, model interpretation, supporting evidence, counter-evidence, uncertainty and model versions separately.
8. The immutable evaluation ledger records the forecast and later outcome for research and model evaluation.

## Security and deployment gates

- No vendor key or shared gateway token in the APK or public repository.
- No production deployment until real user/session authentication, per-user authorization, rate limiting, abuse controls, privacy/retention policy, provider terms review, monitoring and a cost budget exist.
- No image upload without explicit user action, clear consent and a bounded media contract.
- Reconcile Android and backend media limits before enabling image transport.
- Use mock provider tests only to validate request/response handling; they do not prove provider availability or model quality.
- Never send secrets in logs. Apply request IDs, redaction, bounded payloads and timeout/retry budgets.
- Keep market data, deterministic calculations, model interpretation and presentation as separate trust domains.

## Implementation sequence

### Phase A — make current AI foundation explicit
- Inventory and document current Android contracts, consensus logic and backend routes.
- Add contract tests for missing providers, duplicate providers, conflicting assessments, stale timestamps, unknown evidence IDs, malformed output and timeout behavior.
- Add a PADRA_DOMAIN evidence bundle with versioned feature names and provenance.
- Add a single normalized result contract consumed by Android and backend tests.

### Phase B — connect a secure development gateway
- Implement authenticated Android-to-gateway transport without shipping a shared secret in the APK.
- Add development/staging deployment configuration and health checks.
- Run end-to-end tests with controlled provider credentials in a secret manager.
- Show provider availability and model version in diagnostics.
- Do not label mocked responses as AI results.

### Phase C — first PADRA-owned model
- Build a versioned historical dataset and labeling protocol.
- Train/evaluate a narrow model against deterministic baselines.
- Record dataset lineage, training code/config, model card, evaluation report and inference adapter.
- Integrate as PADRA_LOCAL only after reproducible tests demonstrate actual local inference.

### Phase D — continuous evaluation
- Maintain immutable forecasts and outcomes.
- Run walk-forward and holdout evaluation.
- Detect drift and regressions.
- Candidate improvements require independent tests and explicit release approval; no silent self-modification.

## Acceptance criteria

PADRA AI is considered connected only when:
- A real authenticated client request reaches a deployed gateway.
- The gateway invokes at least one configured real provider using server-side secrets.
- The response returns to Android and is validated against the exact request and evidence.
- UI shows provider/model identity, timestamps, evidence, uncertainty and failures.
- End-to-end tests pass in staging.
- Privacy, rate-limit, cost, logging and rollback controls are verified.

PADRA's own model is considered implemented only when:
- PADRA-owned weights or a documented trained artifact exist.
- Training data lineage and licence are documented.
- Reproducible evaluation and baseline comparisons are published internally.
- The inference adapter runs and passes tests without silently delegating to an external provider.

## Current verified status (2026-12-21)

| Component | Status |
|---|---|
| Deterministic domain analysis foundations | Source and unit tests exist |
| Android AI request/provider contracts | Source and unit tests exist |
| AI consensus validator | Source and unit tests exist |
| OpenAI/Gemini gateway template | Source and mocked tests exist |
| Gateway deployed | No |
| Android authenticated gateway transport | No |
| Real provider calls verified end-to-end | No |
| PADRA-trained model weights | No |
| PADRA local inference | No |
| Production AI connection | No |

## Relationship to chart integrations

The AI engine is independent of chart rendering. TradingView Widgets, Lightweight Charts and any future authorized Advanced Charts integration are presentation surfaces. All chart surfaces must consume the same canonical snapshot as the PADRA domain engine; screenshots are supplementary visual evidence, not the source of truth.


## Additional first-party research capabilities approved — 2026-12-21

Three connected capabilities are now part of the PADRA-owned intelligence roadmap:

1. **PADRA Research Memory:** an append-only, provenance-aware ledger of canonical snapshots, deterministic feature snapshots, regime assessments, provider assessments, adjudication records and later outcomes. Historical assessments are never silently rewritten.
2. **AI Adjudication Lab:** a comparison workspace for PADRA deterministic evidence, OpenAI and Gemini. It evaluates schema/timestamp validity, evidence grounding, disagreement, abstention, calibration (only after calibration is measured), latency and cost. Agreement is not treated as truth.
3. **Market Regime Classifier:** the first narrow PADRA-owned model candidate. It classifies completed historical windows as trending, ranging, high volatility, low volatility or unclassified. The taxonomy must resolve overlap or support multilabel output; features must be past-only and evaluation must use chronological splits, embargo, walk-forward tests and an untouched temporal holdout.

Detailed specification: `docs/PADRA_RESEARCH_INTELLIGENCE.md`.

These are approved design additions, not implemented services or a trained model. First delivery sequence: version evidence schemas, create a local/replay research ledger, add adjudication fixtures, implement deterministic regime baselines, then consider training only after lawful data provenance and sample sufficiency are established.
