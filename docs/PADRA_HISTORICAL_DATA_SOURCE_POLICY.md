# PADRA Historical Dataset Source and Permission Policy

Status: policy baseline; no historical provider dataset is approved for model training until its rights and provenance are verified.

## Purpose

This policy governs historical OHLC and derived feature data used for PADRA's non-actionable educational market-regime classification research and model evaluation. It does not authorize trading signals, order generation, brokerage connectivity, or execution.

## Source decisions

### TradingView

Do not scrape, automate extraction from, export unofficially, or use TradingView-originated charts, prices, indicators, alerts, scripts, AI outputs, or other content to train, fine-tune, test, or improve PADRA models unless TradingView and the relevant data providers grant explicit written permission covering that exact use.

TradingView's published Terms of Use describe its market data as display-only, prohibit automated collection absent an expressly authorized interface, and expressly restrict using its content or market data to train, fine-tune, test, or improve AI/ML models. A visible chart, paid account, screenshot, browser endpoint, or third-party scraper is not proof of data rights.

Permitted alternative: use TradingView only as a human-visible comparison/display reference where the applicable terms allow it. Obtain model-training data independently from a provider that expressly licenses that use.

### HivaEx

HivaEx historical or exported data is **not pre-approved** for training merely because it is visible in the app/site or accessible to an account.

Before ingestion into a training dataset, obtain and archive written confirmation from HivaEx that specifies:
- historical OHLC fields, instruments, intervals, and date range covered;
- permission to download, retain, transform, derive features, and use the data for internal AI/ML training and evaluation;
- whether redistribution, public display, commercial use, or publication of derived results is allowed;
- retention, attribution, rate limits, and any restrictions or revocation conditions.

Until that evidence is recorded, HivaEx data may be used only for the existing authorized application display/integration scope, not as a training corpus.

### Other providers and public datasets

A source is eligible only when its license or written permission explicitly covers the intended collection, storage, transformation, internal model training/evaluation, and any planned product use. Publicly reachable does not mean unrestricted.

Record source owner, canonical URL, acquisition date, license/permission evidence, symbol mapping, timezone, session definition, interval, OHLC units, adjustment policy, and checksum for every imported batch.

## Dataset integrity requirements

- Keep instruments separate: Iranian gold quote (mazaneh) must not be mixed with XAU/USD.
- Preserve source timestamps and original timezone; normalize timestamps in a separate field.
- Store raw source rows immutably; perform cleaning in a versioned derived dataset.
- Detect duplicates, missing intervals, out-of-order bars, impossible OHLC relationships, stale bars, and unexplained source changes.
- Never fabricate missing candles or volume. Mark missing/unknown values explicitly.
- Keep train, validation, and test splits chronological, with an embargo between splits; prevent look-ahead and leakage.
- Record dataset manifest, transformation version, label policy, and reproducible split boundaries.

## Release gate

A dataset cannot be used for model training until:
1. permission evidence is reviewed and stored;
2. provenance and schema are complete;
3. quality checks pass or documented exceptions are approved;
4. instrument/timeframe boundaries are verified;
5. chronological evaluation splits are reproducible.

A model cannot be described as trained or ready until a real model artifact, reproducible training record, held-out evaluation, runtime integration, and on-device inference evidence exist.

## References

- TradingView Terms of Use, especially section 3 (ownership, data redistribution, non-display usage) and section 12 (access and prohibited uses): https://www.tradingview.com/policies/
- TradingView widget data FAQ (states that chart data export is unavailable and that it does not provide an API giving access to its data): https://tr.tradingview.com/widget-docs/faq/data/

This document is a technical project policy, not legal advice. Obtain provider-specific written permission and qualified review where needed.
