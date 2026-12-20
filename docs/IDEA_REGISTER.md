# PADRA / Gold AI Analyst — Complete Idea Register

> Purpose: canonical register for product, analysis, engineering, UX, business and ecosystem ideas from both the user and the assistant. This is a backlog and strategy record, not proof of implementation.
>
> Updated: 2026-12-21
> Repository: https://github.com/ali321heydari-jpg/Goldai-
> Rule: every item carries a status. Brainstormed ideas do not silently become release requirements. Gold AI Analyst remains the only active product until its first release is complete.

## 1. User-confirmed product principles

### 1.1 Directional output must remain visible
- **Status:** USER-CONFIRMED REQUIREMENT (2026-12-21).
- Every valid, sufficiently populated analysis must display an explicit directional label: **BUY** or **SELL**. The confidence/quality score supplements the direction; it must never replace it.
- Separate two concepts:
  1. **Directional bias:** BUY or SELL, including weak/medium/strong evidence strength.
  2. **Setup/entry readiness:** READY FOR REVIEW, WAIT FOR TRIGGER, or BLOCKED BY INVALID DATA.
- A low-quality setup must not erase the directional bias. It can lower the score, show conflicting evidence, and mark the setup as not ready.
- WAIT is a readiness state, not a substitute for BUY/SELL when a valid directional assessment exists.
- If the core input itself is invalid or absent, the system must not fabricate a direction; it must state that a valid analysis cannot be produced and identify the missing input.
- The score is not a win probability unless calibrated and independently validated. Show factor contributions, contradictions and sample size.

### 1.2 No repeated screenshot burden / no opportunity-destroying gate
- **Status:** USER-CONFIRMED REQUIREMENT (2026-12-21).
- The core workflow must not depend on the user repeatedly taking and uploading chart screenshots.
- Primary path: validated market-data feed + local analysis engine + automatic refresh/event-driven updates. A screenshot is an optional supplementary input, not a prerequisite for each new analysis.
- The No-Trade / Setup Validity Gate must not suppress BUY/SELL directional analysis merely because an entry trigger has not yet occurred or a secondary evidence source is missing.
- The gate controls **setup readiness and alert quality**, not whether the engine can report its current directional bias.
- Use graceful degradation: missing news, volume profile, one secondary timeframe or a noncritical provider should reduce evidence coverage/score and add a warning, not automatically block the whole report.
- Hard-block only when core integrity is compromised (e.g. invalid OHLC, impossible/future timestamps, symbol/unit mismatch, corrupted ordering, or no usable price history).
- A stale cached dataset may show a clearly marked **last-known** directional assessment with its as-of time, but must never be represented as a fresh/current assessment.
- Automatic refresh must update the report without requiring the user to reopen the picker or re-upload media. Alerts should be deduplicated and tied to the exact data timestamp and rule version.
- Never lower quality thresholds solely to increase signal count. Evaluate missed opportunities and false alerts together.

### 1.3 First release boundaries
- **Status:** USER-CONFIRMED / EXISTING PRODUCT CONSTRAINT.
- Android-first, Persian RTL, no-cost/local-first where feasible.
- No automatic order execution or broker click automation.
- No paid recurring provider, subscription service or production credential without explicit approval.
- The app must distinguish live, delayed, stale, historical, demo and unavailable data.
- The assistant performs research, code changes and tests autonomously when connected tools allow; request the user's help only for a genuinely necessary device, account, permission or business decision.

## 2. Gold AI Analyst — analysis and signal intelligence ideas

### Existing assistant-proposed ideas (brainstorm; sequence after core data path)
1. **No-Trade / Setup Validity Gate** — separate directional bias from entry readiness; gate only the setup, not the directional report.
2. **Explainable Signal Quality Score** — factor-level score from multi-timeframe alignment, EMA/RSI/ATR, structure, volume/profile, fair value and data integrity; no uncalibrated win-probability claims.
3. **Market Regime Classifier** — trend, range, high volatility and transition/uncertain regimes, with evidence and regime-specific evaluation.
4. **Signal Replay and Evaluation Lab** — chronological replay, immutable snapshots, trigger/invalidation/outcome tracking, false alerts, missed setups, expectancy and drawdown under realistic simulated costs.
5. **Iran Gold Fair-Value and Divergence Monitor** — compare domestic gold with XAU/USD and USD/IRR; disclose units, conversion, premium/discount, timestamp, source, formula version and uncertainty.
6. **News and Event Context Filter** — verified source, publication/event times, relevance and developing/confirmed status; no unsupported causal claims.
7. **Candle Integrity and Session Awareness** — open/closed state, timezone, session calendar, missing intervals, provider outage and stale-feed handling.
8. **Signal Audit Card and Analyst Memory** — preserve input snapshot, evidence for/against, assumptions, invalidation, quality, engine version and outcome; prior analyses never override current evidence.
9. **Smart Alert Scheduler** — event-triggered alerts after defined conditions, deduplication, cooldown, explanation and invalidation; no order placement.
10. **Multi-Source Quote Reconciliation** — compare price/timestamp/source quality; expose disagreement and degrade safely rather than blindly averaging.

