# PADRA Intelligence & Analysis Roadmap

Status: product roadmap / design backlog. This document does not claim that listed features are implemented.
Principles: zero recurring cost by default; offline-first deterministic core; transparent evidence; strict chronological/no-lookahead evaluation; explicit abstention; Persian RTL first; no automatic execution.

## Product north star

PADRA should behave like an auditable market-analysis workstation, not a black-box signal generator. Every displayed conclusion should answer:
- What data was used, from which source, and as of what timestamp?
- Which calculations and structural observations support it?
- What contradicts it or is missing?
- What would invalidate the current interpretation?
- How would this rule have behaved on unseen historical data after realistic costs?

No feature may label a heuristic score as a probability or imply guaranteed performance.

## Previously approved roadmap — retain all items

1. Proprietary PADRA composite indicator with transparent component contributions, conflicts and missing-input handling.
2. Multi-timeframe confluence with strict closed-bar alignment.
3. Market regime classification: trend, range, compression, expansion, transition/uncertain.
4. Liquidity and structure toolkit: confirmed swings, sweep/reclaim candidates, BOS/CHoCH, FVG, supply/demand zones, freshness, touch count and invalidation.
5. Signal-quality / abstention layer: NO SETUP, data quality, evidence conflict, stale-feed and volatility suitability.
6. Explainable scenario journal comparing saved assumptions to later closed candles and categorizing failure causes.
7. Replay lab: walk-forward/out-of-sample, realistic fees/slippage, parameter stability, regime/timeframe breakdown, confidence intervals and benchmarks.
8. Data-integrity monitor for gaps, duplicates, ordering, stale/future data, invalid OHLCV, missing/proxy volume and unit-scale errors.
9. Chart overlays for PADRA state, zones, structure labels and invalidation markers with Persian explanations.
10. Educational alert engine for confirmed closes, zone proximity, structure breaks, volatility expansion and data-quality faults; no auto-execution.
11. Instrument-aware Iranian gold fair-value context from synchronized XAU/USD and USD quotes, with units, timestamps and stale-input warnings.
12. Privacy-first offline journal with export/import.
13. Future proprietary PADRA indicator must share candle/timeframe semantics and deterministic calculations across Android and web.

## New product ideas — proposed additions

### A. Analysis intelligence
14. **Evidence dependency graph:** show which observations are genuinely independent and which are derived from the same price movement. Prevent EMA, MACD-like momentum and price trend from being counted as three independent confirmations.
15. **Scenario tree, not one-way forecast:** represent bullish, bearish and neutral/range paths with explicit triggers, invalidation and observable conditions. Keep the neutral/no-setup path first-class.
16. **Regime-conditioned rule profiles:** use different validated thresholds in trend, range and high-volatility regimes; fall back to conservative defaults when a regime is uncertain. No self-adjustment from a tiny sample.
17. **Volatility-normalized distances:** express zone width, stop-distance research, breakout displacement and excursion in ATR or robust volatility units so comparisons across instruments/timeframes are meaningful.
18. **Breakout quality diagnostics:** quantify close location, candle body/range, relative volume (only if trustworthy), retest depth, follow-through and failed-breakout evidence. Do not equate a wick through a level with a confirmed break.
19. **Zone lifecycle model:** track zone creation, freshness, touches, penetration, reaction quality, invalidation and merge/overlap. Distinguish algorithmic approximations from manually verified levels.
20. **Price-action event library:** detect and label compression, expansion, rejection, reclaim, gap, range sweep and failed continuation as timestamped events, with reproducible definitions.
21. **Cross-market context panel:** optionally compare gold with USD strength, rates or other relevant series only when the user imports or a verified free source supplies synchronized data. Missing series means “not available,” never fabricated correlation.
22. **Fair-value deviation monitor:** show premium/discount against a documented domestic fair-value formula, sensitivity to FX/XAUUSD changes, and contribution breakdown; do not hide fees, purity assumptions or market basis.

### B. Validation and research
23. **Blind forecast protocol:** freeze a timestamped input snapshot and PADRA output before exposing subsequent bars; later score directional accuracy, calibration, abstention and scenario outcomes.
24. **Calibration and reliability report:** only after sufficient independent out-of-sample samples, compare stated confidence bands with observed frequencies. Until then show rule strength only.
25. **Robustness stress suite:** test missing candles, delayed quotes, outliers, spread widening, gaps, low-volume sessions, timezone changes and provider outages.
26. **Parameter sensitivity surface:** show whether small parameter changes radically alter outcomes; unstable strategies are flagged rather than optimized to a peak.
27. **Multiple-testing guard:** record every parameter/strategy experiment and use untouched holdout periods to reduce selection bias and overfitting.
28. **Benchmark tournament:** compare each candidate rule with simple baselines (buy-and-hold where appropriate, moving-average baseline, random-entry control and no-trade baseline) using the same data and costs.
29. **Trade-path diagnostics:** measure maximum adverse/favourable excursion, time-to-invalidation, time-in-zone, gap risk and intrabar ambiguity under conservative assumptions.
30. **Dataset fingerprint and reproducibility:** record file hash, source, instrument mapping, timezone, timeframe, missing-bar policy, fee model and engine version for every replay.
31. **Strategy retirement rules:** automatically flag degraded, regime-dependent or statistically inconclusive rules; never silently promote a new rule to production.

