# TradingView three-path integration plan — PADRA Gold AI Analyst

Updated: 2026-12-21

## Objective
Evaluate and implement the three distinct TradingView integration paths without coupling PADRA's analysis engine to a hosted widget, a proprietary library, or screenshots. This is chart-visualization and educational/replay scope only; it does not place orders or connect to a broker.

## Path A — TradingView Widgets
Purpose: optional hosted market overview or symbol/context panel where a suitable official widget exists and its symbol/data permissions are appropriate.
Constraints:
- The widget owns its data and rendering; PADRA cannot inject its canonical OHLCV through a supported widget datafeed interface.
- Do not scrape iframe contents, reverse engineer widget internals, or treat widget pixels as canonical data.
- Show external-data/possible-delay labels and provide a fallback if the embed is unavailable.
Acceptance:
- Use only official documented embeds.
- Do not extract widget data.
- Restrict Android WebView to required origins and control external navigation.
- Widget failure must not block PADRA charting or analysis.

## Path B — Advanced Charts
Purpose: future optional enterprise-grade renderer, only if TradingView grants PADRA access and applicable license/eligibility requirements are met.
Constraints:
- Library access is gated/private and must not be assumed.
- It requires PADRA to implement a Datafeed API adapter; it does not provide market data.
- Do not copy, download, or vendor the proprietary library absent authorization.
- Do not represent this path as complete until written access and license terms are confirmed.
Acceptance:
- Document access and licensing.
- A versioned PADRA datafeed adapter passes timestamp, OHLCV, symbol, timeframe, session and candle-finality parity tests.
- Authorized library assets are not committed publicly unless the license permits it.
- Retain a fallback renderer.

## Path C — Lightweight Charts
Purpose: preferred first-party chart proof-of-concept using the open-source Apache 2.0 renderer, subject to attribution/license review.
Architecture:
- PADRA owns canonical instrument, timeframe, OHLCV, source metadata, timestamps and candle-finality.
- A single validated candle snapshot feeds both chart renderer and deterministic analysis engine.
- Renderer is presentation-only; indicators and overlays are calculated by PADRA and passed as series/markers.
- Candidate Android implementation: locally bundled assets in a WebView, with a narrow typed bridge and no arbitrary remote navigation.
Acceptance:
- Add a read-only chart POC using synthetic/historical fixtures only.
- Verify candle order, UTC timestamp conversion, OHLC invariants, gaps and open/closed state.
- Verify chart and analysis consume the same snapshot/version.
- Test WebView bridge input validation, origin policy, offline behavior and memory/performance.
- Include required TradingView/Lightweight Charts attribution and license notices.

## Shared contract
Define a versioned ChartSnapshot with instrumentId, timeframe, priceUnit, sourceId, sourceTimestamp, receivedAt, candles, lastCandleState (OPEN/CLOSED/UNKNOWN), snapshotId and validation diagnostics.
Reject malformed OHLC, non-monotonic timestamps, incompatible units/instruments and impossible future timestamps. Stale/unavailable data must be labelled and never presented as live.

## Delivery order
1. Lightweight Charts local POC and ChartSnapshot contract with synthetic fixtures.
2. Widgets compatibility spike with documented official embeds and safe WebView isolation.
3. Advanced Charts access/eligibility check; implementation remains blocked pending authorization.
4. Integration tests and CI; preserve existing Compose demo until parity and stability pass.
5. Connect an authorized first-party market-data provider only after separate data licensing, privacy and security review.

## Explicit non-goals
- No TradingView account login, password handling or automated browsing.
- No scraping, hidden iframe extraction or screenshot-as-feed.
- No broker connection, order execution, or real-money trading workflow.
- No use of demo fixtures presented as live market data.

## Current status
This document records architecture and acceptance criteria. It does not claim that any of the three paths is connected in the Android app. Existing product code still uses demo chart data; no production chart renderer or live market feed is established by this document.