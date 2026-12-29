# PADRA — Live Charts, Candle Data & Technical Analysis Handoff

Last updated: 2026-12-25

> This document is the canonical continuation note for every future PADRA chat or coding session. Read it before proposing changes or asking the user to restate requirements.

## 1. User's exact product intent

The current product is **PADRA — Gold AI Analyst**. Its immediate goal is to become a working market-data charting and analysis application for:

- Iranian melted-gold **mazaneh** (مظنه آب‌شده), with HivaEx as the requested chart/data source.
- International gold ounce **XAU/USD**, with a verified read-only quote and OHLC candle source.
- Both instruments must have their own correctly labelled chart, price unit, timeframe, source identity, timestamp, and feed-health state.

The user explicitly requires all of the following to be connected as one product workflow:

1. Display the live chart for mazaneh and the international ounce inside the PADRA Android app.
2. Retrieve the underlying candle data (OHLC, timestamps, timeframe, and volume only when the provider supplies meaningful volume), not merely show a website in a WebView.
3. Validate, normalize, timestamp, store/cache and refresh the data reliably.
4. Feed the validated candle datasets into PADRA's technical-analysis pipeline.
5. Calculate and present technical-analysis evidence and market scenarios using the supported indicators and structure tools.
6. Present the analysis result and informational directional assessment/signal output in the app, with clear evidence, strength/confidence, data freshness and invalidation/uncertainty context.
7. Provide configurable informational notifications when the analysis state changes.
8. Keep the system read-only: no brokerage login, no order placement, no execution, no custody, and no movement of funds.

**Do not confuse chart display, public market-data retrieval, candle processing, chart analysis, or informational signal presentation with placing a trade.** The user has repeatedly clarified that they are asking for the former product capabilities, not an in-app trading or brokerage system. Do not derail implementation by treating a read-only chart/data integration as order execution.

The intended end-to-end product architecture is:

`Provider → quote/candle adapter → validation & normalization → market dataset store → chart UI + analysis engine → evidence/scenario/signal presentation → informational alert`

A WebView showing a provider's page is only a visual fallback; it does not satisfy the candle-ingestion or analysis integration requirement.

## 2. Market-data integration requirements

### 2.1 XAU/USD

- The current PR #7 branch implements a read-only Biquote REST adapter.
- It requests the quote and closed OHLC candles, and the dashboard polling loop refreshes every 30 seconds while XAU/USD is selected. Since 2026-12-25 the loop is session-aware and uses adaptive delays: 30 s after a successful poll, 120 s while the provider reports the market closed, and exponential backoff up to 480 s after failures. The provider-reported `marketState` field (open/closed) is surfaced in the UI as `MarketSessionState`; it is never inferred locally.
- Supported provider intervals in the current adapter: 1m, 5m, 15m, 30m, 1h, 1d. The UI mapping exposes 1m, 5m, 10m (derived from complete 5m candles), 15m, 30m, 1h and 2h (derived from complete 1h candles). This supersedes the older interval list recorded on 2026-12-22.
- Provider quote is described by the adapter as indicative MT5/CFD pricing, not exchange-official spot pricing. Provider volume is not represented as traded volume.
- Verify real network responses, units, timestamps, staleness, candle ordering, gaps, reconnects, rate limits and UI rendering on an installed build before declaring the feed operational.
- Never silently substitute demo data or label delayed/stale/unavailable data as live.

### 2.2 Iranian mazaneh / HivaEx

- User wants the HivaEx mazaneh chart displayed inside PADRA and the underlying candle data made available to PADRA's data pipeline.
- Current code in PR #7 embeds `https://hivaex.ir/mazaneh` in a read-only WebView. This is **page display only**; it is not raw candle extraction and does not yet feed the technical-analysis engine.
- No official public HivaEx API/WebSocket contract has yet been verified in the reviewed project state. Do not invent endpoints, reverse-engineer private authenticated interfaces, or claim extraction is complete.
- Next work: inspect the public page and any officially documented/exportable data interface; establish authorization and terms; verify payload schema, instrument identity, price units, candle intervals, timestamps/timezone, open-vs-closed candle semantics and volume meaning. Then implement a dedicated provider adapter and tests.
- If no supported public feed exists, keep the WebView as display fallback and report the exact missing data capability. Do not pretend that the WebView itself provides candles to PADRA.

### 2.3 Shared data quality contract

For every quote and candle series retain:
- instrument and provider/source;
- price unit and currency;
- timeframe;
- observation and receive timestamps;
- freshness/staleness state;
- candle finality (closed/provisional);
- validation result and any warnings;
- volume semantics (real traded volume, tick volume, provider-specific metric, or unavailable).

Reject malformed, duplicate, unordered, impossible or future-dated candles. Preserve the last accepted snapshot when a new provider response is invalid. Handle network loss, retry/backoff, rate limiting and source outages visibly.

## 3. Technical-analysis integration requirements

Once real provider candles are validated, route the selected market/timeframe dataset into the existing PADRA analysis domain. Do not leave live chart state isolated from analysis or continue analysing only the demo fixture/CSV when a live source is selected.

The analysis pipeline should reuse and test existing components where appropriate, including:
- EMA20 and EMA50;
- RSI14 and ATR14;
- MACD, Stochastic RSI, MFI, relative volume, ADX, VWAP, Bollinger bandwidth and OBV where the dataset supports them;
- volume/range profile only when volume semantics are meaningful;
- swing structure, trend and regime, support/resistance, BOS/CHoCH, supply/demand, FVG and pullback/retest evidence where implemented and validated;
- data-quality checks, multi-timeframe consistency, source provenance and evidence traceability.

The UI must show which exact market, timeframe, source and candle snapshot the report used. A change of market or timeframe must trigger analysis from the matching dataset. A stale or incomplete dataset must be clearly marked and must not be presented as a current live result.

Analysis presentation should distinguish:
- measured facts and indicator values;
- supporting and contradicting evidence;
- bullish/bearish/neutral scenario classification;
- strength/confidence and uncertainty;
- confirmation/invalidation conditions;
- missing inputs and data-quality warnings.

Do not fabricate certainty or suppress the direction field merely because a confidence score is low; show the scenario classification and confidence separately, with appropriate uncertainty labels.

## 4. Signal and alert module

The user's product requirement includes an in-app analysis/signal presentation layer and informational alerts driven by the PADRA analysis output. This is a read-only research/education feature and is separate from execution.

The module should be designed around a versioned, auditable result contract containing:
- instrument, timeframe and source snapshot ID;
- analysis timestamp and data freshness;
- scenario/directional classification;
- normalized strength/confidence score with documented meaning;
- evidence summary and contradictory evidence;
- conditions that would confirm, weaken or invalidate the scenario;
- explicit unavailable/uncertain state when required inputs are missing;
- alert event ID, deduplication key and notification timestamp.

Do not wire the signal module to broker APIs, order endpoints, wallets or money movement. Alerts are informational notifications only. Never claim that a signal is guaranteed or that a live feed is connected until it has been verified end-to-end.

## 5. Implementation order and acceptance criteria

Work in this order; do not jump ahead and call a stage complete without evidence.

1. **XAU/USD feed verification:** test the Biquote adapter against real responses, verify displayed quote and candles, refresh, errors and stale states on an installed Android build.
2. **HivaEx public-data investigation:** identify a supported and authorized source for mazaneh candles. Verify its schema before coding the adapter.
3. **Mazaneh adapter:** ingest, validate and refresh real mazaneh quote/candles, or document the provider blocker precisely if no supported feed is available.
4. **Unified dataset routing:** both instruments must populate the same provider-neutral market-data contracts and chart workspace independently.
5. **Live-data analysis wiring:** run the existing deterministic analysis components against the exact selected validated dataset; add tests proving that changing market/timeframe changes the analysed candles.
6. **Analysis UI:** render indicators, evidence, scenario, confidence, freshness and data-quality state; no demo/CSV data may be mislabeled as live.
7. **Informational signal/alert layer:** implement the versioned result and notification contract, with tests for stale data, missing data, duplicate alerts and contradictory evidence.
8. **End-to-end acceptance:** demonstrate both charts, quote/candle timestamps, source labels, refresh, offline/error handling, and a report traceable to the exact candle dataset on a real installed build.

## 6. Verified GitHub state at handoff

Repository: https://github.com/ali321heydari-jpg/Goldai-

PR #7: https://github.com/ali321heydari-jpg/Goldai-/pull/7

- Title: Connect read-only live XAU/USD chart data.
- Branch: `feature/live-readonly-xau-chart`.
- Reviewed head: `2dd49fe24f08a9c9fba160d2df49895cbd7bcba6`.
- State at last inspection: open, draft, not merged.
- GitHub Actions workflow "Build Android APK" for this head: completed successfully.
- `BiquoteXauUsdRestAdapter.kt` exists and implements read-only XAU/USD quote and closed-candle requests.
- `MainActivity.kt` has a 30-second XAU/USD polling loop and renders received candles when present.
- `MainActivity.kt` embeds HivaEx `/mazaneh` in a WebView; the UI text itself says raw candle retrieval is still separately required.
- The current inspected PR does not establish a verified HivaEx raw candle feed.
- No claim is made here that the PR is merged, that a new APK is installed on the user's phone, or that either provider has been successfully tested live end-to-end.

## 7. Collaboration rules for future chats and coding agents

- Start by reading this file, `PADRA_PROJECT_STATUS.md`, and the current PR/branch state.
- Treat the user-approved scope above as the product requirement; do not repeatedly ask whether they mean chart display or order execution.
- Do not equate read-only data integration with brokerage integration.
- Do not restart from zero or ask the user to repeat already documented requirements.
- Do not claim work, tests, live connectivity, APK installation or completion unless tool evidence verifies it.
- Make concrete repository changes when tools and permissions allow; otherwise identify the exact blocker and the smallest required user action.
- Keep the product Persian-first and RTL.
- Update this handoff and the canonical project status after meaningful implementation or verification changes.

## 8. Implementation checkpoint — 2026-12-22

- Commit `41ab963ec6a9e1696e763a89824a07c49f397c45` updates `MainActivity.kt`.
- When XAU/USD candles are received from the existing Biquote adapter, the selected live candle set now drives the main chart, EMA/RSI/ATR and advanced indicator calculations, and the local educational technical-analysis view.
- The analysis view records the selected source and latest candle timestamp; it uses closed candles returned by the adapter.
- If the XAU/USD live feed has not returned valid candles, the XAU chart no longer substitutes the Demo fixture while the XAU instrument is selected.
- This is a code integration change only. No successful Android build/test run for this commit has yet been observed, and no phone-side live verification has been performed.
- HivaEx remains WebView display only. No official public HivaEx candle API/feed contract has been verified; therefore mazaneh raw candle ingestion and its connection to the analysis engine remain blocked pending an authorized provider data contract.
- The local analysis output remains descriptive/educational; it does not issue execution instructions.

## 9. Implementation checkpoint — 2026-12-22 (latest)

- Latest code commit: `23fe9380337a0f2d047931f106bd551b9ddc69f4` on `feature/live-readonly-xau-chart`.
- `MainActivity.kt` now allows the local analysis freshness window to scale with the selected timeframe (minimum 15 minutes, or two selected candle intervals). This prevents otherwise valid higher-timeframe data from being rejected by the fixed 15-minute default.
- Added a regression test proving a 30-minute dataset is accepted within its configured two-candle freshness window and rejected just beyond that window.
- GitHub Actions run `50951275417` for this exact commit completed successfully: backend validation tests, Android unit tests, debug APK assembly and artifact upload all passed.
- Artifact ID: `17501054769`. The downloaded ZIP passed archive integrity validation; extracted APK size: 16,656,132 bytes; APK SHA-256: `eb7802b14d2d7da54718ba688ec11bec4e729d577882617e72f2cf3cf9a7d6c1`.
- This verifies CI compilation and unit tests only. It does not verify live provider connectivity or behavior on a physical Android phone.
- Additional source investigation: Talasanj publishes a documented read-only API for current mazaneh/ounce prices and minute-point history, with a live SSE stream. The documented history is price points, not OHLC candles; history and streaming require a server-held API key, and free use requires visible attribution. The no-key allowance is testing-only (30 requests/day). Therefore this is a possible quote/price-history fallback, not yet a replacement for HivaEx raw candles. Do not put a provider key in the APK or repository. Reference: https://talasanj.info/توسعه-دهندگان and https://talasanj.info/api/v1/openapi.json.
- HivaEx remains embedded WebView display only. No authorized public OHLC candle contract has been verified. No HivaEx adapter or live mazaneh analysis is claimed.
- PR #7 remains open/draft and unmerged. Do not merge without explicit approval.


## 10. Canonical continuation note — 2026-12-22 (supersedes older snapshots)

