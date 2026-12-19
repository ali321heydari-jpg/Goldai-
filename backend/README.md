# PADRA secure AI gateway (deployment template)

This folder contains a provider gateway template for simultaneous OpenAI + Gemini analysis. It is not deployed and does not make live provider calls from the Android app.

## Why this exists
- Vendor API keys stay in server-side environment secrets, never in the APK, Android preferences, logs, or public source.
- Both providers are queried concurrently and their independent responses are returned with provider labels.
- The mobile app must pass closed, timestamped market candles; the gateway rejects unordered, malformed, future-dated, or undersized candle sets.
- The gateway does not create BUY/SELL instructions. The Android deterministic validator and consensus gate must validate provider evidence before presenting research bias.

## Required secrets and configuration
Set these only in the chosen hosting provider's secret manager:
- OPENAI_API_KEY
- GEMINI_API_KEY
- ALLOWED_ORIGIN (exact production app/web origin; configure deliberately)
Optional model names:
- OPENAI_MODEL (defaults to gpt-4o-mini)
- GEMINI_MODEL (defaults to gemini-2.0-flash)

Do not commit secret values. Do not deploy until authentication, rate limiting, abuse protection, privacy notice, provider retention review, and a real origin policy are configured. The starter worker currently demonstrates the provider transport boundary; it is not production-ready authentication.

## Request contract
POST /v1/analyze with JSON:
- instrument: XAUUSD | GOLD18_IR | MELTED_GOLD_IR
- timeframe: M1 | M5 | M10 | M15 | M30 | H1 | H2
- asOfMillis: trusted feed timestamp in milliseconds
- source: named market-data source
- candles: 50–500 closed candles with t/o/h/l/c and optional v
- indicators: optional calculated EMA20/EMA50/RSI14/ATR14
- note: optional user context

The mobile client must not upload private chart screenshots/audio unless the user explicitly chooses that action and the privacy/retention policy is presented. Provider output is untrusted until schema, timestamp, evidence-reference and consensus validation succeeds.

## Zero-cost rule
No hosting or provider call is active until the user explicitly authorizes a deployment/provider budget and supplies credentials through a secure secret manager. Free tiers can change and are not assumed.
