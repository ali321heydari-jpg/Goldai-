> **Security hardening (2026-12-21):** Explicitly disabled Android cleartext traffic and kept automatic app-data backup disabled. Added a Node regression test for these manifest properties and wired it into GitHub Actions (commits `a90a168`, `b69d918`, `35de46d`). CI verification is pending. This does not resolve release signing, identity, gateway, media upload integration or verified market-data blockers.

> **Latest verified checkpoint (2026-12-21):** CI run `50727959266` passed backend tests, Android unit tests, debug APK assembly and artifact upload. Artifact `17407332526` is available; extracted APK SHA-256: `c96046a02fafa94feaf313b10f7ecdccd9dffe0a28393c0ea625cee4de6f8b42`. Docs-only runs `50729130294` and `50729124505` also passed. Current Android package remains `com.goldai.analyst.test` / `0.1.1-test`, with no release signing configuration. Image gateway client is not wired into the UI; media selection currently performs local preview and validation only. Production still requires final package identity, secure release signing, deployed gateway, user-session/JWT issuer, server-side provider configuration, end-to-end verification and an authorized market-data source. No live prices, connected media AI, order execution or money movement are implemented.

# PADRA / Gold AI Analyst — Session Handoff

> **Current checkpoint (2026-12-21 07:55 +03:30):** Branch `feature/market-dataset-registry`. Latest code commits: media contract image cap aligned to gateway (2 MiB) and boundary test added. CI run `50727149809` passed backend tests, Android unit tests and APK build; artifact `17407420235` extracted and verified (APK SHA-256 `098e9f29245e5fbb19a70700dfff65245f1191e616d546e5c649ca95b69f78c7`). That APK predates the just-committed cap adjustment; wait for fresh CI. The image endpoint is one-image-only; multi-media selection/frame extraction remains local preparation only. Production blockers: gateway deployment, JWT issuer/session, provider secrets and verified live data source. No trade execution or money movement.

> **Purpose:** This is the durable handoff record for continuing work if the ChatGPT conversation is lost or a new chat is opened. Read this file first, then inspect the live GitHub repository and latest CI before changing code. Update this file at the end of every meaningful work session.
>
> Last verified: 2026-12-19 20:24 UTC
> Repository: https://github.com/ali321heydari-jpg/Goldai-
> Main branch HEAD before this handoff refresh: `97f55d15f45d14e9c949d90c05230e67a75d7d6d` (`97f55d1`)
> Latest observed CI: run #95, ID `50535321809`, queued for this documentation commit. Run #94, ID `50535305678`, was in progress for the media-identifier privacy change; its test result was not yet available.

## 0. Instructions for the next assistant/session

1. Start by reading this handoff file and the linked source documents; do not ask the user to repeat known project information.
2. Fetch the current `main` HEAD, recent commits, latest GitHub Actions run/jobs/artifacts, open PRs and relevant files. This handoff is a checkpoint, not a substitute for checking live repository state.
3. Continue from the exact latest commit and pending task recorded below. Never assume a run is still queued if its status may have changed.
4. Work autonomously through the connected GitHub integration where possible: inspect, edit, test, commit, and report. Ask the user only for things requiring their device, private credentials, provider account, legal/business decision, or explicit approval.
5. Do not invent completed work, test results, APK availability, live data, or connected services. Clearly separate implemented, tested, planned, and blocked.
6. At the end of each work session, update this file with date, new HEAD, changed files, tests/CI, PRs, artifacts, decisions, blockers, and the next exact action. Send the user this file's URL as the recovery link.
7. Do not let future PADRA platform work delay the first usable Gold AI Analyst release. Build only documentation/contracts and safe architecture seams alongside it when this does not increase risk, dependencies, cost, or delivery time.

## 1. Long-term vision

The user's ambition is to build a durable, international technology and AI company/ecosystem over approximately five years, not just a single gold-trading app. The first product is Gold AI Analyst under the PADRA identity. The first product must be delivered and validated before launching separate products, while its architecture should avoid preventable rewrites.

The ecosystem concepts already documented in the repository include:
- PADRA Search / research assistant: source-grounded search across web, news, technical and business information.
- PADRA Personal Agent: permissioned agent that plans and executes approved multi-step workflows.
- PADRA Media AI: image, video, audio and document understanding/creation; the user specifically mentioned a PADRA-owned media question/analysis capability.
- PADRA Knowledge Vault / private memory and files.
- PADRA Decision Lab.
- PADRA Social / community and collaboration spaces.
- PADRA Academy / learning.
- PADRA Cybersecurity / Trust Centre.
- PADRA Ventures: founder/investor and venture discovery.
- PADRA Workflow Studio and Business OS.
- Developer Platform, APIs and Agent Marketplace.
- Shared account, identity, subscription, payment, localization, security and cross-device foundations.

These are strategic domains, not all implemented products. Keep product sequencing disciplined: Gold AI Analyst first; expand only after a usable first release and validation.

## 2. First product: Gold AI Analyst

### User's intended product
- Phone-first Android application, with a web version planned; Persian language and RTL interface initially.
- Markets: Iranian 18-karat gold, Iranian melted-gold quote (`مظنه آب‌شده`), and global XAU/USD.
- Independent charting and analysis rather than permanent dependence on Hiva/Tiva or another execution platform. External chart/platform integration may be added where practical.
- Useful timeframes include 1m, 5m, 10m, 15m, 30m, 1h and 2h, with correct candle-close handling.
- Technical analysis: EMA20/EMA50, RSI14, ATR14, volume/mix profile, support/resistance, supply/demand, order blocks, BOS, FVG, trendlines, breakout/retest and pullback context.
- Explain bullish/bearish/ranging context, evidence, uncertainty, invalidation and important zones. The app is an analysis/education tool; it must not autonomously execute trades.
- Multi-factor context: global XAU/USD, USD/IRR, domestic quote/fair-value comparison and relevant news. Show source, timestamp, freshness and formula/assumptions. Never present stale or synthetic values as live.
- Media analysis: user should eventually be able to submit chart screenshots and other media for contextual interpretation, with marked-up chart output where technically supported. Distinguish image interpretation from calculations based on trusted raw data.
- Future conversational/voice-like interaction with the assistant.
- Strong emphasis on accuracy, cautious uncertainty, testability and an understandable report.

### Existing user workflow and preferences
- The user has used Hiva X/Hiva Gold as the intended execution venue and Tiva Gold screenshots for chart review; these are not supposed to own or limit the app's chart/data architecture.
- User wants analysis that considers the last candle's open/unconfirmed state and clearly distinguishes it from closed candles.
- Earlier selected indicator set to avoid clutter: EMA20, EMA50, RSI14 and ATR14; volume profile is an additional analysis feature.
- User wants market/news/fair-value context before interpreting an entry zone. Do not claim real-time accuracy without a verified live feed.
- The user wants autonomous implementation and testing by the assistant wherever GitHub tooling allows, not repeated instructions to manually inspect code or open notebooks.

## 3. Five-year ecosystem architecture principles

See also the detailed architecture proposal in the open PR linked below. The core principles:
- Modular first, distributed only when justified; do not create idle microservices or empty modules.
- Shared identity does not mean unrestricted cross-product access. Personal, business and social data must be permission-scoped and isolated by tenant/workspace.
- A PADRA AI Gateway should abstract replaceable model providers. Never embed model-vendor API keys in the Android app or public repository.
- Agent runtime lifecycle: plan → preview → authorize → execute → verify → report. Consequential actions need explicit user confirmation, audit and revocation.
- Search/knowledge retrieval must enforce source, user, tenant and document permissions before content reaches a model; preserve citations/provenance.
- Version APIs and persisted contracts; use canonical IDs, UTC timestamps, idempotency keys and correlation IDs.
- Server-authoritative entitlements and auditable billing; keep payments and sensitive signing keys server-side.
- Privacy by default, least privilege, security controls, retention/export/deletion, backups, audit and staged rollout.
- Localization must separate interface locale from market/instrument/currency/timezone/legal jurisdiction.
- Do not let an LLM silently replace raw quotes, candle data or deterministic calculation results.

## 4. Repository documentation to read

- `README.md`: project overview.
- `ARCHITECTURE.md`: modular architecture and dependency direction.
- `PRODUCT_SPEC.md`: first product requirements.
- `ROADMAP_WORLD_CLASS.md`: longer-range quality/product roadmap.
- `PADRA_SOCIAL_VENTURES_AGENT_SEARCH.md`: Social, Ventures, Agent and Search concepts.
- `PRODUCT_CONCEPTS_ADDENDUM.md`: additional product concepts.
- `docs/platform/PLATFORM_FOUNDATION.md`: shared PADRA architecture foundation, currently on the draft PR branch.
- This file: `docs/SESSION_HANDOFF.md`, the canonical session checkpoint.

## 5. Current implementation inventory (verified against repository tree at HEAD above)

Implemented source/contracts/tests present:
- Android app entry point: `app/src/main/java/com/goldai/analyst/MainActivity.kt`.
- Analysis report contracts: `analysis/AnalysisReportContracts.kt`.
- Indicator engine: `analysis/IndicatorEngine.kt`.
- Fixed-range volume profile calculator: `analysis/FixedRangeVolumeProfile.kt`.
- Forecast evaluation component: `analysis/ForecastEvaluator.kt`.
- Technical analysis report engine: `analysis/TechnicalAnalysisEngine.kt`.
- Market data contracts and quality gate: `market/MarketDataContracts.kt`, `market/MarketDataQualityGate.kt`.
- Media analysis contracts: `media/MediaAnalysisContracts.kt`.
- Unit tests exist for report contracts, indicator engine, fixed-range volume profile, forecast evaluation, technical analysis, market contracts/quality gate and media contracts.
- PADRA graphic resources exist: `ic_padra_lion.xml`, `ic_padra_mark.xml`.

Important boundary: source contracts and calculation engines do not prove that live market providers, a production backend, AI model integration, image understanding, a complete chart UI or cross-device sync are already implemented. Verify before claiming these are available.

## 6. Exact latest work and CI

### Last known main HEAD
- Commit: `022828cd2cb328e5abfc3260ad77449f5cf05667`
- Message: `Assert exact POC VAL and VAH profile levels`
- Date: 2026-12-19 19:56 UTC.

### Recent completed work
1. Earlier fix in `TechnicalAnalysisEngine.kt`: corrected Kotlin `when` branch ordering so the `else` branch does not pre-empt `UNKNOWN`.
2. Added fixed-range Volume Profile as neutral supporting evidence in technical analysis report:
   - POC, VAL and VAH included in report evidence.
   - Description explicitly discloses the OHLCV approximation: volume is assumed uniformly distributed across each candle's high-low range; this is not true trade-at-price volume.
   - Profile is excluded if invalid or its range end is later than report generation/data-as-of time.
3. Added tests for Volume Profile evidence, POC/VAL/VAH presence, neutral polarity and out-of-scope/future profile exclusion.
4. Tightened profile calculator test assertions to check exact expected POC, VAL and VAH values.

### CI run #77
- Run ID: `50532698276`
- URL: https://github.com/ali321heydari-jpg/Goldai-/actions/runs/50532698276
- Status at last verification: **completed / success**.
- Unit tests: success.
- Assemble debug APK: success.
- Upload artifact step: success.
- This confirms CI built an artifact for that run; do not assume the artifact remains available forever.

### Current pull request
- PR #2: https://github.com/ali321heydari-jpg/Goldai-/pull/2
- Title: `Document PADRA shared platform foundation`
- State at last verification: open, draft.
- Branch: `foundation/padra-platform-blueprint-v2`.
- Contains documentation-only ecosystem architecture; review/merge when appropriate. Do not merge automatically without checking current PR state and diff.

### Current foundation document
- `docs/platform/PLATFORM_FOUNDATION.md` is on PR #2 branch, not yet confirmed merged into main.
- It defines future product boundaries, shared identity/tenancy, AI gateway/model registry, permissioned agent runtime, search/knowledge, API/event conventions, billing, trust/security, localization, dependency direction and phased implementation.
- This was intentionally documentation-only to avoid slowing the first product.

## 7. Immediate next engineering priorities

Do not start a new ecosystem product now. Continue the first product in this order, adjusting after inspecting actual current code:

1. **Verify the current UI and app flow.** Read all of `MainActivity.kt`, manifest, Gradle config and current screens. Determine what is truly interactive versus placeholder/demo. Capture an accurate feature inventory.
2. **Live market data adapter.** Implement provider-neutral interfaces and a real source only after evaluating access, licensing, geographic availability, reliability, rate limits and cost. No fake live data. Include source ID, observed-at/received-at timestamps, timezone, instrument, timeframe, candle-finality and freshness.
3. **Market data quality.** Extend tests for stale/future/missing/out-of-order/duplicate candles, gaps, invalid OHLC, timezone/session and incomplete current candle.
4. **Candle aggregation and timeframe support.** Ensure derived timeframes use closed candles correctly; explicitly mark current candle provisional.
5. **Chart UI.** Build a usable independent candlestick chart, indicators/volume profile overlays, timeframe selection, zoom/scroll and clear data-source/freshness display. Avoid adding large dependencies without justification.
6. **Domestic fair-value context.** Define and test the formula using XAU/USD, USD/IRR and relevant domestic quote conventions; document units, purity, fees/premiums and timestamp alignment. Do not invent a formula or use mismatched timestamps.
7. **News/context layer.** Source-grounded news with publication/retrieval timestamps and clear fact vs interpretation separation.
8. **Media AI.** Build on the existing media contracts; add image upload/validation and chart-image interpretation only after a real model/API route and secure server-side key handling are available.
9. **UX polish, localization, error states, accessibility and privacy.**
10. **Release verification.** Install/test on an actual Android device when user participation is required; prepare release signing securely and never commit keystores/secrets.

## 8. What may be prepared in parallel without slowing release

Allowed now:
- Keep architecture docs and API/domain contracts clean and versioned.
- Record future account/identity, agent, Search, Media, Knowledge, Social, Ventures and subscription requirements.
- Keep provider interfaces replaceable and testable.
- Preserve clear boundaries between deterministic analysis, AI interpretation and raw market data.
- Use tests and documentation to prevent future rewrites.

Not allowed now unless required by the first product:
- Building separate Social, Search, Ventures or Agent products.
- Adding backend/cloud/database/authentication infrastructure without a concrete first-release requirement.
- Adding empty Gradle modules or microservices.
- Integrating paid services or adding recurring cost without explicit evaluation.
- Sacrificing first-release reliability for speculative features.

## 9. User collaboration rules

- The user asked that every work session end with an updated recovery link to this file.
- User prefers the assistant to inspect the repository and perform available work independently; do not ask them to send repository links or paste files when the connected repo is accessible.
- Ask only one concise question when a decision genuinely blocks progress.
- When a user action is needed, explain exactly what action, why, and what cannot be done without it.
- Do not claim background work continues between messages or sessions. Work only when tools are invoked in the active session.
- Keep progress reports factual: completed, tested, pending, blocked.

## 10. Verified media-analysis gap and blind-test status (2026-12-19)

A focused source review was performed after the user requested autonomous TradingView chart-image testing.

### What the current app actually does
- `MainActivity.kt` lets the user pick images/videos, decodes images locally for preview, extracts up to six preview frames per video, and builds/validates a `MediaAnalysisRequest`.
- The UI explicitly states that selected files are **not sent to a server**, that AI analysis is not active, and that intelligent image/video interpretation is not connected.
- `MediaAnalysisContracts.kt` defines `MediaAnalysisGateway` as an interface only. No concrete provider implementation or network call was found in the inspected app flow.
- `TechnicalAnalysisEngine.kt` is a deterministic educational report engine. It returns `WAIT` for usable inputs and `UNAVAILABLE` when data/indicators are insufficient; it is deliberately not a BUY/SELL signal engine.
- `README.md` also confirms that live/historical market feeds and AI image/video analysis are not implemented.

**Conclusion:** the current APK cannot yet receive a TradingView screenshot, send it to an AI model, interpret the chart image, or generate a directional signal. Do not claim that a chart was sent to or analyzed by the app until a real gateway/provider route exists.

### TradingView blind-test research
- TradingView's official Bar Replay documentation describes selecting a historical starting bar and revealing subsequent bars step by step: https://www.tradingview.com/support/solutions/43000474024-how-do-i-turn-bar-replay-on/
- Official data-availability limits vary by symbol, timeframe and plan: https://www.tradingview.com/support/solutions/43000692816-how-much-data-is-available-for-bar-replay/
- A public XAUUSD snapshot was found, but it contains later candles and annotations; it is **not** a valid blind-test input and was not used as a passing test.
- No authenticated TradingView browser session or direct browser-control tool was available in this run, so no genuine Bar Replay screenshots were captured.

### CI and artifact verification
- Current main HEAD before this handoff refresh: `5a485e48b76c80bfda24163f50bdd6b0d7da4723` — `Document verified media-analysis gap and blind-test plan`.
- GitHub Actions run #78, ID `50532961433`: completed successfully.
- Unit tests, debug APK assembly and artifact upload all succeeded.
- Artifact: `Padra-Gold-AI-Analyst-debug`, ID `17328355093`, 15,935,392 bytes; expires 2027-03-19.
- Run URL: https://github.com/ali321heydari-jpg/Goldai-/actions/runs/50532961433
- A subsequent docs-only push triggered run #79 (`50533568655`), which was queued at the last check: https://github.com/ali321heydari-jpg/Goldai-/actions/runs/50533568655

### Next exact implementation sequence
1. Add a real, provider-neutral media upload/gateway implementation; keep model credentials server-side and never embed secrets in the APK.
2. Add a concrete backend/model provider only after provider access, cost and credential handling are resolved; add integration tests proving bytes are uploaded and a result is returned.
3. Build a repeatable blind-test harness: historical chart screenshot at a fixed cutoff, hide all later candles, store timestamp/symbol/timeframe/source, collect model output before revealing future bars, then score the predefined outcome window. Include trending, ranging and volatile regimes; report abstentions and uncertainty, not just apparent wins.
4. Only after the media gateway is real, capture several valid Bar Replay snapshots and send them through the app. Until then, do not claim the app has passed image-analysis or signal-accuracy tests.

## 11. Next exact action

Implement the missing media-analysis transport/provider seam and its tests without adding any paid provider or secret. If a concrete AI provider is required, first evaluate a genuinely available no-cost option and document its limits; do not fake a model response. Then update this handoff and verify CI again.


