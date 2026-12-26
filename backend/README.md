# PADRA secure AI gateway (deployment template)

This folder contains a provider gateway template for simultaneous OpenAI + Gemini analysis. It is not deployed and does not make live provider calls from the Android app.

## Why this exists
- Vendor API keys stay in server-side environment secrets, never in the APK, Android preferences, logs, or public source.
- Both providers are queried concurrently and their independent responses are returned with provider labels.
- The mobile app must pass closed, timestamped market candles; the gateway rejects unordered, malformed, future-dated, or undersized candle sets.
- The gateway verifies short-lived HS256 JWTs, including signature, issuer, audience, expiry, subject and the analysis:write scope. It restricts configured browser origins, caps request bodies at 256 KB, and sends the Gemini key in a request header rather than its URL.
- The gateway does not create BUY/SELL instructions. The Android deterministic validator and consensus gate must validate provider evidence before presenting research bias.

## Required secrets and configuration
Set these only in the chosen hosting provider's secret manager:
- OPENAI_API_KEY
- GEMINI_API_KEY
- PADRA_JWT_SECRET (at least 32 bytes; shared only with the trusted identity issuer and gateway, stored in secret managers)
- PADRA_JWT_ISSUER (exact issuer claim expected in signed session tokens)
- PADRA_JWT_AUDIENCE (exact audience claim expected by this gateway)
- ALLOWED_ORIGIN (exact production app/web origin; configure deliberately)
Optional model names:
- OPENAI_MODEL (defaults to gpt-4o-mini)
- GEMINI_MODEL (defaults to gemini-2.0-flash)

Do not commit secret values. The gateway now verifies signed session JWTs but does not issue them; a trusted identity provider must issue short-lived tokens with sub, iss, aud, exp and analysis:write scope. Configure key rotation, rate limiting, abuse protection, privacy notice, provider retention review, monitoring, and a real origin policy before deployment. HS256 uses a shared signing secret; consider asymmetric verification (for example EdDSA/ES256) when a separate identity service is introduced. Never ship the JWT signing secret in the APK.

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


## Screenshot vision route (implemented, not deployed)

POST `/v1/analyze-image` accepts a JSON image payload:
- `imageBase64`: base64 image bytes, maximum decoded size 2 MiB
- `mimeType`: image/jpeg, image/png or image/webp; the gateway verifies the file signature
- optional `instrument`, `timeframe`, and `note`

The gateway sends the image to OpenAI vision and Gemini multimodal APIs concurrently, then validates a bounded descriptive JSON schema. The result is a visual interpretation only (trend impression, visible text, observations, possible levels and uncertainty); it is not a verified quote, not a candle-data feed, and not an entry/exit signal. Provider output remains untrusted.

The route has the same scoped JWT-session and origin checks as the candle route and a separate 2.9 MB encoded request cap. It does not log image bytes. This endpoint is source-code complete but is not deployed, and no provider requests are active. Deployment still requires a real user/session authentication design, rate limiting, privacy/retention review, configured secrets, and explicit cost approval. Do not embed the gateway token in the Android APK.


## PADRA-owned third AI provider

The text-analysis route now has a third, independent provider slot named `PADRA_LOCAL`. It calls a separately operated PADRA model service through `PADRA_AI_ENDPOINT`, authenticates with the server-only `PADRA_AI_API_KEY`, and labels the returned model with `PADRA_AI_MODEL`. The service must return either an assessment object or `{ modelVersion, assessment }` matching the same evidence-grounded schema as the other providers. The endpoint must use HTTPS. The gateway reports a provider-level failure when PADRA service configuration is absent; it does not pretend the provider is connected.

Required server secrets/configuration to activate the third provider: `PADRA_AI_ENDPOINT`, `PADRA_AI_API_KEY`, optional `PADRA_AI_MODEL`. This adapter is an integration seam only: a real PADRA-owned model service still must be built, hosted, evaluated, and configured. No model is included in this repository and no live PADRA AI call is active until that service exists.
