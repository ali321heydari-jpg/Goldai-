# Padra Gold AI Analyst — Product Specification

## Product identity
- Product name: Padra Gold AI Analyst
- Brand direction: premium black-and-gold identity; crowned lion and the Padra "P" monogram.
- Primary language: Persian (RTL).
- Platforms: Android first; responsive web client planned.
- The approved lion-and-crown artwork is the brand reference. Launcher artwork must be simplified/cropped for legibility at small sizes, while splash/about screens may use the full crest.

## Markets and data
- Iranian 18-karat gold (gram18)
- Iranian melted-gold quote (mazaneh)
- International spot gold reference (XAU/USD)
- USD/IRR reference
- Every quote must show provider, instrument, unit, timestamp, and freshness state.
- Clearly distinguish live, delayed, stale, unavailable, and demo data. Never present synthetic values as live.
- Talasanj integration: use the documented prices/history/stream endpoints; respect rate limits and attribution requirements. Keep API credentials on a server, never in the APK.
- Biquote XAUUSD feed may be used as a secondary indicative source after validation; do not treat CFD quotes as an official exchange price.
- Cross-check feeds, detect outliers, and expose source disagreement rather than silently blending incompatible prices.

## Charting and analysis workspace
- Timeframes: 1m, 5m, 15m, 30m, 1h, 2h, and daily where data supports them.
- Candlesticks and volume, zoom/pan, crosshair, selected-range inspection, and clear session/timezone labels.
- Indicators: EMA20/50, RSI14, ATR14, volume, VWAP where supported, and volume/range profile.
- Market structure: swing highs/lows, trend, support/resistance, BOS, CHoCH, liquidity areas, supply/demand, order blocks, FVG/IFVG, breakouts, retests, and pullbacks.
- Each detected feature must include its timeframe, evidence, confidence/quality, and invalidation conditions. Avoid claiming a pattern exists when data is insufficient.

## Media analysis
- Select multiple chart screenshots in one gallery operation (up to 12 assets per analysis case).
- Select multiple chart videos in one gallery operation; later support camera capture.
- Each asset may declare its own timeframe; otherwise it inherits the case timeframe. A single case can combine 1m, 5m, 15m, 30m, 1h, 2h, and daily chart evidence.
- Extract timestamped frames, remove duplicates, preserve temporal order, and analyse all selected timeframes as one coordinated case rather than issuing disconnected per-image opinions.
- Apply aggregate limits (300 MB and 48 extracted video frames per case) and report omitted/failed assets explicitly.
- Read visible price/indicator labels only when legible; report unreadable values as unknown, never guess.
- Show selected media, upload progress, file errors, and privacy/retention information.
- Media selection is not the same as AI analysis; the analysis service must be implemented and tested separately.

## Multi-factor educational analysis
- Technical context across higher and lower timeframes.
- Fundamental context: spot gold, currency rates, real yields, central-bank policy, inflation, risk sentiment, and relevant macro releases when reliable sources are available.
- News context: source, publication time, event time, relevance, and whether the information is confirmed or developing.
- Iranian fair-value estimate: document the formula, units, purity/conversion assumptions, FX source, premium/discount, and uncertainty range. Do not mix units or quote conventions.
- Scenario engine: bullish, bearish, and neutral possibilities; supporting evidence, contradictory evidence, confirmation conditions, invalidation, and what would change the assessment.
- Explain uncertainty, missing inputs, spread, fees, slippage, volatility, and data delay.
- Educational analysis only; no automatic order execution, no guaranteed outcomes, and no instructions to place real-money trades.

## Learning and review
- Explain concepts in Persian: trend, market structure, support/resistance, supply/demand, order blocks, FVG, liquidity, risk/reward, position sizing concepts, drawdown, and trading psychology.
- Demo-only journal and replay/backtesting tools with explicit assumptions and realistic transaction costs.
- Track model/rule versions and evaluate out-of-sample performance; no unbounded self-modification.

## Assistant and accessibility
- Persian text chat first; voice assistant later.
- Screen sharing, if added, must be opt-in and view-only. Never automate clicks or trading orders.
- Responsive layout, readable contrast, accessible controls, and clear empty/error/loading states.

## Delivery phases
1. Stable Android shell, branding, navigation, and gallery selection.
2. Validated live market data with source/freshness labels and fair-value calculation.
3. Real chart engine and indicator calculations on verified OHLCV data.
4. Evidence-based multi-timeframe analysis and news/fundamental context.
5. Image/video ingestion and analysis service.
6. Demo journal, replay/backtesting, voice, and web client.

## Current implementation status (2026-12-19)
- Implemented: Persian RTL Compose shell, demo dashboard, demo indicator calculations, timeframe selection, gallery image/video selection, app display name Padra Gold AI Analyst.
- Implemented since initial shell: provider-independent media analysis request/result contracts, per-asset timeframe metadata, up to 12 assets per case, aggregate payload/frame limits, timestamped frame provenance, and unit tests. Android gallery UI now supports multi-select for images or videos and prepares previews/frames. The actual AI analysis service is not connected. The launcher icon resource is currently a temporary vector approximation, not the approved original crest artwork.
- Not yet implemented: live data connection, real OHLC chart, news ingestion, fair-value engine, automated structure detection, AI media interpretation/backend connection, voice, and web client.
- Any screen still using demo data must remain explicitly labelled Demo.


## Strategic requirements — multilingual product, companion indicator, and learning
- Persian is the first language, not the only language. Build localization foundations now: stable translation keys, RTL/LTR support, locale-aware dates/numbers/units, accessible labels, and language packs. Future languages may include English, Arabic, Turkish, German, and others; add them only with domain-aware review. UI language must remain independent from market, currency, instrument, and timezone.
- Build a separate chart-platform companion indicator for users who want concise chart-native directional markers/alerts. The mobile/web app is the detailed destination for rationale, evidence, multi-timeframe context, uncertainty, invalidation, history, and explanations.
- The indicator and app must share versioned analysis definitions and compatible data/time semantics through a documented contract. Validate feed differences, symbol mapping, timeframe alignment, candle-close behavior, latency, alerts, and platform constraints before claiming parity. No order execution.
- Plan a substantial multilingual learning centre from beginner to advanced, connected contextually to concepts shown in analysis reports. It is a later priority; do not divert current effort from reliable data and analysis.
- Quality is pursued through reproducible tests, independent reference fixtures, held-out and walk-forward evaluation, calibration, false-positive tracking, realistic simulated costs, and conservative abstention. Never promise flawless predictions or hide failures.
