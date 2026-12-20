# TradingView, chart rendering and AI media integration — PADRA Gold AI Analyst

Updated: 2026-12-21

## Executive decision

TradingView can be integrated at the chart-rendering layer, but it must not be treated as PADRA's market-data API or AI-analysis backend.

Preferred architecture for the Android-first product:
1. PADRA owns the canonical instrument, timeframe, OHLCV data contract and data-source provenance.
2. A first-party data adapter obtains licensed/authorized market data and normalizes timestamps, sessions, units and candle-finality.
3. The same validated candle dataset feeds both the deterministic analysis engine and the chart.
4. Use TradingView Lightweight Charts as a candidate visualization library inside a locally bundled Android WebView, subject to a proof-of-concept and license/attribution review. It is Apache 2.0 and does not provide market data or built-in indicators; PADRA must supply data and implement indicators/overlays.
5. Keep analysis independent of chart rendering. The analysis engine must still run from OHLCV if the chart library is unavailable.
6. Do not scrape TradingView pages, extract data from widget internals, automate TradingView login, or use screenshots as a substitute for a licensed feed.

## TradingView product distinctions

- **Widgets:** quickest visual embed; TradingView hosts the iframe/web component and provides the widget's own data. They are not a supported channel for injecting PADRA's own candles or extracting the raw chart dataset for analysis. Availability and delay depend on instrument/data permissions.
- **Advanced Charts:** customizable self-hosted library with Datafeed API, but the library is private/restricted and requires access approval. It does not include market data; PADRA must implement a datafeed. Current public eligibility guidance requires a registered company and a working dedicated website, and does not offer this library for individual hobby/study/testing projects.
- **Lightweight Charts:** open-source Apache 2.0 chart-rendering library suitable for custom projects. It is a renderer, not a market-data API; indicators, data retrieval, symbol handling, and application UI remain PADRA responsibilities.

Official references:
- https://www.tradingview.com/free-charting-libraries/
- https://www.tradingview.com/lightweight-charts/
- https://tradingview.github.io/lightweight-charts/docs/product-comparison
- https://www.tradingview.com/widget-docs/faq/data/
- https://tradingview.com/charting-library-docs/latest/connecting_data/

## AI image-analysis status — verified from repository source

The current repository has:
- Android gallery selection, preview decoding and video-frame extraction.
- Media request contracts and validation.
- Backend `POST /v1/analyze-image` route that can call OpenAI vision and Gemini multimodal APIs concurrently.
- Input signature/size checks and provider response schema validation.
- Mocked backend tests for authentication, MIME validation and provider request construction.

The current repository does **not** have:
- A deployed/hosted backend endpoint.
- Configured production provider secrets in a secure hosting secret manager.
- A production authentication/session system or rate limiting.
- An Android HTTP client that uploads selected media to the backend.
- An end-to-end live provider test with real credentials.
- A real multi-asset/video upload implementation. Current backend image route accepts one image payload up to 2 MiB; Android media contracts permit up to 12 mixed media and video frames. These contracts are not yet wired together.
- A user-facing AI result screen connected to returned visual observations.

Therefore "AI integration implemented" currently means source code and mocked tests exist, not that AI is connected or operational. Never claim the feature is connected until a secure deployment, client transport, end-to-end tests and result UI all pass.

## Screenshot testing constraints

- An image fixture can test decoding, validation, transport and response parsing, but mocked provider tests do not test model quality.
- A real screenshot test requires a lawful, user-provided or otherwise authorized chart image, an active backend and approved provider credentials.
- Screenshot interpretation is visual context only; it cannot establish a live quote, exact candle close state, full volume-at-price, or market news.
- Do not use screenshot OCR as the canonical market-data feed. Where candles are available, deterministic analysis uses the candles; vision is supplementary and uncertainty-aware.
- This assistant session does not have an authenticated interactive TradingView browser session or a device session for uploading a screenshot into the installed APK. No claim is made that a TradingView screenshot was captured or tested here.

## Release blockers and implementation order

1. Decide and implement the canonical market-data provider contract and secure feed access.
2. Build the first-party chart proof-of-concept with bundled Lightweight Charts and the exact same validated candles as the deterministic engine. Include chart/data timestamp parity tests.
3. Implement Android-to-backend media transport with safe authentication, request limits, timeouts, retry policy and explicit consent. Never put OpenAI/Gemini keys or a shared gateway token in the APK.
4. Reconcile the media contract mismatch: single image vs mixed media, current 2 MiB server image cap vs larger Android media limits, and video frame upload semantics.
5. Deploy the worker only after secure auth, rate limits, privacy/retention review, monitoring, provider secret setup and explicit cost approval.
6. Add a result UI showing provider status, observations, source image/frame references, uncertainty and failure reasons.
7. Test with deterministic fixtures, mock providers, then authorized end-to-end provider calls. Do not claim visual accuracy based only on mocked tests.
8. Keep chart and AI image analysis optional: missing AI service must not prevent core OHLCV-based analysis.

## Explicit non-goals

- No TradingView account login or password handling in PADRA.
- No scraping or reverse-engineering of TradingView website data.
- No order placement or broker execution.
- No hidden screenshot upload, continuous screen capture or background surveillance.
- No provider spend or paid hosting without explicit user approval.
