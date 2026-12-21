# PADRA — Canonical Project Status & Handoff

Last updated: 2026-12-21 (UTC)

This file is the concise, canonical handoff/status index for ongoing PADRA work. Update it after every meaningful implementation, test, design decision, blocker, or release step. Detailed specifications remain in the linked source documents below. Never describe planned work as implemented.

## 1. Product identity and current focus

- Product: **PADRA — Gold AI Analyst**.
- Android-first, Persian-first (RTL); responsive web is planned.
- Current delivery focus: complete Gold AI Analyst. The wider PADRA ecosystem is strategic scope, not the current implementation target.
- Core purpose: reliable market-data research, charting, evidence-based multi-timeframe analysis, educational explanations, historical evaluation, and alerts.
- Current operational boundary: market-data reading and analysis only. No order placement, trade execution, custody, deposits, withdrawals, or money movement in this product.

## 2. Gold AI Analyst modules

1. **Market data:** Iranian 18k gold, melted-gold mazaneh, XAU/USD, USD/IRR; provider adapters; historical OHLCV; source, unit, timestamps, freshness, and feed-health metadata.
2. **Chart workspace:** independent mazaneh and XAU/USD charts; candlesticks, volume, pan/zoom/crosshair; supported timeframes 1m, 5m, 15m, 30m, 1h, 2h, daily where data exists.
3. **Technical analysis:** EMA20/50, RSI14, ATR14, VWAP where supported, Volume/Range Profile; swing highs/lows, trend, support/resistance, BOS/CHoCH, liquidity, supply/demand, order blocks, FVG/IFVG, breakouts, retests, pullbacks.
4. **Fundamental and fair-value analysis:** XAU/USD, USD/IRR, documented unit/purity conversions, local premium/discount, macro context, uncertainty range.
5. **News context:** sourced and timestamped news/events, relevance, confirmation status, and event time.
6. **Evidence-based analysis engine:** bullish/bearish/neutral scenarios, supporting and contradicting evidence, confirmation/invalidation conditions, uncertainty, missing inputs, and versioned calculations.
7. **Media Lab:** mixed image/video cases (up to 12 assets), per-asset timeframe, timestamped video frames, deduplication, temporal order, legibility checks, privacy and failure states.
8. **AI assistant:** Persian text assistant through a PADRA backend gateway; AI interprets validated evidence and never invents or overwrites raw market data. Voice is later.
9. **Alerts and research desk:** configurable informational alerts, watchlists, layouts, notes, bookmarks, and auditable analysis history.
10. **Learning, journal, replay and backtesting:** Persian education; demo/historical replay; realistic simulated costs; walk-forward and out-of-sample evaluation.
11. **Platform foundation:** Android first, web later; localization; accessibility; secure backend; account and entitlement services only in later phases.

## 3. Wider PADRA ecosystem — strategic, not current build

Future product directions include: unified identity and multi-device sessions; subscription/billing; companion chart indicator; multilingual academy and research room; PADRA Search; Personal AI Agent; cybersecurity/device-safety centre; PADRA Social and creator monetization; PADRA Ventures; Workflow Studio; Business OS; Knowledge Vault; Decision Lab; API/agent marketplace.

Brokerage, exchange, custody, deposits/withdrawals, order execution, and real-money copy trading are separate, regulated future businesses/services. They are not part of Gold AI Analyst and must not be coupled to its analysis permissions.

## 4. Architecture principles

- Domain-first, provider-neutral contracts; ports and adapters.
- Android UI → application use cases → domain contracts.
- Provider/network/database/AI-specific details remain in replaceable adapters.
- Backend mediates AI provider access; no model/API secrets in APK or public repository.
- Every quote/candle carries source and time provenance; distinguish live, delayed, stale, unavailable, and demo.
- Never synthesize missing market candles or present demo data as live.
- Deterministic calculations and detections are inspectable; AI explanations cite evidence.
- Missing, stale, invalid, or conflicting data must fail closed into an explicit unavailable/uncertain state.
- Version schemas, algorithms, models, prompts, and evaluation datasets.
- Keep market analysis isolated from all trading/execution permissions.

## 5. Verified implementation snapshot (2026-12-21)

Implemented in the Android prototype / current feature branch:
- Persian RTL Jetpack Compose application shell and demo dashboard.
- OHLC candlestick rendering for bundled Demo fixture and user-imported historical CSV.
- Independent in-memory historical datasets and side-by-side historical chart panels for mazaneh and XAU/USD.
- Timeframe selection and indicator calculations over the currently displayed candle dataset.
- Mixed image/video gallery selection in one case, previews/frame preparation, and media request/result contracts.
- Media contracts include per-asset timeframe metadata, up to 12 assets, aggregate payload/frame limits, timestamped frame provenance, and unit tests.
- Canonical market contracts define instruments, timeframes, price units, quote validation, and freshness states.
- MarketDatasetRegistry validates dataset metadata, candle validity/order/future timestamps and closed/provisional state; unit tests cover isolation and rejected writes.
- CSV historical metadata/provenance validation and report rebuild workflow are documented in the product/roadmap files.