- Current branch: `feature/live-readonly-xau-chart`; current HEAD: `db0927ecf8e79c5dd377aef35af77f1309ebf47a`.
- PR #7 is open, draft and unmerged: https://github.com/ali321heydari-jpg/Goldai-/pull/7.
- Exact-HEAD CI run `50951976833` succeeded: backend validation, Android unit tests, debug APK assembly and artifact upload. Artifact ID: `17502651900` (not expired).
- Latest code resamples XAU/USD M10 from complete M5 candles and H2 from complete H1 candles; incomplete/gapped buckets are dropped and derived timeframes are labeled. CI is green; physical-device testing is still outstanding.
- Biquote XAU/USD code integration exists, but no real-phone end-to-end live-feed test is verified.
- HivaEx is currently only displayed in a read-only WebView. No authorized public raw OHLC contract has been verified, so no HivaEx candle ingestion or live mazaneh analysis is complete.
- Talasanj is only a documented possible fallback for quotes/minute price points, not verified OHLC candle data; any key must remain server-side and free-tier attribution requirements must be followed. No adapter/key is currently implemented.




## 11. Implementation checkpoint — 2026-12-22

- Commit `e2117114cae6b0b58e8f9469418073462093fd68` updates Android `MainActivity.kt`.
- Added a second read-only HivaEx WebView for `https://hivaex.ir/dashboard` so the app displays both the HivaEx mazaneh page and its dashboard/ounce chart view.
- The local chart selector no longer substitutes Demo/CSV candles when XAU/USD is selected but the live XAU feed has not returned valid candles; the indicator panel now states the actual source state.
- The local analysis panel now shows BUY / SELL / NEUTRAL as educational directional classifications and displays rule strength separately. Rule strength is not a probability or win-rate estimate.
- XAU/USD technical analysis still uses validated closed candles from the existing Biquote adapter, not candle data extracted from the HivaEx WebView. HivaEx remains display-only because no authorized public raw OHLC contract has been verified. Mazaneh live candles therefore do not yet enter the analysis engine.
- The OpenAI/Gemini online analysis connection remains inactive pending a deployed authenticated gateway and a trusted session/JWT issuer. The local deterministic analysis engine is the only verified analysis path in this checkpoint.
- CI for this new commit has not yet been observed. No physical-device test or provider end-to-end test has been performed. Do not describe this change as a verified APK or live HivaEx candle integration.

## 12. Development autonomy and improvement policy — 2026-12-25

The goal is to complete PADRA and continuously improve its quality, reliability, usability and technical capabilities. Future coding agents should use engineering judgment and must not treat the current implementation or architecture as permanently fixed.

- Explore better technical approaches, architectures, libraries, services and AI models when they offer a clear benefit.
- Propose and evaluate new capabilities and improvements instead of limiting ideas to the current implementation.
- Prefer the most suitable reliable and maintainable solution; explain meaningful trade-offs before choosing between materially different approaches.
- Preserve working functionality and project history. Do not restart the project or discard existing work merely for convenience.
- Make routine, reversible improvements and add or update tests where appropriate.
- Before destructive changes, deleting or replacing user data, exposing secrets, changing access/security settings, incurring costs, or making a major architectural migration, explain the impact and obtain the user's approval.
- Respect applicable law, provider terms, platform requirements, privacy, security and the user's explicitly stated product scope.
- Never claim a capability is complete or verified without evidence from code, tests or an end-to-end check.
- Keep this handoff and the project status documentation current after meaningful changes, including decisions, rationale, files changed, tests run and remaining blockers.

These rules are intended to give the development agent broad freedom to find better solutions while protecting the user's existing work, data, credentials and control over consequential changes.

## 13. Implementation checkpoint — 2026-12-25 (registry wiring, session state, HivaEx contract discovery)

### 13.1 CI verification of the previous code commits

- Commit `301c8d0` (enable live XAU 10m and 2h timeframes) and commit `f1dba4f` (keep analysis labels descriptive and educational) both passed GitHub Actions "build" check runs, verified through the GitHub check-runs API on 2026-12-25. The handoff previously recorded CI only up to `db0927e`; both later code commits are now verified green.

### 13.2 HivaEx data-contract investigation (first verified contract shape)

The public JavaScript bundle served at `https://hivaex.ir/mazaneh/assets/index-BmlbYmi6.js` was analyzed from outside. This establishes the real technical contract of the HivaEx mazaneh chart app for the first time:

- The chart is a self-hosted **TradingView Charting Library** integration (not a picture or a plain page).
- OHLC history endpoint: `GET https://hivaex.ir/mazaneh/api/{code}-bars/?resolution={R}&from={unix}&to={unix}` where `{code}` is one of `mazaneh`, `ounce`, `xag`. Format follows the TradingView UDF bars shape (an array of bars). A live probe on 2026-12-25 returned HTTP 401 `{"detail":"Authentication credentials were not provided."}` (Django REST Framework style), so the endpoint exists but **requires a Bearer JWT from a HivaEx session** (the SPA stores `access`/`refresh` tokens and sends `Authorization: Bearer ...`).
- Live WebSocket paths used by the SPA: `/ws/{code}/live-bars/` and `/ws/{code}/trading/`, plus `/ws/notification/`. Anonymous WebSocket availability was not confirmed.
- Instruments exposed by the SPA: `mazaneh/usd` (chartName `mazanehusd`), `ounce/gold` (`ouncegold`), `xag/usd` (`xagusd`).
- Supported resolutions in the SPA datafeed: `1S, 5S, 15S, 30S, 1, 3, 5, 15, 30, 45, 60, 120, 180, 240, 1D, 1W, 1M`.
- The page title hints the mazaneh quote is derived from **PAXG** (title `مظنه(PAXG 0.107)`); the exact conversion formula still needs verification.

**Consequence:** the mazaneh ingestion blocker is no longer an unknown technical contract; it is an authorization/product decision. The exact same contract analysis does NOT authorize PADRA to call these authenticated endpoints. Options (a) user token held server-side, (b) Talasanj documented API as a fallback (quotes/minute points, not OHLC), (c) keep WebView display-only — remain open and require explicit user approval before any adapter is written. This finding supersedes the older statement that "no API contract has been identified", but the feed is still NOT verified end-to-end and nothing is claimed as connected.

### 13.3 Live-path implementation: dataset registry, quality gate, session state, adaptive polling

Commits in this checkpoint change `MainActivity.kt`, `BiquoteXauUsdRestAdapter.kt`, `MarketDataContracts.kt`, `app/build.gradle.kts` and add `BiquoteXauUsdRestAdapterTest.kt`:

- `MarketDataContracts.kt` now defines `MarketSessionState` (OPEN/CLOSED/UNKNOWN) and `QuoteFeedContext`. Both carry only provider-declared fields; nothing is inferred from silence or the device clock.
- `BiquoteXauUsdRestAdapter` exposes `lastQuoteFeedContext` parsed from the provider `marketState`, `stale` and `quoteAgeSeconds` fields. The HTTP fetch is injectable so provider responses are unit-testable offline.
- The live XAU/USD polling loop now writes every validated closed-candle set into the previously unused `MarketDatasetRegistry` under `MarketDatasetKey(XAU_USD, selected timeframe)`. Rejected or failed responses no longer wipe the last accepted snapshot; the retained snapshot is always shown with an explicit freshness/session status. This matches the documented data-quality contract (preserve the last accepted snapshot when a new response is invalid) and intentionally replaces the older wipe-on-failure behavior.
- A stale provider quote never displays; the quote row hides while the session status row explains the state.
- The analysis tab now runs `MarketDataQualityGate.evaluate` over the exact analysed dataset (same freshness threshold as `OfflineTechnicalAnalysisEngine`, minimum 50 candles) and shows READY / WARNING / BLOCKED plus reasons above the analysis result.
- Adaptive polling: 30 s on success, 120 s while the provider reports the market closed, exponential doubling up to 480 s on failures; the current interval is displayed in the chart panel.
- `app/build.gradle.kts` adds `testImplementation("org.json:json:20240303")` so adapter tests can use real JSON parsing instead of the throwing android.jar stubs.

### 13.4 Verification evidence for this checkpoint

- Backend Node tests: 30/30 passed locally (`node --experimental-strip-types --test worker.test.mjs image-input.test.mjs image-route.test.mjs android-security-boundary.test.mjs`).
- Android unit tests: 232/232 passed locally via Gradle `testDebugUnitTest` (Gradle 8.9, SDK 35), including 9 new adapter tests covering quote parsing, session-state mapping, stale suppression, open-bar filtering, duplicate/invalid rejection and M10/H2 derived-bucket requests.
- `assembleDebug` succeeded locally: APK `app-debug.apk`, 16,656,132 bytes, SHA-256 `8161d9e59e022231e5fb8e468e0edf9fe3c20e50edb2ba10c3d3e08ff0eed89c`. This is a local sandbox build, not yet a CI artifact; CI on the pushed commit must also pass before it is treated as build-verified in the canonical sense.
- No physical-device verification has been performed yet. The market was closed during this checkpoint (weekend), so live open-market behaviour is still unverified.

### 13.5 Remaining blockers (unchanged)

- Physical-device acceptance of the live Biquote feed while the market is open.
- User decision on the HivaEx authorization path (options a/b/c in 13.2) before any mazaneh adapter is written.
- Deployed gateway, trusted JWT issuer, server-side provider credentials, connected AI/media UI, release signing and a release application ID.
- PR #7 remains open, draft and unmerged; do not merge without explicit approval.

## 14. Implementation checkpoint — 2026-12-25 (versioned informational signal/alert layer, handoff step 7)

This checkpoint implements handoff section 4 / implementation-order step 7 as pure, Android-free Kotlin in a new `signal` package (`SignalContracts.kt`, `SignalReportFactory.kt`, `AlertDeduplicator.kt`), plus a small read-only UI card in the analysis tab. No broker/notification-permission integration is claimed or added.

### 14.1 Contract (SignalReport v1 + AlertEvent)

- `SignalReport(contractVersion = 1)` carries every field required by handoff section 4: instrument, timeframe, `datasetSnapshotId` (`source@observedAtMillis`), generation time, `dataAsOfMillis`, `dataAgeSeconds`, availability (`AVAILABLE` / `UNCERTAIN` / `UNAVAILABLE`), directional classification (reuses `AnalysisDirection`), normalized `strength` in 0..1 with a documented non-probabilistic meaning constant, evidence summary, contradictory/qualifying evidence, explicit confirm / weaken / invalidate conditions, and abstention reasons.
- `AlertEvent` carries the alert decision, a stable `deduplicationKey` (`signal-v1|INSTRUMENT|TIMEFRAME|AVAILABILITY|DIRECTION` — deliberately timestamp-free), a unique `alertEventId`, the evaluated-at timestamp and a Persian summary. Both types ship `validationErrors()` and reject invalid states (e.g. directional scenario without an invalidation condition, NOTIFY for an unavailable signal).

### 14.2 Factory and deduplication semantics

- `SignalReportFactory` maps only real engine fields: engine status `!= AVAILABLE` or gate `BLOCKED` → `UNAVAILABLE` with the actual warnings/reasons as abstention reasons; gate `WARNING` → `UNCERTAIN` with gate reasons appended to weaken conditions; otherwise directional/`WAIT` from the engine bias with `strength = ruleStrength`. Confirm/invalidate conditions are derived strictly from engine outputs (EMA alignment persistence, RSI band, latest structural break, nearest support/resistance closing rule, threshold drop). Nothing new is invented.
- `AlertDeduplicator` notifies only when the scenario identity changes for the same instrument/timeframe. `UNAVAILABLE` and invalid reports are always suppressed and never update the last-notified key, so a data outage cannot cause a duplicate burst when data returns.

### 14.3 Wiring and intentional limits

- The analysis tab builds the report from the exact analysed dataset + quality gate result and renders a signal card (availability, direction, strength, alert decision, dedup key, dataset snapshot id, confirm/weaken/invalidate lists, abstention reasons). Suppressed duplicates remain visible as a decision — nothing is hidden.
- OS-level notifications are intentionally NOT implemented: requesting `POST_NOTIFICATIONS` changes app permissions and requires the user's explicit approval per section 12. The layer is in-app only at this checkpoint.

### 14.4 Verification evidence

- Backend Node tests: 30/30 passed (`node --experimental-strip-types --test` from `backend/`).
- Android unit tests: 262/262 passed (35 suites; 30 new signal tests: 12 contract validation, 11 factory mapping including stale/blocked/null inputs and dedup-key stability, 7 deduplicator semantics including outage-then-return and per-timeframe isolation). Gradle 8.9, SDK 35.
- `assembleDebug` succeeded: APK 16,815,630 bytes, SHA-256 `6ce70ce310174c4bf0ed3dabeae05e9b65ac6268331bbc209dfa8055b140bf1a`. Local sandbox build; CI remains the canonical gate.

### 14.5 State and remaining blockers

- Commits `1ed1934` (registry wiring, section 13) and the signal-layer commit of this section are **local only — not yet pushed**; GitHub write access for the `feature/live-readonly-xau-chart` branch is pending user action. The handoff above documents them so no work is lost either way.
- Unchanged: physical-device acceptance, HivaEx authorization decision (13.2 a/b/c), gateway/JWT/signing, PR #7 open draft unmerged (do not merge without explicit approval).

---