## 12. Work continued after the media-analysis review (2026-12-19)

### Implemented
- `ForecastEvaluator.kt`: added `dataAsOfMillis` to `DirectionalForecast` (defaults to forecast creation time) and reject any forecast whose input market-data timestamp is later than the forecast creation time. The validation error explicitly identifies possible future-data leakage.
- `ForecastEvaluatorTest.kt`: added tests proving that future-dated market data is rejected and historical snapshots at or before forecast creation remain scoreable.
- `MainActivity.kt`: replaced full-resolution image preview decoding with a two-pass, power-of-two sampled decoder capped at a 1600 px maximum dimension. This reduces the risk of out-of-memory crashes when users select high-resolution chart screenshots on low-memory Android devices. A follow-up correction ensures the bounds-only decode's expected null bitmap does not abort the helper before the sampled decode.

### Commits
- `14ffafb9c634ff4868869dc3f44b3c1ce9fe53f8` — Reject forecasts using future market data.
- `18ce7e3bcb67d7fb5a97cd9a7fbf99418bab4679` — Test forecast look-ahead leakage guard.
- `46dc111673d80373eea0e99a88f08b8f80b37c3e` — Bound chart image preview decoding for low-memory devices.
- `d3e03132bb89cda17b1b52154090a607e6f8a1ea` — Correct bounds-only image decode stream handling.

### Verification
- Run #82, ID `50533835014`, was observed in progress while processing the forecast evaluator commits; unit tests had started but no final result was available at last poll.
- Run #84, ID `50533882313`, was observed in progress for handoff commit `896816f`; Gradle setup was still running at last poll.
- The subsequent image-preview correction commit `d3e0313` landed after run #84's commit and therefore still requires a CI run on the latest HEAD.
- No live AI provider, server upload endpoint, TradingView screenshot capture, or image-to-signal integration has been added. Those remain explicitly blocked on a real model/backend route and must not be represented as completed.

### Next exact action
- Poll run #82 to completion; then verify CI for the latest HEAD. Continue with a provider-neutral media transport contract and server-side integration boundary, without inventing a provider or embedding secrets in Android.


## 13. PADRA identity in the app UI (2026-12-19)

- Updated `MainActivity.kt` to replace the plain letter-P header badge with the existing PADRA lion emblem resource and a clearer PADRA / Gold AI Analyst wordmark.
- The Android manifest already points both launcher and roundLauncher icons to `@drawable/ic_padra_lion`; the dashboard now visibly uses that same resource too.
- Important distinction: the repository resource is the simplified vector lion/crown emblem, not the full ornate approved raster artwork (lion, crown, P, PADRA and GOLD AI ANALYST). The full artwork has not yet been embedded as a bitmap resource. Do not claim pixel-identical artwork is integrated.
- Change commit: `dc7c76d369c5986c914fcc668f5ef89041f41fb5`.
- Pre-change baseline CI on prior HEAD `7aff207`: run #86 / ID `50533932402`, completed successfully; unit tests, debug APK assembly and artifact upload all passed. A fresh CI run is required for the UI change.
- Next: verify CI for commit `dc7c76d`; if successful, retrieve the artifact ID and provide the APK download/install link. Then replace the simplified vector with the exact approved raster artwork if the binary asset can be added to the repository.


### CI follow-up for dashboard emblem change
- Run #88 / ID `50534669398` targets handoff HEAD `7a03707220797f7e0a3fb179e4be518b2dfa1d1d`.
- At the latest check it was still in progress at Gradle setup; unit tests, APK assembly and artifact upload had not yet run. No APK artifact is available for this commit yet.
- Run URL: https://github.com/ali321heydari-jpg/Goldai-/actions/runs/50534669398
- The dashboard now displays the existing vector lion emblem, but the exact approved full-resolution PADRA logo artwork is still not embedded. Treat this as a partial brand integration, not completion of the original raster-logo request.


## 14. Chart timeframe coverage update (2026-12-19)

### Implemented
- Added the missing canonical 10-minute interval (`Timeframe.M10`, 600,000 ms) to the market domain contract.
- Expanded the chart timeframe selector to the requested set: 1m, 5m, 10m, 15m, 30m, 1h and 2h.
- Corrected media-analysis request mapping so selecting 10m or 2h records the corresponding domain timeframe instead of silently falling back to 5m.
- Added unit assertions for the 10m and 2h durations.

### Commits
- `d0b7f32ac8f3b438b6b974f6bba1f59af8245da9` — Add ten-minute market timeframe.
- `d488f45c95c08df2afc9d1660c03c5879ed8bb42` — Test ten-minute and two-hour timeframe durations.
- `d71d229d1aa171ec7c769acf080237910c582b21` — Expose complete requested chart timeframes.

### Verification status
- CI runs #90 (ID `50535231503`) and #91 (ID `50535234284`) were in progress; run #92 (ID `50535238772`) was queued for the latest code commit when checked.
- The previous dashboard/logo code had successful CI in run #89 (ID `50534714601`), but that success does not validate these timeframe changes.
- No real market feed or AI provider was added by this change. The chart remains explicitly Demo-only.

### Next exact action
- Verify the latest CI run after this handoff update.
- Continue the core media-analysis transport/backend boundary without embedding credentials or inventing a model response. Provider selection remains an external decision; the Android app must call a PADRA-controlled backend rather than a vendor API directly.

## 15. Local media identifier privacy hardening (2026-12-19)

- Media request asset IDs are now generated as opaque local labels (`asset-1`, `asset-2`, ...) instead of copying Android `content://` URIs into the analysis contract. This prevents a future transport adapter from accidentally treating a device-local URI as a remote asset identifier or exposing URI metadata.
- The URI remains local to the Android adapter for reading file bytes; the domain request receives only the opaque ID and media metadata.
- Change commit: `9f0707dc7ab0b16bc41297f4228bfc12e9423c32`.
- This change has not yet been validated by CI. Earlier runs #90–#93 cover earlier commits only; verify the run for this exact commit before treating it as tested.

Next: verify CI for the latest HEAD, then implement the real authenticated upload + backend inference path once the provider decision is made. Do not send local URIs to a backend; stream bytes through an authenticated upload flow and keep model credentials server-side.

## 2026-12-20 continuation — CI repair and zero-cost architecture direction

- Re-read the live repository architecture, analysis engine, report contracts, media contracts, and current handoff before changes.
- Confirmed the app currently has deterministic indicator/technical-report components and provider-neutral media request contracts, but no production market-data adapter, no connected vision provider, and no backend AI gateway. Do not represent these as live capabilities.
- Checked Actions run #96 (commit 0ba3f2b): failed at Kotlin compilation in MainActivity.kt:220 because a lambda label still used `return@mapNotNull` after the collection was changed to `mapIndexedNotNull`.
- Fixed that exact label to `return@mapIndexedNotNull` in commit a578d9608a9f205d96dc60fc3daa481cc3051dbc. The fix is committed; its CI result must still be checked before claiming the build passes.
- User approved a zero-cost-first direction combining a deterministic PADRA analysis engine, OpenAI and Gemini adapters, and a gradually specialized open-source/self-hosted model. No paid API, hosting, or training spend is authorized. Keep provider credentials out of Android and source control. Implement contracts and local tests first; actual external API calls require a user-supplied key and incur provider usage charges unless a genuinely free allowance is available.
- Next actions: verify CI for a578d96; then implement a provider-neutral AI request/result contract and a conservative consensus/evaluation layer in the domain, with tests. Keep all model output advisory and evidence-linked; missing/stale data or model disagreement must result in WAIT/UNAVAILABLE. Do not add a heavy model dependency or pretend a local model is trained/production-ready.


## 2026-12-20 continuation — provider consensus foundation

- Fixed the confirmed Kotlin compilation error in MainActivity.kt (commit a578d9608a9f205d96dc60fc3daa481cc3051dbc): the indexed media mapping now uses the correct lambda return label. Run #97 was queued/in progress when checked; this fix is not yet CI-verified.
- Added `analysis/AiConsensusEngine.kt` (commit 2e50f90ec093fdd8d2489bd5b92f09040931b01b): provider-neutral assessment types for OpenAI, Gemini and PADRA local model; validates model version, timestamps, stale/future data, confidence range and evidence references; deduplicates provider votes; requires at least two valid providers and a strict majority for a directional research bias; otherwise abstains. Model-reported confidence is not used as vote weight.
- Added `AiConsensusEngineTest.kt` (commit abfedf450e376ada867546ac19c871fddc417164) for majority, disagreement, stale data, insufficient provider count, and confidence-weighting resistance.
- CI runs #99 and #100 were queued for the new source/test commits at last check. Do not claim tests pass until the latest run completes successfully.
- These are domain contracts and deterministic tests only. No OpenAI/Gemini API adapter, backend gateway, local model runtime/training, or live market feed has been connected. The local model is represented as a provider slot, not a trained model.
- Zero-cost constraint: continue with Kotlin/JVM unit tests, free CI, and architecture/code work. Do not add paid cloud resources, paid datasets, paid APIs, or heavy model runtime dependencies without explicit approval. Actual vendor inference requires user-managed credentials and may incur charges.

Next: check runs #97–#100 and fix any failures; then implement a provider-neutral gateway/backend contract without embedding secrets in Android, improve deterministic market-structure analysis with fixture-based tests, and resume the selected original PADRA logo/media-picker UI work.


## 2026-12-20 continuation — market structure and AI provider contracts

- Latest previously completed CI runs #97–#101 succeeded, including the corrected media mapping and AI consensus engine/tests. This confirms those earlier commits only; newer changes below are pending CI.
- Added `analysis/MarketStructureEngine.kt` (commit f9a43527c777d41432f8cb8951126746e193ce17): deterministic swing-high/low pivots, basic BOS detection, three-candle FVG candidates, and heuristic supply/demand origin zones. Explicitly documents that these are approximate educational observations, not institutional order blocks or volume-at-price truth.
- Added `MarketStructureEngineTest.kt` (commit 4d7880e9a3dde8e9736ea3f6ef0a6eb27ce429c0) for insufficient input, FVG detection and zone validity.
- Added `analysis/AiProviderContracts.kt` (commit 4e3e7f84246e449a63614bd8fdda17abb0389157): provider-neutral request/response contracts, evidence-reference validation, timestamp binding, and adapter/router interfaces for OpenAI, Gemini and PADRA local. These are contracts only; no API transport or live model is connected.
- Added `AiProviderContractsTest.kt` (commit 950175093414535dfb86d3f5726918fd782ce3f6) for request timestamp and response evidence integrity.
- CI runs #102 and #103 were in progress, #104 queued at last check. Do not claim these new tests pass until CI finishes.
- User explicitly requested zero-cost-first parallel progress: prioritize fastest possible genuine OpenAI/Gemini integration, development of PADRA's own model, and completion of the deterministic analysis engine. No paid services, paid APIs, cloud server, datasets or model training spend are authorized. Do not put vendor API keys in the Android app or repository. A secure backend and user-provided credentials are prerequisites for real provider calls; until then, only contracts and local tests can be completed without cost.

Next: check CI #102–#104, fix any failures; add tests and integrate MarketStructureEngine evidence into TechnicalAnalysisEngine; then build an Android-to-backend client contract and backend deployment plan. Local model path remains a provider slot only until an open model/runtime and actual device/server capacity are assessed.


## 15. Continued implementation — closed-candle structure evidence (2026-12-20)

### Implemented
- TechnicalAnalysisEngine.buildReport now accepts an explicit closedCandles input, defaulting to empty for backward compatibility.
- When the supplied candle series is valid, strictly time-ordered, and ends no later than the validated market-data timestamp, the report adds neutral, source-attributed observations for confirmed BOS and approximate FVG/supply-demand zones.
- The engine deliberately does not convert these observations into BUY/SELL instructions. The report remains WAIT-only when inputs are usable and UNAVAILABLE when the quality/indicator gate fails.
- Provisional candles are excluded by contract: callers must pass only closed candles. Future-dated candle sets are rejected from structure evidence.
- Added tests for neutral structure evidence, timestamp provenance, and exclusion of candle sets extending beyond the market-data as-of time.

### Commits
- 2ce56671f1f724e82baa405bbb2726eaf390cccd — integrate closed-candle market-structure evidence into reports.
- 43b5b6456e20b3aec2f3a8050edff84f59820e5b — test structure evidence and timestamp gate.

### Not yet implemented
- No OpenAI or Gemini network adapter, backend gateway, API credentials, or live provider call exists yet.
- No trained PADRA machine-learning model exists yet; current PADRA work is deterministic calculation and validation logic.
- Voice/audio is currently file selection only; no speech-to-text, text-to-speech, or live voice conversation is connected.
- Live market feed and live chart are still absent. The Android UI currently labels displayed values as demo data.
- The newly integrated market-structure evidence is descriptive and approximate; it is not a validated entry-signal engine.

### Next exact work
1. Run CI for the two commits above; resolve any test/build failure before publishing a new APK.
2. Implement an offline-first voice pipeline contract and permission-safe UI states, without claiming speech recognition works until a concrete on-device engine is included and tested.
3. Continue deterministic analysis quality: candle finality, market-data freshness, multi-timeframe alignment, and backtest/forward-test evaluation harness.
4. Evaluate local model feasibility against Android device memory/CPU constraints before selecting or downloading any model weights.
5. For OpenAI/Gemini, prepare a backend-only gateway specification and integration test stubs. Real calls remain blocked on secure backend deployment, provider credentials and cost authorization; do not put keys in the app or public repository.


## 16. Parallel implementation — device voice and provider gateway (2026-12-20)

### Device voice added to Android UI
- Added runtime RECORD_AUDIO permission declaration and a microphone action using Android's installed speech-recognition activity with Persian locale fa-IR.
- Recognized speech is appended to the analysis note field; user can review/edit it before preparing a media request.
- Added device TextToSpeech read-aloud action for the recognized text. Availability and Persian voice quality depend on speech services/voice data installed on the user's phone; this is not a continuous live voice assistant.
- Updated UI wording to distinguish device voice controls from the still-unconnected AI media interpretation and audio-file transcription.

### OpenAI + Gemini gateway template
- Added backend/worker.ts: a server-side Cloudflare Worker-style gateway that calls OpenAI and Gemini concurrently, validates market input shape/order/timestamps, and returns separate provider assessments.
- Added backend/README.md with request contract, secret handling, deployment/security requirements, and zero-cost rule.
- This is code only, not a deployed service. Provider credentials, secure hosting, authentication/rate limiting, privacy review, and explicit cost/deployment authorization remain required before live calls.
- No provider keys are present in Android or source control. The worker does not make trading decisions; deterministic evidence validation and consensus remain mandatory.

### Commits
- 5f5236955d0505cbba67bf90f495594dadf7a04a — add Android speech input and TTS controls.
- ab981d13ff8ee5fe3c0b28540f3f59f63943e452 — declare microphone permission.
- 920ff8ed665d0f8aead24b2235ec9955049514ed — add parallel OpenAI/Gemini gateway template.
- 5d26399203883f5c79898af1fc0706ec9f023a0b — document gateway security and deployment.
- 42bf0c02bead8fb1b079dc4ffd8db5334a4bceba — clarify UI voice/media status.

### Current blockers / next steps
1. Verify Android compile/test after voice changes; inspect CI run 110–114.
2. Add gateway-specific TypeScript tests and authentication/rate limiting before any deployment.
3. Connect the Android client only after a real gateway URL and secure authentication are provisioned; never ship provider secrets in APK.
4. Add chart screenshot payload transport and model vision calls only after explicit user consent, size limits, retention/privacy controls, and backend validation.
5. Add historical labeled dataset/evaluation workflow before claiming a trained PADRA model or signal accuracy.
6. Live market data, macro fair value (XAUUSD + FX), sourced news, and multi-timeframe alignment remain unconnected.


### Gateway hardening follow-up
- Commit 641878e9cec6c6d2092eb835972c4507bdd15cac applies the configured CORS headers to health, validation-error, and successful analysis responses. This remains a deployment template and is not production-authenticated or deployed.


## 17. CI verification and gateway security hardening (2026-12-20)

### Verified
- GitHub Actions runs 50538334248, 50538340571, 50538375065, 50538378364, 50538386724, 50538408149, 50538428183, and 50538447189 all completed successfully. Each Android workflow completed unit tests and assembled the debug APK.
- Latest verified APK artifact: artifact 17330206892 from commit 6915ad9e4344e0299ca01909406351a55dc229b2. APK ZIP integrity passed; SHA-256 f5257ed3f96c12b86aba60b29a24ba4f402f5cf8234ecaaf4262b8c2b07b6423. This artifact predates the gateway security changes below.

### Gateway changes
- Commit c9de805f3e641a382e0841ae1b18d4fed7422105 adds a required server-side PADRA_GATEWAY_TOKEN bearer check, moves Gemini API key from URL query to x-goog-api-key header, and enforces a 256 KB body limit after reading the actual request body (not only Content-Length).
- Commit 305f5cee948fb5c54cba8abb1d19ac533edbbe71 adds Node built-in tests for unauthorized requests, disallowed origins, undersized candles, actual body size limit, parallel provider calls, and Gemini key URL hygiene.
- Commit e5f53a288a4367c8cd7ebd288adf26155dcf6a17 adds Node 22 gateway tests to Android CI.
- Commit b60c9e4708e7409a2569fdc119092d43fa3877f3 documents gateway token configuration and clarifies that bearer token alone is not production-grade user authentication or rate limiting.

### Important status
- The new gateway tests and workflow changes have been committed but their CI run has not yet been verified.
- The bearer token is a basic gate only. Do not deploy or embed a shared token in the APK; proper user/session authentication and rate limiting remain mandatory.
- No API credentials, hosting, or paid provider calls have been activated.
- Android app still does not call the gateway; live data, screenshot vision, sourced macro/news, and a trained PADRA model remain unimplemented.
- The newly downloaded APK is the last verified Android build from 6915ad9e, not a build containing commits c9de805f onward.


## 18. Provider evidence provenance validation (2026-12-20)

### Implemented
- Gateway request validation now rejects malformed indicator values (including RSI outside 0..100), unsupported indicator keys, oversized source labels, and oversized user notes.
- Both OpenAI and Gemini response payloads are validated against a strict schema before being returned.
- Directional provider assessments must include evidence items whose timestamps exactly match one of the supplied candle timestamps. Fabricated or out-of-request timestamps cause that provider response to be rejected.
- Provider confidence is range-checked and text fields are bounded; the gateway returns failed-provider entries rather than trusting malformed model output.
- Added tests for impossible RSI input and fabricated evidence timestamps.

