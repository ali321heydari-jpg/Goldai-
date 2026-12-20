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


## Strategic expansion — global multi-product ecosystem (2026-12-19)

These are approved product directions for architecture and roadmap planning, not claims that the features exist today.

### Phase 0 — Foundations (current)
- Finish stable Android prototype, correct approved brand artwork, media-contract validation, per-asset timeframe selection, and reliable CI.
- Keep provider credentials and future account/payment secrets off-device and out of the public repository.
- Stabilize versioned domain contracts and define backend API boundaries before adding complex UI.

### Phase 1 — Global account and multi-device foundation
- Build backend identity, verified email, unique username, secure password storage, account recovery, optional MFA/passkeys, session/device registry, and revoke-session controls.
- Support concurrent sessions across phone, tablet, and web under configurable security policy.
- Introduce server-side subscription entitlements and role-based access; no client-only premium checks.

### Phase 2 — Market data and first-party charting
- Validate Iranian and international market feeds, normalized instruments, venue/timezone/unit metadata, and real historical OHLCV.
- Build provider-independent charting, drawing tools, indicators, and reliable chart data APIs.
- Keep broker/exchange execution out of this phase.

### Phase 3 — Analysis, replay, and rigorous backtesting
- Complete evidence-based analysis and historical replay/backtesting.
- Add point-in-time data, fees/spread/slippage/funding, anti-look-ahead controls, walk-forward and out-of-sample evaluation, reproducibility, and benchmark comparisons.
- Launch AI evaluation loop: immutable prediction log, outcome scoring, calibration, error diagnosis, candidate experiments, human-reviewed release gates, canary, rollback.
- Demo/paper only until independently validated and legally reviewed.

### Phase 4 — Learning academy and global research room
- Add multilingual beginner-to-advanced education, contextual lessons, moderated research rooms, shared charts, educator tools, reporting, and anti-scam/manipulation safeguards.

### Phase 5 — Subscription and global payment
- Add plans, billing portal, renewals, cancellation, receipts, refunds, tax and currency handling.
- Integrate compliant local and international bank/card providers per jurisdiction.
- Evaluate BTC and USDT subscription payment only after chain-specific custody/settlement security, AML/sanctions, tax, refunds, and legal reviews.
- Add referral codes and subscription credits with proposed 5 percentage-point discount per qualifying referral, capped at 50%, subject to abuse controls and commercial validation.

### Phase 6 — Copy-trading marketplace
- Start with opt-in trader profiles, verified performance, strategy publication, and paper-copy simulation.
- Only after regulatory and operational approval consider real-money copy execution.
- Proposed 10% profit share must be defined on realized net gains, with high-water mark, fee/funding treatment, consent, risk caps, pause/revoke, and auditable statements.

### Phase 7 — Regulated broker/exchange expansion
- Treat brokerage, crypto exchange, conversion, custody, deposits/withdrawals, and commission-based execution as separate regulated businesses and services.
- Complete licensing, KYC/AML, sanctions, custody, cybersecurity, market surveillance, financial controls, consumer protection, and jurisdiction-specific legal review before any customer funds or orders are accepted.
- Start with market data and paper trading; do not imply exchange/broker capabilities until actually licensed, integrated, tested, and operational.

### Product design recommendations
- Offer one unified account and consistent cross-device workspace, with separate permission scopes for analysis, community, billing, and any future trading/exchange service.
- Add a personal "research desk": watchlists, multi-chart layouts, alerts, notes, strategy versions, replay bookmarks, and an auditable journal.
- Create a transparent "AI performance centre" showing sample size, methodology, out-of-sample results, calibration, drawdown, regime breakdown, model version, and known limitations.
- Give users granular privacy controls for profile visibility, copy-trading consent, community activity, and data retention.
- Use modular add-ons and staged launch gates rather than bundling unproven financial services into the first release.


### Mandatory daily AI evaluation cycle
- Schedule a daily pipeline that evaluates all matured forecasts, analysis scenarios, signal-like educational outputs, and strategy versions against subsequent market data.
- Keep an append-only prediction/outcome ledger and reproducible input snapshots. Evaluate direction, calibration, invalidation behavior, and strategy economics separately.
- Generate daily model-quality and strategy-quality reports with baseline comparisons, regime breakdowns, sample sizes, uncertainty, costs, and failure analysis.
- Let research automation propose and test candidate improvements continuously, but never let it silently change production. Require held-out/walk-forward evidence, release approval, staged rollout, and rollback.
- The objective is continuous improvement; never promise that each calendar day will outperform the previous day. When evidence is weak or performance degrades, hold or roll back.