## 15. Checkpoint — 2026-12-25 (GitHub token event, live provider probe, "no analysis" diagnosis)

### 15.1 GitHub write access — still blocked, exact gap identified

- The user issued a fine-grained PAT (prefix `github_pat_`, 93 chars). API verification: authenticates as `ali321heydari-jpg`; `GET /repos/ali321heydari-jpg/Goldai-` → 200. The token value is never written to disk or the repo — used transiently in shell env only, and never echoed.
- `git push origin feature/live-readonly-xau-chart` → HTTP 403: `Permission to ali321heydari-jpg/Goldai-.git denied to ali321heydari-jpg`. Identity resolves correctly; the token simply lacks repository **Contents: Read and write**. Remote branch head remains `2215b58` (verified via `git ls-remote`).
- Lesson recorded: the repo API's `permissions` object (`push: true`) reflects the user's collaborator/owner role, not the token's scopes; a git 403 is the ground truth for fine-grained token permissions.
- Requested user action (no new token value needed — editing a fine-grained token keeps its value): token → Edit → Repository access must include `Goldai-` → Repository permissions → **Contents: Read and write** (and ideally **Pull requests: Read and write** for PR #7 updates). Once granted, push commits `1ed1934` + `b2bf932` + this doc commit immediately.

### 15.2 Live provider probe (2026-12-25 ≈05:00 UTC / 08:30 Tehran — Friday, Christmas holiday)

- `GET https://biquote.io/api/XAUUSD` → 200: mid ≈ 3636.67 USD/oz, `timestamp` = 2026-12-24T18:44:39Z (quote age ≈ 10.5 h), `marketState` = `closed`, `stale` flag present, `source` = ScoreCM.com.
- OHLC endpoint currently accepts ONLY lowercase intervals — `1m, 5m, 15m, 30m, 1h, 4h, 1d`; `M30` → HTTP 400 with `validIntervals`. The adapter already maps `Timeframe` enum → lowercase strings (BiquoteXauUsdRestAdapter.kt lines 69-78), so **no code change is needed**; recorded in case the provider changes names again.
- Newest 30m bar carries `isOpen: true`; newest CLOSED 30m bar = 2026-12-24T18:00:00Z. The adapter correctly drops open bars.

### 15.3 Diagnosis of the user report "APK installed but there is no analysis"

- Expected fail-closed behavior, not a defect. Gate limit is `max(15 min, 2×timeframe)` (`OfflineTechnicalAnalysisEngine.DEFAULT_MAX_DATA_AGE_MILLIS = 15 * 60_000`); for every offered intraday timeframe (≤ 2 h) the limit is ≤ 4 h, while the newest closed candle is ≈ 11 h old → `MarketDataQualityGate` = BLOCKED → engine unavailable → `SignalReportFactory` → `UNAVAILABLE` with the gate reasons as abstention reasons. The analysis tab therefore shows «وضعیت بازار: بازار بسته», «گیت کیفیت دادهٔ ورودی: مسدود», the reasons list, and a signal card with وضعیت سیگنال غیرقابل‌دسترس + دلایل عدم ارائه — no fabricated verdict.
- Difference vs the old version: earlier builds analyzed demo/static data unconditionally; this branch only analyzes live candles that pass the quality gate (or a user-imported CSV confirmed closed) and explicitly explains abstention. That difference is the point of handoff sections 2-4.
- Re-check plan once the source reopens after the holiday (source-declared state only, no guessing of hours): poller resumes → gate READY → analysis + signal appear. Verify on the physical device then.

### 15.4 HivaEx authorization — update to 13.2

- The user filed a support ticket with HivaEx and is awaiting the official answer on whether using one's own personal account token for third-party personal API access is allowed. A public web search found no indexed public terms page covering API use, so the ticket reply is the authoritative input for the option A/B/C decision. No HivaEx integration code is written while that decision is open.

---

## 16. Checkpoint — 2026-12-25 (media analysis pipeline audit, video-frame coordinator, APK step8)

### 16.1 Photo analysis — full chain verified ready on both sides

- Android: `PadraImageAnalysisGatewayClient` (HTTPS-only `/v1/analyze-image`, Bearer JWT from `GatewayAccessTokenProvider`, Base64 JSON payload, magic-byte signature checks, 2 MB image / 2.9 MB request caps) plus `MediaAnalysisContracts` plus the UI picker/preview/frame-extraction/validation button. Without a session everything fails closed; nothing is ever uploaded.
- Backend: `image-input.ts` matches the client field-by-field (requestId, imageBase64, mime whitelist jpeg/png/webp, instrument/timeframe enums, note ≤ 1000 chars, 2 MB cap, MIME signature checks). Worker tests 30/30.
- Conclusion: the user's original "analyze a chart screenshot" request is code-complete end-to-end. What remains is purely operational: deployed Worker URL + identity-provider JWT session + `OPENAI_API_KEY` / `GEMINI_API_KEY` / `PADRA_JWT_SECRET` (cost-bearing; explicit user approval required) + app configuration. No client code work remains for the single-image path.

### 16.2 Video analysis — new pure-Kotlin frame coordinator

- The backend currently supports single-image requests only, so video goes frame-by-frame through the image contract. New `media/VideoFrameImageAnalysis.kt`: `VideoFramePayload` → strictly sequential single-image requests (`PadraImageInput` per frame, `requestId = seed-f{index}`, note carries `frame_offset_ms`/asset/user note), per-frame failure isolation (a failed frame never aborts the rest), run cap 12 frames (dropped frames are counted and reported, never hidden), pre-flight error report, Persian summary, and label mapping helpers (`backendInstrumentFor`, `backendTimeframeCode` with `D1 → UNKNOWN`).
- Deliberately NOT wired into the send button yet: no session source exists in the app. Wiring happens together with the sign-in flow once the deployment/identity-provider decision is made — no half-working UI, per the fail-closed policy.
- Tests: 11 new JVM tests (cap/drop counting, sequential unique request ids, metadata notes, skip-without-call for empty/oversized frames, failure isolation, Persian summary, instrument/timeframe mappings). Full suite now **273 tests / 39 suites, 0 failures**.

### 16.3 GitHub write access — unchanged blocker (user-side web-UI toggle)

- Re-verified with the token via API: branch `feature/live-readonly-xau-chart` is NOT protected; PR #7 open/draft with head `2215b58`. So the only missing piece is the token's `Contents: Read and write` permission. Fine-grained PATs have no management API — a token cannot modify its own permissions — so the user must toggle it in the browser at https://github.com/settings/personal-access-tokens (token → Edit → Repository permissions → Contents: Read and write). Local commits are now 4: `1ed1934`, `b2bf932`, `e9a7d3a`, plus this doc commit; the push lands immediately after the toggle.

### 16.4 APK

- Rebuilt after the coordinator: `PADRA-debug-2026-12-25-step8.apk`, 16,815,630 bytes, SHA-256 `b4dedc5c2e23dc8a1bef5bf1b5c0ce7ea7afb0aa2551d2a6764a65cdeea859f3`. UI behavior is identical to step7 — the coordinator is library-level pending session wiring.

---

## 17. Checkpoint — 2026-12-25 (session restart, token re-send needed, install-link policy)

### 17.1 Token not recoverable after context reset — user action: re-send it

- The assistant session was restarted (context compression). The PAT value existed only in the previous session's transient shell env — it was never written to disk (by design), so after the restart it is gone. A disk-wide scan for token patterns found only documentation prose, no secrets.
- Remote state re-verified unauthenticated (`git ls-remote`): `feature/live-readonly-xau-chart` still at `2215b58`; all 4 local commits (`1ed1934`, `b2bf932`, `e9a7d3a`, `9952b2d`) plus this doc commit still unpushed. Unauthenticated REST is rate-limited from this sandbox (403), so branch heads via `ls-remote` are the reliable external check.
- If the user only toggled `Contents: Read and write` on the existing fine-grained token, its value is unchanged — re-sending the same token lets the push test run immediately. If a new token was issued, send that instead (ideally also with `Pull requests: Read and write`).

### 17.2 User instruction — no install links until the app is complete

- The user asked to stop sending APK install links in every message; links are sent only once the app is complete/accepted. APKs remain in `download/` and are documented here by name + SHA-256 only (latest: `PADRA_debug_2026_12_25_step8.apk`). The message footer keeps the handoff doc link only.

---

## 18. Checkpoint — 2026-12-25 (multi-AI coordination requirements, GitHub visual guide delivered)

### 18.1 User requirements for the analysis/coordination layer (consolidated)

- **Three-AI coordination:** connect the two external AIs (OpenAI, Gemini) in the next steps; PADRA's own AI engine is to be built afterwards; the local analysis engine coordinates all three (`AiConsensusEngine`, `AiProviderContracts`, `AiResearchCoordinator` already exist as scaffolding to build on).
- **Inputs:** live chart sources (HivaEx ounce + mazaneh once the support-ticket answer arrives — user will forward it; TradingView path per section 11) AND user-sent screenshots/videos. All three AIs analyze even image/video inputs.
- **Outputs:** buy/sell signals with explicit take-profit and stop-loss levels — informational levels only, no order execution (unchanged fail-closed policy; gate still applies).
- **Indicators:** render all indicators on charts, but signal generation uses ONLY the agreed set from PRODUCT_SPEC.md line 26 (EMA20/50, RSI14, ATR14, volume, VWAP where supported, volume/range profile); all key zones must be marked on the chart (MarketStructureEngine `ZoneKind`: SUPPORT, RESISTANCE, BULLISH_FVG, BEARISH_FVG, DnD, SUPPLY) and keep every ChatGPT-era requirement already recorded in the product docs.

### 18.2 GitHub — visual guide delivered, two paths offered

- User confirmed enabling "Only select repositories" on the token — correct step; the selected list must contain `ali321heydari-jpg/Goldai-`. The remaining gap is still `Contents: Read and write`.
- Delivered `download/github_contents_permission_guide.png` (3120x1744, Persian-annotated GitHub settings mockup): path A = edit the fine-grained token at github.com/settings/personal-access-tokens (Contents → Read and write, Pull requests → Read and write, Update token; token value unchanged, user re-sends it); path B = classic token via github.com/settings/tokens/new?scopes=repo&description=PADRA%20push (user sends the new ghp_ token). Push of the 6 local commits + PR #7 update runs immediately after either.
- Fine-grained PATs cannot modify their own permissions, so "take full access myself" resolves to: user sends the (same or classic) token once, then the assistant handles all GitHub operations autonomously.
- Local commits now 6: `1ed1934`, `b2bf932`, `e9a7d3a`, `9952b2d`, `9100300`, this doc commit. Remote head unchanged at `2215b58`.

### 18.3 HivaEx access mechanism — user asked how to hand over account access (2026-12-25)

- Answered: never the account password (not needed, not stored, not used). The supported handover is a personal API token/key from the HivaEx account settings once the support-ticket authorization answer arrives (13.2 a/b/c decision still open, no integration code written before it).
- If HivaEx exposes no token and only the website, the fallback is the user copying the chart/data endpoint URL their browser loads, plus explicit permission for personal-use reading; quality gate and source-declared-state rules apply as with any feed.
- UI note: chat clients copy code-formatted URLs instead of opening them; links to the user are now sent as plain markdown links (both GitHub paths re-sent accordingly).

---

## 19. Checkpoint — 2026-12-26 (HivaEx verbal approval + re-probe, GitHub classic-token scope guidance)

### 19.1 HivaEx: user reports verbal approval, but no key will be issued — re-probe confirms auth wall

- User contacted HivaEx: permission granted verbally ("no problem"), but no API key/token will be sent. This answers the 13.2 a/b/c decision partially: personal use is tolerated, but there is no company-issued credential.
- Re-probe 2026-12-26 (fresh fetch of `hivaex.ir/mazaneh/assets/index-BmlbYmi6.js`, 977,427 bytes): contract re-confirmed — `barsEndpoint: api/${n}-bars/`, WS paths `/ws/${n}/trading/` and `/ws/${n}/live-bars/`, resolutions include seconds (`1S,5S,15S,30S,1,3,5,15...`), currency Toman, TradingView UDF bars shape. localStorage keys `access_token`/`refresh_token` (JWT pair).
- Live endpoint tests (unauthenticated): `mazaneh/api/mazaneh-bars/` → **401** `{"detail":"Authentication credentials were not provided."}` + `www-authenticate: Bearer realm="api"`, `allow: GET, HEAD, OPTIONS`; `mazaneh/api/status/` → 401; `mazaneh/api/quotes/` → 404; `mazaneh/api/ounce-bars/` → 404 (base path is per-symbol product page, not shared under `/mazaneh/api/`).
- Conclusion: no anonymous path exists; bypassing auth is out of the question. The only viable credential is the user's OWN session JWT pair from their browser localStorage (`access_token` + `refresh_token` at `https://hivaex.ir`), given the verbal approval. Password is never requested, tokens are used transiently for adapter build/verification only, never stored in the repo/APK; the shipped app design is: user pastes their own token into app settings (secure storage) and the adapter refreshes access tokens via `api/user/api/auth/token/refresh/`. User can revoke anytime by logging out.
- Setup instruction sent to user: desktop browser → F12 → Application → Local Storage → `https://hivaex.ir` → copy `access_token` + `refresh_token`; mobile fallback to be provided if no PC available.

### 19.2 GitHub classic token — scope guidance delivered

- User is on the classic-token creation page and asked which scopes to enable. Answer: **repo only** (auto-ticks repo:status / public_repo / repo_deployment sub-scopes); workflow optional and not needed yet; everything else unticked. Expiration "No expiration" recommended for friction-free personal use; revocable at any time from the tokens list. Then Generate token and send the `ghp_...` value; assistant pushes the 8 pending local commits and updates PR #7.

---

## 20. Checkpoint — 2026-12-26 (push succeeded, HivaEx read-only adapter built, mobile token instructions)

### 20.1 GitHub write access FIXED — batch push landed

- The user's classic token (`ghp_`, 40 chars, repo scope) authenticates as `ali321heydari-jpg` with push permission. Batch push `2215b58..93c7743` landed: all 8 pending commits (registry wiring, signal layer, media coordinator, docs) are on `feature/live-readonly-xau-chart`. Remote head verified `93c7743`.
- PR #7 auto-updated to head `93c7743`; remains OPEN DRAFT (do not merge without explicit owner approval). Traceability comment posted: pull/7#issuecomment-8082155625.
- Environment rebuilt after sandbox recycle: Gradle 8.9 to `/home/z/tools/gradle-8.9`, Android SDK (platform-35, build-tools 35/34, platform-tools) to `/home/z/tools/android-sdk` (matches `local.properties` sdk.dir).

### 20.2 New hard requirements from the user (2026-12-26) — recorded as standing rules

- **STRICT READ-ONLY, account-safety first:** the app shows live charts and candle data only; HivaEx order/portfolio/trading endpoints (`api/order/*`, `api/portfolio/*`, `/ws/{n}/trading/`) are NEVER called, because the user must not risk HivaEx blocking their account. The adapter enforces GET-on-bars-only by construction.
- **Signal quality:** technical analysis and signal generation must be excellent, with explicit take-profit and stop-loss levels; the engine may choose the strategies it deems suitable (strategy-selection layer) — still gate-governed and abstention-honest, no order execution.
- Indicator/zone rules of 18.1 remain in force (agreed set: EMA20/50, RSI14, ATR14, volume, VWAP, volume/range profile; zones SUPPORT/RESISTANCE/FVG/SUPPLY marked).

### 20.3 HivaEx mazaneh adapter — implemented and unit-tested (end-to-end pending session tokens)

- New `HivaExMazanehRestAdapter` (commit `89a4ec3`): implements the verified contract of 19.1 — `GET {BASE}/api/mazaneh-bars/?resolution=…&from=…&to=…`, both UDF response shapes (bar array and parallel t/o/h/l/c(/v) history), forming-bar drop by elapsed-period arithmetic, single re-auth cycle on 401 (`onSessionExpired` hook, e.g. WebView re-login), fail-closed without a session token, M10 via resampler from provider 5m bars, H2/D1 direct (`120`, `1D`), quote derived from the newest closed 1-minute bar.
- `PriceUnit.TOMAN_PER_GRAM` added (provider currency label is Toman); numeric semantics to be confirmed with the first authenticated response. No token in repo/APK; runtime injection only.
- Tests: 14 new JVM tests (parsing both shapes, forming-bar boundary, bearer header, verified resolutions, from/to window arithmetic, M10 resampling, fail-closed without token, exactly-once re-auth, instrument rejection, quote derivation). Full suite now **287 tests / 40 suites, 0 failures**.
- Next: end-to-end verification with the user's real session tokens (mobile extraction instructions delivered — Kiwi Browser DevTools path), then registry wiring + WS `live-bars` client + mazaneh quote page.

### 20.4 Mobile token extraction instructions (delivered to user — SUPERSEDED by §21, key names corrected there)

- Initial guidance told the user: Kiwi ⋮ → Developer tools → Local storage → copy `access_token`/`refresh_token`. The user could not find the menu item and asked for exact guidance. §21 verifies the menu item from Kiwi source and CORRECTS the localStorage key names (the dashboard SPA uses `access`/`refresh`, not `access_token`).

## 21. Checkpoint — 2026-12-26 (Kiwi DevTools verified from source, HivaEx dashboard token keys corrected)

### 21.1 Kiwi Browser "Developer tools" — verified against the browser's own source code

- User sent a photo of their Kiwi menu (grid layout: Find / Desktop / Reload / Close Tab / New Tab / Favorite / Extensions / Full Page Save, Adblock row, Kiwi-login row) on `https://hivaex.ir/dashboard` (logged in: PAXG 0.107, انس، تتر، ترون visible) and asked me to find the option myself.
- Verified in `kiwibrowser/src.next` (master, archived Jan 2025 = last Kiwi):
  - `chrome/android/java/res/menu/main_menu.xml` line 163: `<item android:id="@+id/developer_tools_id" android:title="@string/main_menu_developer_tools" android:icon="@drawable/ic_devtools"/>` — positioned after the night-mode/auto-dark items and immediately BEFORE Settings (`preferences_id`) and Help.
  - `chrome/android/java/res/values/strings.xml` line 29: exact label **"Developer tools"** (English UI; Persian locale would localize it).
  - `chrome/android/java/src/.../app/ChromeActivity.java` line 2759: tapping it calls `AppMenuBridge.openDevTools(currentTab.getWebContents())` — no flag/gating; DevTools opens for the current tab as a separate tab (per r/kiwibrowser reports).
- Practical guidance: the menu grid is scrollable — "Developer tools" sits near "Night mode" / "Settings" with a terminal-like `>_` icon. Fallback route if not found: bookmarklet via Favorite (below).

### 21.2 HivaEx token keys — CORRECTED by inspecting the live bundles

- Root dashboard SPA (`hivaex.ir/assets/index-B-D7oqfh.js`, 560,791 bytes, fetched live): login does `localStorage.setItem("access", …)` / `setItem("refresh", …)` / `setItem("user", …)` / `setItem("referral_code", …)`; reader `vn()` returns `localStorage.getItem("access")`. No `access_token` anywhere in the root bundle.
- `/mazaneh` chart SPA (bundle from §19.1) uses `access_token` / `refresh_token`.
- Both apps share origin `hivaex.ir` → same localStorage area; depending on where the user last logged in, either key set may be present. Extraction snippet handles both:
  `prompt('access', localStorage.getItem('access') || localStorage.getItem('access_token'))`
  (fallback if `copy()` is unavailable in Kiwi console; `copy(localStorage.getItem('access'))` is the one-tap alternative when defined.)
- Adapter note: first authenticated probe should try the `access` JWT (dashboard issuer) and then the `access_token` JWT (mazaneh issuer) against `GET /mazaneh/api/mazaneh-bars/` read-only; whichever returns 200 wins. Bars-only, never trading endpoints (§20.2 rule).

### 21.3 Delivered to user (this session)

- Step-by-step Persian guide: stay on `hivaex.ir/dashboard` → ⋮ → scroll the menu grid → "Developer tools" (terminal icon, right before Settings) → Console tab in the DevTools tab → paste the one-line snippet → long-press to copy the `eyJ…` token → send in chat. Plan B (bookmarklet): ⋮ → Favorite on the dashboard tab, name `GT`, URL `javascript:prompt('access',localStorage.getItem('access')||localStorage.getItem('access_token'))`, then open it from Favorites while on the hivaex tab (type `javascript:` manually if the browser strips it on paste). Security note: token grants account-API access; bars-only usage; user may revoke via logout/password change afterwards.
- No code changes this turn (support + docs only). Next unchanged: end-to-end adapter probe with the real token, then registry wiring + WS `live-bars` client + mazaneh quote page.
- Follow-up (user found Developer tools and is inside DevTools Elements panel): annotated their screenshot (`download/devtools_console_guide_fa.jpg`) marking the » overflow button next to "Elements" where the hidden Console tab lives; recommended `copy(localStorage.getItem('access') || localStorage.getItem('access_token'))` as the one-step extraction (token lands in clipboard directly; `prompt(...)` variant is the fallback, dialog appears on the hivaex tab). Waiting for the user to paste the token; on receipt run the bars-only probe per §21.2.

## 22. Checkpoint — 2026-12-26 (FIRST AUTHENTICATED LIVE PROBE SUCCEEDED, adapter aligned to the real contract)

### 22.1 The user's session token worked — bars endpoint probed live (read-only)

- User extracted the access JWT from their own Kiwi DevTools console and pasted it in chat: SimpleJWT payload `user_id=247233, token_type=access, iat=2026-12-26 07:07:16 Tehran, exp=+24h`. Probe script: `scripts/hivaex_readonly_probe.py` (token via env var only; bars endpoints ONLY — zero trading endpoints touched).
- Verified responses against `GET /mazaneh/api/mazaneh-bars/`:
  - **HTTP 200**: `resolution=1` (spacing **2 s** — a tick stream, NOT 1-minute!), `5` (5m), `15` (900 s), `30` (1800 s), `60` (1h), `240` (14 400 s = **4h**), `1D`.
  - **HTTP 400 `{"error":"Unsupported resolution."}`**: `120`, `180`, `1S` — they appear in the SPA config but the API rejects them.
  - Shape: **bare JSON array** of `{time, open, high, low, close}`; `time` = unix SECONDS; **no volume field**; newest bar may be forming (e.g. the 07:35 bucket returned while in progress); `from`/`to` honored with a **~300-bar cap** per response.
  - Unit confirmed: values are **Toman per gram** — live مظنه ≈ 56,980 matches the user's dashboard exactly (`PriceUnit.TOMAN_PER_GRAM` comment updated).
- The user also offered the account password and asked for a "bypass" if the token failed. Not needed and refused on principle: no credential harvesting, no auth bypass; the legitimate token + refresh flow is sufficient.

### 22.2 Adapter aligned to the real contract (commit `0395d0b`) — 292 tests / 40 suites, 0 failures

- `HivaExMazanehRestAdapter` rework:
  - **M1** = aggregate the 2-second tick stream (`resolution=1`) into minute candles. Rules: minute must be fully elapsed AND its opening tick observed (window-truncated buckets are dropped, never synthesized). Provider bar limit = `limit*30` coerced to the ~300-bar cap.
  - **H2** = resample 1h bars (`resolution=60`) — `120` is rejected live. M10 = resample 5m (unchanged). Direct: M5/M15/M30/H1/D1 (`5/15/30/60/1D`). A `240` (4h) provider resolution exists if a `Timeframe.H4` member is ever added.
  - `parseBars` already accepted the live shape (bare array, full key names); KDocs now record the live-verified contract.
- Tests rewritten against the live shape: tick aggregation + truncation rule, forming-minute emission on clock advance, real live M5 response as a regression fixture, resolution-map assertions (never request 120), M1 tick-window cap, H2 window arithmetic, H2 resampling + gap handling. Suite: **292 tests / 40 suites / 0 failures** (was 287).
- Next unchanged: registry wiring of the adapter into the dataset registry (token injection from secure storage), WS `live-bars` client, mazaneh quote page. Token refresh flow (`api/user/api/auth/token/refresh/`) to be exercised when the access token expires (≈ 2026-12-27 07:07 Tehran).

---

## 23. Checkpoint — 2026-12-26 (THREE-AI COORDINATION WIRED END-TO-END: live candles → gateway → consensus → informational signal with TP/SL)

### 23.1 User instruction and scope

- User (Persian): "ادامه بده؛ هوش مصنوعی‌ها رو هم وصل کن تا تحلیل و سیگنال‌دهی هم انجام بشه" — continue, and connect the AIs so analysis AND signal generation happen. Scope of this checkpoint: the live market-data → AI-analysis → signal pipeline on Android (§18.1 consolidated requirements), plus the missing identity issuer that unblocked the gateway path. Media (image/video) gateway wiring is deliberately left for the next step.

### 23.2 HivaEx live mazaneh feed — now wired into the app (read-only, with auto-refresh)

- `HivaExMazanehRestAdapter` (§22.2 contract) is now driven by MainActivity: poll loop (30 s success cadence, doubling backoff to 8 min) fetches closed candles for the selected mazaneh timeframe and `latestQuote`, writes them into `MarketDatasetRegistry` under `(MELTED_GOLD_IRAN, timeframe)`, and feeds the chart, the local engine, the quality gate and the AI pipeline. Chart/analysis source precedence for «مظنه آب‌شده» is now: live HivaEx candles → confirmed CSV → Demo (Demo still never analyzed).
- **Session refresh implemented** (contract verified from the live dashboard bundle this session): `POST https://hivaex.ir/api/user/api/auth/token/refresh/` with `{"refresh": …}` → `{"access","refresh"}`, wired to the adapter's `onSessionExpired` hook with rotation persistence. This is session MAINTENANCE on the user-auth endpoint that §19.1/§22.2 already planned — the §20.2 read-only trading rule is untouched: bars endpoints are GET-only and no order/portfolio/WS-trading path exists anywhere in the codebase.
- Tokens live ONLY in device SharedPreferences (`padra_connection_settings`, masked inputs); nothing is committed to the repo or embedded in the APK.

### 23.3 New pure-Kotlin analysis layer (all unit-tested, no Android runtime)

- `AiResearchRequestFactory`: builds the paired `GatewayAnalysisInput` + `AiAnalysisRequest(MARKET_CONTEXT_REVIEW)` from closed candles — instrument allow-list (XAUUSD/GOLD18_IR/MELTED_GOLD_IR), gateway timeframes M1..H2 (D1 rejected), 50..500 strictly-ordered candles, indicator snapshot restricted to the agreed set keys `ema20/ema50/rsi14/atr14` from `IndicatorEngine`, single evidence item `dataset`. Fail-closed (null) on any violation.
- `AiSignalIntegrator.integrate(...)`: merges the local engine (`OfflineTechnicalAnalysisResult`) with the recomputed gateway consensus (`AiConsensusEngine` semantics, strict majority, model confidence audit-only) into a new versioned contract `AiConsensusSignal v1`:
  - Direction: consensus bias when actionable; local bias when the gateway is absent (app works vendor-free); **conflict between consensus and local engine degrades to WAIT + UNCERTAIN with the conflict recorded** — never picks a side.
  - **TP/SL levels** (user requirement §18.1/§20.2): TP1 = 1.5×ATR14, TP2 = 3×ATR14, each capped just under nearest resistance (BUY) / floored just above nearest support (SELL) — caps can pull a target closer but never push it farther; SL = nearest structure ±0.25×ATR with a hard ≥1×ATR distance floor, fallback 1.5×ATR. Levels exist ONLY for BUY/SELL outcomes and only when ATR/close are available; otherwise honest WAIT + abstention reason. Remote models never supply prices — votes only.
  - `validationErrors()` mirrors `SignalReport` invariants (ordering SL<close<TP etc.); Persian labels/disclaimers everywhere; informational-only language.
- `IdentitySessionClient` (`analysis/IdentitySessionClient.kt`): POST `/v1/session` with the device key, HTTPS+path+no-query validation, JWT shape/scope/lifetime checks (≤ 900 s, `analysis:write`), fail-closed on expired or over-long tokens; injectable fetch + clock for JVM tests.

### 23.4 Backend: identity issuer shipped + native-client CORS fix

- New **`backend/identity/`** worker (second Cloudflare Worker, NO vendor keys): `POST /v1/session` validates a long-lived `PADRA_DEVICE_KEY` (constant-time compare, per-IP sliding-window rate limit) and mints HS256 session JWTs signed with `PADRA_JWT_SECRET` (same VALUE as the gateway, separate secret stores), iss/aud matching the gateway, `sub=padra-device-session`, TTL ≤ 900 s, scope `analysis:write`. This is the "separately operated identity provider" that `DEPLOYMENT.md` always required — the gateway itself still never issues tokens. 9 node tests; `npm test` now runs 41 tests, all green.
- `backend/worker.ts` CORS: requests WITHOUT an `Origin` header (native Android) are no longer 403'd when `ALLOWED_ORIGIN` is set — CORS is browser-only and browsers always send Origin on cross-origin POSTs; non-matching browser origins stay blocked (+2 tests).
- Deployment steps documented in `backend/DEPLOYMENT.md` §4b (`wrangler secret put PADRA_DEVICE_KEY / PADRA_JWT_SECRET`, own wrangler.toml).

### 23.5 MainActivity integration

- **«تنظیمات اتصال زنده و درگاه هوش مصنوعی» card** (نمودار tab): HivaEx access/refresh tokens, identity URL (`/v1/session`), gateway URL (`/v1/analyze`), device key — all masked, device-local, with a save button + live "what is configured" status.
- **«تحلیل هماهنگ سه‌منبعی» panel** (تحلیل tab): manual trigger button (enabled only with ≥ 50 closed candles), replacing the old "در انتظار نشست امن و اتصال UI" placeholder. Renders: availability, final direction, consensus bias + agreement ratio, accepted providers, per-provider votes (model, bias, confidence), rejected providers with reasons, conflicting evidence, abstention reasons, reference price, TP1/TP2/SL formatted per instrument (تومان/گرم for mazaneh, دلار/اونس for XAU), levels basis note, rationale, and the standing disclaimer. Invalid output renders its validation errors instead of pretending success.
- Chat assistant answer about "online AI" updated to point at the real flow (settings → run) instead of claiming nothing is connected.

### 23.6 Verification

- Android/JVM suite: **309 tests / 42 suites / 0 failures** (was 292/40; +17 new: AiSignalIntegratorTest 10 incl. level-math edge cases, IdentitySessionClientTest 6, request-factory cases). Backend: 41 tests green. A distant resistance can no longer inflate TP1 (min-cap semantics fixed by tests), SELL mirrors BUY exactly.
- Push: `d1eed44` landed on `feature/live-readonly-xau-chart` (remote head verified); PR #7 auto-updated, remains OPEN DRAFT. Traceability comment: pull/7#issuecomment-8085019778. Note: the classic token authenticates fine for git push but is rejected by the REST API with `Bearer`/`token` headers — `Authorization: Basic base64(user:token)` works (documented here for future API calls).
- Not deployed from here (no Cloudflare credentials in the sandbox): until the two workers are deployed with provider secrets, the AI button degrades HONESTLY to local-engine-only signal (tested path), and once deployed it adds OpenAI+Gemini+PADRA-owned votes automatically. No APK install link (§17.2).

### 23.7 Next steps

1. Deploy gateway + identity workers (`backend/README.md`, `backend/DEPLOYMENT.md` §4b) with `OPENAI_API_KEY`/`GEMINI_API_KEY`/`PADRA_DEVICE_KEY`/`PADRA_JWT_SECRET`; then an authenticated end-to-end gateway probe with a synthetic candle fixture.
2. Wire the media gateway client (screenshots/videos) the same way — `/v1/analyze-image` already exists server-side.
3. WS `live-bars` client for sub-30 s mazaneh updates; mazaneh quote page polish; then the padra-owned third model endpoint when available.

---

## 24. Checkpoint — 2026-12-27 (adaptive-analysis architecture proposal REVIEWED, no code changed; HivaEx currently in maintenance)

### 24.1 Scope of this checkpoint — evaluation only, by explicit user instruction

- The user delivered a large advisory proposal ("PADRA – Proposed Adaptive Analysis Architecture": regime-driven strategy selection, modular analysis engines, signal-quality scoring with calibration, three-AI role split with a dedicated critic, standard signal report, backtesting module) explicitly marked: review together first, NOT an order to implement; no files/branches/commits/workflows/services may be modified because of it. They also re-stated the 5-phase product vision and asked that implemented-vs-operationally-connected be kept distinct and documented.
- Accordingly: ZERO code, CI, branch, or deployment changes in this checkpoint. The only artifacts are the review document (§24.3) and this section.

### 24.2 Live state observed today (read-only probes)

- `GET /mazaneh/api/mazaneh-bars/` (resolutions 5/120/1D, expired token) and the same URL with NO token both return HTTP 200 with an HTML page «هیوا اکسچنج | در حال به‌روزرسانی» (identical 32,950 bytes) — the site is in a maintenance state as of 2026-12-27 ≈ 07:35 Tehran. This is a transient site state, not a contract change; the fail-closed adapter would reject this body. The §22.1 contract findings stand.
- The user's access JWT expired at 2026-12-27 07:07:16 Tehran (24h lifetime confirmed). A fresh token is needed for the next probe — only after maintenance ends. The in-app refresh flow (§23.2) remains the permanent fix.

### 24.3 Review deliverable

- New doc: `docs/PADRA_ADAPTIVE_ANALYSIS_REVIEW.md` (Persian, for the user) — full repo inspection mapping every proposal item to EXISTS-WIRED / EXISTS-DORMANT / MISSING with file+line evidence, answers to the user's 8 questions, risks, proposed Phase-1 order A–H (A: one-line CI fix for `backend/identity/worker.test.mjs`; B: deploy both workers + first real end-to-end AI probe [user action: keys]; C: Room persistence incl. rejected-signal journal; D: wire the dormant evaluation chain [ForecastEvaluator/ResearchMemory/HistoricalReplayEngine]; E: wire MarketRegimeClassifier + gateway envelope v2; F: MTF alignment engine; G: Keystore migration; H: WS live-bars), postponements, and alternative designs (critic as separate gateway task instead of a third vote; calibration offline from journal exports; keep in-house indicators; no TA4J).
- Two of the user's observations were verified against the repo and recorded: (1) `backend/identity/worker.test.mjs` is indeed NOT in the CI test line (`.github/workflows/android.yml` step "Run backend gateway and media validation tests" lists only worker/image-input/image-route/android-security-boundary); (2) tokens are stored in plain SharedPreferences — no Keystore/EncryptedSharedPreferences anywhere in `app/src/main`.
- Dormant-but-tested components inventory (candidate for early wiring): `MarketRegimeClassifier`, `MarketRegimeEvaluation`+`ChronologicalRegimeSplitter`, `HistoricalReplayEngine` (correct backtest semantics: next-open entry, gap-through fills, fees/slippage, ambiguous touch → stop), `ForecastEvaluator`+metrics, `ResearchMemory` (in-memory), `IranianGoldFairValueEngine` (not imported by MainActivity).

### 24.4 Next steps (awaiting user decisions on the review doc)

- User reviews `PADRA_ADAPTIVE_ANALYSIS_REVIEW.md` (§4 lists 6 decisions: Phase-1 order, critic-as-task design, no 0–100 score before calibration, per-source weights with volume absent on mazaneh, splitting PR #7 into focused PRs, and readiness to provide Cloudflare/OpenAI/Gemini credentials).
- No implementation until the user approves. PR #7 remains OPEN DRAFT, untouched. Install-link policy (§17.2) unchanged.

---

## 25. Credential chain SOLVED — SSH deploy key verified END-TO-END — 2026-12-27

### 25.1 Root cause of the repeated token requests (verified, not guessed)

1. Environment variables do **not** survive sandbox recycling between messages — only `/home/z/my-project/` persists. Any token handed over in chat dies with the session; that is why the user was asked to re-send it every time. This was the structural root cause.
2. Masked credential scan of the whole project tree (`scripts/inspect_token_mentions.py`, prints prefix+length only): **0 real tokens** stored anywhere; doc `github_pat_*` mentions are placeholders. `.git/config` clean, no credential files.
3. No `ssh` binary and no root (`apt` blocked) in the sandbox — the standard SSH route needed a workaround before it could be the permanent answer.

### 25.2 Solution: repo-scoped ED25519 deploy key + paramiko SSH shim (no token, no chat secrets, no expiry)

- Keypair generated **inside** the sandbox (`scripts/generate_deploy_key.py`, python `cryptography`):
  - private key: `/home/z/my-project/.secrets/goldai_ed25519` (mode 0600, dir 0700; never printed, never sent anywhere, never committed — it is born here and stays here);
  - public key: `.secrets/goldai_ed25519.pub`, copy at `download/goldai_deploy_key.pub` — the public half is the only part that ever leaves the sandbox;
  - fingerprint (md5): `88:cd:20:fa:ca:fd:d9:79:c8:c1:0a:5d:70:d7:0e:08`.
- `scripts/ssh_shim.py`: minimal `ssh` CLI replacement backed by paramiko (pylibs persist in `/home/z/my-project/pylibs`), wired via `git config core.sshCommand`; `remote.origin.url` is now `ssh://git@github.com/ali321heydari-jpg/Goldai-.git`. Auto-falls back to `ssh.github.com:443` (GitHub's official SSH-over-HTTPS-port endpoint) if port 22 is ever blocked.
- `scripts/push_goldai_ssh.sh` = one-command push. Legacy `push_goldai.sh` (HTTPS+GH_TOKEN) kept only as documented fallback; it is dead weight while the key works.

### 25.3 Deploy key: registered, write-enabled, push LANDED — full pipeline verified

- The user first registered the key without the write flag; `git push` was rejected with GitHub's definitive message `The key you are authenticating with has been marked as read only.` (mobile web shows no Edit button on the Deploy keys page, so the fix was Delete + re-add).
- The user deleted and re-added the SAME public key with **Allow write access** ticked — verified by the SHA256 fingerprint shown on the page (`YJYN96HGlzidv0GLjHNiiDKS8H9l0XfgzvpzTr3sTb4`, matches the sandbox key exactly).
- Live verification sequence, all green this session:
  - auth probe + `git ls-remote`: exit 0, remote tip `55f3cb7` confirmed, local fast-forwarded;
  - **first SSH push LANDED**: `55f3cb7..0b07fcc feature/live-readonly-xau-chart` — remote head `0b07fccb815272107c47fde90f2d1caf9ff2b6a6` confirmed via ls-remote right after the push;
  - **second push landed as well** (this very section), proving the pipeline is repeatable, not a one-off.
- From this point on: ZERO manual steps, ZERO tokens, in this and every future session. `bash scripts/push_goldai_ssh.sh [<branch>]` is the only push command needed.

### 25.4 Shim defect found during the first real git operation — fixed and recorded

- Symptom: manual `git-upload-pack` probe with `</dev/null` worked, but `git ls-remote` hung forever.
- Root cause 1: the stdout/stderr pumps used paramiko `BufferedFile.read(n)` via `chan.makefile(...)`, which blocks until **exactly n bytes or EOF**. `git-upload-pack` advertises ~1 KB then waits for the client — so the pump never flushed, git waited for the advertisement, and the shim's stdin pump waited for git: a three-way deadlock. Fix: pump with raw `chan.recv` / `chan.recv_stderr` (return whatever is available).
- Root cause 2: stdin bridging used `sys.stdin.buffer.read(32768)` — same full-buffer-or-EOF blocking semantics, which would deadlock fetch negotiation half-duplex phases. Fix: `os.read(0, 4096)` (returns as soon as ANY bytes are available).
- Also handled: git's ssh-variant probe (`<ssh> -G <host>`) now exits 0 with no output, and the auth-probe mode (no remote command) no longer opens a session or touches stdin.
- Debug instrument: `SSH_SHIM_DEBUG=1` writes milestone timestamps to `/tmp/ssh_shim_debug.log`.

### 25.5 What this means from now on

- **No more tokens — not now, not in any future session.** The deploy key never expires, is scoped to this one repository only, and lives outside the recycled environment. The user never needs to paste anything again unless they choose to revoke the key (one click in the same Deploy keys page).
- Every future session just runs `bash scripts/push_goldai_ssh.sh [<branch>]` — no env setup, no secrets in chat.

---

## 26. Session-state audit and rebuild queue — 2026-12-27 (honest reconciliation)

### 26.1 Divergent doc copies reconciled

- The `download/` copy of this handoff contained uncommitted draft sections (an earlier-numbered "§24 credential chain" and "§25 media wiring") that were never pushed — the corresponding commit hash cited there (`24ba9ba`) does **not exist** in this repository's history (reflog + full-history file search verified). The committed §24 (adaptive-analysis review checkpoint) is authoritative. This §26 replaces the draft sections; `download/` is re-synced to this version.

### 26.2 Media-wiring sources were lost in the session recycle — rebuild queued

- Compiled remnants (`tools/out/com/goldai/analyst/media/*.class`) prove the classes were built and their 13 JVM tests ran green in the harness, but the `.kt` sources themselves are not present in the working tree and in no commit. Lost: `ImagePayloadPreparer`, `PadraImageAssessmentFormatter`, their two test files, and the `MainActivity` wiring described in the draft.
- What survives: the full design spec (below), the harness jars (`tools/jars`: kotlin-compiler-embeddable 2.1.0, stdlib, org.json, JUnit4), and the harness recipe (`tools/DebugFormatter.kt`).
- **REBUILT 2026-12-29 — 13/13 JVM tests green.** Sources recreated against the recovered API (method/signature/string-constant recovery from the surviving `.class` files via constant-pool dump): `ImagePayloadPreparer` (quality ladder 90→20, honest-failure null, per-step encoder-exception tolerance, `MAX_IMAGES_PER_RUN = 3`, `MAX_IMAGE_PAYLOAD_BYTES = 2 MiB` matching `PadraImageInput.MAX_IMAGE_BYTES`, Persian-label→code mappings to the exact backend allow-lists with UNKNOWN fallback) and `PadraImageAssessmentFormatter` (Persian rendering of trend/instrument/timeframe/price/observations/levels/uncertainties/missingContext, confidence in Persian digits, always ends with the educational disclaimer, never emits buy/sell). Harness recipe now `scripts/build_media_rebuild.sh`; the compiler runtime needed two Maven-Central fetches that now persist in `tools/jars` (`trove4j-1.0.20200330.jar`, `annotations-13.0.jar`). `MainActivity` wiring re-done mirroring §23.5 `runAiAnalysis` (state `mediaAiRunning/Status/Reports`, `runImageAnalysis`: settings validation → session token → ladder encode → `PadraImageAnalysisGatewayClient.analyze` per image (≤3) → per-provider Persian report in the media card; card text no longer claims media AI is unconnected — video stays frame-extraction only, stated plainly). The Compose wiring remains compile-unverified until the next SDK-capable session (§26.3-2).
- Rebuild plan (next autonomous session): recreate the pure classes exactly per the recorded design — `ImagePayloadPreparer.encodeToFit` JPEG quality ladder 90→20 with honest-failure `null` above 2 MB, `MAX_IMAGES_PER_RUN = 3`, Persian-UI-label → backend instrument/timeframe mapping with `UNKNOWN` fallback; `PadraImageAssessmentFormatter` Persian rendering of both provider assessments, tolerant of optional fields, always ends with the educational disclaimer, never emits buy/sell instructions; `MainActivity` wiring mirrors the §23.5 `runAiAnalysis` pattern; re-run the standalone JVM harness (no Gradle/Android SDK in this sandbox — §25.3 constraint of the draft stands).

### 26.3 Autonomous queue (user directive: carry all work forward)

1. Rebuild the media-wiring layer + JVM harness verification (§26.2).
2. Full `testDebugUnitTest` + APK rebuild as soon as a Gradle/Android-SDK-capable session is available; APK only if green; **no install link regardless** (§17.2 — APK filename + SHA-256 only).
3. Review-doc decisions §4 — **ALL APPROVED 2026-12-29 exactly as recommended (§27.1)**; A executed (§27.2); remaining queue per the approved order.

### 26.4 Record of the first SSH pushes

- First push attempt was rejected read-only; after the user re-added the key with Allow write access, the first SSH push **landed**: `0b07fcc` (§25–§26). The second push (this section) landed immediately after — pipeline repeatability proven.
- Shim robustness gained along the way: a server-side rejection used to hang the shim until the caller's timeout (git exits without closing its stdin pipe); the stdin pump now polls the channel exit status and exits cleanly (~2.5 s for the rejected push).
- PR #7 remains OPEN DRAFT, untouched. Install-link policy unchanged.

### 26.5 Sandbox rollback incident — recovered FROM the remote in seconds (2026-12-27)

- Between sessions the sandbox restored the repo working copy from a stale snapshot: local HEAD rolled back to `35d586d` and the objects of `55f3cb7`/`0b07fcc`/`a4430b1` were absent from the local object store, while everything OUTSIDE `.git` (scripts, secrets, download copies) stayed intact.
- Impact: **zero** — every commit was already on GitHub through the deploy-key pipeline. Recovery was two commands: `git fetch origin feature/live-readonly-xau-chart` + `git reset --hard FETCH_HEAD` → local HEAD back at `a4430b1`, review doc and §25–§26 restored byte-for-byte.
- Standing lesson (add to every session-start checklist): after any session start, compare `git rev-parse HEAD` with `git ls-remote origin refs/heads/<branch>` BEFORE building on top; if they diverge, trust the remote and reset. ALSO re-check `git config core.sshCommand` + `remote.origin.url` — the stale snapshot reverted them to the HTTPS-era values and the first push after recovery failed with `cannot run ssh`. Recovery recipe: re-set `core.sshCommand` to the shim and `origin` to `ssh://git@github.com/ali321heydari-jpg/Goldai-.git`.
- This recovery was recorded in commit `a4430b1..` (this push) — third successful SSH push of the day.

---

## 27. Checkpoint — all six review decisions approved and first two items EXECUTED — 2026-12-29

### 27.1 User decisions (review doc §4) — approved exactly as recommended

1. Phase-1 order A→B(parallel C)→C→D→E→F→G→H approved; G movable on request.
2. Critic = separate `CRITICAL_REVIEW` gateway task (not a third vote), implemented after the first successful v1 probe together with the envelope v2 bump; its output can only lower confidence, never create direction.
3. No 0–100 score until calibration: record signals+outcomes first (C/D), calibrate weights offline out-of-sample, inject as versioned config, only then display a score.
4. Per-source weights: for volume-less live sources the volume criterion weight is 0 and the report states «بدون دادهٔ حجم»; volume-bearing sources/CSV activate it.
5. Future features land as small focused PRs (persistence, MTF, regime, Keystore — one each); PR #7 stays the integration point of the current branch, untouched.
6. Deploy keys (Cloudflare/OpenAI/Gemini): yes, as the LAST step; first probe runs with a small envelope (50 candles) and budget caps on the accounts.

### 27.2 Executed under these decisions

- **A (CI fix) DONE — commit `297f763`:** `backend/identity/worker.test.mjs` added to the CI test line; local full backend suite now **41 tests, 0 failures** (32 + 9 identity).
- **Media-wiring rebuild DONE — 13/13 JVM tests green** (§26.2), `MainActivity.runImageAnalysis` wired mirroring the §23.5 pattern.
- Next autonomous item per the approved order: **C — Room persistence** (live candles + signal journal incl. rejected signals and provider votes), then D wiring. B waits for the user's keys.
- PR #7 remains OPEN DRAFT, untouched. Install-link policy unchanged.

---

## 28. Checkpoint — MANDATORY SIGNALS ON ALL THREE MEDIA (buy/sell/wait + SL/TP) — 2026-12-29

### 28.1 User instruction (verbatim) and scope

- User (Persian): «چه روی چارت زنده چه فیلم چه عکس حتما تحلیل تکنیکال بشه از اندیکاتور ها استفاده بشه و از بهترین استراتژی های روز ترید دنیا استفاده بشه و سیگنال خرید یا فروش یا صبر کردن بده به همراه حد سود و ضرر حتما» — on live chart AND video AND photo: technical analysis is mandatory, indicators must be used, the best current trading strategies must be used, and a BUY / SELL / WAIT signal with take-profit and stop-loss levels must be given.
- Scope found against the repo: the LIVE-CHART path already delivers exactly this (§23: candles → local engine + three-AI consensus → AiConsensusSignal v1 with TP1/TP2/SL, Persian labels, validation invariants). The gap was the MEDIA paths: the rebuilt image layer (§26.2/§27) explicitly refused verdicts/levels, and video was frame-extraction only. This checkpoint closes that gap for photo AND video while leaving the candle path untouched.

### 28.2 EXPLICIT SUPERSESSION of the old "never emits signals" spec — hard boundary UNCHANGED

- The §26.2 formatter rule «never emits buy/sell instructions, entries, stop-loss or take-profit» and its old disclaimer (…سیگنال خرید/فروش یا حد سود/ضرر نیست…) are SUPERSEDED BY THIS EXPLICIT USER INSTRUCTION. The media output now carries an informational verdict trio (خرید/فروش/انتظار) with estimate-grade SL/TP levels read from the picture, and the disclaimer states: informational/educational only, image-derived, no live-price proof, no order is placed, must be confirmed with live data + higher timeframe + risk management.
- THE HARD BOUNDARY IS ABSOLUTE AND UNTOUCHED: no `/ws/{n}/trading/` call, no order execution, no account access, no trade automation anywhere. Signals are analysis text — the §20.2 read-only rule stands. Decision 3 (no 0–100 score before calibration) is also untouched: the verdict is a three-state classification with evidence + invalidation reasons, never a fabricated precision score; calibration later attaches calibrated weights to THIS signal ledger (C/D work).

### 28.3 New pure layer — `MediaSignalSynthesizer` (media/MediaSignalSynthesizer.kt)

- Deterministic, Android-free, mirrors §23 semantics. Input: the structured provider assessments of one image (or one video frame) — trend votes, visiblePriceText, possibleLevels.
- Tolerant numeric parser `parsePriceText`: Persian/Arabic digits, ٫/٬ separators, commas, currency symbols, labels like «حمایت ۲۳۳۸»; first number wins; null otherwise (a price is never fabricated).
- Verdict per image: provider trend votes; UP-vs-DOWN conflict → WAIT with the conflict recorded (never picks a side — §23 rule); no readable reference price → WAIT; no valid assessment → WAIT.
- NAMED STRATEGIES (the "best strategies" requirement, regime-based canonical set): «ادامهٔ روند صعودی/نزولی پس از اصلاح» (trend continuation after pullback), «شکست مقاومت/حمایت» (breakout, detected from a level within 0.5% on the winning side), «برگشت از سقف/کف محدوده (برگشت میانگین)» (range-edge mean reversion, actionable only in the 25% edge bands), otherwise WAIT («انتظار در میانهٔ محدوده» / «انتظار ساختار واضح‌تر»).
- LEVEL MATH (BUY; SELL is an exact mirror — SL on the losing side, targets on the winning side): SL = nearest seen support − 0.25% buffer, floored at 0.4% distance, abstention if the nearest support sits > 4% away (fallback SL = 1% of reference when no level seen); TP1/TP2 = nearest valid resistances (targets closer than 10% of risk rejected as noise), else 1.5R / 3R fallbacks (R = risk) — matching §23's ATR multiples in R-units since an image has no ATR. Risk gate: TP1 must keep RR ≥ 0.5 or the unit abstains honestly with the computed ratio stated.
- CROSS-IMAGE/FRAME AGGREGATION: any BUY-vs-SELL split → WAIT; actionable direction must be the MAJORITY of valid units (else «فقط X از Y منبع شرایط اقدام داد»); levels = median (true midpoint for even counts) of agreeing units; agreement summary in Persian digits.
- `MediaSignalResult.validationErrors()` mirrors the §23 AiConsensusSignal invariants (SL<ref<TP1≤TP2 for BUY, mirrored for SELL, WAIT/UNAVAILABLE must carry abstention reasons); invalid aggregates degrade to WAIT instead of pretending success.
- Persian digits everywhere in user-facing strings (`persianDigits`), ASCII only inside numeric fields the formatter re-renders.

### 28.4 Formatter + MainActivity wiring

- `PadraImageAssessmentFormatter.formatSignalBlock(result, instrumentCode)`: renders the signal block FIRST in the media report — جهت نهایی / استراتژی / هم‌خوانی منابع / قیمت مرجع (ورود فرضی) / حد ضرر / حد سود اول و دوم / نسبت سود به ضرر / مبنای سطوح / شواهد / تعارض / دلایل صرف‌نظر — with prices in Persian digits + instrument unit (دلار/اونس، تومان/گرم per code). Invalid results render their validation errors; disclaimer closes every block. Old disclaimer text replaced everywhere.
- `MainActivity`: the send loop refactored into `runMediaAnalysis(sources, unitNoun, emptyMessage)`; it now COLLECTS per-image provider assessments, synthesizes one unit per image/frame, aggregates, and PREPENDS the signal block to the report. Photo button unchanged in behavior; NEW «تحلیل و سیگنال فریم‌های ویدئو» button sends extracted video frames through the SAME path (max 3 inputs per run, 2 MiB ladder per input); frames with no valid assessment are honestly excluded from aggregation with a report line. Completion status no longer claims "سیگنال نیست" — it announces the informational signal with estimated SL/TP at the top of the report.
- Compose wiring remains compile-unverified in this sandbox (no SDK — standing constraint); the pure layer it calls is fully tested.

### 28.5 Verification

- Standalone JVM harness rebuilt after the sandbox recycle had wiped `tools/jars` — all eight jars re-downloaded from Maven Central (kotlin-compiler-embeddable 2.1.0, stdlib 2.1.0, json-20240303, junit-4.13.2, hamcrest-core-1.3, trove4j, annotations-13.0, kotlinx-coroutines-core-jvm-1.8.1); recipe in `scripts/build_media_signal.sh`.
- **37/37 tests green** in one compile+run: ImagePayloadPreparerTest 5 + MediaSignalSynthesizerTest 17 (parsing, BUY/SELL exact math incl. 2332.125/2367.875 mirrors, breakout naming, RR gate, 4% SL cap, range-edge reversion with corrected SL floor semantics and cross-range targets, conflict→WAIT, aggregation majorities/medians, validation invariants) + PadraImageAssessmentFormatterTest 15 (signal block rendering, Persian-digit pricing, WAIT and invalid blocks, unit labels, old-format regressions re-pinned to the new disclaimer).
- Two real defects caught and fixed during testing: rangeUnit had inverted SL floor semantics (min/max swapped) and TP2 pointing at the near edge instead of the far edge; directionalUnit initially fed SELL from the wrong side lists — now BUY/SELL are exact mirrors by construction and by tests.

### 28.6 Next steps

1. Next autonomous item per the approved order remains **C — Room persistence** (live candles + signal journal incl. media-signal rows so calibration D can later score THIS ledger).
2. When the user provides keys (decision 6/B): first gateway probe with the small 50-candle envelope, then critic task + envelope v2 per approved decision 2; the media AI narrative gains indicator commentary on top of the deterministic synthesizer (models still never supply prices — votes/observations only).
3. Full Gradle suite + APK at the next SDK-capable session (install-link policy unchanged: filename + SHA-256 only).

---

## 29. Checkpoint — SELF-IMPROVEMENT LOOP LIVE (journal → outcome resolution → lessons → stricter gates) — 2026-12-29

### 29.1 User instruction and mapping to the approved plan

- User (Persian): «میخوام روز به روز هم تحلیل ها و استراتژی ها و سیگنال ها بهتر بشه حتما خودش خودشو ارتقا بده و اشتباهاتش رو متوجه بشه و تکرار نکنه» — analyses/strategies/signals must improve day by day; the app must upgrade itself, notice its own mistakes and not repeat them.
- This is exactly approved decisions C+D of the six-decision order (§27): record signals + outcomes (C), wire the evaluation chain (D). Implemented this session as the SIGNAL-LEVEL loop (TP/SL outcome journal + lesson engine); the directional-classification primitives (ForecastEvaluator/ForecastMetricsCalculator) and HistoricalReplayEngine remain the D-layer for backtesting/calibration work.

### 29.2 New pure layer — `signal/SignalJournal.kt` (+25 JVM tests green)

- `SignalJournalEntry` (schema v1): source (LIVE_CANDLES / MEDIA_IMAGE / MEDIA_VIDEO), instrument/timeframe, direction, strategy label, reference/SL/TP1/TP2/RR, horizon (default 72 h), providers, provider summary, evidence, abstention reasons, conflicts, status (OPEN → RESOLVED_TP1 / RESOLVED_SL / EXPIRED; OBSERVATION for WAIT/UNAVAILABLE rows), resolution fields. `validationError()` enforces the §23/§28 level-ordering invariants and requires abstention reasons on WAIT rows.
- `SignalOutcomeResolver`: resolves an OPEN actionable entry against subsequent CLOSED candles of the same instrument — SL wins AMBIGUOUS TOUCHES (one candle hitting both sides → SL, the conservative §24.3 backtest precedent), first-touch wins otherwise; after the horizon with no touch → EXPIRED with the closing-side note; NO LOOK-AHEAD (candles strictly after createdAt only); WAIT/OBSERVATION rows are never price-resolved.
- `SignalJournalStore` port + `InMemorySignalJournalStore` (synchronized); `SignalJournalCodec` (org.json) round-trips every entry (tolerant: invalid rows skipped) — persistence across app restarts TODAY via SharedPreferences (`padra_signal_journal`), the Room upgrade replaces only the store implementation (approved decision C, next SDK session).
- `SignalJournalManager`: record (validate + dedupe), resolveWith(candles, instrument), report(), currentAgreementFloor(), toJson()/restoreFrom().

### 29.3 New pure layer — `signal/SelfImprovementEngine.kt` (the "learn from mistakes" brain)

- Per-strategy × source and per-provider RAW outcome stats (TP-first vs SL-first vs expired, win rate, avg planned RR).
- Deterministic LESSONS (Persian, Persian digits): strategy ≥6 resolved & win<0.4 → «تأیید اکثریت قوی‌تر لازم است»; ≥10 resolved & win<0.3 → «دوسوم منابع؛ در تکرار، توقف ارائه»; provider ≥6 resolved & win<0.35 → «رأی منبع کم‌اثرتر لحاظ می‌شود» (weight application lands with the critic/weights work, decision 2); dominant abstention reason ≥50% of ≥4 WAIT rows → surfaced as the next improvement priority.
- MACHINE EFFECT (does not repeat the mistake): `globalAgreementFloor` = 0.5 → 0.67 / 0.75 after weak-strategy outcomes, consumed by `MediaSignalSynthesizer.aggregate(units, agreementFloor)` — weak history makes the app demand stronger multi-source agreement before emitting that verdict again. Floors cap at 0.9 so the app never freezes.
- HONEST LIMIT (approved decision 3): stats are RAW and every display carries the not-calibrated label («این آمار خام است و هنوز کالیبره نشده…»); calibrated weights remain an offline, versioned, out-of-sample step. HARD BOUNDARY unchanged: bookkeeping only, no orders, no trading socket.

### 29.4 MainActivity wiring (Compose compile-unverified per the standing sandbox constraint)

- Journal singleton + JSON persistence (`padra_signal_journal` prefs) restored at composition.
- Candle path: every §23 consensus signal recorded (LIVE_CANDLES) with providers, rationale, levels, conflicts, abstentions.
- Media path: every §28 media signal recorded (MEDIA_IMAGE/MEDIA_VIDEO) — and the synthesizer now receives `signalJournal.currentAgreementFloor()` so lessons immediately affect the NEXT media verdict.
- Resolution hook: BOTH live poll loops (Biquote XAU + HivaEx mazaneh) call `resolveWith(closedCandles, instrument)` after every accepted dataset write and persist on change — outcomes land as candles flow, exactly "day by day better".
- New panel in the تحلیل tab: «یادگیری و ارتقای خودکار (دفتر سیگنال‌ها)» with a refresh button rendering stats/lessons/floor changes + the not-calibrated label.

### 29.5 Verification

- Two JVM harnesses, **63/63 green total**: `scripts/build_media_signal.sh` → 38/38 (media layer incl. the new raised-floor aggregation test) and `scripts/build_self_improvement.sh` → 25/25 (journal validation/dedupe, TP/SL/ambiguous/expiry/no-look-ahead resolution, codec round-trips incl. malformed-row tolerance, manager instrument filter, stats, all four lesson rules, floor escalation 0.5→0.67→0.75, Persian-digit rendering with zero ASCII digits in report lines).
- Two real defects caught during testing: lesson strings embedded ASCII digits (now Persian) and an inverted test expectation (a decided SL group has winRate 0.0, not null — null only when no decided outcomes exist).

### 29.6 Next steps

1. Next SDK-capable session: Room-backed `SignalJournalStore` (same interface, entities/DAO per decision C) + full Gradle suite + APK (filename + SHA-256 only).
2. Decision D deeper wiring: HistoricalReplayEngine backtests of the named media strategies on stored candles → offline calibration → versioned weight config (decision 3 completion).
3. Decision B (user keys) unchanged: critic task + envelope v2 after the first probe; per-provider lesson stats become per-provider weight adjustments.

---

## 30. Cross-assistant handoff guide + install-link CI — 2026-12-29

### 30.1 Why this section exists (user instruction)

- User (Persian): «بنظرت میشه وقت هایی که محدودیت تو فعال میشه بقیه پروژه رو ببرم پیش چت جی پی تی ادامش بدم و وقتی محدودیتت تموم شد برگردن پیشت و از ادامه اون کارارو جلو ببری؟» — the user will hand the repo to ChatGPT (or any other assistant) when the Z.ai session hits limits, then bring it back. Answer: YES — this repository + this document is the handoff contract. Any capable assistant can continue from the "Next steps" of the newest section after reading the whole document.
- User also asked for a direct install link NOW («یه لینک نصب مستقیم الان برام بساز») — satisfied via CI releases (30.3), NOT by bypassing verification.

### 30.2 The non-negotiable contract (any assistant, human or AI, must preserve)

1. READ-ONLY HARD BOUNDARY: PADRA is an educational/analysis product. NEVER call `/ws/{n}/trading/`, never add order execution, account access, or any trading socket (§1).
2. Decision 3: no user-facing 0–100 confidence scores until calibration D completes; learning stats always carry the not-calibrated label (§29.3).
3. Media/visual AI models never supply prices — votes/observations only; prices come from the deterministic synthesizer (§28.3).
4. PR #7 stays an open DRAFT — never merge without the user's explicit instruction.
5. Every signal block keeps the Persian disclaimer (§28.4).
6. Real status reporting only: never claim a test/build/feature is green without running it.

### 30.3 Working environment map (what the next assistant needs)

- Repo: `ali321heydari-jpg/Goldai-`, working branch `feature/live-readonly-xau-chart`, PR #7 = draft of this branch into main.
- This document (`docs/PADRA_LIVE_CHARTS_CANDLES_ANALYSIS_HANDOFF.md`, §1→§30) is the single source of truth; read the newest sections FIRST, then the rest.
- Pure logic lives in `app/src/main/java/com/goldai/analyst/{analysis,market,media,signal}/` and is verified WITHOUT an Android SDK via the committed JVM harnesses `scripts/build_media_signal.sh` + `scripts/build_self_improvement.sh` (run `bash scripts/build_media_signal.sh` from the repo root; first run auto-downloads the eight tool jars from Maven Central into `build/jvm-jars`, or point `PADRA_JVM_JARS` at a pre-provisioned dir). Current state: **63/63 green** (38 media + 25 learning) re-verified in-repo before this push.
- Full Android build (unit tests + debug APK) runs on GitHub Actions: `.github/workflows/android.yml` — node backend tests → `gradle testDebugUnitTest` → `assembleDebug` → artifact + public Release `apk-<run_number>` with `PADRA-debug.apk` + `PADRA-debug.apk.sha256`.
- Direct install link pattern (repo is public): `https://github.com/ali321heydari-jpg/Goldai-/releases/latest/download/PADRA-debug.apk` (always points at the newest green build); per-build links: `https://github.com/ali321heydari-jpg/Goldai-/releases/download/apk-<run_number>/PADRA-debug.apk`. Releases publish ONLY from this feature branch (or manual dispatch), never from other branches/PRs.
- A local Android-SDK session (JDK 17, compileSdk 35, Gradle 8.9) is needed only for: Room-backed store implementation (decision C upgrade), emulator/UITest runs, release signing.

### 30.4 Handoff protocol (leaving AND returning)

1. Before handing over: commit+push everything to the feature branch, update this document with a new dated section describing exactly what was done and what remains (precedent: §25→§30 each end with Next steps).
2. The other assistant MUST: read this document fully, keep the contract in 30.2, keep commits on `feature/live-readonly-xau-chart`, keep the JVM harnesses green before pushing, and append its own dated section documenting its changes (numbered sequentially, e.g. §31).
3. On returning to Z.ai: pull the branch, diff the new handoff sections against what actually landed in code (trust but verify), re-run both harness scripts, and continue from the newest "Next steps".

### 30.5 Current status snapshot (what "our AI" can do TODAY, per the user's three questions)

- Analysis engine: DONE at the logic level and test-covered — offline indicator engine + market structure + regime classification + consensus (§23) with BUY/SELL/WAIT verdicts incl. estimated SL/TP1/TP2; media path (photo AND video frames) emits the same signal block (§28); live candle feeds (Biquote XAU + HivaEx mazaneh) drive both analysis and outcome resolution.
- Self-improvement loop v1: LIVE — signal journal records every live/media signal, outcomes resolve as candles close (SL wins ambiguous touches, 72h horizon, no look-ahead), the lesson engine flags weak strategies/providers in Persian and raises the global agreement floor 0.5→0.67→0.75 so weak history demands stronger agreement before the next verdict (§29).
- Not yet: Room store upgrade (SharedPreferences JSON works today), critic v2 + versioned weights (needs user gateway keys + calibration), calibrated scores (decision 3 gate).
- APK: GitHub Actions publishes the debug APK per green run of this branch (30.3); first run was triggered by the same commit that added this section.

---

## 31. SDK session achieved — historical CI failure root-caused and FIXED, first verified APK — 2026-12-29

### 31.1 Trigger (user instruction)

- User asked for a direct install link NOW («یه لینک نصب مستقیم الان برام بساز و بفرست»). While wiring the release step (§30.3) it surfaced that the `Build Android APK` workflow had NEVER succeeded — every run failed at `testDebugUnitTest`. The user's demand became the excuse to finally stand up a real Android SDK session inside the sandbox and root-cause it.

### 31.2 Root cause of ALL historical CI failures — two MainActivity compile bugs

Reproduced locally with a real SDK; Kotlin failed in `:app:compileDebugKotlin`:

1. `MainActivity.kt:861` — `v.provider.toProviderMode()` with an unresolved receiver: `AiConsensusSignal.votes` elements are `AiProviderVoteView` whose `provider` is ALREADY `AiProviderMode`; `toProviderMode()` is an extension on `AiProvider` only. Fix: call `AiSignalIntegrator.providerLabel(v.provider)` directly. (Line 1521 was correct because `acceptedProviders` IS `List<AiProvider>`.)
2. `MainActivity.kt:915` — `ImagePayloadPreparer.encodeToFit { quality -> ... }`: trailing-lambda syntax binds to the LAST parameter, but the last parameter is `qualities: List<Int>` while the function type `encoder` is FIRST. Fix: `encodeToFit(encoder = { quality -> ... })`.

Both bugs were invisible in the JVM harnesses (they only compile the pure layers) and invisible to CI (log access needs admin). Lesson: ANY change to MainActivity must be compile-verified in an SDK session before push — see 31.3.

### 31.3 Re-provisionable SDK session recipe (sandbox recycle-proof)

1. `curl -fsSL -o cmdline-tools.zip https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip` and `curl -fsSL -o gradle-8.9-bin.zip https://services.gradle.org/distributions/gradle-8.9-bin.zip` (both worked in-sandbox, ~280 MB total).
2. Unzip cmdline-tools to `<tools>/android-sdk/cmdline-tools/latest`; `yes | sdkmanager --licenses`; `sdkmanager "platforms;android-35" "build-tools;35.0.0" "platform-tools"` (AGP auto-installed `build-tools;34.0.0` itself). ~460 MB.
3. Unzip Gradle 8.9 (CI parity — AGP 8.7.3 minimum).
4. `echo "sdk.dir=<abs path>/android-sdk" > local.properties` (gitignored) or export `ANDROID_HOME`.
5. Run `/path/gradle-8.9/bin/gradle --no-daemon testDebugUnitTest assembleDebug --console=plain`. Sandbox JDK 21 works (CI uses Temurin 17).

### 31.4 Verification (first fully verified APK of this feature line)

- `testDebugUnitTest` **BUILD SUCCESSFUL** (full Android unit suite, 22 tasks) and `assembleDebug` **BUILD SUCCESSFUL** (35 tasks).
- Artifact: `app-debug.apk`, 16,836,414 bytes, **SHA-256 `978e5cae742137a0bbb8727f833d1b7b4f4771cc435ea60085dcb14dd8eb0320`** (applicationId com.goldai.analyst.test, versionName 0.1.1-test, debug-signed). Session copy kept as `PADRA-debug-0.1.1-test.apk`.
- CI confirmation: with the compile fix commit `bdc9d8f` the workflow went GREEN for the first time ever — push run **#647** and PR run **#648** both `success`; Release `apk-647` published. Released APK SHA-256 `8b1515cc187e5b1b81ec86f1b650aa989b2600b183accc45b5c59a90442fadf2` (differs from the local build by debug-signing/zip metadata only; identical byte size; the release's own `.sha256` asset matches its APK).
- Known-harmless warnings only (Compose `Divider` deprecations, actions Node 20 notices).

### 31.5 Install link (user request honored — with honest caveats)

- CI on this branch now publishes a public GitHub Release per green run (tag `apk-<run_number>`, asset `PADRA-debug.apk` + `.sha256`); stable direct link: `https://github.com/ali321heydari-jpg/Goldai-/releases/latest/download/PADRA-debug.apk`.
- Caveats stated to the user: DEBUG build (install via «منابع ناشناس»), educational read-only product, no trading of any kind, learning stats carry the not-calibrated label (§29.3). This supersedes the old filename+SHA-256-only policy: the user explicitly requested the link and the build is now compile+test verified end to end.
- The commit that fixes the two compile bugs is what makes CI green for the FIRST time; run 646 (pre-fix) is the historical proof of the failure.

### 31.6 Next steps

1. Room-backed `SignalJournalStore` (decision C) is now implementable IN-sandbox (SDK + ksp available) — no longer needs a future "SDK-capable session".
2. Release signing + versioned versionName bumps when the user asks for a stable install line.
3. Decision D calibration: HistoricalReplayEngine backtests of media strategies on stored candles → offline versioned weights (decision 3 completion).

---

## 32. Decision C COMPLETE — Room-backed signal journal + the "why my keys?" answer — 2026-12-29

### 32.1 User question (archived verbatim) and the clear answer

- User (Persian): «یعنی چی بخش تحلیل هوشمند به کلید من نیاز داره واضح بگو؟ ادامه بده» — asked for a CLEAR explanation of why smart analysis needs the user's keys, then continue.
- Answer (now also a permanent repo doc, 32.2): the "smart" part runs vision/LLM models hosted by OpenAI/Google — paid APIs. Architecture keeps ALL paid keys as Cloudflare Worker SECRETS in the USER'S OWN account; the app holds only device-local connection settings (gateway URL, identity URL, device key); models return votes/observations, never prices; synthesis/SL/TP/lessons stay deterministic and local. WITHOUT keys (all working today): live feeds (Biquote/HivaEx), offline deterministic indicator/structure/regime analysis, journal + learning on whatever gets recorded. WITH keys: multi-model consensus + smart photo/video analysis → the full BUY/SELL/WAIT signal blocks with SL/TP. Gateway currently REQUIRES BOTH `OPENAI_API_KEY` and `GEMINI_API_KEY` (worker returns 503 `provider_credentials_missing` otherwise); defaults are the cheap `gpt-4o-mini` / `gemini-2.0-flash`.
- New committed guide: `docs/PADRA_GATEWAY_SETUP_FA.md` — Persian step-by-step (workers, secrets, vars, device key, in-app «تنظیمات اتصال», cost transparency, security boundaries).

### 32.2 Decision C executed — Room replaces JSON-only persistence

- Gradle: KSP `2.0.21-1.0.28` (matches Kotlin 2.0.21), Room 2.6.1 (runtime/ktx/compiler-ksp), Robolectric 4.14.1 + androidx.test:core 1.6.1 for REAL JVM database tests; `unitTests.isIncludeAndroidResources = true`.
- New `signal/SignalJournalRoom.kt`: `SignalJournalEntryEntity` (TEXT columns for enums; JSON TEXT columns for string lists — boring, debuggable schema), `SignalJournalDao` (insert IGNORE / byId / allOrdered / update / clearAll / count with indices on instrument/status/createdAtMillis), `PadraSignalJournalDatabase` v1, and `RoomSignalJournalStore : SignalJournalStore` — the SAME port the pure layer already used; mappers are total functions with tolerant enum fallbacks.
- MainActivity wiring (§29.4 upgraded): Room store primary; ONE-TIME import of the legacy prefs JSON snapshot when the DB is empty; the JSON copy in prefs is kept updated as a portable export/backup; `runCatching` fallback to the in-memory store keeps the app functional if Room ever fails to open.
- Tests: `SignalJournalRoomStoreTest` — 8 REAL database tests via Robolectric (append/dedupe, full-field round-trip incl. Persian strings, ordering, update semantics, unknown-id update rejection, reopen-durability across store instances, manager record→resolveWith→RESOLVED_TP1 integration, codec JSON import, empty-store agreement floor 0.5).

### 32.3 Verification + environment notes

- `testDebugUnitTest` **BUILD SUCCESSFUL — 380/380 tests green** (372 existing + 8 new Room/Robolectric) and `assembleDebug` **BUILD SUCCESSFUL**; APK 17,000,992 bytes (app-debug.apk).
- Sandbox env fixes (recycle-proof recipe additions to §31.3): the sandbox JRE has NO jlink/javac — Room's generated Java sources now need a FULL JDK; downloaded Temurin JDK 17 to `<tools>/jdk-17.0.21.1+2` and set `JAVA_HOME` per invocation (NEVER commit org.gradle.java.home). repo.maven.apache.org 429-limits this IP and Gradle does NOT fail over on 429 — `settings.gradle.kts` now lists Google's official Central mirror BEFORE mavenCentral (same artifacts; helps CI too), and Robolectric's runtime fetcher is steered to the same mirror via `robolectric.dependency.repo.url` in testOptions.

### 32.4 Next steps

1. Decision D: HistoricalReplayEngine backtests of the named media strategies on stored candles → offline versioned weight config (completes decision 3; the journal Room DB is now the data source).
2. Critic v2 + per-provider weights (decision 2) — blocked ONLY on the user's gateway keys (§32.1 guide above).
3. Release signing + versionName bump when the user wants a stable install line.

## 33. Follow-up implementation checkpoint — 2026-12-29

Branch: `feature/padra-auto-refresh-chart-signal` (created from the previously reviewed head `e0d7143115212583ca6d2d5a929a38b9d43afae2`).

- HivaEx startup now accepts either a saved access token or a saved refresh token as a reason to start session restoration. If the access token is missing after an app restart, the app calls the existing HivaEx refresh-token endpoint once and stores the rotated pair before starting the existing read-only candle polling loop.
- The existing HivaEx adapter, GET-only market-data endpoint, token-authenticated read-only behavior, and polling loop are preserved. No HivaEx integration is removed or replaced. A valid refresh token is still required; no login bypass is introduced.
- The live XAU/USD and live HivaEx mazaneh chart views now show an overlay from the existing local offline analysis result when that result is available and passes freshness/quality checks: descriptive direction, rule-strength context, and approximate support/resistance. If the local engine cannot produce a current result, the overlay says it is waiting for sufficient fresh data.
- The local analysis and signal-report pipeline already recalculates from selected validated candle data. This change surfaces its current output on the live chart; it does not claim that the external three-provider AI runs automatically.
- Cloud image analysis still depends on the separately deployed authenticated gateway and configured provider credentials. A no-cost on-device vision model is not yet integrated; do not describe cloud image analysis as available until the gateway is configured and end-to-end tested.
- CI must verify this branch before build/test success is claimed. No live-device or live-provider end-to-end verification is claimed by this checkpoint.


## 34. Secondary live chart consistency — 2026-12-29

- The second live HivaEx mazaneh chart panel uses the same `LiveSignalChart` component as the primary chart.
- A review found that reusing the primary dashboard's `offlineAnalysis` could show XAU/USD analysis over mazaneh candles whenever the primary market selection was XAU/USD. This mismatch is corrected: the secondary panel now computes `mazanehOfflineAnalysis` directly from `liveMazanehCandles`, using the selected analysis timeframe and the same freshness gate.
- The primary chart continues to use `offlineAnalysis` from its selected market. The secondary chart's analysis is now instrument-consistent and remains local/descriptive, not an external-AI verdict or an execution signal.
- CI verification is pending for the instrument-consistency fix; no live-device or live-provider end-to-end verification is claimed.