### Commits
- f6c3c55908eb4b1f090c99c23c75a59ed40da6ef — validate provider assessment evidence against input candles.
- e126362f307e289a2189e8285f44892cdd8332b1 — test evidence provenance and indicator validation.

### CI
- Run 121 (50539042525) passed all gateway tests, Android unit tests, and APK assembly.
- Run 123 (50539562908) was queued at the time of this note; its result must be checked before publishing a new APK.

### Remaining limitations
- Gateway remains undeployed; no API credentials or paid calls are configured.
- Bearer token is a basic service gate, not user authentication or rate limiting.
- Provider outputs still require the Android consensus validator; no automated entry/SL/TP is generated.
- No live market feed, screenshot vision upload, or trained PADRA model is connected.


### CI test-fix note
- The first gateway provenance-test commit exposed a syntax error in the test file (an extra closing block). The failure was confirmed from the GitHub Actions job log, not assumed.
- Commits 6cc0f458bd6e300f43f2183fa1b3e47ea31b5ca2 and 130b4190ac0875025a83f3c9e9a50dd1aa4eedd8 corrected the test block closure and removed the redundant final close.
- Run 127 (50539672703) is the verification run for the corrected tests; do not treat it as passed until the job finishes successfully.


## 13. Work continued — image validation and dual-provider vision route (2026-12-20)

### Verified CI
- Run #134, ID `50541776877`: completed successfully.
- Passed: backend gateway + image-input validation tests, Android unit tests, debug APK assembly and artifact upload.
- URL: https://github.com/ali321heydari-jpg/Goldai-/actions/runs/50541776877

### Implemented after that run
- Added `backend/image-input.ts`: validates base64, maximum decoded image size (2 MiB), accepted JPEG/PNG/WebP MIME types, and file signatures; constrains optional instrument/timeframe/note.
- Added `backend/image-input.test.mjs`: five tests for valid image payload, MIME spoofing, malformed Base64, unsupported values and oversize images.
- Added `POST /v1/analyze-image` to `backend/worker.ts`: authenticated route that submits user-provided chart images concurrently to OpenAI vision and Gemini multimodal APIs, validates bounded descriptive JSON, and returns separate provider assessments. It explicitly prohibits entry/SL/TP outputs and describes screenshot interpretation as non-live, non-authoritative context.
- Separate 2.9 MB encoded body limit for image route; no image logging added.
- Added `backend/image-route.test.mjs`: auth rejection, MIME spoof rejection before provider calls, and mocked dual-provider image payload/response validation.
- CI workflow updated to run the new image route test suite as well as previous backend tests, Android unit tests and APK assembly.
- `backend/README.md` documents the route and its not-deployed boundary.

### Current verification status
- The successful run #134 predates the new vision route.
- New CI run #137, ID `50542381292`, was queued at the last check for commit `979365c2d1b6a9ff2b85c9199a69d789dd2bd50e`.
- Runs #135 and #136 were still in progress at the last check. Do not claim the new vision route passed CI until run #137 (or a later run on the final code) completes successfully.
- No endpoint deployed, no provider API call executed, no secrets or paid service configured.
- Android app is not yet connected to this route. Do not describe image analysis as available in the APK.

### Remaining blockers / next actions
1. Verify latest CI, fix any actual test/build failures.
2. Review and implement a secure user-session authentication flow before exposing any gateway to mobile clients; never embed the shared gateway token in APK.
3. Add a concrete Android media upload client only after auth/session design is secure; maintain explicit user consent before sending screenshots.
4. Continue live market-data feed and chart UI work; current chart still uses demo/synthetic values.
5. Keep no-cost rule: no provider credentials, paid requests, hosting or deployment without explicit approval.


## 19. Iranian 18k fair-value calculation foundation (2026-12-20)

### Implemented
- Added `IranianGoldFairValueEngine.kt` with the documented raw-metal formula:
  `(XAUUSD / 31.1034768 grams per troy ounce) × IRR per USD × 0.750`.
- The result is explicitly an indicative raw-metal reference, not a local executable price. It excludes local premium, taxes, fees, spreads, workmanship, and venue-specific quote conventions.
- Calculates the local 18k quote premium/discount against the derived reference.
- Enforces canonical instrument/unit combinations, valid quote values, freshness thresholds, and maximum timestamp skew across the three inputs. Invalid or stale inputs abstain with a typed reason.
- Added five unit tests covering formula/premium arithmetic, unit mismatch, stale input, timestamp skew, and invalid configuration.

### Commits
- `3c317f45f928587f91ea885194199d1c02c56649` — add fair-value engine.
- `a222b539bb0c8e8c89b0db7d604c22710453fd6a` — add fair-value tests.
- `9fdeb614134cb2d826bf409685a40d6f149a6181` — remove unused import.

### Not yet complete
- No market-data providers are connected; this engine cannot produce live fair value until validated XAU/USD, USD/IRR, and local 18k quotes are supplied.
- The calculation is not yet surfaced in the Android UI and has not yet been verified by the next CI run.
- The formula does not calculate the melted-gold quote (mazaneh); its unit/purity convention must be explicitly specified and validated before implementation.
- No provider credentials, paid data, hosting, or deployment were enabled.


## 20. Independent offline technical engine (2026-12-20)

### User requirement
The app's core technical analysis must continue to work without internet and without OpenAI/Gemini. External models are optional assistants, never a runtime dependency for core chart calculations.

### Implemented in source (not yet UI-integrated)
- Added `app/src/main/java/com/goldai/analyst/analysis/OfflineTechnicalAnalysisEngine.kt`.
- The local engine consumes locally stored **closed** OHLCV candles only and has no network/API/model dependency.
- It computes EMA20, EMA50, RSI14 and ATR14 via the existing deterministic `IndicatorEngine`; computes swing/BOS/FVG and approximate supply/demand observations via `MarketStructureEngine`.
- Produces a bounded directional context (bullish/bearish/neutral) from explicit rule scoring, plus evidence, approximate nearest swing support/resistance, data timestamp and warnings.
- It rejects invalid/out-of-order/future data, fewer than 50 candles, and stale cache data. Default offline cache freshness limit is 15 minutes; this is a conservative default, not a universal market rule.
- The result is not an executable signal, order, entry, stop-loss or take-profit. It does not include fresh news, live XAU/USD, USD/IRR or quotes published after the last local cache update.
- Added `OfflineTechnicalAnalysisEngineTest.kt` covering local computation, insufficient history, stale cache, invalid candle and future timestamp cases.

### Commits
- `727f922ab0af08612a14b0bc36d0e2c15b6e3def` — add offline engine.
- `bf2dbe5d07c6fcdb0742489a03f914d714f2cb10` — add offline engine tests.

### Important remaining work
1. Wire local candle persistence and the offline engine into the Android analysis flow and show data age/offline mode clearly.
2. Ensure network failure automatically selects cached local candles; never wait for an AI provider to calculate indicators or market structure.
3. Add a visible offline/online source-status panel and explicit "insufficient/stale data" state.
4. Verify tests and APK build on a CI run whose commit includes both engine and tests.
5. The existing `TechnicalAnalysisEngine` still deliberately returns WAIT-only educational reports; the new offline engine is separate and not yet the UI's default analysis path. Do not claim the app is fully offline-ready until integration and UI tests pass.
6. No API credentials, paid data, hosting, model requests or deployment without explicit user approval.


## 21. Transparent educational scenario engine (2026-12-20)

### User requirement
The user requires rigorous, explainable analysis and clearly displayed signal scenarios with entry, stop-loss and take-profit. Accuracy must be measurable; never imply certainty or guaranteed fills/results.

### Implemented in source (not yet UI-integrated)
- Added `EducationalScenarioEngine.kt` and `EducationalScenarioEngineTest.kt`.
- Produces a review-only BUY/SELL scenario only when the offline directional context is non-neutral and the explicit rule-strength gate is met; otherwise explicitly returns NONE / no setup.
- Exposes entry review zone, stop-loss, TP1, TP2, per-unit risk, reward/risk ratios, invalidation condition, confirmation trigger, rationale and limitations.
- Stop is placed beyond approximate structural level with ATR buffer; targets use a minimum reward/risk gate and R-multiple fallback if the structural target does not meet it.
- Explicit caveats: local cached data only, no current news/cross-market context, no spread/slippage/fees/liquidity modeling, no order execution. Touching entry zone alone is not a trigger.
- Added tests for bullish/bearish geometry, no setup on neutral/weak evidence, and invalid risk/reward configuration.
- This is an educational scenario calculator, not a validated predictive model. The former confidence field was renamed to ruleStrength in commit c1446a3b25ea44260e9925907e8ff577b5248e63. It is an arbitrary mapping from internal rule score, **not** a statistically calibrated probability or chance of success. Scenario gating now uses that explicitly named rule-strength field.

### CI finding and correction
- Run #144 (ID `50545979575`) failed during unit tests. The failing test was the existing `IranianGoldFairValueEngineTest.rejectsQuotesWithExcessiveTimestampSkew`; the fixture unintentionally made the XAU quote stale before reaching the timestamp-skew assertion.
- Corrected the fixture so all quotes remain within stale limits while the inter-quote observation skew exceeds the configured maximum.
- New CI verification is pending; do not claim the offline/scenario changes pass until a run on the corrected commit completes.

### Essential next work
1. Add deterministic tests for scoring boundaries, pivot selection, support/resistance, target geometry, and data timestamp handling.
2. Keep ruleStrength explicitly labeled as an uncalibrated internal score; do not describe it as probability. Any future reliability estimate must come from chronological out-of-sample evaluation.
3. Build a replay/backtest harness including spread, fees, slippage, missed fills, candle-close execution, and no-lookahead rules. Report sample size, win rate, expectancy, max drawdown, profit factor, and confidence intervals.
4. Integrate the scenario into Android UI with explicit entry range / SL / TP1 / TP2 / invalidation / trigger / rationale / data age, and a visible NO SETUP state.
5. Never emit real-money trading prompts or auto-execute orders. No performance claim until reproducible evaluation.


## 22. CI verification and rule-strength terminology correction (2026-12-20)

### Verified
- GitHub Actions run #151 (50546467154) completed successfully on commit 5826b77b61d212b71ae45a17e7600460fbb1d0a5.
- Backend gateway/media validation tests, Android unit tests, debug APK assembly and artifact upload all completed successfully for that commit.
- This verifies source state through the fair-value test-fixture correction. It does not verify the subsequent rule-strength rename commits below.

### Changed after that CI run
- Renamed OfflineAnalysisResult.confidence to ruleStrength in OfflineTechnicalAnalysisEngine.kt so an arbitrary score mapping is not mistaken for statistical probability.
- Added a Persian warning that rule strength is an internal score, not a probability or calibrated win rate.
- Updated EducationalScenarioEngine to gate on ruleStrength, and updated its unit-test fixture and weak-evidence assertion.
- Commits: c1446a3b25ea44260e9925907e8ff577b5248e63; 87c91c0249fb273157b9bb34c1ea2566e07dce86; 08844f68e9fdbcb4f17b3793e6cb72342a9b2581.

### Remaining
- The rename commits still require a fresh CI run.
- Offline engine and scenario engine remain disconnected from main Android analysis UI and local candle persistence.
- Historical replay/backtesting with realistic execution costs and no-lookahead remains unimplemented.
- No APK is being delivered; user requested no install package until the product is complete.

## 23. First chronological historical replay harness (2026-12-20)

### Implemented in source
- Added app/src/main/java/com/goldai/analyst/analysis/HistoricalReplayEngine.kt.
- Added app/src/test/java/com/goldai/analyst/analysis/HistoricalReplayEngineTest.kt.
- Replay requests a signal only after each candle has closed and fills at the next candle open; the signal provider receives only the prefix of candles available at that time.
- If stop and target are both touched within one candle, stop is assumed first as a conservative ambiguity rule.
- Supports quantity, per-unit per-side fees, per-unit per-side slippage, trade ledger, net PnL, win/loss counts, win rate, expectancy, profit factor and peak-to-trough drawdown.
- Rejects invalid configuration, unordered/invalid candles and invalid stop/target geometry. Empty samples report null win rate/expectancy rather than fabricated values.

### Commits
- 489400bb8d4ea069c5c8c066dce8a01848872d52 — add chronological no-lookahead replay engine.
- add379a07a5863bd249ecbfc110abcda40a3bdb5 — add replay engine unit tests.

### Important limitations
- This is a generic replay harness, not yet connected to EducationalScenarioEngine or a strategy signal provider.
- Costs must be converted by the caller into the instrument's price units; taxes, liquidity, funding, gaps and venue-specific fill rules are not modeled yet.
- It does not yet model partial fills, limit-order queue position, position sizing by risk budget, multi-target exits, walk-forward splits or confidence intervals.
- No historical market dataset is bundled; no win-rate or strategy-performance claim can be made.
- A fresh CI run for the ruleStrength rename and replay engine commits has not yet been observed. Earlier run #151 passed before those commits.

### Next exact actions
1. Verify the new replay code and tests in CI; fix any compile/test failures.
2. Add instrument-specific cost and tick-size adapters, explicit gap-through-stop fills, and risk-based sizing as separate tested modules.
3. Add walk-forward evaluation and bootstrap confidence intervals only after real, timestamped historical data is available.
4. Integrate local candle persistence and replay results into the Android UI; keep the app clearly marked demo until a verified data feed exists.

## 24. Scenario-to-replay integration and execution-model corrections (2026-12-20)

### Implemented
- Added `EducationalScenarioReplayProvider.kt`, which feeds each historical prefix into `OfflineTechnicalAnalysisEngine`, passes an explicit historical as-of timestamp, then calls `EducationalScenarioEngine`.
- Only WAIT_FOR_TRIGGER scenarios with complete levels become replay plans. BUY/SELL scenarios map to long/short replay sides; the scenario entry zone is carried into the replay plan.
- Replay now skips an entry if the next candle opens outside the scenario entry zone. This avoids treating every generated zone as an unconditional market entry.
- Corrected a prior accounting defect: slippage was already reflected in entry/exit fill prices and was also subtracted as a fee. Slippage is now applied only to fill prices; `totalCosts` contains explicit fees only.
- Added conservative gap handling: stop gaps fill at the adverse opening price, target gaps at the opening price, both with adverse slippage. Same-candle stop/target ambiguity still resolves to stop-first.
- Invalid replay metrics now use a safe equity fallback rather than propagating NaN/invalid initial equity.
- Expanded replay tests for prefix-only signal input, single-count slippage, entry-zone misses, and gap-through-stop execution.

### Commits
- `e21fd9bffe8ee7c2314b190054b4d9bae1bb2568` — correct replay fills, gap handling and slippage accounting.
- `4e72ce0346c47b5660d5cbbeeca8939236089312` — test replay gaps, entry zones and single-count slippage.
- `87cdbf17d4ed1c1729e15d815171e115df765714` — connect offline educational scenarios to replay provider.

### Boundaries / next work
- This is a source-level integration seam; it is not yet surfaced in Android UI and no historical market dataset has been imported.
- Historical freshness is evaluated against each historical candle's own timestamp; the provider does not fabricate current data or use wall-clock time for old replay samples.
- The scenario engine currently uses its existing ATR/structure rules and TP1 only. It is not a trained or optimized strategy, and ruleStrength is not a win probability.
- Next: add provider tests with deterministic synthetic OHLCV fixtures, add a walk-forward split/evaluation report, then integrate a local historical candle store/import path. Only real, licensed, timestamped datasets can support reliability claims.
- CI for these commits must be checked before claiming the new integration compiles or passes tests. No APK is being delivered.


### Follow-up test arithmetic correction
- Corrected the slippage test's expected arithmetic: with a 100.25 long entry and 109.75 exit at quantity 2, gross PnL is 19.0; round-trip fees are 2.0; net PnL is 17.0.
- Commit: `ec658bf91ca4323ba3c3018862d87e57cb7d26e7`.
- CI for the final test correction has not yet been observed; runs #160–162 for the preceding replay commits were still in progress at the last status check.

## 25. Free offline advanced indicators (2026-12-20)

### User decision
The user approved adding the previously discussed indicators, with a strict no-cost requirement. No paid data, APIs, provider credentials, hosting or deployment may be activated.

### Implemented
- Added `AdvancedIndicatorEngine.kt` with deterministic local calculations for:
  - Wilder ADX14 (trend strength, not direction).
  - Explicitly anchored VWAP (requires valid volume; no implicit timezone/session reset).
  - Bollinger Bandwidth (20-period, 2 standard deviations by default).
  - OBV (requires explicit volume on all input candles).
- Added `AdvancedIndicatorEngineTest.kt` covering ADX history/validity, anchored VWAP math and volume failures, Bollinger bandwidth, OBV signed volume and missing-volume abstention.
- Integrated the additional indicators as neutral supporting evidence in `TechnicalAnalysisEngine.kt`, using only caller-supplied closed candles validated against the report as-of timestamp.
- Descriptions explicitly distinguish ADX strength from direction, disclose anchored VWAP's explicit start, and note OBV's dependence on history start and trustworthy volume.
- All calculations are local and free; no network or external model dependency.

### Commits
- `f47ed480c51aa0327015d8d7f682a85092c5a0d6` — add offline advanced indicator engine.
- `3a9b36b5aeddbf4732a562f9389d81951c40db2f` — add advanced indicator unit tests.
- `dab9fde6beb1737adb7afafbdb24cb86447e9f3a` — integrate advanced indicator evidence into reports.
- `b9edcbfe3c73e4c8e42b0096c25e83aab3046048` — correct report integration to avoid mutating immutable reasons.

### CI status at handoff
- Earlier replay commits #160, #162 failed Android unit tests; replay correction #164 and handoff update #165 passed. Runs #160/#162 failures were confirmed in the unit-test step; inspect logs if revisiting.
- Advanced indicator CI runs #166 (50549002072), #167 (50549006106) were in progress when this note was written; run #168 (50549018602) was queued for the integrated report change. Recheck latest main HEAD and CI before claiming success.
- Do not provide an APK; user explicitly requested no partial APK.