## Strategic expansion — personal agent, search, security, social, and ventures (2026-12-19)

The detailed product specification is in `PADRA_SOCIAL_VENTURES_AGENT_SEARCH.md`. These are approved strategic directions, not implemented features.

- **Padra Personal AI Agent:** permissioned daily task execution, planning, research, document/report creation, reminders, connected productivity tools, and verified action logs. Use plan/preview/authorize/execute/verify; require confirmation for consequential actions and provide revoke/undo controls.
- **Padra Market Opportunity Monitoring:** evidence-based, user-configured informational alerts tied to timestamped evaluation records. Show sample size, horizon, uncertainty, regime scope, data freshness, and counter-evidence. Never invent success probabilities or promise returns; abstain when evidence is inadequate.
- **Padra Cybersecurity & Device Safety:** device-health and security-awareness centre using supported OS APIs and vetted security providers. Clearly distinguish confirmed detections from heuristic advice and unavailable checks. Never claim complete malware detection or guaranteed protection; no covert monitoring or destructive actions without consent.
- **Padra Search:** general web and news search plus business, science, education, software, media, and market research. Cite sources, dates, and publishers; distinguish facts from inference; turn research into saved projects and practical deliverables.
- **Padra Social:** profiles, follow graph, posts, short videos, stories, engagement, reporting, blocking, moderation, appeals, copyright processes, anti-scam/manipulation controls, and clear sponsorship disclosures. Keep advertising separate from editorial ranking and AI analysis.
- **Creator monetization:** consider a transparent share of net attributable ad revenue based on qualified monetizable views. The proposed $1 creator / $2 Padra per illustrative $3 net per 1,000 qualified views is not a guaranteed rate. Define invalid traffic, deductions, tax, reserves, eligibility, disputes, and payout statements.
- **Padra Ventures:** opt-in founder/investor profiles, criteria-based matching, permissioned pitch rooms/data rooms, identity/status verification where required, IP protection, fraud controls, and auditable introductions. Start with networking; defer success fees, securities placement, custody, and transaction execution until jurisdiction-specific legal/licensing approval.
- **Further concepts:** Workflow Studio, Business OS for small businesses, private Knowledge Vault, Decision Lab, vetted API/agent marketplace, and a public Trust Centre.
- **Platform architecture:** unified account with separate service permissions and data boundaries; tenant isolation, consent, audit, retention/export/deletion, and explicit controls for external AI processing of private data.
- **Sequencing:** core market/data/account foundations → low-risk personal agent → cited Search → security-awareness centre → moderated Social pilot → non-transactional Ventures introductions → broader workflow/business tools. Each stage requires measurable user validation, reliability, privacy/security, accessibility, and legal gates.


## 63. Historical dataset semantic metadata and provenance (2026-12-20)

- Added an optional, explicit metadata contract for historical CSV datasets: instrument, timeframe, price unit, volume meaning, timestamp basis, source label, and assertion provenance.
- Price-unit compatibility is validated against the canonical instrument (18k gold / IRR per gram, melted gold / IRR per mithqal, XAU/USD / USD per troy ounce, USD/IRR / IRR per USD).
- Metadata remains optional. Missing semantic metadata is not inferred from generic OHLCV columns.
- User declarations and provider-documentation declarations are both explicitly labelled as not independently verified. Provider documentation is not presented as live verification.
- The historical pipeline rejects supplied metadata that is invalid or conflicts with the pipeline's instrument/timeframe; accepted metadata is attached to the report result and its trust boundary is disclosed in notes.
- Tests cover unit compatibility, blank source, provenance wording, propagation, and mismatch rejection.
- Not yet complete: Android UI entry for these optional declarations, source-document attachment, raw CSV byte hash, provider verification, and timezone conversion/session validation.


## 63. CSV workflow: rebuild reports from retained parsed data
- [x] Retain validated parsed candles in screen state after CSV import.
- [x] Rebuild the historical report when closed-candle confirmation, metadata declarations, selected instrument or timeframe changes; do not require re-importing the same file.
- [x] Derive the declared price unit from the selected instrument to prevent incompatible unit selection in the UI.
- [ ] Add lifecycle/state-transition tests and process-death behavior if parsed-dataset persistence is later introduced.
- [ ] Implement timezone normalization and source-specific volume semantics only with explicit, documented source rules.
