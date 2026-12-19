# Padra Gold AI Analyst — Modular Architecture

This document defines boundaries that allow major components to be replaced without rewriting the product.

## Architectural rules

1. **Domain first:** market concepts and analysis contracts must not depend on Android, Compose, network clients, storage vendors, or a specific AI provider.
2. **Ports and adapters:** the domain defines interfaces; Android, remote APIs, databases, and AI vendors implement adapters.
3. **No provider leakage:** provider-specific JSON, authentication, rate limits, and error formats stay inside that provider's adapter.
4. **Versioned contracts:** persisted analysis inputs/outputs include schema and algorithm versions. Migrations are explicit.
5. **Replaceable AI:** the app talks to a Padra backend contract, never directly to a model vendor. The backend can route between providers or a future Padra model.
6. **Evidence before interpretation:** calculated indicators and detected structures remain deterministic, inspectable outputs. AI explanations reference those outputs and source media; AI cannot silently overwrite raw market data.
7. **Fail closed:** missing, stale, invalid, or conflicting data produces an explicit unavailable/uncertain state, not fabricated values.
8. **Feature isolation:** each major capability has its own package/module boundary and can be disabled or replaced independently.

## Target dependency direction

`Android UI → Application use-cases → Domain contracts`

`Android data adapters → Domain contracts`

`Backend API → Application services → Domain contracts`

`Provider adapters / AI adapters / persistence adapters → Domain contracts`

The domain must never import Android or a vendor SDK.

## Planned package boundaries

- `core/domain`: Candle, Quote, Instrument, Timeframe, DataQuality, AnalysisCase, Scenario, Evidence, domain interfaces.
- `core/analysis`: indicator and market-structure algorithms; deterministic and independently testable.
- `core/application`: use-cases and orchestration; no UI or vendor dependencies.
- `data/provider-*`: one adapter per market-data provider.
- `data/local`: cache, preferences, and local history implementations.
- `feature/dashboard`, `feature/chart`, `feature/analysis`, `feature/media`, `feature/learning`, `feature/journal`, `feature/settings`: isolated UI features.
- `platform/android`: Android lifecycle, permissions, media pickers, and platform integrations.
- Backend (separate deployable): authenticated API, provider secrets, AI gateway, request limits, audit/version metadata.

The current repository is a small prototype. These boundaries will be introduced incrementally; do not create empty modules just for appearance.

## Stable contracts to introduce

- `MarketDataRepository`: fetch normalized quotes and historical candles with provenance and freshness. The first Android-side contract now defines canonical instruments, timeframes, price units, quote validation, and explicit freshness states; provider DTOs remain outside this boundary.
- `AnalysisRepository`: run a versioned analysis case and return evidence plus uncertainty.
- `MediaAnalysisGateway`: submit one coordinated case containing up to 12 images/videos, per-asset timeframe metadata, and timestamped video frames; receive structured, confidence-scored observations with source-asset and frame-time provenance. Aggregate payload and frame caps are validated. The provider-independent contract and tests are implemented; no AI provider is connected.
- `AssistantGateway`: send a conversation request to the Padra backend; backend chooses the AI provider.
- `AnalysisStore`: persist user-approved cases, model/rule versions, and evaluation results.

All interfaces use domain types. DTOs and serialization models belong in adapters.

## AI provider strategy

The Android app must not contain model API keys. The app calls a Padra-controlled backend. The backend owns provider selection, credentials, cost limits, redaction, logging policy, retries, and fallback. A future self-hosted or Padra-trained model implements the same gateway contract.

AI is an interpretation assistant, not the source of truth for prices or indicator arithmetic. It receives validated data and must return structured claims with evidence references, confidence, and unknowns.

## Testing and quality gates

- Unit tests for domain calculations and validation.
- Contract tests for provider adapters and backend API schemas.
- Fixture-based tests for OCR/vision and market-structure detectors.
- Integration tests for persistence and request orchestration.
- UI tests for RTL, loading, empty, stale, permission-denied, and error states.
- Every algorithm and model release is versioned and evaluated against held-out data before rollout.

## Current implementation boundary

The isolated domain components are `analysis/IndicatorEngine.kt`, `market/MarketDataContracts.kt`, and `media/MediaAnalysisContracts.kt`. They accept validated OHLC candles and normalized quote data without Android/UI/network dependencies. Unit tests cover indicator calculations, quote validation, and freshness classification. The dashboard's synthetic demo series remains explicitly demo-only and must not be passed off as market data.


## Internationalization and market context

The product separates **UI locale** from **market configuration**. A user's display language must never silently change the instrument, quote currency, market venue, or timezone used by an analysis.

- UI locale controls translated strings, help content, number/date presentation, font selection, and text direction (RTL/LTR).
- Market configuration independently selects instrument, venue/provider, quote currency, and market session.
- Timezone is explicit market/user presentation metadata; all stored event timestamps remain UTC epoch values.
- Instrument identifiers and price units are canonical domain values, never translated labels.
- User-facing labels are resolved in the presentation layer; domain calculations do not depend on locale.
- Initial locale is Persian (RTL). English, Arabic, Turkish, and German are planned; unsupported translations fall back to a defined base locale without changing market settings.
- Translation keys are stable identifiers, not embedded prose. Pluralization and locale-aware formatting belong to the presentation layer.

This separation is a release requirement for the future multi-country product and for consistent output between the app and the companion chart indicator.


## Future global platform architecture

The long-term product is a modular platform, not a monolithic Android app. The following bounded services are planned; implement them only when their phase is reached.

