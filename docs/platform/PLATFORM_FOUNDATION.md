# PADRA Shared Platform Foundation

Status: architecture foundation for phased implementation. This document defines reusable boundaries; it does not claim that future platform services already exist.

## 1. Objective

PADRA Gold AI Analyst is the first product. It must reach a usable release without waiting for the wider ecosystem. New code should avoid decisions that would force future PADRA products to be rewritten.

The strategy is **modular first, distributed when justified**:
- Keep the current Android product small and testable.
- Define stable domain and API contracts before adding providers or external services.
- Extract shared capabilities only when a second real product needs them.
- Do not create empty modules, idle microservices, or cloud infrastructure merely to look enterprise-ready.

## 2. Planned product domains

These are strategic product boundaries, not claims of current implementation:

| Product/domain | Primary responsibility |
|---|---|
| PADRA Markets / Gold AI Analyst | Market data, charting, deterministic analysis, research journal and evaluation |
| PADRA Personal Agent | Permissioned planning and multi-step task execution across approved tools |
| PADRA Search | Source-grounded web, news, technical and business research |
| PADRA Media AI | Image, document, audio and video workflows |
| PADRA Knowledge Vault | Private notes, files, saved research and project knowledge |
| PADRA Decision Lab | Assumptions, alternatives, risk, scenarios and post-decision review |
| PADRA Social / Research Rooms | Profiles, community, collaboration, moderation and creator tools |
| PADRA Academy | Learning paths, lessons, progress and educator tools |
| PADRA Cybersecurity / Trust Centre | Security awareness, transparency, privacy and service status |
| PADRA Ventures | Founder/investor discovery and permissioned introductions |
| PADRA Workflow Studio | User-authorized automations with approvals, logs and rollback |
| PADRA Business OS | Tenant-isolated small-business workflows |
| PADRA Developer Platform / Agent Marketplace | Versioned APIs, scoped integrations and vetted specialist agents |

Each domain owns its business rules and data. Shared identity and navigation do not imply unrestricted access to private data.

## 3. Shared platform capabilities

Implement these only when a real product phase requires them.

### Identity and account control
- One PADRA account across web and mobile.
- Secure recovery, optional MFA/passkeys, device/session registry and revocation.
- Server-side authorization; no client-only entitlement decisions.
- Concurrent sessions governed by transparent account policy.

### Tenant, workspace and permission model
- Personal workspaces by default; organization/business workspaces are separate tenants.
- Every resource has an owner/tenant, classification, retention policy and explicit access policy.
- Cross-product access uses scoped grants, not implicit trust.
- Private files, media, agent memory, research and social content remain separate unless the user explicitly shares them.

### AI Gateway and model registry
- Clients call PADRA-owned API contracts; model-vendor credentials are never embedded in mobile apps.
- Provider adapters are replaceable; a future PADRA-hosted or PADRA-trained model can implement the same contract.
- Record model, prompt, policy and schema versions for reproducibility.
- Enforce cost limits, redaction, rate limits, retries and provider fallback server-side.

### Agent runtime and tool registry
- Agents are permissioned orchestrators, not unrestricted account operators.
- Standard lifecycle: plan → preview → authorize → execute → verify → report.
- Tools declare schemas, risk level, required scopes, rate limits and audit requirements.
- Consequential actions require explicit confirmation; pause and revoke are always available.
- No silent financial trading, money movement, account-security changes or irreversible external commitments.

### Search and knowledge
- Search returns source identity, URL, timestamp, retrieval time and citation spans where available.
- Knowledge Vault is private by default and supports export, retention and deletion.
- Retrieval respects tenant, document, connector and field-level permissions before content reaches a model.
- Search synthesis distinguishes sourced facts, inference and unknowns.

### Data, events and API conventions
- Use canonical IDs and UTC instants; localize only at presentation boundaries.
- Version public API schemas and persisted contracts.
- Use idempotency keys for retried writes and stable request/correlation IDs across services.
- Events carry event ID, event type/version, occurred-at time, tenant context, actor, correlation ID and schema version.
- Provider-specific payloads remain inside adapters; domain contracts stay provider-neutral.

### Billing, entitlements and ledgers
- Subscription entitlements are authoritative on the server.
- Payment webhooks are verified, idempotent and reconciled against an auditable ledger.
- Billing, creator payouts, referral rewards and any future regulated financial ledger are separate accounting domains.
- Payment credentials and signing keys never belong in mobile apps or source control.

### Trust, audit and operations
- Least privilege, encryption, key rotation, audit logs, backups, restore tests and incident response.
- Separate operational telemetry from private user content; minimize collection and retention.
- Use feature flags and staged rollout for risky changes.
- Publish measured availability, data freshness and AI evaluation methodology; never claim untested guarantees.

## 4. Dependency direction

Preferred dependency flow:

`Product UI → Product application/use-cases → Domain contracts`

`Adapters (market providers, storage, AI vendors, connectors) → Domain contracts`

`PADRA API → Application services → Domain contracts`

A product domain must not import another product's database or internal implementation. Cross-domain collaboration happens through versioned APIs or events with explicit authorization.

## 5. Initial repository and deployment strategy

For the first release:
- Keep the existing Android application and its deterministic analysis packages.
- Keep provider-neutral Kotlin contracts and pure calculation code independently testable.
- Do not add a backend framework, database, authentication SDK or model SDK to the APK until there is a concrete implementation need.
- Keep provider/model credentials server-side when the backend phase begins.
- Start with a modular backend deployment when needed; split into independently deployed services only after measured scaling, security or ownership requirements justify it.
- Keep mobile and web clients as consumers of the same versioned API contracts.

Backend hosting, database, queues, search engine and model-serving technology remain open until cost, regional availability, privacy and operational constraints are evaluated.

## 6. Localization and international operation

- Separate UI locale from market, instrument, venue, currency and timezone configuration.
- Use stable translation keys; no business logic based on translated labels.
- Support RTL/LTR, locale-aware dates/numbers, Unicode-safe search and per-market session calendars.
- Keep legal, tax, payment, data-residency and product-availability policies configurable by jurisdiction.
- Do not assume technical availability means legal availability in every country.

## 7. Implementation sequence that does not slow the first product

### Now — documentation and safe seams only
- Preserve provider-neutral domain boundaries.
- Keep analysis and media contracts versioned and testable.
- Keep demo data visibly labelled and excluded from live analysis.
- Add source provenance, freshness and UTC timestamps to future data adapters.
- Avoid empty future-product modules and unnecessary dependencies.

### After Gold AI Analyst's first usable release
1. Add a minimal PADRA backend/API boundary for authenticated data and AI requests.
2. Add identity, session control and user-owned workspaces when cross-device sync is implemented.
3. Add AI Gateway and model registry for the first real AI feature.
4. Add Agent Runtime and tool registry for the first low-risk personal-agent workflows.
5. Add Search and Knowledge Vault with strict source/tenant permissions.
6. Add billing, Social, Ventures, Business OS, Academy and Marketplace only after separate user validation and launch gates.

## 8. Non-negotiable architecture decisions

- No API secrets in APK, Git history or public client configuration.
- No synthetic or stale market data presented as live.
- Model output never silently overwrites raw quotes, candles or deterministic calculations.
- No cross-product access to private user data by default.
- No autonomous trade execution in the analysis product.
- No microservice proliferation before operational need.
- No AI self-modification of production models; model releases require evaluation, approval and rollback.
- Every feature has a testable acceptance criterion and a clear statement of what is not implemented.