Not implemented / not verified:
- No verified live feed or automatic refresh.
- No verified direct HivaEx API/WebSocket adapter.
- No production historical OHLCV feed.
- No production news pipeline or fair-value pipeline.
- No complete automated market-structure detector.
- No connected AI media-analysis service or production AI backend.
- No complete live alert system, journal, replay/backtest suite, voice assistant, or web client.
- Current chart renderer is a native Compose Canvas proof of concept, not Lightweight Charts.
- Launcher artwork is still a temporary vector approximation, not the approved final crest.

## 6. HivaEx integration — current blocker and next action

User's requirement: read-only chart data for Iranian mazaneh and international ounce/XAUUSD from HivaEx, display both in PADRA, and use validated data for charting/analysis. No account login, order execution, or money movement is required.

Market hours stated by user: approximately 07:00–24:00. Outside this window, live market activity may be unavailable; this does not prevent inspection of public site structure or historical data.

Research to date did not verify public official HivaEx API/WebSocket documentation. Attempts to open the dashboard/mazaneh pages through the available browser interface were unsuccessful. Do not infer undocumented endpoints, scrape private authenticated endpoints, or claim live integration.

Next investigation when the HivaEx market is open:
1. Inspect public dashboard and chart behavior for both mazaneh and XAU/USD.
2. Identify whether the page exposes documented public historical data, a public feed, or an official supported export.
3. Verify actual payload fields, units, timestamps, candle intervals, closed/open candle behavior, and source identity.
4. Confirm access is authorized and compatible with the site's terms.
5. Implement a provider adapter only after the actual contract is established.
6. Test historical backfill, live updates, reconnects, rate limits, stale-feed behavior, unit conversion, and candle finality.
7. Never label the source live until real received data and timestamps are validated.

## 7. GitHub development record

Repository: https://github.com/ali321heydari-jpg/Goldai-

Known latest reviewed branch: `feature/market-dataset-registry`.

PR #6: https://github.com/ali321heydari-jpg/Goldai-/pull/6
- Title: Add validated market dataset registry.
- Latest reviewed head: `05f1e119b4d797e3f4cee7a835051cefd93b2dd8`.
- PR state at last check: open, draft, not merged, mergeable.
- GitHub Actions run 50703286561 for that head was completed successfully; build job and its listed validation/unit/build/artifact steps passed.
- A successful CI run does not mean live data integration or product completion.
- Do not merge without reviewing the full diff and confirming the intended checks.

Key code areas:
- `app/src/main/java/com/goldai/analyst/analysis/IndicatorEngine.kt`
- `app/src/main/java/com/goldai/analyst/market/MarketDataContracts.kt`
- `app/src/main/java/com/goldai/analyst/market/MarketDatasetRegistry.kt`
- `app/src/main/java/com/goldai/analyst/media/MediaAnalysisContracts.kt`
- `app/src/main/java/com/goldai/analyst/MainActivity.kt`

## 8. Next work queue

Priority order:
1. Continue HivaEx public chart/feed investigation during its stated market hours; establish a verifiable data contract.
2. Keep the provider adapter isolated from domain/UI code.
3. Complete a validated source and historical OHLCV pipeline for mazaneh and XAU/USD.
4. Connect the chart UI to the validated repository and clearly display source/freshness/open-vs-closed candle state.
5. Complete and test indicator/chart behavior on verified candles.
6. Build fair-value and news pipelines with explicit provenance.
7. Complete deterministic structure detection and evidence output.
8. Connect backend AI/media analysis only after stable contracts and privacy controls.
9. Add alerts, journal, replay/backtesting and quality evaluation.
10. Perform end-to-end, accessibility, security, and release testing.

## 9. Change-log format — append after every meaningful work session

For each update record:
- Date/time (UTC)
- Goal and scope
- Files changed (exact paths)
- Summary of code/design changes
- Tests run and exact outcomes (never infer success)
- Commit SHA / branch / PR link
- Remaining blockers and next action

### Change log

- 2026-12-21: Created this canonical project status and handoff document from the current product, architecture, roadmap, and GitHub state. No application source code changed in this documentation step. PR #6 remained open/draft at the time of review; its latest known CI run was successful. HivaEx live integration remained unverified.
