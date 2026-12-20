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
- Keep independent historical datasets and chart panels for Iranian melted-gold mazaneh and international XAU/USD so users can inspect both markets side by side without overwriting one instrument's data with another's.
- HivaX may be listed as a user-declared source only when provenance is supplied. Direct HivaX integration requires an official documented data API/feed and authorized access; do not scrape private endpoints or infer undocumented chart transport.
- Indicators: EMA20/50, RSI14, ATR14, volume, VWAP where supported, and volume/range profile.
- Market structure: swing highs/lows, trend, support/resistance, BOS, CHoCH, liquidity areas, supply/demand, order blocks, FVG/IFVG, breakouts, retests, and pullbacks.
- Each detected feature must include its timeframe, evidence, confidence/quality, and invalidation conditions. Avoid claiming a pattern exists when data is insufficient.

## Media analysis
- Select up to 12 chart images and videos together in one mixed-media picker operation per analysis case; later support camera capture.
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

## Current implementation status (2026-12-21)
- Implemented: Persian RTL Compose shell, demo dashboard, OHLC candlestick rendering for the bundled Demo fixture and user-imported historical CSV candles, independent in-memory historical datasets per selected instrument, a side-by-side historical chart panel for mazaneh and XAU/USD, indicator calculations over the currently displayed candle dataset, timeframe selection, mixed image-and-video gallery selection in one case, app display name Padra Gold AI Analyst.
- Implemented since initial shell: provider-independent media analysis request/result contracts, per-asset timeframe metadata, up to 12 assets per case, aggregate payload/frame limits, timestamped frame provenance, and unit tests. Android gallery UI now supports mixed multi-select for images and videos in one case and prepares previews/frames. The actual AI analysis service is not connected. The launcher icon resource is currently a temporary vector approximation, not the approved original crest artwork.
- Not yet implemented: live market-data connection/refresh, verified direct HivaX feed/API integration (no official public feed documentation was verified), Lightweight Charts integration (the current candlestick renderer is a native Compose Canvas POC), news ingestion, production fair-value pipeline, automated structure detection, end-to-end AI media interpretation/backend connection, voice assistant integration, and web client.
- Any screen still using demo data must remain explicitly labelled Demo.


## Strategic requirements — multilingual product, companion indicator, and learning
- Persian is the first language, not the only language. Build localization foundations now: stable translation keys, RTL/LTR support, locale-aware dates/numbers/units, accessible labels, and language packs. Future languages may include English, Arabic, Turkish, German, and others; add them only with domain-aware review. UI language must remain independent from market, currency, instrument, and timezone.
- Build a separate chart-platform companion indicator for users who want concise chart-native directional markers/alerts. The mobile/web app is the detailed destination for rationale, evidence, multi-timeframe context, uncertainty, invalidation, history, and explanations.
- The indicator and app must share versioned analysis definitions and compatible data/time semantics through a documented contract. Validate feed differences, symbol mapping, timeframe alignment, candle-close behavior, latency, alerts, and platform constraints before claiming parity. No order execution.
- Plan a substantial multilingual learning centre from beginner to advanced, connected contextually to concepts shown in analysis reports. It is a later priority; do not divert current effort from reliable data and analysis.
- Quality is pursued through reproducible tests, independent reference fixtures, held-out and walk-forward evaluation, calibration, false-positive tracking, realistic simulated costs, and conservative abstention. Never promise flawless predictions or hide failures.


## International platform, accounts, markets, and financial services (strategic scope)

### Identity, authentication, and concurrent sessions
- Each person has one Padra account with a unique verified email, unique username, and securely hashed password; support secure password reset, email verification, optional MFA/passkeys, session revocation, and account recovery.
- One paid entitlement is associated with the account, not a single device. The product should support concurrent signed-in sessions on phone, tablet, and laptop/web, subject to a configurable fair-use device/session policy.
- Show a session/device list (device label, platform, last activity, approximate sign-in time); allow the account owner to revoke individual sessions and sign out everywhere.
- Enforce entitlements and subscription expiry server-side. Never trust a client-side "premium" flag. Keep authentication, authorization, billing, and session management separate from the Android UI.
- Plan for account privacy, data export/deletion, consent, audit logs, abuse detection, and secure handling of credentials. Never store plaintext passwords or API/payment secrets in the app or public repository.

### International charting, broker, and exchange architecture
- Design the chart/data layer to accept multiple independent venues and providers: Iranian markets and international markets, spot/CFD/reference feeds, equities/FX/commodities, and crypto venues where legally and technically supported.
- Canonical instrument identifiers, quote/base currency, venue, market session, precision, lot/contract rules, timezone, and trading calendar must be explicit. Never silently merge prices from incompatible venues or instrument types.
- Build a first-party charting workspace that can later support exchange/broker integrations without coupling chart rendering to a single provider.
- A future Padra brokerage/exchange business is a distinct regulated product, not just another chart connector. Before offering custody, deposits, withdrawals, fiat/crypto conversion, or buy/sell execution, complete jurisdiction-by-jurisdiction licensing, AML/KYC, sanctions screening, custody/key management, market surveillance, consumer protection, capital, audit, and operational-resilience assessments.
- Separate market-data access, charting, paper trading, broker execution, exchange matching, custody, and settlement into independent services and permission scopes. Default analysis and chart features must not have order-placement privileges.
- Model transaction fees, spreads, funding, withdrawal/network fees, and maker/taker rules transparently. Commission revenue must never be confused with investment performance.