### Limitations / next steps
1. Run CI on the latest integrated commit and fix any confirmed compile/test failures.
2. Add integration tests proving advanced evidence appears in a report only when closed-candle data and volume inputs are valid.
3. Define instrument/timeframe session calendars before presenting a true session VWAP. Current default is an anchored calculation beginning at the earliest supplied candle; the UI must label that anchor and never imply it is a session VWAP.
4. Verify actual volume semantics per data provider. If volume is missing, zero, proxy or estimated, VWAP/OBV must be withheld or clearly qualified.
5. Bollinger Bandwidth needs historical percentile/regime context before labeling a value as unusually compressed/expanded.
6. No historical licensed market dataset is bundled; no predictive performance claims until chronological out-of-sample evaluation with real data.

## 26. Future product vision: proprietary PADRA indicator + intelligent analysis roadmap

### User requirement
The user explicitly wants a proprietary PADRA indicator built later and fully integrated with the app. It must not be a detached chart overlay: it should share the same validated candle model, instrument/timeframe definitions, closed-candle policy, market-structure evidence, alert system, analysis reports, and historical replay/backtest contracts. The indicator should expose inspectable component values and explanations, support Android chart rendering and future web parity, and remain usable offline. Do not start implementation until the core indicator specification and data semantics are defined.

### Product principles
- User expects proactive product and analytical ideas, not merely implementation of suggestions they happen to make. Continue proposing high-value, testable improvements independently.
- Keep all core calculations local/offline and free. No paid market data, APIs, provider usage, hosting, subscriptions, deployment or spending without explicit user permission.
- Educational analysis only; no guaranteed outcomes, no uncalibrated probability claims, no pressure to trade. Prefer explicit WAIT/NO SETUP when evidence is weak or conflicting.
- Every new feature must be measurable in chronological out-of-sample replay, with realistic fees/slippage and no look-ahead leakage before it influences analysis.

### Candidate roadmap (not yet implemented)
1. Proprietary PADRA composite indicator: modular score/state from trend, momentum, volatility, volume quality, market structure and fair-value context. Show component contributions, conflicts, missing inputs and reasons; avoid treating correlated indicators as independent votes.
2. Multi-timeframe confluence: distinguish higher-timeframe regime from lower-timeframe timing; align candle close timestamps and never use unfinished higher-timeframe bars.
3. Market regime classifier: trend, range, compression, expansion/high volatility, transition/uncertain. Use ADX, Bollinger bandwidth percentiles and price/structure context; calibrate thresholds per instrument/timeframe.
4. Liquidity and structure toolkit: confirmed swing levels, sweep/reclaim candidates, BOS/CHoCH, FVG/imbalance and supply-demand zones, each with freshness, touch count, invalidation and confirmation state.
5. Signal quality / abstention layer: explicit NO SETUP; evidence completeness, data quality, conflict score, spread/volatility suitability, stale-feed detection and scenario invalidation. Do not call heuristic strength a probability.
6. Explainable scenario journal: save analysis snapshots and later compare forecast assumptions with subsequent closed candles; record what was right/wrong and categorize failure causes.
7. Replay lab: walk-forward/out-of-sample evaluation, realistic costs, parameter stability, regime/timeframe breakdown, confidence intervals and benchmark comparisons; prevent tuning to a single historical period.
8. Data integrity monitor: candle gaps, duplicates, out-of-order timestamps, stale data, suspicious OHLCV, missing/proxy volume, instrument-specific unit/price-scale checks.
9. Visual chart layer: overlay PADRA indicator, zones, structure labels and invalidation markers with Persian explanations; keep rendering and numerical calculations in sync.
10. Alert engine: user-configurable educational alerts for confirmed close, zone approach, structure break, volatility expansion and data-quality failures; no auto-execution.
11. Instrument-aware fair-value context: optional Iranian gold fair-value calculation from synchronized XAU/USD and USD rates, with source timestamps, spread/deviation and stale-input warnings; never silently mix asynchronous quotes.
12. Privacy-first offline journal and export/import of candle sets/reports; no cloud dependency for core workflows.

### Suggested build order
A. Complete and validate current advanced indicators and main analysis integration.
B. Improve candle persistence, source/volume semantics and data-quality monitoring.
C. Implement market regime classifier and multi-timeframe alignment.
D. Specify proprietary PADRA indicator contract and UI before implementation.
E. Connect it to chart rendering, report explanations, alerts and replay.
F. Validate with chronological walk-forward/out-of-sample datasets before making performance claims.

### Proprietary indicator design constraints
- Define a versioned contract and deterministic formula before coding.
- Return a state (e.g. bullish/bearish/neutral/uncertain) plus transparent component scores; never present the composite score as a win probability.
- Include warm-up requirements, null/missing-data behavior, timestamp/as-of metadata and closed-candle semantics.
- Normalize across instrument price scales and test separately per instrument/timeframe.
- Avoid repainting: confirmed pivots/structure must not be backdated as if known earlier; provisional values must be visually distinct.
- Add unit, property, prefix/no-look-ahead, integration and replay tests.
- Expose the same calculations to Android and future web clients through a shared deterministic specification.


## 27. Expanded PADRA intelligence roadmap (2026-12-20)

- User approved adding the previously proposed PADRA product/analysis ideas and requested further proactive concepts.
- Added the dedicated durable roadmap: `docs/PADRA_INTELLIGENCE_ROADMAP.md`.
- It consolidates all 13 prior roadmap requirements and adds 35 further proposals across analysis intelligence, research/validation, user experience, data trust, privacy and Android/web parity. Major additions include evidence dependency graphs, scenario trees, regime-conditioned rules, volatility-normalized diagnostics, breakout quality, zone lifecycle, event library, fair-value sensitivity, blind forecast protocol, calibration gates, robustness stress tests, parameter sensitivity, multiple-testing controls, benchmark comparisons, MAE/MFE path diagnostics, dataset fingerprints, rule retirement, PADRA Confidence Map, historical analysis timeline, "Why not?" explanations, snapshot diffs, voice reports, learning mode, session reviews, accessibility, source trust registry, quote synchronization, CSV/JSON import, encrypted local workspace, conformance tests, feature rollback and privacy audit panel.
- The roadmap explicitly marks these as planned, not implemented. It preserves zero-cost/offline-first constraints, no automatic execution, no uncalibrated probability claims and strict no-lookahead rules.
- New roadmap commit: `87b5a002b9cd1a411845a05896989923a27bc1a2`.
- CI review found push run #171 (ID `50549377377`) for earlier HEAD `14c549b` completed **failure** during unit-test compilation. Backend validation passed; Kotlin production sources compiled; failure was a nullable expected value passed to JUnit `assertEquals` in `AdvancedIndicatorEngineTest.kt` (anchored VWAP assertion).
- Corrected the test to assert the non-null value explicitly. Fix commit: `b4c3d27b8037937d68ecd695a8be1831cc62f620`.
- The fix and roadmap commits landed around the same time; verify the latest main HEAD and CI run before claiming the correction is validated. APK assembly was skipped in failed run #171. No APK is being delivered.
- Next: verify current main HEAD and run CI; if tests pass, continue by checking ADX Wilder reference-vector correctness and adding report-integration tests for closed-candle/volume gating.


## 28. Live multi-market charts and final product-design requirements (2026-12-20)

- User explicitly confirmed future live-chart connectivity for forex and other markets. Added section 49 to `docs/PADRA_INTELLIGENCE_ROADMAP.md`: FX, XAU/USD, metals, commodities/energy, indices/equities and optional additional market categories subject to legal/regional/product constraints.
- Architecture requirements: provider-neutral adapters; separate ingestion/chart/analysis/execution; streaming plus polling fallback; symbol/contract/session/timezone normalization; bid/ask vs last/mid; source/receive timestamps; reconnect/backoff/heartbeat/gap recovery; provisional-vs-closed candle distinction; historical backfill; official API/license compliance; no embedded secrets; explicit cost approval.
- Initial sequence: local CSV/JSON imports and offline chart data first, then a verified free provider adapter only if its license, availability and reliability are suitable. Paid feeds, hosting or backend spend require explicit user approval.
- User wants visual appearance and user experience polished in the final phase, not prematurely. Added section 50-51: premium distinctive PADRA identity (restore selected crowned golden lion/P asset when available), Persian RTL, progressive disclosure, readable charts, low-clutter dashboard, onboarding/demo, accessibility and final visual design gate.
- User asked for addiction/dependency-oriented psychological design. Do not implement addictive or coercive dark patterns. Reframed product goal as ethical engagement through trust, clarity, measured reliability and user control. Explicitly prohibit FOMO pressure, fake scarcity/social proof/performance, shame, compulsive notification patterns or claims users cannot trade independently. Measure comprehension, false-confidence, alert fatigue and user satisfaction rather than session length.
- Added live-data and UI acceptance tests for stale feeds, reconnect, timestamp skew, duplicates, gaps, provisional candles, market sessions and contract metadata.
- Roadmap update commit: `574e6bdb98accc01a2f21f8a9a8bc2ec57f403fc`.
- Reminder: roadmap entries are planned, not implemented. Maintain zero-cost/offline-first approach; no paid services or provider calls without approval. Continue checking latest CI after the prior test fix before claiming validation.


## 29. Zone taxonomy, strategy library and first lifecycle implementation (2026-12-20)

### User-approved scope
- User approved adding all newly proposed PADRA ideas and asked to continue implementation autonomously.
- Added roadmap sections 52-55 covering expanded zone taxonomy, strategy families/governance, initial zone lifecycle implementation boundary, and additional ideas such as session/auction maps, multi-resolution zones, pattern grammar, rule-interaction audits, synthetic/adversarial tests and data lineage.
- Roadmap commit: `08265b60246ff47d4eb758a894a26f1c1293a1b9`.

### CI failure diagnosed and corrected in source
- Main HEAD before this work was `5f5e63f9172e8711d6655a2a78a91b34ca450b68`.
- Workflow run #176, ID `50550832261`, failed at `testDebugUnitTest`: 103 tests completed, one failed. Backend validation and Kotlin production/test compilation succeeded; APK assembly was skipped.
- Exact failing test: `AdvancedIndicatorEngineTest.anchoredVwapUsesOnlyCandlesAtOrAfterExplicitAnchor`, line 34.
- Root cause: test expected typical price using open instead of low, while the implementation correctly uses (high + low + close) / 3. Corrected only the expected-value fixture to use low.
- Fix commit: `d8807742c87be367c35a2c729bcc5fc9c891a496`.
- No passing CI run has yet been observed after this fix; do not claim tests pass.

### New implementation
- Added `ZoneLifecycleEngine.kt` with FRESH / TESTED / INVALIDATED states, OHLC overlap touch counting, first/last touch timestamps, close-based invalidation by zone polarity, and exclusion of formation/earlier candles.
- Added `ZoneLifecycleEngineTest.kt` for formation-candle exclusion, repeated touches, bullish/bearish invalidation and invalid-input handling.
- Source commit: `897d5c3f4f2534b5c58c01e1d33f3959cce3ca1c`.
- Test commit / current observed main HEAD at time of this note: `f3d412b86ec53bd321d3d9a4033c9b6c0b8750ed`.
- Roadmap update followed as noted above.
- Important limitation: lifecycle engine is currently standalone, not integrated into analysis reports or chart UI. Touches are OHLC approximations; actual intrabar sequence and resting liquidity are unknown.
- GitHub Actions query for push runs associated with `f3d412b86ec53bd321d3d9a4033c9b6c0b8750ed` returned no runs. Recheck repository Actions; do not infer CI success from source commits.

### Next exact engineering actions
1. Confirm all commits are present on main and inspect latest CI.
2. Run/trigger the existing Android workflow through an authorized mechanism if available; otherwise make a minimal meaningful source/test push and inspect its run.
3. Validate the ADX Wilder calculation against a published numeric reference vector; current boundedness-only test is insufficient.
4. Add report-integration tests proving zone lifecycle consumes only validated closed candles and reports freshness/touches/invalidation without look-ahead.
5. Define versioned strategy contracts and no-trade/abstention semantics before implementing individual strategy rules.
6. Continue zero-cost/offline-first; no paid feeds, model APIs, hosting, provider calls, deployment or auto-execution without explicit approval.
7. Update this handoff after the next meaningful implementation session.


## 30. Final quality gate and direct Android installation requirement (2026-12-20)

### User requirements
- User explicitly requires that no known problem/error remain at project completion.
- Explain honestly that absolute zero defects cannot be guaranteed for software; release policy is zero known release-blocking/high-severity defects, all required gates passing, and no unresolved known defect without explicit risk acceptance.
- User reports prior APK links led to a file browser/downloaded files flow, requiring manual navigation through Downloads/settings. Final delivery must instead be a direct standalone APK asset link that opens Android's package installer after download/open, subject to Android's normal permission prompt. Never claim Android security prompts can be bypassed.
- Do not provide partial APKs. Final installation link only after complete release candidate passes.

### Repository inspection
- `app/build.gradle.kts` currently contains:
  - namespace `com.goldai.analyst`
  - applicationId `com.goldai.analyst.test`
  - minSdk 26, targetSdk 35
  - versionCode 2, versionName `0.1.1-test`
  - no explicit release signing configuration observed.
- `.github/workflows/android.yml` runs backend tests, `gradle testDebugUnitTest`, `gradle assembleDebug`, and uploads `app/build/outputs/apk/debug/app-debug.apk` as a GitHub Actions artifact named `Padra-Gold-AI-Analyst-debug`.
- Actions artifact download is not the desired direct standalone APK link; it commonly arrives as an archive. Final distribution should attach a standalone `.apk` file to a versioned GitHub Release and provide the direct asset URL.
- Release signing key must be stable across versions for in-place upgrades. Never commit keystore/passwords. Protected CI secrets require owner provisioning. A throwaway debug key is not acceptable for public updates.
- Before first public distribution, review package ID and version values carefully. Do not change applicationId after distribution without a deliberate migration plan.

### Roadmap
- Added section 56 to `docs/PADRA_INTELLIGENCE_ROADMAP.md`: zero-known-critical-defect release gate, exact-commit build provenance, artifact SHA-256, signing fingerprint, clean install/upgrade/device checks, direct standalone APK release asset, and Android package-installer flow.
- Roadmap commit: `a83b70bfa6472d1d5a8fb5fa5d4db69a092eaaf3`.

### Acceptance gates before final delivery
1. Unit, integration, regression, static/lint and dependency/security checks pass on the exact release commit.
2. Install and launch on representative Android versions/devices; test clean install and upgrade over the previous signed version.
3. Validate RTL, permissions, offline/data-error states, persistence/migrations, accessibility, performance and crash-free core flows.
4. Sign with stable release key; verify signature continuity and monotonically increasing versionCode.
5. Publish standalone APK asset (not ZIP) and test its direct URL on Android browser.
6. Confirm downloaded APK opens Android Package Installer; document only unavoidable platform permission prompts.
7. Record checksum, version, signing fingerprint, CI run and known limitations. No release link before these checks.

### Current state / next work
- No standalone release APK or public release asset exists.
- No stable release signing secret has been provisioned/verified.
- CI after recent commits has not been observed as passing. Do not claim release readiness.
- Next: verify current workflow and CI; add release build/signing workflow only after deciding a safe secret-provisioning process; do not generate or publish a final release before owner approval of signing-key setup.


### CI status update after the above work
- Verified GitHub Actions run #179 (`50551626831`) for commit `f3d412b86ec53bd321d3d9a4033c9b6c0b8750ed`: **success**. Backend tests, Android unit tests, debug APK assembly and artifact upload all succeeded.
- Verified run #180 (`50551663224`) for roadmap commit `08265b60246ff47d4eb758a894a26f1c1293a1b9`: **success**, including unit tests, debug APK assembly and artifact upload.
- Verified run #181 (`50551701682`) for handoff commit `4105f6c97ac3ee4f0909d02502d00495ba420b54`: **success**, including unit tests, debug APK assembly and artifact upload.
- The release-gate roadmap commit `a83b70bfa6472d1d5a8fb5fa5d4db69a092eaaf3` triggered run #182 (`50552084496`), and the following handoff commit `b3422935731ae7d31c027aaf77489f860ed29ed3` triggered run #183 (`50552106336`). Both were queued at last check; recheck before claiming these exact commits pass.
- These passing runs establish that the earlier zone lifecycle implementation and tests compile and pass the repository's existing automated workflow. They do not prove zero defects, device installation behavior, release signing or final product completeness.


## 2026-12-20 continuation checkpoint

### Verified repository and CI state
- Main branch HEAD: `849ae5edd2ec8f6c3c5112f01f82766216fbdce7` (`849ae5e`), commit message: `Record successful zone lifecycle CI runs`.
- Latest Actions run: #184, ID `50552142978`, for that exact HEAD; **completed / success**.
- Its single build job completed all listed steps successfully: backend gateway/media validation tests, Android unit tests, debug APK assembly and artifact upload.
- This is CI evidence for source/build correctness on the runner only. It is not a production release, not a signed release APK, and not proof of installation on a physical Android device.
- Runs #182–184 were reported successful in the prior checkpoint; #184 is now explicitly re-verified.

### Current implementation review findings
- `ZoneLifecycleEngine.kt` exists and has tests. It computes FRESH / TESTED / INVALIDATED from OHLC overlap and close-based invalidation, strictly excluding the formation candle and earlier candles.
- The zone lifecycle engine is **not yet integrated into `TechnicalAnalysisEngine.buildReport` or any chart UI**. Its OHLC-derived touch count is heuristic; it cannot reveal intrabar ordering or resting orders.
- `TechnicalAnalysisEngine.kt` already emits neutral descriptive evidence for EMA/RSI/ATR, optional fixed-range volume profile, ADX, anchored VWAP, Bollinger bandwidth, OBV, BOS and approximate structure zones. The report remains WAIT-only / educational.
- `AdvancedIndicatorEngine.kt` has Wilder-style ADX, explicitly anchored VWAP, Bollinger bandwidth and OBV. ADX still needs an independent numerical reference-vector test for seed/index correctness; VWAP anchor semantics and the validated closed-candle prefix should receive additional regression tests.
- `OfflineTechnicalAnalysisEngine.kt` remains local-only and depends on caller-supplied closed candles. It has no live news, XAU/USD or USD/IRR feed.
- `EducationalScenarioReplayProvider.kt` connects the offline educational scenario builder to chronological replay, but deterministic provider-level integration fixtures and robust walk-forward/holdout evaluation remain outstanding.
- The current analysis report and Android UI are not yet a complete end-user product. The core engine is materially further along than the interface/data/release layers.

