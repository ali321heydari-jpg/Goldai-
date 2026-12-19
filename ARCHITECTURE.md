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