### Backtesting, replay, and continuous model evaluation
- Provide a TradingView-like historical replay and strategy backtesting workspace, initially demo/paper only.
- Backtests must use point-in-time data where available and explicitly model fees, spread, slippage, latency, funding, liquidity/market impact, corporate actions where relevant, and missing data.
- Guard against look-ahead bias, data leakage, survivorship bias, overfitting, cherry-picked windows, and unrealistic fills. Support train/validation/test separation, walk-forward tests, multiple market regimes, benchmark strategies, and reproducible configuration.
- Persist every strategy, model, prompt, feature set, data snapshot/version, parameter set, and result so a historical result can be reproduced.
- The AI may continuously evaluate its forecasts and strategies against later market outcomes, identify systematic errors, propose candidate changes, and run offline experiments. It must not silently rewrite or deploy its own production strategy.
- Improvement loop: collect outcomes → score forecasts and calibration → diagnose failure modes → propose versioned candidate → run independent and out-of-sample tests → compare against baseline → human approval/release gate → staged rollout → monitor → rollback if degraded.
- Track more than win rate: expectancy, profit factor, drawdown, tail loss, calibration, precision/recall, false positives, false negatives, turnover, capacity, latency, and performance by regime/instrument/timeframe. Publish limitations and sample sizes.
- A model must abstain when evidence or data quality is inadequate. No guaranteed-profit claims or "self-improving" marketing without measurable evidence.

### Copy trading and trader-following marketplace
- Plan a consent-based strategy/trader directory. A trader must explicitly opt in, choose which performance and identity details are public, define eligible followers, and accept a clear revenue-sharing agreement.
- Support read-only strategy following and paper-copy simulation first. Real-money copy execution, if ever launched, requires a separately approved regulated execution path and explicit follower consent.
- The proposed 10% share of follower profits is a configurable commercial concept, not a fixed promise. Define "net profit" precisely (fees, funding, losses, high-water mark, crystallization period, refunds, and withdrawal treatment) and ensure the fee cannot be charged on gross or unrealized gains.
- Show verified track record, account age, risk, maximum drawdown, leverage, exposure, sample size, strategy changes, and conflicts. Never rank traders solely by return or imply past performance predicts future outcomes.
- Provide pause/stop/unfollow, risk caps, loss limits, notifications, dispute handling, and full activity/fee statements. A follower must retain control and be able to revoke consent.

### Referral, rewards, and subscription discounts
- Referral codes may grant the referred user a subscription discount and a referrer reward, but the reward base and duration must be explicit and auditable.
- The proposed discount is 5 percentage points per qualifying referral, capped at 50% of subscription price. Treat this as a product hypothesis to validate, not an unconditional promise.
- Avoid paying rewards from a percentage of trading losses or encouraging excessive trading. Prefer transparent subscription-credit rewards or a legally reviewed share of net subscription revenue.
- Add fraud controls: self-referral prevention, duplicate-account detection, refund/chargeback reversal, abuse limits, clear attribution windows, and tax/accounting records.
- Referral balances, earned credits, expiry, and redemption must be visible to the user.

### Global subscription and payment rails
- Design a provider-neutral billing and entitlement service supporting local bank/card gateways and internationally available payment providers, subject to country and platform rules.
- Plan multi-currency pricing (for example IRR, USD, GBP, EUR) with clear taxes, FX conversion timestamp, renewal amount, billing period, cancellation, refunds, and receipts.
- Consider BTC and USDT subscription settlement only after legal, sanctions, tax, payment-provider, wallet security, chain/network, confirmation, refund, and accounting reviews in each target jurisdiction. Do not treat "Tether" as one universal network; display and validate the exact supported chain and asset.
- Never ask users to send funds to an unverified wallet address. Reconcile payment events server-side, use idempotent webhooks, and grant entitlements only after verified settlement.
- Mobile and web billing must comply with applicable app-store billing policies and local laws. Keep billing provider adapters replaceable.

### Learning centre and global trading room
- Build a multilingual learning academy from beginner to advanced: market basics, technical/fundamental analysis, crypto, risk, backtesting, market microstructure, portfolio concepts, and responsible use of AI.
- Add a moderated international trading/research room with educational discussion, shared charts, watchlists, scheduled sessions, and expert-led content. Clearly distinguish education, commentary, and regulated financial advice.
- Include user reporting, moderation, anti-scam controls, verified educator credentials where claimed, and protection against pump-and-dump/manipulation.
- Do not let community popularity override evidence quality or create artificial urgency.