### Next exact engineering sequence
1. Add report-level zone lifecycle summaries using only the same validated, closed-candle prefix used for market-structure evidence. Keep lifecycle evidence neutral and descriptive; do not score it as a probability or signal.
2. Add deterministic report integration tests covering fresh, tested and invalidated zones, formation-candle exclusion, malformed/out-of-scope candles and no-look-ahead behavior.
3. Add independent numerical reference tests for Wilder ADX and edge-case tests for anchored VWAP and advanced-indicator candle-prefix validation.
4. Define versioned strategy contracts and no-trade/abstention semantics before implementing a strategy library. Keep all strategy outputs educational and non-executable.
5. Prioritize a usable Android chart/report/journal flow and local data import before any provider-dependent live feed.
6. Continue zero-cost/offline-first. No paid market data, model API usage, hosting, subscriptions, deployment or spending without explicit user permission.
7. Do not publish an APK until release signing, package identity, clean-install/upgrade tests and direct APK asset delivery are resolved and device-tested.

### Progress estimate (planning estimate, not a test metric)
- Overall first-product completion is estimated at approximately 30%. The offline calculation/research engine is substantially implemented; live data, full Android UI, user workflow, validation on real historical datasets, release signing and physical-device delivery remain major work.


## 2026-12-20 engineering update — zone lifecycle report integration

- Added report-level integration of `ZoneLifecycleEngine` in `TechnicalAnalysisEngine.kt`.
- Lifecycle now evaluates swing highs/lows, FVGs and heuristic supply/demand zones using one shared validated chronological closed-candle prefix. Future, malformed, unordered or otherwise invalid candle sets are excluded by the common prefix validator.
- Reports now expose neutral descriptive evidence for lifecycle counts (fresh/tested/invalidated and estimated OHLC overlaps) and zone-type counts. This remains educational evidence, not a probability, forecast or execution signal.
- Corrected structure-zone timestamps to avoid look-ahead: swing pivots are timestamped at the close of the right-side confirmation candle, not the earlier pivot candle; heuristic supply/demand zones are timestamped at the displacement candle that makes the candidate identifiable. FVGs remain timestamped at their third/formation candle.
- Added report integration tests for FVG lifecycle progression and rejection of a candle set containing future data relative to the quality-gate cutoff.
- Commits:
  - `d4db82e003f56c5d8336a12a645c55e8da676a6a` integrate lifecycle evidence in reports.
  - `8a7b1b51515b1298af5bea2a8cde8f6a1c67e2f6` timestamp zones at confirmation to prevent look-ahead.
  - `fb3cb0fdabd826ede9816ffc19e20dfcacd756e2` add report integration tests.
- CI for commits above: run #186 and #187 were in progress and run #188 was queued at the time of this checkpoint. Do not mark this integration verified until run #188 completes successfully.
- Next: inspect run #188; if it fails, fix the exact cause and rerun. Then add independent numerical reference tests for Wilder ADX and anchored VWAP edge cases, and inspect the Android app's actual user-facing flow before expanding engine scope.


## 2026-12-20 engineering update — ADX boundary correction

- Independent review found an off-by-one history requirement in `AdvancedIndicatorEngine.adxWilder`: the first valid Wilder ADX can be produced from exactly `2 * period` candles, but the implementation required `2 * period + 1`.
- Corrected the minimum history check and the Persian insufficient-history warning.
- Updated the boundary test to require 27 candles to return null and 28 candles to produce a value for period 14.
- Added deterministic directional reference vectors: monotonically rising and falling directional movement must yield ADX 100; a flat series must yield ADX 0. These test the numerical behavior independently of the implementation's own output.
- Commits:
  - `5d4bf0217e8d131cca9b917bcd5317c9e208ba84` fix ADX minimum history boundary.
  - `ac24fab85fc200b1228968a432d1546185470586` add ADX reference-vector tests.
- CI runs #186–190 were still queued/in progress at checkpoint time; run #190 corresponds to the latest code commit. Verify the latest run before claiming success.


## 2026-12-20 CI failure investigation and correction

- Investigated failing CI runs #186–192 rather than treating the earlier implementation as complete. Unit-test logs showed two regressions:
  1. Existing test `closedCandleStructureIsIncludedAsNeutralEvidence` still expected the established evidence ID `market-structure-zones`; the integration had unintentionally renamed it. Restored the stable ID.
  2. New lifecycle integration fixture supplied only five candles, below `MarketStructureEngine`'s minimum of seven for pivot strength 2, so no structure zones were generated. Expanded the fixture to seven valid candles and moved the as-of timestamp to the final candle.
- The latest inspected failing run #192 had 111 tests, with exactly those two test failures; Kotlin compilation itself succeeded. The ADX test changes compiled.
- Fix commits:
  - `acf85a13bc0fc2da3ecfcb5cdfd4174e235d7ee4` preserve the existing evidence identifier.
  - `8890ac936bffc5154671415343795d27ae3e88c7` correct the lifecycle fixture and as-of cutoff.
- CI run #193 for the identifier correction was in progress; run #194 for the fixture correction was queued at checkpoint time. Verify run #194 before declaring tests green.
- No APK is being distributed. Release and physical-device verification gates remain unchanged.


## 2026-12-20 engineering update — CI recovery and VWAP/UI hardening

- Re-checked GitHub Actions after the previous checkpoint:
  - Run #194 (commit `8890ac936bffc5154671415343795d27ae3e88c7`) completed successfully.
  - Run #195 (handoff commit `2ecc705fe377b5c195002b683d6b9f28d082dc39`) completed successfully.
  - Both completed backend gateway/media validation tests, Android unit tests, debug APK assembly and artifact upload. This verifies those exact commits; subsequent commits still require their own CI result.
- Added anchored VWAP regression coverage:
  - zero-volume bars are ignored when positive volume remains;
  - anchor timestamp is inclusive;
  - anchor after the latest candle returns null;
  - unordered input is rejected even when the malformed ordering is before the selected anchor.
  - Commit: `0b767cf686df37a5894eee00d44cb6add9c51cd0`.
- Reviewed the Android demo interface and corrected two clarity/quality issues:
  - voice transcript concatenation now inserts a real newline instead of the two literal characters backslash+n;
  - the chart explicitly states that its demo series has a fixed one-minute interval and that changing the request timeframe does not resample the displayed data. This prevents a misleading impression that the chart changes timeframe.
  - Commit: `3702193be4894c5de1d936b2471419b923112084`.
- The two latest changes were committed sequentially. Their CI runs must be checked before claiming these new changes pass.
- Current UI remains a clearly labeled demo shell. Media is previewed and request metadata validated locally; no AI media request is sent. The chart is synthetic and not a market feed. The timeframe selector is request metadata only, not a resampling engine.
- Next: verify CI for commits `0b767cf` and `3702193`; then prioritize a real local CSV candle-import and validation path, so the existing offline analysis engine can receive user-supplied historical data without paid providers or network access. Keep the import format explicit and reject malformed, unordered, duplicate-time, or incomplete OHLCV rows rather than silently repairing them.


## 2026-12-20 engineering update — first local historical-data import path

- Latest CI check before this work: runs #196, #197 and #198 all completed successfully, including unit tests, backend validation and debug APK assembly.
- Added `CandleCsvParser` as a dependency-free strict parser for local historical OHLCV files:
  - comma or semicolon delimiter;
  - UTF-8 BOM handling and quoted CSV cells;
  - standard English headers plus common aliases;
  - Unix epoch milliseconds or ISO-8601 timestamps with explicit timezone;
  - optional volume column; decimal separator remains dot;
  - rejects invalid OHLCV, negative values, non-finite numbers, missing required columns, malformed quotes, duplicate/out-of-order timestamps, empty datasets and oversized input;
  - all-or-nothing behavior: if any data row is invalid, no partial candle list is returned; input is never silently sorted, repaired or dropped.
  - 25 MB text and configurable row-count safety limits.
- Added parser regression tests for standard/alias headers, UTC timestamps, optional volume, semicolon delimiter, BOM/quoted headers, ordering, OHLC validity, malformed rows, invalid values and limits.
- Commits:
  - `ccf7e67e6ce44b9d56a77fd7c5b03659ad6aa4e6` parser.
  - `bffd61c4e888e330a5e57e8cdf41cdbe145e4d52` parser tests.
  - `1a3b9e72deaffdf23c3d85b3b2f0da4a4e0a409c` corrected ISO timestamp test vector and covered quoted headers.
  - `d8c9f030be73b2e6bf2597599a48b1f5613c207d` Android local CSV picker and validation status.
- Android UI now lets the user choose a local CSV file, validates it off the main thread, and reports accepted candle count and latest timestamp. It explicitly states that validated data is not yet connected to the displayed chart or analysis engine. It also warns that candle closure, timeframe/instrument identity and historical continuity require separate verification.
- CI runs #199 (parser), #200 (parser tests), #201 (test-vector correction), and #202 (Android UI integration) were in progress/queued at the time of this update. Do not claim these commits passed until the latest relevant run completes successfully.
- Important limitation: CSV timestamps in this first version are epoch milliseconds or ISO-8601 with an explicit offset; epoch seconds are intentionally not guessed because seconds-versus-milliseconds ambiguity can shift data by decades. Multi-line quoted CSV cells are not supported. The parser is intentionally conservative.
- Next high-value engineering step: add a dataset diagnostics/passport layer (timestamp range, median interval, gaps, volume coverage, and instrument/timeframe provenance) and only then connect imported candles to the offline analysis engine with a historical/replay mode that does not confuse old data with live data.


## 2026-12-20 engineering update — dataset integrity passport and CSV import UI

- Added `CandleDatasetDiagnosticsEngine` and immutable diagnostics output:
  - candle count and first/last timestamps;
  - median and largest observed interval;
  - gap count using a robust median-interval threshold (greater than 1.5× median);
  - volume coverage percentage;
  - observed low/high price bounds;
  - warnings for short history, gaps, missing volume and single-candle datasets.
- Diagnostics rejects empty, invalid, duplicate-time and unordered input instead of attempting repairs.
- Added deterministic tests for median interval, price range, volume coverage, large-gap detection, single-candle behavior and invalid input.
- Integrated the diagnostics into the Android CSV-import summary. The user can now see structural file quality immediately after import. The app still explicitly does not treat the imported dataset as a live feed or silently connect it to the synthetic demo chart.
- Commits:
  - `3021066d44c2ca21c18cf52a8ed4327635c43f5a` diagnostics engine.
  - `1736cf44314c5f3d3632e6b8e26c6ef33882fa5c` diagnostics tests.
  - `21d5221bcd500a4926adb6e06beff02df4931a2e` UI diagnostics integration.
- CI investigation: run #199 (parser-only commit) succeeded. Run #200 (parser tests at commit `bffd61c`) failed with one failure in `parsesIso8601UtcAndOptionalVolume`; the failure was at the success assertion. The ISO timestamp parser was then hardened to try canonical `Instant.parse` first and explicit-offset `OffsetDateTime.parse` second in commit `603fce8994ea9c8fcab2a514786f85084f118b63`. This is a targeted correction, not yet verified by CI at the time of this note.
- Runs #201–207 were in progress or queued at checkpoint time. Verify the newest run after all queued commits before marking this series green.
- Quality note: CSV file-size checks use provider-declared file size when available and the parser enforces a 25 MB character limit after reading. A future hardening step should stream-read with a hard byte cap even when a document provider omits size metadata, rather than relying only on the post-read parser limit.
- Next: verify CI, then harden bounded stream reading and add a golden end-to-end import fixture that checks parse → diagnostics → offline analysis readiness without treating historical data as current market data.


## 2026-12-20 continuation — contradiction review and bounded import

### Implemented
- Added `AnalysisConsistencyChecker.kt` and unit tests. The independent review layer checks report-contract validity, duplicate evidence IDs, instrument provenance mismatch, evidence timestamp beyond report generation or data cutoff, mixed supporting/contradicting evidence, scenario/evidence disagreement, and multi-timeframe context. Blockers are separated from review warnings and informational context. It does not create a market direction or probability.
- Corrected scenario consistency semantics: `SUPPORTS` and `CONTRADICTS` are relative to the report scenario, so both BUY and SELL compare the report's supporting and contradicting groups rather than hard-coding bullish/bearish polarity.
- Hardened Android CSV import: stream is read in 8 KiB chunks with a strict 25,000,000-byte cap before UTF-8 decoding. This protects the app when a document provider does not report file size; parser's independent character cap remains in place.

### CI
- Earlier CSV parser fallback and diagnostics work: runs #201–208 completed successfully except the superseded run #200, which failed before the ISO parsing correction.
- New CI runs at checkpoint: #209 (checker source) in progress; #210 (checker tests), #211 (bounded CSV stream), and #212 (scenario consistency correction) queued. Do not mark the new feature verified until the latest runs complete.
- Latest relevant commits: `f99525a` checker; `d4797d3` checker tests; `a658881` bounded stream; `f324107` scenario consistency correction.

### Next exact actions
1. Poll runs #209–212; inspect failing job logs and fix any compile/test issue.
2. Integrate checker into the analysis report/UI only after confirming the app's report production path; display blockers as "analysis withheld" and warnings as "review required", never as trade instructions.
3. Add deterministic tests for report-to-UI status mapping and keep dataset provenance (symbol/timeframe/source) explicit user-supplied metadata; never infer it from OHLC values.
4. Continue offline-first and no-cost. No provider/API spend, live feed, hosting, deployment, or automated execution without explicit approval.

- Follow-up roadmap commit: `bb03e1e` adds section 57 specifying the independent contradiction/provenance review layer and severity semantics.
- CI checkpoint after the latest code/docs commits: #209–212 were still in progress and #213 (roadmap documentation) was queued. No success claim is made for those runs yet.
- Important integration boundary: the checker is implemented and unit-tested in source, but it is not yet connected to the report-generation/UI path. Next step is to verify the report lifecycle and then surface BLOCKER/WARNING/INFO states in UI without turning them into trade instructions.

- Added `AnalysisControlRoomEngine.kt` and unit tests. It aggregates independent report-consistency review with candle dataset diagnostics into CLEAR / REVIEW_REQUIRED / BLOCKED. Missing passport, gaps and partial volume coverage require review; provenance/contract blockers dominate and block the report.
- Test fixture correction: control-room clear-path tests use 60 candles to avoid the dataset engine's intentional short-history warning.
- New CI for control-room source/tests and roadmap is pending at the current checkpoint; verify before claiming pass.


## 2026-12-20 continuation — evidence-chain traceability

### Implemented
- Added `EvidenceTraceabilityEngine.kt`: consistency findings resolve to exact report evidence IDs, instrument, timeframe, source, polarity, summary and observed timestamp.
- Added timestamped dataset issues to `CandleDatasetDiagnosticsEngine`: time-gap issues identify the previous/current candle timestamps plus observed and expected interval; missing-volume issues identify the exact candle timestamp.
- Connected trace entries to `AnalysisControlRoomResult.traceability`. The control room now carries both aggregate status and drill-down provenance records.
- Added unit tests for provenance mismatch, data-cutoff mismatch, exact gap boundaries, missing-volume candle timestamps and clean datasets.
- Corrected the earlier control-room test fixture compile issue by defining its local candle factory.

### CI diagnosis and verification
- Runs #216 succeeded for the control-room engine source.
- Runs #217–220 failed in unit-test compilation/execution. The failures were traced to the control-room test fixture: an undefined `candle(...)` helper in the provenance test, plus a short-history warning in the original clear-path fixture. The helper is now defined and the healthy fixture uses 60 candles.
- The evidence-traceability code and tests were committed after this correction. Their CI results must be polled before marking the work verified.
- Existing Android UI still does not display a drill-down trace view; traceability is exposed by the analysis/control-room API. CSV import remains validation/diagnostics only and is not silently treated as a live feed or connected analysis result.

### Latest commits
- `fb34fdc` fix control-room test candle fixture.
- `9b943b7` add timestamped dataset integrity issues.
- `4e52ae5` add evidence-chain traceability engine.
- `f3d71f0` add traceability tests.
- `68af664` connect traceability to control room result.
- `5db20c1` assert traceability exposure in control-room tests.
- `92bd785` document roadmap section 59.

### Next
1. Poll CI for the latest commits and inspect any failing unit test logs.
2. If green, add a focused report-review UI that renders each trace finding and exact evidence/candle timestamp; only after a real historical report-generation path is available.
3. Build an end-to-end historical import → metadata declaration → validation → report → control-room → trace workflow without treating historical data as current.
4. Keep all work offline/no-cost; do not activate paid APIs, live feeds, hosting, deployment, or automated execution without explicit approval.


## 2026-12-20 continuation — historical CSV analysis and UI integration

### Implemented
- Added `HistoricalCsvAnalysisPipeline.kt`: validated local CSV candles → dataset diagnostics → IndicatorEngine → MarketDataQualityGate → TechnicalAnalysisEngine report → AnalysisControlRoom review → evidence traceability.
- Historical quality is evaluated relative to the final candle timestamp (not current wall clock), so old CSV data is not falsely marked as a live quote. The report still records its actual generation time and data cutoff.
- Instrument and timeframe are explicit user-selected metadata; the CSV parser cannot prove them. The pipeline states this limitation and never silently re-labels or repairs data.
- Insufficient history produces an UNAVAILABLE report rather than invented indicator values or a directional scenario.
- Added declared-timeframe integrity check: median observed interval differing from the selected timeframe by >20% creates a warning and a traceable issue. This is a review threshold, not a claim that all market sessions have perfectly regular bars.
- Android CSV import now calls the historical pipeline and renders control-room status, selected metadata, regime, evidence count, notices and exact evidence/dataset trace details.
- The CSV report is independent of the synthetic demo chart; imported history is not mislabeled as live or automatically merged into the demo series.

### Tests added
- Valid historical report and clean control room.
- Insufficient history abstention.
- Exact gap-boundary trace.
- Rejection of future/invalid dataset.
- Declared timeframe mismatch detection and traceability.

### Latest commits
- `e4823ab` historical CSV pipeline.
- `522b770` pipeline tests.
- `de1d603` Android CSV report and trace UI.
- `4527f04` dataset timeframe mismatch issue type.
- `67e2833` observed-vs-declared cadence guard.
- `0120f02` cadence mismatch test.
- Roadmap section 60 and this handoff update follow.

