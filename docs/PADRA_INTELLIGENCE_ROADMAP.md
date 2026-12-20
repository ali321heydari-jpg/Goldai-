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


## 52. Expanded price-zone taxonomy and lifecycle (approved 2026-12-20)

PADRA's zone engine should recognize and explain, where the underlying data supports it:
- Horizontal support/resistance, prior day/week highs and lows, session ranges and confirmed swing levels.
- Supply/demand and origin-candle zones, explicitly labeled heuristic unless independently validated.
- Bullish/bearish FVG and imbalance regions, with fill/mitigation progress and invalidation.
- Order-block candidates only when the exact rule is versioned; do not imply institutional order visibility.
- Liquidity-sweep/reclaim candidates, equal highs/lows and clustered extrema, labeled as inferred liquidity rather than observed resting orders.
- Volume Profile POC/VAH/VAL and high/low-volume areas only when volume semantics are documented; OHLCV distribution approximations must be labeled.
- VWAP/anchored VWAP and mean-reversion bands only with a declared anchor/session and valid volume.
- Pivot levels, range boundaries, gaps and breakout/retest zones.

Every zone must carry type, bounds, instrument/timeframe, formation timestamp, source/rule version, confidence/quality description (not win probability), freshness, touches, penetration/mitigation, invalidation and warnings. Zone merge/overlap must preserve source provenance. A wick touch and a close-based invalidation are distinct events. Historical evaluation must never use bars after the as-of timestamp.

## 53. Strategy library and rule governance (approved 2026-12-20)

Build a versioned educational strategy library, not a menu of unverified "signals":
- Trend-following and pullback continuation.
- Breakout, close-confirmation and retest.
- Range rotation and mean reversion.
- Volatility compression/expansion.
- Market-structure shift and swing continuation.
- Multi-timeframe context/trigger combinations.
- Volume/auction context where trustworthy volume or trade-at-price data exists.
- Cross-market/fair-value context where synchronized series are present.

Each strategy definition must specify instrument/timeframe scope, required inputs, entry-condition hypothesis, confirmation timing, invalidation, exit/timeout logic, costs, no-trade conditions, parameter version and known limitations. The app must distinguish an educational pattern observation from a validated strategy. Strategies remain disabled from any live recommendation surface until they pass chronological walk-forward, untouched holdout, cost, regime and parameter-stability tests. No auto-execution.

## 54. Zone lifecycle engine — initial implementation boundary

An initial deterministic lifecycle evaluator now exists in:
- `app/src/main/java/com/goldai/analyst/analysis/ZoneLifecycleEngine.kt`
- `app/src/test/java/com/goldai/analyst/analysis/ZoneLifecycleEngineTest.kt`

It classifies a supplied zone as FRESH, TESTED or INVALIDATED, counts later OHLC overlaps, records first/last touch and uses close-through-boundary invalidation by zone polarity. It excludes the formation candle and earlier bars. It emits an explicit warning that OHLC cannot reveal intrabar event order or actual resting orders. This is a standalone engine and is not yet integrated into reports or chart UI. CI verification is pending.

## 55. Additional PADRA concepts

- **Session and auction map:** session high/low, opening range, overnight range and session transitions with explicit exchange calendar/timezone.
- **Zone confluence matrix:** show overlapping independent zone types and shared data dependencies without double-counting correlated evidence.
- **Multi-resolution zone projection:** project higher-timeframe zones onto lower-timeframe charts while preserving the original timeframe and formation time.
- **Pattern grammar:** versioned event sequences (compression → expansion → retest, sweep → reclaim, range break → failed follow-through) rather than isolated candle-name recognition.
- **Strategy explainability cards:** display exact rule clauses that passed, failed or were unavailable.
- **No-trade opportunity cost audit:** evaluate abstention versus simple baselines after the fact, without shaming the user for not trading.
- **Synthetic-data and adversarial tests:** generate controlled price paths to test edge cases, not to claim market predictability.
- **Rule interaction audit:** detect when two strategy rules conflict or are merely aliases of the same underlying price event.
- **Market calendar risk layer:** mark scheduled closures, holidays and known session transitions only from a trustworthy calendar source; no fabricated event feed.
- **Personal research notebook:** let the user annotate charts and attach a hypothesis to a zone/strategy, then test it blind against later bars.
- **Data lineage explorer:** trace each report field back to source quotes, candle rows, calculation version and assumptions.
- **Cross-platform golden vectors:** ensure Android, web and any future PADRA-owned analysis implementation produce identical outputs from identical normalized inputs.