- **Identity & Access service:** verified email, unique username, password hashing, MFA/passkeys, access/refresh sessions, device registry, concurrent sessions, session revocation, account recovery, RBAC, and server-side authorization.
- **Entitlement & Billing service:** subscription plans, invoices, payment intents, provider webhooks, receipts, refunds, renewals, cancellations, tax/currency metadata, and entitlement state. Payment adapters are provider-specific; entitlements are authoritative on the server.
- **Market Data service:** provider adapters, normalized instruments, venue metadata, OHLCV, ticks, order books where licensed, freshness, source provenance, and feed-health monitoring.
- **Chart service:** provider-independent chart model and rendering API, drawing objects, indicators, replay, annotations, and shared versioned indicator definitions.
- **Analysis & Model Evaluation service:** deterministic feature pipeline, AI interpretation gateway, model registry, immutable predictions, outcome attribution, calibration, backtest jobs, experiment tracking, release approvals, staged rollout, and rollback.
- **Backtest & Strategy service:** point-in-time datasets, event-driven simulation, execution-cost models, strategy definitions, replay, reproducibility manifests, and isolated paper-trading execution.
- **Broker/Exchange services (separate regulated domain):** order management, matching/execution, balances, ledger, custody, deposits/withdrawals, conversion, reconciliation, surveillance, KYC/AML, and jurisdiction policy. Never merge these privileges into the analysis service.
- **Copy & Social service:** opt-in trader profiles, strategy publication, follower consent, paper-copy simulation, performance verification, fee/high-water-mark ledger, risk controls, pause/revoke, and dispute workflows.
- **Referral service:** attribution, code issuance, eligibility, subscription credits, caps, fraud controls, reversals, and immutable reward ledger.
- **Learning & Community service:** multilingual course content, progress, educator profiles, moderation, community charts, reporting, and anti-manipulation controls.
- **Audit, Notifications & Support services:** security/audit events, user notifications, operational status, support cases, and privacy-aware telemetry.

### Concurrent sessions and account security
A subscription belongs to a verified account, not a handset. Multiple active sessions across Android, tablet, and web are supported by policy. Use short-lived access tokens, rotating refresh tokens, server-side session records, revocation, device visibility, optional MFA/passkeys, rate limiting, and suspicious-login controls. Do not use a single shared device token or trust local entitlement state.

### AI improvement governance
Separate inference from research. Production models are immutable versioned releases. The research pipeline evaluates predictions against later outcomes and can propose candidates, but only signed, reviewed, reproducible releases pass deployment gates. Keep a complete lineage from raw data snapshot to feature version, model/prompt version, prediction, outcome, and evaluation. Use shadow/canary deployment and automatic rollback on regression. Prevent training/test contamination and look-ahead leakage.

### Broker/exchange security boundary
The future exchange/broker must use separate services, credentials, permissions, ledgers, and operational controls. Analysis services receive no trading permission by default. Custody and signing keys require hardened key-management infrastructure and independent security review. Regulatory obligations must be assessed separately for every jurisdiction before launch.

### Copy-trading fee accounting
Use an auditable fee ledger and define profit sharing on realized net gains only, with a high-water mark and explicit treatment of losses, fees, funding, withdrawals, and strategy changes. User consent and revocation must be recorded. Never allow a trader to debit a follower outside the agreed authorization scope.

### Payment and referral accounting
Payment provider events are verified server-side and idempotent. Entitlements derive from reconciled ledger entries, not client callbacks. Crypto payments must bind the exact asset, chain, address, amount, expiry, and confirmation policy. Referral rewards are separate ledger entries with caps, eligibility, fraud reversals, and tax/accounting metadata.

### Data isolation and privacy
Use explicit data classifications and retention policies for identity, KYC, financial, trading, media, community, and analytics data. Apply least privilege, encryption, key rotation, audit trails, deletion/export workflows, and region-specific data residency where required. Do not send sensitive identity or financial data to AI providers unless necessary, consented, and contractually protected.


### Daily evaluation scheduler and immutable prediction ledger
- A scheduler starts daily evaluation jobs and can also enqueue event-triggered jobs when forecast horizons mature or enough new market data is available.
- Store predictions append-only with data snapshot IDs, source timestamps/freshness, instrument/venue/timeframe, algorithm/model/prompt/strategy versions, confidence, forecast horizon, conditions, and invalidation. Store outcomes as linked records; do not mutate the original prediction.
- Evaluation workers calculate forecast metrics and strategy metrics separately. Strategy simulation includes venue-specific fees, spread, slippage, funding, latency, and fill assumptions. Reports include sample size, uncertainty, regime segmentation, baseline comparisons, and failure diagnostics.
- Research workers may generate candidate versions and run reproducible experiments against isolated datasets. Dataset partitioning and point-in-time joins must prevent look-ahead, leakage, and contamination.
- A release controller is the only path from research to production: signed candidate artifact → independent validation → approval → shadow/canary → monitoring → promote or rollback. The inference service never self-edits its deployed model or strategy.
- The daily pipeline must record skipped/failed jobs and data-quality blockers. Absence of adequate data must produce "not evaluated" rather than fabricated performance.

## Shared PADRA platform foundation

The cross-product boundaries, shared capabilities, phased extraction strategy, and non-negotiable platform rules are documented in [`docs/platform/PLATFORM_FOUNDATION.md`](docs/platform/PLATFORM_FOUNDATION.md). This is an architecture-only plan; implementation remains gated by product readiness and must not slow the first Gold AI Analyst release.