### Additional assistant-proposed ideas (new register entries)
11. **Continuous Analysis Stream / No-Screenshot Mode**
    - Maintain an automatically refreshed current market state from the selected data feed.
    - Recompute only when a new valid candle/quote or relevant event arrives; do not require manual screenshot uploads.
    - Keep a local cache and show last update, source health and whether the displayed direction is current or last-known.
    - Dependency: a reliable and legally usable feed. No fake live data.

12. **Two-Layer Decision Display**
    - Top line: mandatory BUY/SELL directional bias for valid analyses.
    - Separate status: READY FOR REVIEW / WAIT FOR TRIGGER / LOW QUALITY / STALE / INVALID DATA.
    - This prevents a conservative setup gate from erasing useful directional context.
    - Explicitly label weak directional lean as weak; do not imply it is a validated entry.

13. **Evidence Dependency Graph / Anti-Double-Counting**
    - Group correlated evidence (e.g. EMA trend and some trend indicators) so multiple derivatives of the same price movement do not masquerade as independent confirmations.
    - Display evidence families and their independent contribution.
    - Test with ablation and correlation analysis.

14. **Counter-Evidence / Devil's Advocate Pass**
    - For every BUY/SELL report, automatically search for the strongest evidence against that direction.
    - Display what would invalidate the view and which evidence is missing.
    - It challenges the analysis; it does not veto it merely because one secondary indicator disagrees.

15. **Confidence Calibration Centre**
    - Track calibration by instrument, timeframe, regime, horizon and engine version.
    - Use Brier score, reliability diagrams, confidence buckets, sample counts and uncertainty intervals where applicable.
    - Keep raw rule strength separate from empirically calibrated probability.
    - Do not expose probability language until the relevant holdout sample supports it.

16. **Data Source Health Monitor**
    - Track latency, missing candles, schema changes, outliers, timestamp drift, source outages and source-to-source divergence.
    - Display provider health separately from market direction.
    - Switch to a declared fallback source only when symbol/unit/time alignment and licensing permit it.

17. **Adaptive Analysis Scheduler**
    - Recompute on new candle close, quote movement thresholds or scheduled macro events rather than continuously wasting resources.
    - Use timeframe-aware cadence and rate limits.
    - Prevent repeated identical alerts and preserve a clear data-as-of timestamp.

18. **Multi-Timeframe Role Separation**
    - Define higher timeframe as context, middle timeframe as structure and lower timeframe as trigger/confirmation.
    - Do not let a lower timeframe silently overwrite a higher-timeframe context; show conflicts explicitly.
    - Make the role mapping configurable and test it across markets.

19. **Visual Evidence Layer**
    - Optional chart overlays for EMA, support/resistance, BOS/CHoCH, FVG, supply/demand and volume profile.
    - Every annotation links to its source candle/range, timeframe, detection rule and invalidation.
    - Avoid decorative drawings that cannot be traced to data.

20. **Market Shock / Anomaly Guard**
    - Detect abnormal spread, price gaps, volatility spikes, source disagreement and scheduled high-impact events.
    - Degrade confidence and explain the anomaly; do not silently suppress the directional context.
    - Distinguish genuine market shock from provider/data corruption.

21. **Walk-Forward Strategy Lab**
    - Separate development, validation and untouched holdout windows chronologically.
    - Include realistic fees, spread, slippage, latency and conservative fill assumptions.
    - Compare with simple baselines; report drawdown, expectancy, sample size and regime breakdown.
    - Prevent look-ahead, survivorship and parameter-selection leakage.

22. **Shadow-Mode Engine Releases**
    - Run candidate rule/model versions alongside the current baseline without changing user-visible production output.
    - Compare predictions on identical snapshots, then promote only after holdout evidence and explicit release approval.
    - Keep rollback and version provenance.

23. **Scenario Tree / What-Would-Change**
    - Show the primary directional case plus the strongest opposite case, trigger conditions and invalidation.
    - Explain what new evidence would change BUY to SELL or SELL to BUY.
    - Keep scenarios conditional and time-bounded.

24. **Local-First Offline Continuity**
    - Preserve recent verified candles and prior analysis snapshots on-device.
    - When offline, show last-known analysis with prominent age/status; do not pretend it is current.
    - Resume synchronization safely and reconcile duplicates after reconnect.

25. **Source and Formula Registry**
    - Maintain versioned source metadata, symbol mapping, unit conventions, conversion formulas, licensing/attribution, update cadence and known limitations.
    - Reject unit mismatch and record every formula/source version in reports.

26. **Analysis Explainability Tutor**
    - Let users tap any evidence item (EMA, RSI, ATR, BOS, FVG, profile, fair-value) to see a concise Persian explanation and how it affected the report.
    - Keep educational content tied to the exact observed data and rule, not generic filler.

27. **User-Controlled Alert Policies**
    - Let users select instruments, timeframes, alert categories, quiet hours and cooldowns.
    - Explain why each alert fired and provide a direct route to the relevant analysis snapshot.
    - Never create artificial urgency or execute orders.