## 56. Zero-known-critical-defect release gate and Android direct-install delivery (approved 2026-12-20)

### Quality policy
- Do not promise mathematically impossible "zero bugs"; target zero open release-blocking/high-severity defects and no known unresolved defects without an explicit documented risk acceptance.
- A release candidate is blocked until unit, integration, regression, static/lint, security/dependency, data-integrity, accessibility, UI, install/upgrade and device compatibility checks pass.
- CI must build the exact commit intended for release; artifact SHA-256, versionCode/versionName, applicationId, signing certificate fingerprint and build provenance must be recorded.
- Test both clean install and upgrade over the previous signed version, app launch after install, permissions, offline/error states, data migration, backup/restore expectations and uninstall behavior.
- Keep a release checklist and known-limitations register. A passing test suite is evidence, not proof of no defects.

### Direct APK delivery requirements
- The final user-facing Android link must point directly to a standalone `.apk` asset, not a ZIP containing the APK and not a repository folder/artifact browser page.
- Preferred delivery: attach the APK as a standalone asset to a versioned GitHub Release and provide the direct asset URL. The asset must have `.apk` MIME/type and be verified downloadable from a mobile browser.
- On Android, the direct URL should lead to download and then the system package installer when the user opens the downloaded APK. Android/browser security may still require the user to permit installation from that browser/source; do not claim silent one-tap installation or bypass platform security.
- Provide a concise fallback install guide only if the device/browser cannot launch the package installer automatically.
- Never point to an APK inside a ZIP or ask the user to browse the Downloads folder as the normal flow.

### Signing and update continuity
- A release APK must be signed with a stable release key so future updates install over the existing app. Never publish a release-signed APK with a throwaway CI/debug key.
- Keep keystore and passwords outside Git; use protected CI secrets only after the owner has securely provisioned them. If a signing key has not been provisioned, the build may be tested as debug but must not be presented as the final updatable release.
- Verify signature identity and versionCode monotonicity before publishing updates. Document key backup/recovery; losing the key can prevent in-place updates.

### Current repository findings (2026-12-20)
- `app/build.gradle.kts` currently sets `applicationId = "com.goldai.analyst.test"`, `versionCode = 2`, and `versionName = "0.1.1-test"`. These are test identity/version values and must be reviewed before first public release; do not change package identity casually after distribution.
- Existing `.github/workflows/android.yml` builds `assembleDebug` and uploads the APK using GitHub Actions artifact storage. Such artifacts are commonly packaged for download and do not satisfy the requested direct standalone APK release link.
- No production release signing configuration or owner-provisioned signing secret was verified during this inspection.
- No public release asset has been created. Do not send an installation link until a standalone APK release asset exists and has been tested from Android.


## 57. Independent contradiction and provenance review layer

The first deterministic implementation is `analysis/AnalysisConsistencyChecker.kt` with unit tests. It is intentionally a second-pass reviewer, separate from the primary technical calculations.

### Required checks
- Report contract validity and duplicate evidence identifiers.
- Instrument provenance mismatch between report and evidence.
- Evidence timestamps after report generation or after the report's declared data cutoff (look-ahead risk).
- Coexistence of supporting and contradicting evidence.
- Scenario/evidence disagreement when contradicting evidence outnumbers supporting evidence.
- Multi-timeframe evidence disclosure; mixed timeframes are informational, not automatically a defect.

### Severity semantics
- **BLOCKER:** do not present the report as a completed analysis; show a data/provenance/contract integrity problem.
- **WARNING:** require review and expose the conflicting evidence; never hide disagreement behind one aggregate score.
- **INFO:** preserve context such as multi-timeframe composition without treating it as a failure.

This layer must never convert findings into a trade instruction or a probability. It should eventually appear in the report UI as a visible integrity panel, with each finding linked to the exact evidence and source timestamp. Keep all findings deterministic and testable. Future extensions may compare independently computed indicators and synchronized cross-market datasets, but only when instrument, timeframe, source and timestamp semantics are explicit. Never compare raw price levels across different instruments as though they share a scale.


## 58. PADRA Analysis Control Room

The concept is now represented by `AnalysisControlRoomEngine.kt`, which aggregates the independent report-consistency review and the candle dataset integrity passport into one deterministic status.

- **CLEAR:** no consistency finding and no dataset warning.
- **REVIEW_REQUIRED:** warnings, mixed evidence, missing dataset passport, time gaps or incomplete volume coverage need visible review.
- **BLOCKED:** a report-contract or provenance/timestamp integrity blocker exists; the report must not be presented as a completed analysis.