### Platform security, trust, and operations
- Plan tenant/account isolation, role-based access, least privilege, encryption in transit/at rest, secure secret management, key rotation, backups, disaster recovery, incident response, vulnerability management, penetration testing, and independent security audits.
- Separate production, staging, research, and backtest datasets/environments. Restrict staff access and log sensitive administrative actions.
- Define service-level objectives for data freshness, chart availability, authentication, billing reconciliation, and incident communication.
- Provide transparent privacy, retention, deletion, terms, risk disclosures, fee schedules, and support channels for each launch jurisdiction.


### Daily autonomous evaluation and controlled improvement (core product requirement)
- Run a scheduled evaluation cycle every day, plus event-triggered checks when sufficient new outcome data arrives. Evaluate the AI itself, each analysis, every published educational signal/scenario, and every strategy version against the market outcome that followed.
- Maintain an immutable prediction ledger: original timestamp, instrument/venue, timeframe, input-data snapshot and freshness, analysis/model/rule version, forecast direction and conditions, confidence, invalidation, and outcome window. Never rewrite a historical prediction after seeing the result.
- Score predictions only after their defined evaluation horizon has elapsed. Distinguish forecast accuracy from strategy profitability; include realistic spread, fees, slippage, funding, latency, and fill assumptions for strategy tests.
- Daily reports must identify what improved, what degraded, which market regimes/instruments/timeframes changed, sample sizes, statistical uncertainty, and known data gaps. Compare candidate versions against the current production baseline and simple benchmarks.
- The system should continuously seek improvement, but monotonic day-over-day improvement cannot be guaranteed. If a candidate does not demonstrate robust out-of-sample improvement, retain the previous production version or abstain; never promote a candidate solely because it performed well on recent in-sample data.
- Any proposed change to prompts, features, thresholds, strategies, or models must be versioned, reproducible, independently tested, and pass leakage/overfitting checks. Production promotion requires explicit release approval, staged monitoring, and rollback capability.
- Users should be able to inspect historical AI forecasts and their eventual outcomes, including failed calls and abstentions, in the AI Performance Centre. Do not delete losing predictions from performance statistics.


## User-confirmed directional-output and low-friction analysis requirements (2026-12-21)

### Direction and setup readiness are separate
- Every valid analysis with usable core price data must show an explicit **BUY** or **SELL** directional bias alongside its quality/confidence score.
- The score supplements the direction and never replaces it. Show factor contributions, contradictory evidence, missing evidence and the score's meaning.
- The system must separate directional bias from setup readiness. A report may say BUY with weak evidence and "WAIT FOR TRIGGER"; a conservative entry gate must not erase the directional bias.
- WAIT is a setup/alert state, not the main directional label. If core data is invalid or absent, do not fabricate a side; clearly state that a valid direction cannot be computed.
- Do not call rule strength a win probability. Probability language requires calibration and independent out-of-sample validation.

### No repeated screenshot requirement
- Repeated screenshot capture/upload must not be the normal analysis workflow. A screenshot is optional supporting evidence only.
- The intended primary workflow is a validated data feed, automatic refresh, local deterministic analysis, and event-driven report/alert updates.
- The No-Trade / Setup Validity Gate evaluates trigger readiness and setup quality; it must not block a directional report solely because a trigger has not occurred or a secondary evidence source is missing.
- Missing secondary inputs should lower evidence coverage/quality and add a visible warning. Hard blocks are reserved for compromised core data integrity, such as invalid OHLC, impossible/future timestamps, corrupted ordering, or symbol/unit mismatch.
- Cached stale data may show a last-known direction with its timestamp, but must be visibly stale and must not be presented as current.
- Automatic updates must not require reopening the media picker or re-uploading a chart.



## TradingView charting and AI media integration status (2026-12-21)

- TradingView is a possible chart-rendering technology, not PADRA's source of market data or AI analysis.
- Preferred candidate: locally bundled TradingView Lightweight Charts inside an Android WebView, after a proof-of-concept. The same canonical, validated OHLCV dataset must feed the chart and deterministic analysis engine. The chart renderer must never be the source of truth.
- TradingView Widgets can display TradingView-hosted data but do not accept PADRA's own candles or provide a supported raw-data export path for PADRA's analysis. Advanced Charts requires separate access approval and a PADRA-owned datafeed; public eligibility guidance is oriented toward registered companies and working dedicated websites.
- AI vision backend code exists but is not deployed; Android currently validates/previews media and does not upload it. The backend accepts one image up to 2 MiB, while Android's media contract allows mixed assets and much larger totals. The contracts need reconciliation before end-to-end use.
- Do not mark AI image analysis as connected until secure deployment, client transport, live provider calls, result UI and end-to-end tests all pass.
- Screenshot analysis is supplementary visual evidence only; it must not replace a trusted OHLCV feed.