### C. User experience and workflow
32. **PADRA Confidence Map:** a chart heatmap of confluence, disagreement, missing data and no-setup regions; visual intensity is not a win probability.
33. **Analysis timeline / replay scrubber:** move through closed candles and see exactly what PADRA knew at each historical point, with later information hidden.
34. **Why not? explainer:** explain why the engine abstained (unfinished candle, conflicting timeframes, weak structure, stale quote, missing volume, poor reward/risk geometry).
35. **What changed? diff:** compare two analysis snapshots and identify which candle, indicator, zone or external quote changed the interpretation.
36. **Voice query and spoken report:** Persian speech-to-text/text-to-speech for asking about an existing report; voice must not bypass evidence or safety gates.
37. **Personalizable workspace:** selectable chart panels, watchlists and alert preferences, while keeping the underlying calculations and defaults versioned.
38. **Learning mode:** explain a detected concept on the actual chart, then let the user test understanding on historical examples without presenting it as a guaranteed trading method.
39. **Session review card:** summarize the day's observed regimes, important levels, data quality and missed/invalidated scenarios without pressuring the user to trade.
40. **Accessibility and low-bandwidth mode:** readable contrast, scalable typography, reduced animation, compact data transfer and graceful offline states.

### D. Data, privacy and platform
41. **Source trust registry:** record provider identity, license/terms review, update cadence, known delays, volume semantics and failure history.
42. **Quote synchronization monitor:** measure timestamp skew between XAU/USD, FX and domestic prices; block fair-value conclusions when skew exceeds a documented threshold.
43. **Import adapters:** CSV/JSON first, with explicit column mapping, decimal separators, timezone selection, duplicate handling and preview before import.
44. **Local encrypted workspace:** optional device-protected storage for journals and imported datasets; export remains user-controlled.
45. **Offline-first update packs:** versioned calculation definitions and app resources can update without requiring always-on cloud analysis.
46. **Shared engine conformance suite:** the Android and future web implementations must pass the same golden test vectors and serialized report contract.
47. **Feature flags and rollback:** experimental analysis stays visibly experimental and can be disabled without corrupting saved reports.
48. **Privacy audit panel:** disclose what stays on device, what leaves the device, retention behavior and which integrations are inactive.

## Delivery sequence

### Phase 0 — stabilize what exists
- Fix and verify the advanced-indicator unit-test compilation issue.
- Recheck ADX Wilder initialization against reference vectors and add report integration tests.
- Ensure all advanced indicators consume exactly the same validated closed-candle prefix as the primary analysis.
- Keep ADX/VWAP/Bollinger/OBV as neutral evidence until validated.

### Phase 1 — trustworthy data foundation
- Candle persistence/import, source metadata, timestamp alignment and quality monitor.
- Volume semantics and instrument/timeframe/session metadata.
- No fake live feed and no paid data source without explicit approval.

### Phase 2 — analysis intelligence
- Regime classifier, multi-timeframe alignment, event library and zone lifecycle.
- Evidence dependency graph, scenario tree and abstention explanations.
- Specify PADRA indicator version 1 before coding it.

### Phase 3 — chart and workflow
- Independent candlestick chart, overlays, Confidence Map, timeline and diff.
- Local journal, import/export, alert preferences and voice report.

### Phase 4 — validation
- Deterministic replay, blind tests, walk-forward and untouched holdout.
- Stress, sensitivity, baseline and calibration reports.
- Promote no rule until its evidence is adequate; preserve NO SETUP as a valid result.

### Phase 5 — optional integrations
- Only after cost, availability, license, privacy and security review: free data sources, AI providers, cloud sync or web deployment. No credentials in the Android app or source control.

## Non-negotiable engineering gates

- Closed candles only for confirmed evidence; provisional values must be visually distinct.
- No look-ahead, repainting, backdated pivots or future data in historical decisions.
- Missing or unreliable volume must disable volume-dependent calculations.
- Timestamp skew blocks synchronized fair-value conclusions.
- Every score has a definition and version; never call an uncalibrated score a probability.
- Costs, slippage, gaps and ambiguous intrabar paths are handled conservatively in replay.
- Every material rule change is versioned and re-evaluated on untouched data.
- The app remains useful offline; no recurring cost is introduced without explicit approval.
- No automatic trade execution.


## 49. Live charts and multi-market connectivity (user-confirmed requirement)

PADRA must eventually connect to live charts and market data beyond Iranian gold. Treat this as a first-class platform capability, while preserving the offline core.

### Market coverage targets
- FX spot and major/minor currency pairs.
- XAU/USD and other precious metals where supported.
- Global commodities and energy contracts.
- Equity indices and, where legally and technically supported, individual equities.
- Digital-asset markets only as an optional market-data category, subject to regional/legal restrictions and age-appropriate product decisions.
- Iranian domestic gold instruments and relevant FX references.

