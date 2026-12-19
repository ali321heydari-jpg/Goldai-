# Padra Gold AI Analyst — Product & Engineering Roadmap

## Product objective
Build a trustworthy, Persian-first gold-market research and education platform, Android first and web next. "World-class" is a quality target, not a performance or commercial guarantee. The product must earn trust through transparent data provenance, reproducible analysis, measurable validation, accessibility, privacy, and reliability.

## Product principles
- Never fabricate prices, candles, news, indicator values, or detected chart structures.
- Every market value carries instrument, unit, provider, timestamp, and freshness.
- Distinguish live, delayed, stale, unavailable, and demo states in the UI.
- Separate observations, interpretations, uncertainty, and educational scenarios.
- Do not automate trades or orders. No guaranteed returns or personalized real-money trade instructions.
- Protect provider/API secrets on a backend; never embed them in the APK or public repository.
- User media is private by default; disclose processing, retention, and deletion behavior before upload.
- Monetization must not compromise analytical integrity or conceal data limitations.

## Target feature set

### A. Brand and product experience
- Approved black-and-gold identity with crowned lion and Padra P monogram.
- Launcher icon, splash screen, dashboard identity, about page, and coherent iconography.
- Persian RTL throughout; accessible contrast, scalable typography, responsive layouts.
- Clear navigation: Dashboard, Charts, Analysis, Media Lab, Learning, Journal/Replay, Settings.
- First-run onboarding and transparent data/source status.

### B. Markets and data infrastructure
- Iranian 18k gold, melted-gold quote (mazaneh), XAU/USD, and USD/IRR reference.
- Provider adapters, server-side credentials, retries, rate limits, caching, health checks.
- Validate timestamps, units, outliers, stale feeds, and provider disagreement.
- Historical OHLCV where genuinely available; do not synthesize missing candles.
- Every chart displays provenance and freshness; demo data is visually unmistakable.

### C. Charting workspace
- Candlesticks and volume, pan/zoom, crosshair, selected-range inspection.
- 1m, 5m, 15m, 30m, 1h, 2h, and daily only where source history supports each interval.
- EMA20/50, RSI14, ATR14, VWAP and volume/range profile when source data supports them.
- Correct indicator implementations with unit tests and reference fixtures.

### D. Evidence-based analysis engine
- Multi-timeframe trend and market-structure observations.
- Candidate swing highs/lows, support/resistance, BOS/CHoCH, liquidity areas, supply/demand, order blocks, FVG/IFVG, breakouts, retests, and pullbacks.
- Every detection reports timeframe, algorithm/version, evidence, confidence/quality, and invalidation conditions.
- Multi-factor context: XAU/USD, FX, rates, macro events, news, and Iranian fair-value estimate.
- Fair-value calculation documents units, purity/conversion assumptions, FX source, premium/discount, and uncertainty.
- Scenario output includes bullish/bearish/neutral alternatives, supporting and contradicting evidence, confirmation conditions, invalidation, missing inputs, and uncertainty.
- No single opaque score presented as certainty. Keep rule-based evidence inspectable and versioned.

### E. Media Lab
- Select multiple screenshots and videos; preserve source and timestamps.
- Extract timestamped frames, de-duplicate, retain temporal order, and group by timeframe.
- OCR only reports values that pass legibility/confidence checks; unreadable values remain unknown.
- Vision analysis identifies chart elements with evidence and uncertainty; never infer invisible prices.
- Show previews, processing status, file errors, privacy/retention policy, and delete controls.
- Audio transcription is a separate capability and must not be implied until implemented and tested.

### F. Learning, replay, and evaluation
- Persian learning modules for technical concepts and risk literacy.
- Demo-only journal, historical replay, and backtesting with spread, fees, slippage, and survivorship/look-ahead controls.
- Out-of-sample and walk-forward evaluation; benchmark against simple baselines.
- Track precision/recall for pattern detection, calibration, latency, crashes, and data quality.
- Version every model/rule set; controlled releases and rollback. No unbounded self-modification.

### G. Assistant and platform
- Persian text assistant first; voice assistant later.
- Optional Android screen sharing must be opt-in and view-only.
- Responsive web application after Android core stabilizes.
- Accessibility, localization, crash reporting with privacy safeguards, and support/feedback.

### H. Subscription and commercial readiness (deferred)
- Add subscription purchase only after core product acceptance tests pass.
- Design entitlement service, plans, restore purchases, cancellation, receipts, and feature gating.
- Use Google Play Billing for Android distribution where applicable and a compliant web payment provider for web.
- Publish transparent pricing, terms, privacy policy, refund/cancellation information, and support contact.
- Never paywall source attribution, data freshness warnings, uncertainty, or safety-critical disclosures.
- No subscription UI or live payment flow in the current development phase.

## Delivery gates and acceptance criteria

### Gate 1 — Brand and stable Android foundation
- Correct app identity and approved artwork in launcher and in-app surfaces.
- No misleading analysis action; all unfinished features have honest states.
- Build succeeds; install and smoke tests pass on a real Android device.

### Gate 2 — Reliable market data
- At least one validated source per supported instrument.
- Unit/timezone/provider tests; stale and missing data states verified.
- Historical chart data is real OHLCV, not a generated line disguised as a market chart.

### Gate 3 — Charting and indicators
- Indicator unit tests against independent reference calculations.
- Timeframe aggregation verified from source candles.
- Chart interactions and empty/error/loading states tested.

### Gate 4 — Analysis engine
- Rule specifications and test fixtures for each market-structure feature.
- No pattern emitted without sufficient input.
- Every result traceable to evidence and algorithm version.
- Evaluation report includes false positives and limitations.

### Gate 5 — Media analysis
- OCR/vision evaluated on representative chart screenshots and videos.
- Timestamp and timeframe alignment verified.
- Low-confidence readings explicitly withheld.
- Privacy and failure states tested.

### Gate 6 — Release quality
- Automated unit/UI tests, accessibility checks, security review, crash-free beta, and documented limitations.
- Play Store metadata, privacy disclosures, support, and release signing prepared.

### Gate 7 — Subscription
- Only after Gates 1–6 are accepted; test purchases, restore, cancellation, entitlement expiry, and server-side validation before launch.

## Current implementation reality (baseline)
- Persian RTL Compose shell, demo dashboard, demo indicator calculations, timeframe selector, gallery image/video selection, image preview, and extraction of up to six sample video frames.
- Current analysis is a simple rule demonstration over synthetic closes, not an AI engine.
- No validated live feed, real OHLCV chart, news pipeline, fair-value engine, automated structure detection, semantic image/video analysis, speech-to-text, voice assistant, web client, or subscription flow is complete.
- The crowned-lion/P launcher artwork is not yet integrated into Android resources.


## Strategic requirements added (2026-12-19)
- Internationalization is foundational: Persian first, future language packs (for example English, Arabic, Turkish, German) with RTL/LTR, locale-aware formatting, and language-independent market settings.
- A separate companion chart indicator is planned for concise chart-native markers/alerts. The app provides the detailed explanation and learning context. Both must share versioned analysis definitions through a documented contract and pass synchronization/data/timeframe tests before parity is claimed.
- A comprehensive multilingual learning centre is planned for a later phase, from beginner to advanced, linked to concepts in analysis reports. It is not a current priority.
- Analytical quality outranks signal frequency. Use reproducible and out-of-sample validation, independent fixtures, calibration, false-positive reporting, realistic simulated costs, immutable analysis history, and abstention when data/evidence is inadequate. No flawless-signal claims.
