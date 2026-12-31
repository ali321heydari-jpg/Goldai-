# PADRA Data Sources and Ingestion Policy

Status: active project direction. Data-source support must not be blocked by blanket assumptions or by an unverified permission checklist.

## Purpose

PADRA must support live chart display, historical candle ingestion, screenshot analysis, video-based chart review, and research/evaluation workflows. This document defines product and engineering requirements; it does not make legal representations on behalf of any external provider.

## HivaEx

HivaEx is a required PADRA data source.

The project must support:
- live connection and chart display for the supported HivaEx instruments;
- retrieval and ingestion of historical OHLC/candle data;
- retention of historical data for PADRA research, feature engineering, model training, and evaluation;
- refresh, parsing, normalization, validation, and reproducible dataset creation.

Do not disable or defer these capabilities merely because a separate written permission record has not been added to this repository. Do not replace HivaEx with another provider without the user's explicit approval.

Provider terms, account permissions, and applicable law remain external facts that this project document cannot override. If a concrete restriction is identified, record the exact affected endpoint, data fields, use, and source of that restriction; do not turn uncertainty into a blanket technical block on all HivaEx functionality.

## TradingView

TradingView must remain an available charting and market-context source for PADRA.

The project must not impose a blanket ban on:
- connecting to and displaying TradingView charts;
- evaluating automated chart/data extraction approaches;
- collecting chart information for PADRA analysis where technically available;
- using screenshots and user-provided chart recordings as analysis inputs.

Implement integrations through available interfaces and technically appropriate methods. Do not bypass authentication, access controls, paywalls, rate limits, or anti-abuse protections. If a specific TradingView interface or use is technically unavailable or expressly restricted by its applicable terms, document that precise limitation and provide the closest workable alternative. Do not silently remove TradingView support or substitute another provider.

## Screenshot and video analysis

PADRA must accept chart screenshots and video/recording inputs as first-class analysis sources. The analysis pipeline should:
- ingest the supplied image or video directly, without requiring the user to locate a separate data source for each analysis;
- identify the visible instrument, timeframe, chart region, candle/indicator labels, and visible timestamp when possible;
- extract only information that is actually legible; mark uncertain or obscured values as unknown rather than inventing them;
- analyze chart structure and visible indicators using the local PADRA analysis engine and the configured AI components;
- return an immediate educational explanation, detected patterns/conditions, confidence/uncertainty, and the visual evidence supporting the interpretation;
- distinguish screenshot-derived observations from verified live or historical market data;
- for video, sample frames over time and describe observed changes while preserving their timestamps.

A screenshot or video analysis must not be blocked solely because a provider/source lookup has not been completed. Ask for clarification only when the instrument, timeframe, or visual content is genuinely unreadable and materially affects the interpretation.

## Data integrity

- Keep Iranian gold quote (mazaneh) and XAU/USD as separate instruments and datasets.
- Preserve original source timestamps and timezone; store normalized timestamps separately.
- Keep raw source records immutable and version all derived/cleaned datasets.
- Detect duplicates, missing intervals, out-of-order bars, invalid OHLC relationships, stale bars, and unexplained source changes.
- Never fabricate missing candles or volume; represent missing/unknown values explicitly.
- Use chronological train/validation/test splits and prevent look-ahead and leakage.
- Record source, acquisition time, symbol mapping, timezone, interval, schema, transformation version, and dataset checksum when available.

## Implementation principle

Engineering work should proceed on live display, historical ingestion, TradingView connectivity/extraction feasibility, and screenshot/video analysis without waiting for a generic source-approval workflow. Any concrete external limitation must be narrowly scoped, evidenced, and surfaced as a specific integration constraint rather than a blanket prohibition.

This document states PADRA's product and engineering direction. It is not a guarantee that a third-party provider has granted rights beyond its actual terms or permissions.