### Connection architecture
- Provider-neutral market-data adapter interface; never bind analysis logic to one broker or chart vendor.
- Separate market-data ingestion from chart rendering, analysis calculations and any broker/execution platform.
- Support streaming updates (WebSocket or equivalent where legitimately available) and polling fallback; document latency and rate limits.
- Normalize symbol aliases, contract specifications, tick size, price precision, currency, session calendar, timezone, trading hours and market status.
- Preserve raw source timestamp, receive timestamp, provider, quote type and sequence/version metadata.
- Handle bid/ask separately from last/mid prices; show spread and quote freshness.
- Distinguish spot, CFD, futures, perpetual and broker-specific synthetic instruments. Never silently treat them as interchangeable.
- Build reconnect, backoff, duplicate/out-of-order detection, gap recovery, heartbeat and stale-feed states.
- Live candles must be explicitly provisional until interval close; only confirmed closed candles enter non-repainting confirmed analysis.
- Provide historical backfill and deterministic candle construction from eligible ticks when terms permit.
- Chart connectors must respect vendor API terms, data redistribution rules, authentication and regional availability. No scraping or credential sharing as a shortcut.
- No provider keys embedded in the Android app; use device-safe auth patterns and a backend only if explicitly approved and affordable.
- First delivery target: user-imported CSV/JSON and local chart data; then a provider-neutral connector prototype using a verified free source if its license and reliability are suitable. Paid feeds require explicit user approval.

### Live chart UX
- Independent PADRA chart with live/provisional badge, source name, last update and connection health.
- Multiple synchronized charts/timeframes and symbol watchlists.
- Crosshair, zoom/pan, drawing tools and saved layouts.
- Overlay PADRA levels/events without changing the source chart.
- Clear stale/offline state; never display frozen data as live.
- Optional external chart integrations only where official APIs and permissions support them.

## 50. Product design, visual identity and ethical engagement (final design phase)

The user wants the visual design to be addressed in the final product-polish phase, after the analysis and data foundations are stable. Do not spend time polishing placeholder screens prematurely.

### Design goals
- Distinctive, premium PADRA identity; restore and use the selected crowned gold lion with P emblem when the original user-provided asset is available.
- Persian RTL first, with clean typography, excellent number formatting and readable financial units.
- Simple progressive disclosure: a beginner sees the key conclusion and explanation; an advanced user can open detailed evidence, indicators and settings.
- Calm, high-contrast charts with restrained gold accents, consistent spacing, clear hierarchy and accessible colors.
- One main analysis summary, then optional expandable sections: trend/regime, levels, structure, indicators, fair value, data quality and scenario conditions.
- Avoid clutter, excessive indicators, dense jargon, needless animations and confusing dashboards.
- Fast onboarding, sample data/demo mode, guided first analysis and contextual help.
- Responsive layout, accessibility, low-bandwidth and graceful offline operation.
- Conduct usability tests with representative users before finalizing the visual system.

### Ethical engagement principles
- Optimize for user trust, comprehension, retention through genuine utility and user-reported satisfaction—not compulsion or addiction.
- Never use fear-of-missing-out prompts, countdown pressure, fake scarcity, manipulative streaks, shame, loss aversion nudges or alerts designed to keep users checking compulsively.
- No claim that users are unsafe or incapable without PADRA; explicitly encourage independent judgment and breaks.
- Alerts are user-configurable, rate-limited, quiet-hour aware and default to low-noise.
- Make notification controls, data export, pause and account deletion discoverable.
- Show uncertainty, missing evidence and NO SETUP as legitimate useful outcomes.
- Do not use fake performance stats, fabricated social proof, guaranteed accuracy claims or selectively hidden losing scenarios.
- Measure comprehension, false-confidence rate, alert fatigue, time-to-understand, accessibility and user control—not session length alone.
- Provide a clear educational-only mode and no automatic trade execution.

## 51. Final visual-design gate
Only after the core Android experience, data-quality states, chart, analysis report, local journal and key flows are stable:
1. Define design tokens and typography.
2. Finalize lion/P brand mark, icon, splash and app-store visual assets.
3. Build a small number of polished core screens rather than a maze of dashboards.
4. Test prototypes with users for comprehension and accessibility.
5. Refine motion and micro-interactions sparingly.
6. Verify performance on modest Android devices and low bandwidth.
7. Apply the same design system to the future web client.

## Additional engineering acceptance criteria
- Live data adapters must be isolated behind contracts and mockable in tests.
- Integration tests cover reconnect, stale data, quote timestamp skew, gaps, duplicates, out-of-order events, rate limiting and session boundaries.
- Market-specific unit/tick/contract metadata must be explicit; no hard-coded assumption that every symbol is a simple spot price.
- The analysis engine must receive normalized, timestamped market snapshots and retain provenance.
- Chart UI must visually distinguish live provisional values, closed bars, delayed feeds and offline cached data.
- Any external market connection is opt-in and must pass cost, license, privacy and security review.