28. **Privacy and Retention Controls**
    - Make image retention, local cache, analysis history and optional cloud processing explicit and controllable.
    - Minimize data collection; never upload media unless the user intentionally requests a real analysis service.
    - Keep API keys and provider credentials server-side.

29. **Release Readiness / Self-Test Screen**
    - A built-in diagnostic that checks app version, data source, timestamps, unit mapping, candle continuity, analysis engine version and recent test status.
    - Show what is operational, degraded, demo-only or unavailable.
    - Never claim a feature is ready because its UI exists.

30. **Performance and Cost Budget**
    - Measure refresh latency, battery/network use, storage, backend/model cost and provider quotas.
    - Prefer deterministic local calculations where they are reliable; use AI for interpretation tasks that materially benefit from it.
    - Require cost/benefit review before paid services.

## 3. PADRA long-term ecosystem ideas

These remain strategic concepts, not parallel active builds:
1. PADRA Gold AI Analyst — first product.
2. PADRA Search — source-grounded web/news/technical/business research.
3. PADRA AI Agent / Personal Agent — permissioned multi-step planning and execution.
4. PADRA Markets — broader market intelligence.
5. PADRA Cybersecurity / Trust Centre — privacy, security and trust services.
6. PADRA Social — community and collaboration.
7. PADRA Academy — multilingual learning and education.
8. PADRA Developers / API — developer tools and integrations.
9. PADRA Workflow Studio — workflow automation.
10. PADRA Business OS — business operations workspace.
11. PADRA Media AI — image, video, audio and document understanding/creation.
12. PADRA Agent Marketplace — discovery/distribution of permissioned agents.
13. PADRA Ventures — venture discovery and company-building.
14. PADRA Knowledge Vault — private, permission-scoped knowledge and memory.
15. PADRA Decision Lab — structured decision analysis and scenario evaluation.
16. PADRA Exchange — possible future exchange layer for data/services/agents.
17. PADRA Identity and shared platform foundations — account, tenant/workspace, entitlement, localization, billing and security foundations.

## 4. Intake template for every future idea

For every new idea, append:
- Date and origin: user-proposed / assistant-proposed / researched.
- Status: brainstorm / user-confirmed requirement / approved / implemented / tested / deferred / rejected.
- Customer problem and target user.
- Value proposition and success metric.
- Dependencies and data requirements.
- Cost, legal, privacy, security and operational risks.
- Validation method, including negative outcomes and failure criteria.
- Release phase and decision gate.

## 5. Sequencing and release guardrails

- First release of Gold AI Analyst is the only active delivery priority.
- First solve the data path and core analysis lifecycle; do not build speculative platform products now.
- Directional bias and setup readiness are distinct outputs.
- Secondary missing evidence should degrade confidence, not automatically suppress direction.
- Invalid core data must never be converted into a fabricated BUY/SELL.
- No automatic trading, paid services or recurring costs without explicit user approval.
- A successful CI build proves tests/build for that commit; it does not prove live feeds, device compatibility, prediction accuracy or a production-ready release.


## 6. Newly researched integration ideas (2026-12-21)

31. **TradingView-Compatible Chart Renderer (user-requested; researched)**
    - Status: researched proposal; not yet approved as an implementation dependency.
    - Candidate: TradingView Lightweight Charts, locally bundled in a secured Android WebView.
    - PADRA owns data normalization and the OHLCV feed; chart and analysis engine consume the exact same validated candle snapshots.
    - Chart renderer is presentation only. It cannot be the data source of truth.
    - Advanced Charts is a separate access-controlled product requiring approval and a custom datafeed; Widgets are convenient hosted embeds but do not expose PADRA's own raw candle stream for analysis.
    - Success criteria: candle/time parity, symbol/timezone correctness, closed-candle status, responsive zoom/crosshair, accessible loading/error states, and no dependence on screenshot OCR.
    - Risks: WebView lifecycle/performance, offline operation, licensing/attribution, data licensing, Android memory, and chart-to-engine timestamp drift.

32. **End-to-End Vision Integration and Media Contract Reconciliation (assistant-proposed after audit)**
    - Status: implementation gap identified; not yet deployed.
    - Connect the Android media picker to the existing backend route only after secure user authentication, request signing, rate limiting, privacy/retention policy and provider-cost approval.
    - Reconcile Android's mixed image/video case contract (up to 12 assets and 48 frames) with the backend's current single-image request (2 MiB decoded).
    - Add result UI with provider-by-provider success/failure, visible text, observations, source-asset references, uncertainty and limitations.
    - Separate mocked transport tests from authorized live provider smoke tests; never treat mocked responses as model-quality evidence.
    - Ensure image analysis remains supplementary; it must not replace validated OHLCV or produce unverified live-price claims.
    - Success criteria: authorized test image passes Android selection -> secure transport -> backend -> vision providers -> response validation -> result UI, with negative tests for oversized/invalid assets, provider outage, timeout, malformed output and user cancellation.