### Verification status at handoff
- Previous traceability/control-room batch (#221–228) passed CI.
- Historical pipeline, Android integration and cadence-guard CI runs (#229 onward) were still running at last poll; poll latest Actions before claiming success.
- Important next steps: inspect CI results, fix any compile/test failures, then improve historical metadata capture and present a clear data-source passport. Do not claim CSV data is closed/live, and do not infer instrument identity from OHLCV alone.


### Additional integrity clarification
- Historical CSV reports now explicitly state that OHLC price unit/currency cannot be inferred reliably from generic OHLCV columns. The user must verify unit/currency against the originating export.
- Initial pipeline CI exposed an overstrict test assumption: an otherwise structurally valid report can legitimately carry consistency trace entries (for example mixed/overheated evidence), so a clean dataset test must assert absence of dataset-integrity issues rather than absence of every report finding or force CLEAR. Test fixture was softened to avoid a mechanically overheated trend, and the assertion now checks non-blocking status plus no dataset issue traces.
- The corrected test is in commit `31b0176`; the unit/currency disclosure is in `7b246a5`. CI for these latest changes still needs confirmation.


## 2026-12-20 continuation — explicit historical candle-closure gate

### Verified baseline
- CI runs #238, #239 and #240 all completed successfully.

### Implemented after that checkpoint
- `HistoricalCsvAnalysisPipeline.analyze` now has an explicit `allCandlesConfirmedClosed` gate, defaulting to false. It returns no analysis until the caller confirms closure.
- Android CSV import includes a visible checkbox attesting that all candles in the selected file are closed. If not confirmed, it performs import/diagnostics only and asks the user to confirm then reselect the file.
- Changing the selected market or timeframe clears the prior CSV report and requires re-import, preventing stale instrument/timeframe labels.
- The report notes that candle closure is user-confirmed and cannot be proven from OHLCV itself.
- Tests were updated to require explicit confirmation and add a refusal-path test. A missed short-history fixture argument was caught during review and corrected in commit `86d0c22` before CI verification.

### Commits in this batch
- `8dd84b9` require explicit closed-candle confirmation in CSV UI.
- `7c16cdb` block historical analysis until candle closure is confirmed.
- `d24bdcd` test explicit closed-candle analysis gate.
- `defba99` invalidate stale CSV report when metadata changes.
- `86d0c22` confirm closed historical candles in short-history test.

### Verification status
- CI for commits above is running; inspect the latest Actions runs before claiming success.
- Important limitation: this is a user attestation, not source-authenticated candle-finalization metadata. It reduces accidental use of provisional candles but cannot prove the export's claim.

### Next engineering tracks
1. Finish CI verification for this batch and repair any failures.
2. Add source/file fingerprint and explicit price/volume-unit declarations to a reproducible dataset passport.
3. Add an end-to-end parser → diagnostics → confirmed historical pipeline test using a CSV fixture.
4. Review UI state transitions and import error handling; keep imported historical data separate from demo/live chart state.
5. Keep all work offline/no-cost; no API spend, paid data, hosting or deployment without explicit permission.


### Follow-up test integration and CI findings (2026-12-20)
- Added a parser-to-report integration test: generate a deterministic CSV fixture, parse it through `CandleCsvParser`, then pass parsed candles through the explicitly confirmed historical analysis pipeline.
- Commits: `385a25c` initial integration test; `c6d2524` corrected Kotlin newline delimiters in the fixture.
- CI #241 failed because it ran the UI change before the pipeline signature change had landed on that commit; #242 failed because test call sites had not yet been updated for the new confirmation parameter; #243 and #244 exposed one missed short-history test fixture confirmation. These were sequencing/test-fixture failures, not evidence that the final corrected source passes.
- The missed fixture was corrected in `86d0c22`. The parser-to-pipeline integration test was added and its newline literal was checked in the fetched source.
- Latest observed CI runs #245–249 were still in progress at the last poll. Poll the newest run after the latest code commit and inspect full job logs if it fails. Do not mark the batch verified until the latest source SHA has a successful CI result.
- UI compilation in #242 and #243 succeeded; those runs reached unit tests. Earlier #241 compilation error was due to the concurrent commit ordering described above.


## 2026-12-20 continuation — parsed dataset fingerprint

### Verified prior batch
- CI #249 (parser-to-report integration test) and #250 (handoff update) completed successfully. CI #245–247 also completed successfully; #248 failed on an earlier out-of-order concurrent commit. The final integration-test commit #249 is green.

### New implementation
- Added `DatasetFingerprintEngine.kt`: versioned SHA-256 over validated, ordered parsed candle data using exact IEEE-754 bit patterns for OHLC and explicit NULL marker for absent volume.
- Added `DatasetFingerprintEngineTest.kt`: deterministic hash, 64-character output, changed-value sensitivity, row-order sensitivity, missing-volume distinction, and invalid/unordered rejection.
- `HistoricalDatasetAnalysis` now carries `datasetFingerprintSha256`; the Android CSV report displays it.
- The UI now explicitly shows price/currency and volume units as unverified. Generic OHLCV CSV does not provide sufficient semantic metadata to infer these safely.
- Explicit limitation: this is a fingerprint of the parsed candle sequence, not original file bytes. CSV whitespace, quoting, delimiter and header representation are not included.

### Commits
- `d0f39e1` fingerprint engine.
- `b0a6635` fingerprint tests.
- `7a644f7` pipeline fingerprint integration.
- `1af54ee` UI fingerprint and unit disclosure.

### Verification
- CI runs #251–254 were queued at the last poll. Check newest run and logs before claiming the fingerprint batch passes.

### Next work
1. Verify all fingerprint batch CI runs; fix any compile/test defects.
2. Add source metadata declarations (provider/export name, timezone basis, price unit, volume meaning) without treating user-entered labels as independently verified facts.
3. Keep the original file-byte hash separate from normalized dataset fingerprint if the import flow is extended to retain raw bytes.
4. Extend parser and pipeline tests for malformed and ambiguous metadata; no automatic inference of instrument or currency.


## 2026-12-20 continuation — semantic metadata and provenance

### CI verification
- CI runs #251–256, covering the parsed-dataset fingerprint engine, tests, pipeline integration, Android display, roadmap and previous handoff updates, have now completed successfully.
- Earlier #248 remains a failed intermediate run from the concurrent parser integration sequence; the corrected parser integration and subsequent fingerprint batch are green.
- New metadata commits below have triggered CI runs #257–260. At the time of this handoff refresh, #257–259 were in progress and #260 was queued. Poll latest runs; do not claim the metadata batch is green until the latest SHA succeeds.

### New implementation
- Added `HistoricalDatasetMetadata.kt`: optional semantic metadata contract for instrument, timeframe, price unit, volume meaning, timestamp basis, source label, and assertion source.
- Added deterministic price-unit compatibility checks against canonical instrument families.
- Added trust labels that explicitly state both user declarations and provider-documentation declarations are not independently verified.
- Integrated optional metadata into `HistoricalCsvAnalysisPipeline`. Missing metadata remains allowed and is disclosed as unknown; supplied metadata is rejected if invalid or inconsistent with the pipeline instrument/timeframe.
- Accepted metadata is attached to `HistoricalDatasetAnalysis` and disclosed in report notes.
- Added tests for valid unit mapping, mismatched units across all instrument families, blank source, provenance wording, metadata propagation and pipeline mismatch rejection.

### Commits
- `0fde974` metadata contract.
- `0bc73eb` metadata contract tests.
- `1695b67` pipeline integration.
- `550d3ec` pipeline integration tests.
- `de98c26` roadmap update.

### Explicit remaining limitations
- The Android UI does not yet expose optional metadata entry; current pipeline callers can supply it programmatically.
- No provider-documentation attachment or independent verification is implemented.
- No original CSV byte-level hash is stored; the existing SHA-256 remains a fingerprint of parsed candle values.
- Timestamp basis is recorded as a declaration only; timezone conversion and exchange-session validation are not implemented.
- Volume meaning is recorded as a declaration only; no source-specific volume normalization is implemented.

### Next exact actions
1. Poll CI #257–260 and inspect failing job logs if any.
2. Add optional metadata inputs to the CSV import UI without making them mandatory; preserve clear "unverified declaration" labels.
3. Add tests for UI-to-pipeline metadata propagation and ensure changing metadata invalidates stale reports.
4. Keep local/offline/no-cost and do not enable paid/live providers without explicit permission.


## 2026-12-20 continuation — Android CSV metadata UI

### Implemented
- Added optional metadata controls to the historical CSV import card:
  - user-entered source/platform/export label;
  - price unit declaration, including an instrument-compatible default and explicit alternatives;
  - volume meaning: unknown, traded units, contracts, or tick count;
  - timestamp basis: unknown, UTC, explicit offset, or exchange-local.
- Metadata remains optional. It is only attached when the user enables the section and enters a nonblank source label.
- Metadata is passed into `HistoricalCsvAnalysisPipeline`, where incompatible instrument/unit or instrument/timeframe combinations are rejected.
- Report display now shows the actual declared unit, source label, volume meaning, timestamp basis and explicit trust label. Missing metadata stays visibly unknown.
- Editing metadata clears the prior report so the UI does not display a report based on stale declarations. User must reselect the CSV to regenerate it.
- Added a warning that user/provider declarations are not independent verification.

### Commits
- `148c9fa` UI state and pipeline metadata propagation.
- `4259b5d` optional metadata controls.
- `faaf878` report display and stale-report invalidation.

### Verification
- CI #257–262 (metadata model, tests, pipeline integration, roadmap and handoff) completed successfully.
- CI #263–265 cover the Android metadata UI changes; #263 and #264 were in progress and #265 queued at last poll. Do not mark the UI batch verified until the latest source SHA passes.
- Manual Android device verification has not yet been performed.

### Known limitations / follow-up
- The price-unit selector intentionally allows a user to declare a conflicting unit; the pipeline then refuses to produce a report. A future UI improvement can filter choices to the selected instrument and explain the mismatch inline.
- Volume meaning and timestamp basis are declarations only. No conversion, timezone normalization or exchange-session verification is performed.
- Metadata edits invalidate the report, and the CSV must be selected again. This is safe but not yet an ideal interaction; a future in-memory parsed-dataset state can rebuild without rereading the file.
- No raw file-byte hash or source-document attachment yet.


## 2026-12-20 continuation — CSV report rebuild without re-import

### Implemented
- The Android CSV flow now retains the successfully parsed candle list in Compose state after import.
- Toggling the closed-candle confirmation or editing source/volume/timestamp metadata rebuilds the historical report from the retained parsed candles; the user no longer needs to select the same CSV again.
- Changing selected market or timeframe also triggers a rebuild against the new declaration, rather than leaving a report calculated under the previous selection.
- The price-unit metadata is now derived from the selected instrument's canonical unit in the UI. This removes the prior path where a mismatched unit could be selected and only rejected later by the pipeline.
- The UI still labels all metadata as user declarations, not independently verified source facts.

### Commit
- `264b3af` retain parsed CSV candles and rebuild report when inputs change.

### Verification
- Previous Android metadata UI CI runs #263–266 all completed successfully.
- CI #267 was queued at the last poll for commit `264b3af`; poll and inspect the run before claiming this change is green.
- No manual Android device verification has been performed.

### Limitations / next steps
- The in-memory parsed candles are retained only for the current screen/process lifetime; process-death persistence is not implemented.
- The CSV timestamp basis is still declarative only; timezone normalization and market-session checks are not implemented.
- Volume meaning is still declarative only; no provider-specific volume normalization is implemented.
- Add a dedicated state-transition test or extract the rebuild decision into a testable coordinator if the UI flow grows further.



## 2026-12-20 continuation — CSV UI consistency follow-up

### Implemented
- Corrected the market and timeframe change messages: both now state that the report is rebuilt from the already imported CSV rather than asking the user to select the file again.
- Corrected the optional-metadata toggle message to describe the same retained-data rebuild behavior.
- Removed the one-option price-unit dropdown and its redundant state. The UI now displays a read-only unit derived from the selected instrument (IRR/gram for 18K gold, IRR/mithqal for melted gold, USD/troy ounce for XAU/USD).
- Kept an explicit warning that the displayed unit is a convention derived from the selected instrument, not independent proof that the CSV's actual values use that unit.
- Removed the obsolete price-unit state from the report-rebuild effect dependencies.

### Commit and verification
- Commit: `5dcd7c9` — `Align CSV import UI with automatic report rebuild`.
- CI #270 (run ID `50674879643`) was queued when this checkpoint was written. Do not claim this UI follow-up passes until the run for the final source SHA completes successfully.
- Previous rebuild implementation CI #267, #268 and #269 all completed successfully, including unit tests, debug APK assembly and artifact upload.

### Next exact action
1. Poll CI #270 (and the CI run for this handoff refresh) and inspect failures if any.
2. Add focused state-transition tests for retained CSV report rebuilding if practical without coupling tests to Compose UI.
3. Continue CSV data-quality work: gaps, duplicate/out-of-order timestamps, invalid OHLC ranges, timezone/session assumptions and incomplete candles.


## 2026-12-20 continuation — verified UI CI and expanded quality-test coverage

### Verification of previous UI follow-up
- Commit `5dcd7c92ff09b54f94beb71b235178a7b511baf7` — `Align CSV import UI with automatic report rebuild`.
- CI #270, run ID `50674879643`, completed successfully.
- Verified steps: backend gateway/media validation tests, Android unit tests, debug APK assembly and artifact upload all succeeded.
- Artifact: `Padra-Gold-AI-Analyst-debug`, ID `17385343651`, 16,062,573 bytes; created 2026-12-20 and expires 2027-03-20.
- Run URL: https://github.com/ali321heydari-jpg/Goldai-/actions/runs/50674879643

### New test coverage committed
- Commit `33f2f108e6b51c8ba58eecd3e5694130f04127dc` — `Expand market data quality boundary tests`.
- Expanded `MarketDataQualityGateTest.kt` with focused cases for duplicate timestamps, out-of-order timestamps, invalid OHLC ranges, non-finite volume, exact two-interval gap boundary and latest-candle age at the configured limit.
- Existing quality gate behavior remains conservative: invalid candles, non-monotonic timestamps, future latest candles and stale data are blocked; insufficient history and unusual gaps are warnings.
- CI #272, run ID `50675879589`, was queued for this test commit at checkpoint time. **Do not call this batch verified until #272 completes successfully.**
- Run URL: https://github.com/ali321heydari-jpg/Goldai-/actions/runs/50675879589

### Canonical PADRA idea register (strategic, not implemented)
Keep these as the long-term portfolio, not active parallel work:
1. PADRA Gold AI Analyst — first product and current sole delivery priority.
2. PADRA Search — source-grounded web/news/technical/business research.
3. PADRA AI Agent / Personal Agent — permissioned multi-step task planning and execution.
4. PADRA Markets — broader market intelligence beyond the initial gold scope.
5. PADRA Cybersecurity / Trust Centre — security, privacy, trust and protection services.
6. PADRA Social — community and collaboration.
7. PADRA Academy — learning and education.
8. PADRA Developers / API — developer tools, integrations and APIs.
9. PADRA Workflow Studio — workflow automation.
10. PADRA Business OS — business operations and management workspace.
11. PADRA Media AI — image, video, audio and document understanding/creation.
12. PADRA Agent Marketplace — discovery and distribution of permissioned agents.
13. PADRA Ventures — venture discovery, founder/investor and company-building initiatives.
14. PADRA Knowledge Vault — private, permission-scoped knowledge and memory.
15. PADRA Decision Lab — structured decision analysis and scenario evaluation.
16. PADRA Exchange — a possible future exchange layer for data/services/agents; concept only.
17. PADRA Identity and shared platform foundations — account, tenant/workspace, entitlement, localization, billing and security foundations; shared infrastructure, not a standalone launch commitment.

### Idea intake and sequencing rules
- Preserve every new product, feature, business-model or architecture idea in this file under a dated idea-log entry, with its source/status: user-proposed, assistant-proposed, researched, validated, rejected or deferred.
- Do not silently convert brainstorms into approved requirements. Mark assumptions and ask only when a consequential product/business decision truly needs the user's approval.
- Keep the first release focused: Gold AI Analyst only. No parallel product build, paid provider, recurring cost or live trading execution without explicit approval.
- For each future idea, record the customer problem, target user, value proposition, dependencies, cost/risk, validation method and decision gate before scheduling implementation.

### Immediate next action
1. Poll CI #272 and inspect logs if it fails.
2. If green, extend CSV import quality checks with explicit timezone/session and incomplete-candle declarations; never infer these facts from OHLCV alone.
3. Review the parser/pipeline to determine whether quality diagnostics are consistently surfaced in the UI and whether any blocking condition can still produce a report.
4. Update this file after the next meaningful code/test change.


### Test-fixture correction
- Follow-up commit `6e35d7d335437bac4865deb78b00147ab2acb622` adjusts the exact-two-interval gap test fixture so all subsequent timestamps remain strictly increasing. This ensures the test isolates the gap threshold rather than accidentally creating a duplicate timestamp.
- CI #274, run ID `50675938498`, was queued for the corrected commit.
- CI #272, run ID `50675879589`, was still running when this note was written; it targets the earlier test fixture. Treat #274 as the authoritative verification run for the corrected final test code.


### CI status refresh (2026-12-20)
- CI #272 (`50675879589`) has completed setup and is still running Android unit tests for the first test-fixture commit.
- CI #274 (`50675938498`) has completed checkout, backend/media tests, Java setup and Gradle setup; Android unit tests are currently running for the corrected final test commit.
- No final conclusion or APK artifact is available yet for #274. Recheck before treating the test batch as green.


## 2026-12-20 idea log — analysis intelligence and signal reliability

### CI verification update
- CI #272 (`50675879589`) completed successfully: backend/media validation, Android unit tests, debug APK assembly and artifact upload all passed.
- CI #274 (`50675938498`) completed successfully for the corrected final test fixture: backend/media validation, Android unit tests, debug APK assembly and artifact upload all passed.
- Treat #274 as the authoritative green run for commit `6e35d7d335437bac4865deb78b00147ab2acb622`.

### Assistant-proposed product ideas (brainstorm; not yet approved requirements)

1. **No-Trade / Setup Validity Gate**
   - Problem: many signal tools force a direction even when evidence is weak.
   - Behavior: explicitly return WAIT / NO TRADE when data quality, candle-close confirmation, market structure or risk/reward constraints are insufficient.
   - Value: fewer low-quality alerts and transparent reasons for withholding a setup.
   - Dependencies: market-data quality gate, candle lifecycle state, scenario engine and risk model.
   - Validation: replay historical periods and measure avoided low-quality setups as well as missed valid opportunities.
   - Risk: thresholds can be overfit; report false positives and false negatives separately.

2. **Explainable Signal Quality Score**
   - Score independent evidence groups: multi-timeframe alignment, EMA/RSI/ATR, structure, volume/profile, fair-value context and data integrity.
   - Show factor contributions, conflicts and missing evidence; do not label an uncalibrated score as a win probability.
   - Validate calibration out-of-sample and by market regime before presenting any probability-like interpretation.

3. **Market Regime Classifier**
   - Classify trending, ranging, high-volatility and transition/uncertain regimes.
   - Adapt which analysis rules are relevant without silently changing thresholds; show the detected regime and evidence.
   - Validate across multiple historical periods and instruments; guard against regime-label hindsight leakage.

4. **Signal Replay and Evaluation Lab**
   - Persist timestamped analysis snapshots, assumptions, candle-close state, proposed invalidation and hypothetical outcome.
   - Replay later candles to evaluate whether a setup triggered, invalidated, reached hypothetical levels or remained unresolved.
   - Track expectancy, drawdown, false-alert rate, missed setups and performance by regime; separate development data from holdout data.
   - Educational/simulation only in the first release; no automatic order execution.

5. **Iran Gold Fair-Value and Divergence Monitor**
   - Compare domestic gold quotes with a transparent implied-value calculation from global ounce and FX inputs.
   - Display premium/discount, input timestamps, source provenance, formula version and uncertainty range.
   - Never treat stale, mismatched-unit or unverified inputs as a reliable valuation.

6. **News and Event Context Filter**
   - Attach relevant macro/news context to an analysis and distinguish confirmed facts, scheduled events and unverified headlines.
   - Track publication time versus event time and source quality; avoid claiming causality from simple price/news coincidence.
   - Start as context and risk-warning, not as an autonomous news-based signal generator.

7. **Candle Integrity and Session Awareness**
   - Explicitly label open versus closed candles, stale feeds, missing intervals, timezone basis, session boundaries and provider outages.
   - Block or downgrade analysis when timestamp/session assumptions are unknown or contradictory.

8. **Signal Audit Card and Analyst Memory**
   - For each analysis save: input snapshot, selected market/timeframe, assumptions, evidence for/against, invalidation conditions, data quality and engine version.
   - Compare the new analysis with prior analyses of the same instrument without allowing past conclusions to override current data.

9. **Smart Alert Scheduler**
   - Notify only when a pre-defined condition becomes true after candle close; deduplicate alerts and apply cooldowns.
   - Include why the alert fired, what would invalidate it and whether the data feed is fresh.
   - User-configurable notifications; no trade placement.

10. **Multi-Source Quote Reconciliation**
    - Compare quote timestamps and values from multiple permitted sources; surface spread, delay and disagreement.
    - If source disagreement exceeds a tested threshold, mark the analysis degraded or unavailable rather than averaging blindly.

### Proposed execution order
- Near-term: candle integrity/session awareness, No-Trade gate, and explicit data-quality reasons in the report.
- Next: Signal Audit Card and reproducible analysis snapshots.
- Then: regime classifier and Signal Replay / Evaluation Lab.
- Later: fair-value divergence, news context, quote reconciliation and smart alerts, subject to reliable data-source access and cost review.
- All items remain assistant-proposed ideas until user approval; do not expand MVP scope or add paid services without explicit approval.


### Architectural insight from current code review
- `MarketDataQualityGate` applies a latest-candle freshness limit based on the selected timeframe (default: two intervals). This is appropriate for a live-feed freshness check, but must not be blindly applied to historical CSV imports: a valid historical dataset is expected to be old.
- Keep separate validation profiles or explicit modes: `HISTORICAL_IMPORT` validates OHLCV, ordering, duplicates, gaps, timestamp basis and dataset integrity without requiring the final candle to be recent; `LIVE_FEED` additionally checks feed freshness, future timestamps and live-candle state.
- The Android screen currently computes and displays `CandleDatasetDiagnostics` for CSV imports; verify the historical pipeline's own blocking rules before wiring in any additional gate, to avoid duplicating checks or rejecting legitimate historical data.
- Gap policy deserves an explicit product decision: a timestamp delta of exactly two timeframe intervals represents one missing interval for continuously traded data, but may be normal across market closures. Gap detection must therefore account for declared session/calendar context rather than a universal fixed threshold.


## 2026-12-21 continuation — user-confirmed signal UX and complete idea register

### User decisions recorded
- The user explicitly requires every valid directional analysis to show **BUY or SELL**; the confidence/quality score must accompany the direction, never replace it.
- Directional bias and setup readiness are separate. A weak BUY/SELL bias can coexist with `WAIT FOR TRIGGER`; the No-Trade gate must not erase the directional context.
- Repeated screenshots are not an acceptable primary workflow. The core product must move toward validated data feeds, automatic refresh and event-driven recalculation. Media is supplementary.
- Missing secondary inputs (news, profile, one timeframe or a secondary provider) should degrade confidence and disclose missing coverage, not automatically block the report.
- Hard blocks remain appropriate for invalid core data, impossible timestamps, corrupted ordering, symbol/unit mismatch or absent usable price history.
- Cached old data may show a **last-known** direction only with explicit stale status and as-of time; never present it as live/current.
- No automatic order execution; no fabricated directional side when the core data itself is invalid. BUY/SELL is mandatory for valid directional analysis, not for unavailable input.

### Files updated
- Added `docs/IDEA_REGISTER.md` as the canonical complete register for user ideas, assistant-proposed ideas, and the long-term PADRA product portfolio. It includes 30 Gold AI Analyst intelligence/engineering ideas, all 17 PADRA ecosystem concepts, statuses, sequencing and a template for future ideas.
- Updated `PRODUCT_SPEC.md` with the user's confirmed requirements for explicit BUY/SELL direction, confidence score, separate setup gate, automatic updates and no repeated screenshot dependency.
- This handoff remains the session recovery checkpoint.

### Current repository and CI re-check (before this documentation update)
- Main HEAD: `3aa0fcdad48bf9fede0d474fe9acd242c8f03020` — `Document mode-aware historical and live data validation`.
- Latest CI at that HEAD: run #278, ID `50676530501`, completed successfully.
- Verified job steps: backend gateway/media tests, Android unit tests, debug APK assembly and artifact upload all succeeded.
- Artifact: `Padra-Gold-AI-Analyst-debug`, ID `17385992901`, 16,062,570 bytes; expires 2027-03-20.
- CI URL: https://github.com/ali321heydari-jpg/Goldai-/actions/runs/50676530501
- Open PR #2 remains a separate documentation-only PADRA platform foundation proposal; do not let it delay the Gold AI Analyst release.

### Findings from the full route review
- `README.md` and `PRODUCT_SPEC.md` confirm the current app still contains demo dashboard/chart data; live price/history feeds and a real candlestick chart are not yet connected.
- `MainActivity.kt` currently supports local CSV import/rebuild and media selection/preview. Media selection is not a working AI image-analysis service.
- `HistoricalCsvAnalysisPipeline` correctly anchors the historical quality gate to the last historical observation, avoiding a live freshness rule on historical data.
- `MarketDataQualityGate` still combines historical/live semantics in one API; the explicit mode/profile separation remains a future code task.
- `TechnicalAnalysisEngine` is a deterministic report builder and deliberately emits WAIT-style scenarios; it is not currently wired as a live BUY/SELL signal engine.
- `OfflineTechnicalAnalysisEngine` currently returns a neutral bias when its score is between -2 and +2 and blocks stale data. `EducationalScenarioEngine` also suppresses scenarios when rule strength is below 0.60 or direction is neutral. These behaviors must be refactored into separate direction-vs-readiness outputs and validated with replay tests; do not merely lower thresholds.
- Existing CI success verifies unit tests and APK compilation only. It does not prove a live feed, screenshot AI, real chart, device behavior, signal accuracy or release readiness.

### Next exact engineering sequence
1. Inspect the complete UI flow and all engines against the current requirements; map which screens use demo values and which use imported historical data.
2. Refactor the analysis contract to carry mandatory directional bias for valid core inputs separately from setup readiness and data status.
3. Design a non-blocking evidence model: secondary missing inputs reduce score/coverage; only core integrity failures block.
4. Add regression tests for weak-but-directional BUY/SELL, conflicting evidence, stale last-known state, invalid core data, and no repeated media upload dependency.
5. Separate historical-import and live-feed quality profiles, including explicit session/timezone and candle-finality metadata.
6. Only then integrate a validated, legally usable automatic feed and wire refresh/alerts. No paid provider or secret until approved.
7. Add blind, chronological replay and holdout evaluation before making any claim about signal quality.
8. Continue updating this file after each meaningful change; send the user this recovery URL.

### Release gate
Do not send a final installation link or call Phase 1 complete until the full release checklist passes: real data-source status is honest; all critical user flows work; core tests and CI pass; debug/release APK builds; device install/smoke tests are completed where required; no critical crash or data-integrity issue remains; permissions/privacy and branding are checked; and all advertised features match actual implementation. "Bug-free" cannot be guaranteed, but known blockers must be closed and limitations disclosed.


## 2026-12-21 — TradingView and AI image integration audit

### Verified facts
- CI #281 (run ID `50677455148`) for commit `420b6036af1abfc9272f690ad6266704a2ba90d9` completed successfully. This was a documentation/idea-register update, not a production integration.
- `README.md` explicitly says live data, real candlestick chart, AI image/video analysis and news are not ready.
- `MainActivity.kt` lines around 377–397 explicitly state selected media is not sent to a server and AI media analysis is not connected. Lines around 403–470 only validate and prepare a `MediaAnalysisRequest`; they do not upload media.
- Android supports image/video selection, preview decoding and video frame extraction. `MediaAnalysisContracts.kt` supports up to 12 mixed assets, 300 MB total and up to 48 video frames.
- `backend/worker.ts` contains a source-complete `POST /v1/analyze-image` route calling OpenAI vision and Gemini multimodal endpoints, but `backend/README.md` says the gateway is not deployed and no live provider calls are active.
- Backend image endpoint currently accepts a single image payload capped at 2 MiB decoded. It is not compatible yet with the Android mixed-media contract or video-frame batch workflow.
- Backend tests mock both providers. They validate request construction, MIME checks, auth and response schema; they do not prove actual provider availability or model quality.
- There is no Android network client, no endpoint configuration, no upload transport and no AI result screen wired to this gateway.
- AI provider contracts and consensus logic are abstractions/validation, not a connected provider integration.

### TradingView research and architecture decision
- TradingView Widgets are hosted embeds with TradingView-provided data. They are not a supported way to inject PADRA's own OHLCV candles or export widget data for our analysis.
- Advanced Charts requires a separate private-library access approval and a custom Datafeed API. Public TradingView guidance currently requires a registered company and a working dedicated website; the library is not offered for personal hobby/study/testing projects.
- Lightweight Charts is Apache 2.0 open-source chart rendering, but contains no market data and no built-in indicator engine. PADRA must provide the candles and indicators.
- Preferred candidate for Android: bundle Lightweight Charts locally in a WebView, feed it the exact canonical OHLCV dataset used by deterministic analysis, and keep analysis independent from chart rendering. Validate WebView performance and security before adoption.
- Do not scrape TradingView pages, automate login, extract hidden widget data or use chart screenshots as the primary market feed.
- This chat does not have an authenticated interactive TradingView browser session or access to the user's installed Android app. No TradingView screenshot was captured or uploaded; do not claim otherwise.

### Files added/updated
- Added `docs/TRADINGVIEW_AND_AI_INTEGRATION.md` with product distinctions, architecture, constraints, verified AI status, screenshot testing and release blockers.
- Appended current verified TradingView/AI integration status to `PRODUCT_SPEC.md`.

### Next implementation tasks
1. Add a canonical `ChartDataSource` contract and deterministic candle fixture parity test, then prototype a locally bundled Lightweight Charts WebView using only fixture data.
2. Decide market data provider/authorization and build a canonical OHLCV adapter; do not rely on TradingView widget scraping or image OCR.
3. Reconcile image upload limits and the Android mixed-media/video contract with the backend route.
4. Add secure Android-to-backend transport only after server auth design is safe for a public APK; never embed shared gateway tokens or provider keys in the app.
5. Deploy backend only after privacy/retention review, rate limiting, monitoring and explicit cost approval.
6. Build AI result UI and authorized end-to-end tests.
7. Continue core app integration and release checklist; no final APK until all advertised Phase 1 functions work and are tested.



### Follow-up idea register additions
- Added item 31: TradingView-compatible chart renderer, with Lightweight Charts as a candidate and strict separation between chart display and canonical market data.
- Added item 32: end-to-end AI vision integration and reconciliation of the Android mixed-media contract with the backend's single-image 2 MiB route.


## 2026-12-21 — PADRA-owned AI engine architecture

### Verified current AI foundation
- Android AiProviderContracts.kt defines provider-neutral request/response and adapter/router contracts.
- Android AiConsensusEngine.kt validates provider assessments, timestamps, evidence references and consensus. Its PADRA_LOCAL enum is a contract placeholder, not a local model implementation.
- backend/worker.ts contains OpenAI/Gemini provider routes and validation.
- backend/README.md explicitly says the gateway is a deployment template, not deployed. The tests mock provider calls.
- No authenticated Android-to-gateway transport, production gateway, verified real provider end-to-end call, PADRA-trained weights or PADRA local inference were found.
- Therefore, the current app does not yet have a connected PADRA AI model. The first-party deterministic analysis engines are valuable domain intelligence foundations, but they are not trained ML weights.

### New architecture document and tracking
- Added docs/PADRA_OWNED_AI_ENGINE.md defining the PADRA Domain Engine, PADRA Intelligence Orchestrator and staged PADRA-owned model.
- Created Issue #5: https://github.com/ali321heydari-jpg/Goldai-/issues/5
- The document defines exact acceptance criteria and separates external provider adapters from an actual PADRA-trained model.

### Latest verified commits and CI
- TradingView integration document commit: 4d8f5602467c97945c310e1e0c33122165dc6366.
- CI run #287, ID 50678634174: completed successfully. Backend gateway/media validation tests, Android unit tests, debug APK assembly and artifact upload all passed. This validates the current code build; it does not mean TradingView or AI is connected.
- PADRA AI architecture document commit: 5b09d0cce985bdeffd126f78eb3d4f4218dfa0c8.
- CI run #288, ID 50679102629: queued at last check; result not yet known.

### Next exact implementation sequence
1. Add the normalized PADRA domain-evidence/result contract and tests.
2. Strengthen AI consensus tests for provider absence, duplicate/conflicting opinions, stale data, invalid evidence, timeout and partial failure.
3. Build the secure authenticated client-to-gateway transport without shipping a shared token in the APK.
4. Implement staging deployment with secret management, user/session auth, rate limits, privacy/retention, monitoring and cost controls.
5. Verify real provider calls end-to-end in staging before labelling AI connected.
6. Establish a licensed historical dataset and leakage-safe evaluation protocol for a narrow PADRA-owned model; implement local inference only when a real trained artifact exists.
7. In parallel, continue the read-only Lightweight Charts POC and official Widgets compatibility path using the same canonical fixture snapshot. Advanced Charts remains dependent on formal access/licensing.

### Truth-in-status rule
- Do not call provider abstractions a connected AI.
- Do not call external OpenAI/Gemini calls a PADRA-trained model.
- Do not claim a chart path is connected until its Android implementation, data contract, tests and runtime behavior are verified.


## 2026-12-21 continuation — candlestick chart POC

### Verified repository state
- Main HEAD before this continuation: `d26002df9d5653ee08da255942ed2e4b8cff712c`.
- Previous CI run #289 / ID `50679134032` completed successfully, including backend tests, Android unit tests, debug APK assembly and artifact upload.
- The next run for the chart code was observed queued as run #290 / ID `50679620474` for commit `517f7ec023b8617c97b2b6f0b430ae32f445a977`.

### Code change
- Commit: `517f7ec023b8617c97b2b6f0b430ae32f445a977`.
- File: `app/src/main/java/com/goldai/analyst/MainActivity.kt`.
- Replaced the line-only demo plot with a native Compose OHLC candlestick renderer.
- The chart now selects the imported historical CSV candles when present; otherwise it uses the explicitly labelled synthetic Demo fixture.
- EMA20, EMA50, RSI14 and ATR14 displayed in the dashboard are now calculated from the same candle list currently shown in the chart, rather than always using the demo fixture.
- The chart renders candle wicks and bodies with a bounded 80-candle viewport and grid lines.
- This is a native Compose Canvas POC. It is **not** the TradingView Lightweight Charts library, not a live feed, and not a production market-data connection.

### Specification correction
- Commit: `be4dc053a3dc864fd15ee3f98f7525ceb3d8e40f`.
- Updated `PRODUCT_SPEC.md` implementation status to distinguish the native candlestick POC from the not-yet-integrated Lightweight Charts renderer and live market-data connection.

### Next exact actions
1. Verify CI for the candlestick code and the subsequent specification update; inspect failed job logs if any.
2. Add focused renderer/data-selection tests or extract the candle viewport/geometry calculations into a pure testable component.
3. Research and prototype the official Lightweight Charts Android wrapper separately; confirm the exact artifact/API version and attribution requirements before adding a dependency.
4. Keep chart rendering independent from the analysis engine. Do not treat demo values as live, and do not claim a live provider or AI media service is connected.
5. Continue with historical-data visualization, data-quality tests and educational replay. Do not add order placement or live financial execution capabilities.


## 2026-12-21 continuation — independent ounce and mazaneh chart datasets

### Repository changes
- MainActivity commit: `9318fa8f31adf41b55da2110e6275d49830376e2`.
- Product specification commit: `381c3475bb1692a8d2e08b8f3401881cd2f71b0e`.
- The chart screen now keeps a separate in-memory historical candle dataset per selected instrument, rather than replacing the only dataset when the user changes instruments.
- Added a side-by-side historical chart panel for `مظنه آب‌شده` and `اونس جهانی XAU/USD`. Each panel renders its own imported OHLC candles and explicitly reports when its dataset is absent.
- Existing instrument selection loads the dataset associated with that instrument; CSV imports are stored against the currently selected instrument.
- This remains historical-file visualization. It is not a live feed and does not verify the declared source of a CSV.

### HivaX source status
- The official HivaX homepage was reachable but did not expose a documented public chart/data API in the reviewed page.
- No direct HivaX feed connection was implemented or claimed.
- The specification now requires an official documented feed/API and authorized access before direct integration. Do not scrape undocumented/private endpoints or treat an embedded trading page as a data feed.
- If official API documentation or a provider-approved integration contract becomes available, review authentication, rate limits, timestamp semantics, symbol units, redistribution permissions, and source attribution before implementation.

### Next verification
- CI must verify the chart/data-selection change and spec update.
- Check for state consistency when switching among the three instruments, importing separate files, rejecting a file, and returning to a previously imported instrument.
- Extract a pure dataset registry/state reducer and unit-test per-instrument isolation before adding network transport.
- Continue the Lightweight Charts POC separately; do not conflate native Compose Canvas with TradingView Lightweight Charts.


## 13. Android local-analysis UI integration and verified build — 2026-12-21

Current branch: `feature/market-dataset-registry`.

### Implemented
- Wired `OfflineTechnicalAnalysisEngine` into the Android «تحلیل» screen.
- The local engine runs only when a historical CSV dataset is loaded and the user explicitly confirms all candles are closed.
- The UI displays engine availability, descriptive rule-based bias, last imported close, EMA20/EMA50, RSI14, ATR14, latest market-structure break, approximate support/resistance, evidence and warnings.
- No CSV or no closed-candle confirmation means no analysis. Demo candles are never sent to the directional local-analysis path.
- The screen explicitly identifies live data and OpenAI/Gemini UI connectivity as unavailable; no trade execution or actionable order instructions are provided.

### Code and verification
- MainActivity code commit: `45dfa977fd79b463a0473af38df26e438a0f04dd`.
- Status-document commit: `76ff7ebba6f821594137fb64e374ee18c89f1e8d`.
- CI push run `50715620909`: completed success.
- CI PR run `50715625772`: completed success.
- Backend tests, Android unit tests, debug APK assembly and artifact upload all passed.
- Artifact: `Padra-Gold-AI-Analyst-debug`, 16,114,475 bytes, SHA-256 `bd48b9170f0471ede88b62e7e2c1ee5aaa81fd01dc6a0bd5779ec2754e00024f`, expires 2027-03-21.
- This is CI build evidence only; no physical-device installation/acceptance test has been completed.

### Remaining release blockers
- No production gateway deployment or trusted JWT issuer/session provider.
- No authorized provider credentials or cost/deployment approval; real OpenAI/Gemini calls are not verified.
- No verified live market feed; HivaEx API/feed contract remains unverified.
- Android image-analysis route is not yet wired to the normalized backend image endpoint.
- No device-level regression, release signing, security/privacy review or production release.
- PR #6 remains open and draft; do not imply merged.

### Next exact work
1. Inspect and implement a testable Android image-analysis gateway path using the existing secure session boundary, without inventing token issuance or embedding credentials.
2. Add UI state handling for image request IDs, provider-specific success/failure, schema validation and privacy/size limits.
3. Re-run backend and Android tests plus APK assembly.
4. Keep external deployment, provider secrets, trusted identity issuer and HivaEx authorization as explicit blockers requiring user-controlled account/approval steps.


## 2026-12-21 continuation — Android image gateway transport

- Added `app/src/main/java/com/goldai/analyst/media/PadraImageAnalysisGatewayClient.kt` in commit `c0efafa9defa4b0a21ecce9ce646a13f4bf39e9d`.
- The adapter implements HTTPS-only Bearer-authenticated transport to `/v1/analyze-image`, with no embedded provider keys or static token.
- It matches the current backend contract: one JPEG/PNG/WebP image, maximum 2 MiB, MIME signature verification, instrument/timeframe/request ID/note validation, bounded request/response, no redirects, and per-provider response parsing.
- It deliberately exposes each provider result separately; screenshot interpretation is not live market data, verified candle-finality, or an actionable instruction.
- Not yet wired to MainActivity: selected Android content URIs are not converted/uploaded through this adapter, and no production gateway URL or trusted JWT issuer exists. Video and multi-image upload are not supported by this backend route.
- CI must verify this new file before claiming build success. Do not raise phase completion based on source addition alone.


## 2026-12-21 — اصلاح واقعیت اتصال providerها پس از بازبینی APK/UI

- CI run `50717200282` با موفقیت تمام شد: backend tests، Android unit tests، debug APK assembly و artifact upload سبز هستند.
- این CI فقط صحت build/test را ثابت می‌کند، نه اتصال runtime یا سرویس production.
- بازبینی `backend/worker.ts`: فقط OpenAI و Gemini به‌عنوان provider بیرونی اجرا می‌شوند. `PADRA_LOCAL` در قرارداد Android یک موتور قانون‌محور محلی است، نه مدل AI سوم.
- route تصویر نیز فقط دو provider دارد و adapter اندروید آن هنوز به UI متصل نیست.
- Gateway URL و trusted JWT/session issuer هنوز پیکربندی نشده‌اند؛ بنابراین فراخوانی واقعی از APK ممکن نیست و نباید ادعای اتصال کرد.
- تصویر UI ارسالی نشان می‌دهد داده تاریخی وارد نشده، EMA50 به‌علت ناکافی بودن داده در دسترس نیست و درخواست تصویر به‌دلیل نبود سرویس/نشست عملیاتی قابل اجرا نیست.
- گام‌های بعدی: تکمیل و تست مسیر واقعی داده/CSV و موتور محلی؛ تعیین provider سوم واقعی (یا تصریح PADRA_LOCAL به‌عنوان موتور داخلی غیر AI)؛ اتصال UI تصویر پس از فراهم شدن URL و نشست امن؛ تست end-to-end با پاسخ‌های واقعی و ثبت نتیجه هر provider.
- تا فراهم شدن هویت/نشست، استقرار Gateway و کلیدهای سمت سرور، هیچ provider بیرونی را متصل‌شدهٔ عملیاتی تلقی نکن.


## 12. تصحیح الزام اصلی کاربر: سه هوش مصنوعی + موتور مستقل PADRA (2026-12-21)

قرار محصول به‌صورت صریح این است: **OpenAI آنلاین + Gemini آنلاین + PADRA Local AI آفلاین + موتور تحلیل قطعی مستقل**. موتور تحلیل قطعی، هوش مصنوعی سوم نیست و نباید جای PADRA Local AI شمرده شود.

PADRA_LOCAL در قراردادهای فعلی فقط enum/contract است؛ هنوز وزن‌های مدل، runtime استنتاج محلی، انتخاب مدل با مجوز معتبر، بسته‌بندی یا دریافت مدل و تست airplane-mode پیاده‌سازی نشده‌اند. باید یک مدل پایه کوچک و قابل اجرای محلی برای دستگاه‌های هدف انتخاب شود و با لایه دانش/تنظیم اختصاصی PADRA به محصول تبدیل شود؛ ادعای آموزش مدل از صفر یا وجود مدل آماده ممنوع است مگر شواهد فنی داشته باشیم.

موتور تحلیل قطعی باید جدا از مدل زبانی کار کند و با CSV/داده تاریخی معتبر در حالت آفلاین اندیکاتورها، کیفیت داده و شواهد ساختاری را محاسبه کند. اتصال کامل UI و آزمون انتها‌به‌انتها برای این مسیر هنوز لازم است. در حالت آنلاین، OpenAI و Gemini فقط از backend امن با اسرار سمت سرور فراخوانی می‌شوند. خروجی AI صرفاً تفسیر شواهد است و حق تولید/تغییر داده بازار یا محاسبات قطعی را ندارد.

**معیار پذیرش آفلاین:** دستگاه در حالت airplane-mode بتواند داده محلی را بارگذاری کند، موتور قطعی را اجرا کند و PADRA Local AI (در صورت نصب بودن مدل و کفایت منابع) پاسخ تفسیر شواهد بدهد؛ عدم دسترسی به مدل باید صریح اعلام شود. این الزام باید با تست دستگاه واقعی اثبات شود.


## 13. پیشرفت اجرایی سه‌مدلی — 2026-12-21

در `backend/worker.ts` آداپتور مستقل PADRA_LOCAL برای تحلیل متنی اضافه شد. تنظیمات موردنیاز سمت سرور `PADRA_AI_ENDPOINT` و `PADRA_AI_API_KEY` و نام مدل اختیاری `PADRA_AI_MODEL` هستند. endpoint باید HTTPS و متعلق به سرویس اختصاصی PADRA باشد و schema ارزیابی مبتنی بر شواهد را برگرداند. تست‌های backend شامل حالت provider سوم تنظیم‌نشده و حالت endpoint سوم mock شده است.

این به معنی ساخته‌شدن مدل PADRA نیست: مدل، وزن‌ها/تنظیم تخصصی، سرویس میزبانی و ارزیابی کیفیت هنوز وجود ندارند. وقتی endpoint تنظیم نشده باشد، gateway خطای صریح PADRA_LOCAL برمی‌گرداند. اجرای CI شماره 50719342647 مرحله backend tests را با موفقیت گذرانده؛ ادامه تست اندروید و ساخت APK در زمان این ثبت هنوز در جریان است.


## 14. اندیکاتورهای اضافه‌شده و وضعیت UI — 2026-12-21

موتور پیشرفته اکنون MACD(12,26,9)، Stochastic RSI(14,14)، MFI14 و Relative Volume (حجم کندل آخر نسبت به میانگین ۱۴ کندل قبلی) را در کنار ADX14، Anchored VWAP، Bollinger Bandwidth و OBV محاسبه می‌کند. TechnicalAnalysisEngine شواهد این خروجی‌ها را به گزارش اضافه می‌کند. HistoricalCsvAnalysisPipeline نیز Fixed Range Volume Profile را با ۲۴ ردیف/VA70 به گزارش متصل می‌کند. تست‌ها برای محدوده مقادیر، نیاز به تاریخچه/حجم، و وجود evidence در گزارش افزوده شدند.

توجه: Fixed Range Volume Profile با OHLCV یک تخمین توزیع حجم در محدوده High-Low کندل‌هاست؛ داده واقعی حجم در هر قیمت نیست. Relative Volume + Volume Profile هنوز «MIX Volume» اختصاصی نهایی نیست؛ تعریف ترکیبی، ارزیابی و کالیبراسیون آن باقی است. اندیکاتورها فعلاً در موتور و evidence گزارش هستند و نمایش نموداری مستقل در UI هنوز انجام نشده است. منتظر نتیجه CI آخرین commit بمان.


### UI اندیکاتورهای تکمیلی — 2026-12-21

پنل اندیکاتور نمودار و پنل تحلیل CSV در MainActivity به ADX14، MACD(12/26/9)، Stochastic RSI K/D، MFI14، OBV، Anchored VWAP، Bollinger Bandwidth و Relative Volume مجهز شدند؛ در پنل تحلیل CSV همچنین POC/VAL/VAH از Fixed Range Volume Profile نمایش داده می‌شود. در صورت داده ناکافی/حجم نامعتبر مقدار ساختگی نمایش داده نمی‌شود. نتیجه CI و آزمون دستگاه هنوز لازم است.


## 15. MIX Volume Pressure v1 — 2026-12-21

شاخص ترکیبی MIX Volume Pressure v1 به AdvancedIndicatorEngine اضافه شد: MFI با وزن 50%، فشار حجم جهت‌دار OBV نرمال‌شده با وزن 35% و مشارکت حجم نسبی با وزن 15%. امتیاز محدود به بازه 100- تا 100+ است؛ در snapshot، گزارش شواهد و پنل نمودار/CSV نمایش داده می‌شود. داده ناقص یا حجم نامعتبر => null. شاخص صرفاً توصیفی/آزمایشی است و وزن‌ها هنوز با داده مستقل اعتبارسنجی نشده‌اند. تست واحد اضافه شده و نتیجه CI آخرین commit باید بررسی شود.


## 2026-12-21 — MIX Volume Pressure v1 verified build

- MIX Volume Pressure v1 code, report evidence and chart/CSV UI are included in source commit `f3f290f3c817cc078f0439d59fcf3e176f0b60ba` on `feature/market-dataset-registry`.
- GitHub Actions run `50722096662` completed successfully: backend gateway/media tests, Android unit tests, debug APK assembly and artifact upload all passed.
- Artifact `Padra-Gold-AI-Analyst-debug`, artifact ID `17404199222`, archive size 16,139,228 bytes. Extracted `app-debug.apk` size 16,623,340 bytes; SHA-256 `00224650b65f68a1f14bb7ea76f64022d7eb9441eb2e74d276d86e42dee096ac`.
- Branch documentation head `417e4a009ca5758a081f2d62ffb9afc57691ebba` also passed CI in run `50722118577` (push) and `50722124541` (pull request).
- This confirms CI build/test and artifact generation only. No physical-device install/acceptance test, production gateway, real OpenAI/Gemini/PADRA model call, or live market feed has been verified. MIX Volume weights remain experimental and unvalidated on independent data.


## 2026-12-21 — Backend readiness diagnostics and truthful capability status

- Added unauthenticated `GET /health/ready`. It returns only boolean configuration checks (JWT verifier, OpenAI, Gemini, optional PADRA endpoint) and a `ready`/`not_ready` status; it never returns secret values. Missing required configuration returns HTTP 503. Existing `/health` remains a liveness endpoint.
- Added backend tests for fully configured readiness, missing required config, optional PADRA not configured, and no secret leakage. Backend validation tests passed in CI run `50727149809`; Android unit tests and APK assembly are still pending in that run.
- Corrected README claims: local deterministic analysis works on confirmed-closed historical CSV data subject to freshness checks; media upload/AI analysis is not yet connected; production AI remains blocked on Worker deployment, provider secrets and a real JWT issuer/session provider.
- Current CI: https://github.com/ali321heydari-jpg/Goldai-/actions/runs/50727149809
- This change does not deploy the Worker or activate AI providers. Do not present readiness endpoint implementation as a live production service until deployment and a real environment check are completed.


## 2026-12-21 — Verified media-limit build and consolidated delivery

- Media image contract limit is aligned to the backend image endpoint at 2 MiB; boundary tests accept exactly 2 MiB and reject larger payloads.
- GitHub Actions PR run `50727959266` completed successfully: backend validation tests, Android unit tests, debug APK assembly and artifact upload all passed.
- Artifact `17407332526` extracted and verified. APK size: `16,623,340` bytes. SHA-256: `c96046a02fafa94feaf313b10f7ecdccd9dffe0a28393c0ea625cee4de6f8b42`.
- Consolidated delivery archive `PADRA-Delivery-Bundle.zip` contains the verified debug APK and a Persian handoff note. Archive SHA-256: `c5c2821e938b1c63d332ef41d310732d9e63a30235cc34554bb77d95c6940b59`.
- This is a debug CI artifact only. Physical-device acceptance, release signing, production gateway/JWT issuer, provider secrets, trusted live market data, PADRA offline model weights/runtime, and connected media UI remain incomplete.
- The image endpoint is still single-image only (JPEG/PNG/WebP, 2 MiB); video and multi-image upload are not implemented. Do not describe local preview/frame extraction as AI media analysis.


## 2026-12-21 — Local conversation UI checkpoint

- Added a visible bottom-navigation item named «مکالمه» and a Persian chat-style screen in Android MainActivity.
- The first iteration is explicitly local-only: it answers app/CSV workflow questions and can summarize the currently available local CSV analysis; it does not claim to be connected to OpenAI/Gemini or a hosted PADRA model.
- Reused the existing microphone speech-to-text flow so dictated text is placed into the chat composer when the conversation tab is active. The user reviews and sends it; speech output remains device TTS, not live voice conversation.
- The online chat service, secure session/JWT issuance, live market feed, and true conversational voice remain unimplemented. This checkpoint is awaiting Android CI compilation and APK artifact verification; do not distribute it as a verified build until CI succeeds.


## 2026-12-21 — Local conversation UI: CI verified and APK packaged

- Source commit: `b4180cec341d652e4e4ada7b344d29881fa29204` on `feature/market-dataset-registry`.
- GitHub Actions run `50737514683` completed successfully: backend gateway/media validation tests, Android unit tests, debug APK assembly and artifact upload all passed.
- Artifact `17410972324` downloaded and archive integrity checked. Extracted APK: `16,639,748` bytes; SHA-256 `cd87858463c0df434506b3ffd540bd41c3859bee2b0e55c98fb1977130d49d4d`.
- Consolidated package `PADRA-Delivery-Bundle-2026-12-21.zip` contains the APK and Persian installation/capability note; archive SHA-256 `b959be5a7c5ee6d07210087c075d9178aa6bbe38133500345c32016903c8d181`.
- The new «مکالمه» screen is local-only and rule-based. Speech input is device dictation into the composer; this is not live voice conversation. No OpenAI/Gemini/PADRA-hosted chat, live market feed, or connected image/video analysis is active.
- CI verification does not replace physical-device acceptance. APK is debug-only, not release-signed. Production gateway/JWT issuer, provider credentials, trusted market data, PADRA offline model/runtime and media UI integration remain open.


## 2026-12-21 — AI gateway integration checkpoint (verified)

- Current branch: `feature/market-dataset-registry`; current HEAD: `b7559152168152d1d14e57837d23d0ba4eb8a41a` (`fix(android): explain historical CSV reports in chat`). PR #6 remains open/draft and must not be merged automatically.
- CI run `50738795983` completed successfully. Confirmed steps: backend gateway/media validation tests, Android unit tests, debug APK assembly, and artifact upload all passed.
- Android already contains the HTTPS-only `PadraAiGatewayClient`, `AiResearchCoordinator`, response mapper, and conservative provider consensus. MainActivity still presents the local assistant and historical CSV report; it does not instantiate the online gateway or claim online AI is active.
- Backend `/v1/analyze` calls OpenAI, Gemini and an optional PADRA-owned endpoint; `/v1/analyze-image` calls OpenAI/Gemini vision. Both routes require a short-lived HS256 JWT with configured issuer/audience and `analysis:write` scope. The worker verifies tokens but does not issue them.
- `/health/ready` reports boolean configuration checks only. It is not proof of provider connectivity, authentication issuance, or model correctness.
- Production blockers remain: no deployed gateway URL, no trusted session/JWT issuer, no production provider credentials configured server-side, no end-to-end live AI verification, no connected Android image-analysis UI, and no verified live market-data feed. Never embed API keys or JWT signing secrets in Android or source control.
- Next implementation gate: select and provision a production identity provider/token-exchange design, then implement issuer verification and Android sign-in/session renewal with tests. Until that exists, retain fail-closed behavior and the honest local-only UI. Product scope remains read-only educational research; no order execution or money movement.
