# PADRA gateway deployment

This Worker is an HTTPS research gateway. It accepts only validated, user-supplied
closed-candle datasets and chart images. It does not execute trades or provide
order-routing functionality.

## 1. Prerequisites

- A Cloudflare account with Workers enabled.
- Node.js 22 or newer and npm.
- A separately operated identity provider that can issue short-lived JWTs.
- Provider API credentials, stored only as Worker secrets.

The Android app must obtain its access token through the identity provider's
supported sign-in flow. The Worker does not issue tokens. Do not put a JWT,
provider API key, shared signing secret, or other credential in the APK,
repository, chat, or a public configuration variable.

## 2. Install and run tests

From this directory:

```sh
npm install
npm test
npm run dev
```

Local development requests will be rejected unless valid environment bindings
and a correctly signed short-lived session token are supplied. Do not weaken
authentication to make local testing pass.

## 3. Configure secrets

Create a high-entropy HS256 signing secret of at least 32 bytes in the approved
secret-management system. Configure the identity provider to issue tokens with:

- `iss`: exactly the configured `PADRA_JWT_ISSUER`
- `aud`: the configured `PADRA_JWT_AUDIENCE`
- a non-empty `sub`
- `iat` and `exp`, with a lifetime no longer than 15 minutes
- `scope` containing `analysis:write`

The issuer and Worker must use the same secret through their respective secure
secret stores. Never transmit the signing secret to the Android client.

Set the following Worker secrets using the Cloudflare dashboard or Wrangler's
interactive secret command:

```sh
npx wrangler secret put OPENAI_API_KEY
npx wrangler secret put GEMINI_API_KEY
npx wrangler secret put PADRA_JWT_SECRET
```

Set non-secret configuration in the Worker environment:

- `PADRA_JWT_ISSUER`
- `PADRA_JWT_AUDIENCE`
- `ALLOWED_ORIGIN` (the exact trusted application/web origin, if applicable)
- Optional model identifiers: `OPENAI_MODEL`, `GEMINI_MODEL`

Use the identity provider's actual issuer and audience values. Do not invent
placeholders and do not deploy with authentication disabled.

## 4. Deploy

After the identity provider and secrets are configured and independently
verified:

```sh
npm run deploy
```

The deployment operator must verify the Worker URL, CORS policy, authentication
rejection for missing/expired/wrong-audience tokens, and successful authorized
requests using non-sensitive test data. Then configure the Android app with the
HTTPS Worker URL and integrate the provider's supported token acquisition and
refresh flow. The app must fail closed when no valid session is available.

## 4b. The bundled identity issuer (`backend/identity/`)

The repository now ships the separately-operated identity provider this
deployment guide always assumed. It is a SECOND Worker with NO vendor keys.

Deploy (own wrangler project, own URL):

```sh
cd backend/identity
npx wrangler secret put PADRA_DEVICE_KEY     # long-lived device credential; rotate to revoke
npx wrangler secret put PADRA_JWT_SECRET     # SAME VALUE as the gateway worker's secret
npx wrangler deploy
# after first deploy, set the non-secret vars (must match the gateway):
#   PADRA_JWT_ISSUER / PADRA_JWT_AUDIENCE in identity/wrangler.toml [vars]
```

Contract: `POST /v1/session` with `Authorization: Bearer <device key>` returns a
HS256 session JWT (≤ 900 s, scope `analysis:write`, iss/aud matching the
gateway). The Android app stores only: gateway URL, identity URL, device key,
and the HivaEx session token — all device-local (SharedPreferences), none in
the APK. Requests with an `Origin` header are only accepted from
`ALLOWED_ORIGIN`; native app requests carry no Origin and are authenticated by
the session JWT itself.


## 5. Production release gate

A successful Worker deployment alone does not mean the product's online AI
feature is ready. Do not mark the integration complete until all of these pass:

1. Identity-provider sign-in and token refresh on Android.
2. JWT issuer, audience, signature, expiry, and scope verification.
3. OpenAI and Gemini calls using server-side secrets.
4. End-to-end request/response contract tests against the deployed Worker.
5. Android coordinator integration and user-visible failure handling.
6. Privacy notice and explicit user action before chart images are uploaded.
7. No secrets in APK contents, logs, source control, or analytics.

The PADRA-owned model adapter is optional and remains unavailable until a
separately hosted, evaluated PADRA model endpoint is configured. It must not be
described as an existing trained model merely because the adapter is present.