The control room does not overwrite the primary report, invent evidence, or issue directions. It retains the independent checker result and dataset diagnostics as separate components. Future UI must make each finding traceable to its evidence and timestamp. Cross-market comparisons require synchronized source/time metadata and instrument-specific normalization; raw prices from different instruments must never be directly compared.


## 59. Evidence-chain traceability

Implemented in `analysis/EvidenceTraceabilityEngine.kt` and connected to `AnalysisControlRoomEngine`.

- Every consistency finding is mapped back to the exact report evidence items that triggered it, including evidence ID, instrument, timeframe, source, polarity, summary and observed timestamp.
- Duplicate-ID, foreign-instrument, future-evidence and post-cutoff findings resolve to the relevant evidence rows rather than a generic warning.
- Dataset diagnostics now retain exact timestamp boundaries for detected time gaps and exact candle timestamps for missing-volume rows. The trace layer exposes the interval, expected median interval and issue detail.
- Traceability is navigational and explanatory only; it does not repair input, infer missing data, change the analysis, or create a market direction.
- The current CSV UI still imports and diagnoses a file without silently attaching it to a live chart or report. A later UI task must present trace entries in a dedicated detail view once a real historical-analysis workflow is wired end-to-end.


## 60. Historical CSV analysis pipeline and cadence verification

Implemented `HistoricalCsvAnalysisPipeline` as an offline end-to-end path:
- Validated CSV candles are passed to the existing indicator engine and report contract.
- The selected instrument and timeframe are stored as explicit user declarations. CSV parsing does not prove that the file belongs to that instrument or timeframe.
- The quality gate is anchored to the last historical observation, not the current wall-clock time. This avoids treating old historical files as live quotes while preserving order, OHLCV validation and gap checks.
- The report remains educational and WAIT-only; insufficient indicator history yields UNAVAILABLE rather than fabricated values.
- The resulting report and dataset passport are reviewed by the PADRA Control Room and exposed through evidence traceability.

A further integrity guard compares the observed median candle interval with the user-declared timeframe. Deviations greater than 20% create a traceable warning, not an automatic correction or silent timeframe rewrite. Session gaps and irregular samples still require human review.

The Android CSV import now invokes this pipeline and displays report status, declared instrument/timeframe, market-structure context, evidence count, notices and trace references. This is a local historical workflow; it does not connect imported candles to the synthetic demo chart or claim live-market freshness.

Tests cover successful historical report creation, insufficient history abstention, exact gap trace references, invalid/future datasets and declared-timeframe mismatch.


## 61. Explicit closed-candle confirmation for historical CSV

Implemented a fail-closed guard between CSV import and historical analysis:
- The analysis pipeline now defaults `allCandlesConfirmedClosed` to false and refuses to build an analysis report until the caller explicitly confirms that every imported candle is closed.
- The Android CSV workflow exposes a visible confirmation control and requires the file to be selected again after confirmation, so the confirmation is applied to the exact imported dataset.
- Changing the selected instrument or timeframe clears the displayed historical report and asks for a fresh import, preventing stale metadata from remaining attached to a report.
- The pipeline records that candle closure was user-confirmed, while still disclosing that OHLCV itself cannot prove closure.
- Unit tests cover the default refusal path and explicitly confirm closure in tests that expect an analysis result.

This is a user attestation, not automatic verification. A future adapter may infer closure only when its source contract provides reliable interval-finalization metadata. Never silently treat the last row as closed.


## 62. Reproducible parsed-dataset fingerprint and unit passport

- Added `DatasetFingerprintEngine`, which computes SHA-256 over a versioned canonical representation of the validated parsed candle sequence. The canonical representation preserves row order, timestamps, exact IEEE-754 OHLC values, and the distinction between missing volume and numeric zero.
- The historical analysis pipeline now carries this fingerprint into the dataset analysis result, and the Android report displays it for audit and comparison.
- The UI explicitly labels price/currency and volume semantics as unverified. These cannot be safely inferred from generic OHLCV columns.
- The fingerprint is intentionally **not** described as a hash of the original CSV bytes: whitespace, header spelling, delimiter, quoting and other source-file bytes are not retained by the parser. It identifies the normalized parsed candle sequence only.
- Unit tests cover deterministic output, SHA-256 length, changed-value sensitivity, row-order sensitivity, missing-volume distinction, and invalid/unordered rejection.
- This is a local/offline integrity feature; no cloud, API, or paid data dependency was added.
