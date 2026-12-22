# PADRA Platform Foundation Blueprint

Status: architecture baseline for future implementation. This document does not claim that planned services or products exist.

Last reviewed: 2026-12-19

## 1. Delivery rule

The first deliverable remains **Padra Gold AI Analyst**. Platform preparation must not delay its market-data, charting, analysis, media, or Android release work.

Allowed in parallel now:
- Architecture decisions and interface specifications.
- Naming, ownership, versioning, security, privacy, and interoperability rules.
- Build/test automation and documentation that do not add runtime cost.
- Small refactors only when they directly reduce risk in the current Android product.

Deferred until justified by a real product requirement:
- Deployable identity, billing, search, social, agent, marketplace, or media services.
- Empty Gradle modules, placeholder microservices, Kubernetes, service mesh, event bus, or distributed databases.
- Cross-product UI, subscription screens, or speculative SDK dependencies.

Prefer a **modular monolith / clean architecture first**, with explicit ports and adapters. Extract a service only when independent deployment, scaling, security boundary, team ownership, or legal separation makes it necessary.

## 2. Product portfolio and boundaries

PADRA is the parent platform and brand. Products are separate experiences that consume shared platform capabilities through documented APIs; they are not screens bundled into one oversized application.

| Product / capability | Responsibility | Current status |
|---|---|---|
| Padra Gold AI Analyst | Gold-market research, charting, educational analysis, media cases | First product; active Android prototype |
| PADRA Personal Agent | Permissioned planning, research, and user-approved workflows | Strategic plan |
| PADRA Search | Source-grounded web, news, knowledge, and business research | Strategic plan |
| PADRA Media AI | Image, document, audio, and video understanding/creation | Strategic plan; Gold media contract exists |
| PADRA Social | Profiles, posts, learning/research communities, moderation | Strategic plan |
| PADRA Academy | Structured multilingual learning | Strategic plan |
| PADRA Ventures | Founder/investor discovery and permissioned collaboration | Strategic plan |
| PADRA Developer Platform | Versioned APIs, SDKs, webhooks, sandbox, metering | Strategic plan |
| PADRA Business / Workflow tools | Business workspaces and user-authorized automation | Strategic plan |
| PADRA Marketplace | Discovery of agents, integrations, and reusable workflows | Strategic plan |

Names are working product names. Launch scope, legal entity structure, and regional availability require later validation.

## 3. Shared platform capabilities

These are capability boundaries, not a requirement to create a service for each item immediately.

### 3.1 Identity and access
- One PADRA identity across products when account infrastructure is introduced.
- Verified email and unique username; secure password hashing; account recovery; optional MFA/passkeys.
- Short-lived access tokens and rotating/revocable refresh sessions.
- Device/session inventory and individual/global session revocation.
- Server-side authorization, tenant isolation, role-based access, and scoped consent.
- One account entitlement across devices; product entitlements remain server-authoritative.
- Do not implement authentication or premium access as client-only checks.

### 3.2 API and integration boundary
- All cross-product calls use versioned, documented APIs.
- Keep provider-specific DTOs, credentials, rate limits, and error formats inside adapters.
- Use stable canonical identifiers and explicit units, locale, timezone, timestamps, and provenance.
- Define pagination, idempotency, timeouts, retry policy, rate limits, and structured error envelopes before public API release.
- Backward-incompatible changes require a new API major version and a migration window.
- Webhooks are signed, replay-protected, retried safely, and observable.
- Never expose private user data or licensed provider data beyond its permitted scope.

### 3.3 AI Gateway and model routing
- Clients call a PADRA-controlled backend contract, never a model vendor directly.
- Provider/model selection, credentials, cost limits, redaction, retries, fallbacks, and audit metadata stay server-side.
- Every AI response records provider/model version, contract version, request correlation ID, and applicable evidence references.
- Keep deterministic calculations separate from probabilistic model interpretation.
- Support future hosted, self-hosted, or PADRA-trained models behind the same contract.
- Model output is untrusted until schema-validated and checked against authorization and evidence.

### 3.4 Agent runtime
- Agent lifecycle: **plan → preview → authorize → execute → verify → report**.
- Tools are registered with typed input/output schemas, explicit scopes, timeouts, and risk classifications.
- Least privilege and short-lived delegated credentials; no ambient access to every connected account.
- Require explicit confirmation for sending, publishing, spending, deleting, changing security settings, or making external commitments.
- Provide pause, revoke, audit history, and undo/compensation where possible.
- Treat webpages, files, search results, and media as untrusted input; defend against prompt injection and tool-output instruction attacks.
- No silent financial trades, order placement, fund transfers, or changes to account recovery/ownership.

### 3.5 Search and knowledge
- Search adapters preserve source URL, publisher, publication/update time, retrieval time, language, region, licence/usage constraints, and content type.
- AI synthesis distinguishes sourced facts, inference, and unknowns; citations must resolve to the underlying source.
- Never imply exhaustive coverage or fabricate sources.
- User/project knowledge is permissioned, exportable, deletable under the published retention policy, and isolated by tenant.
- Search indexing must respect access restrictions, copyright, provider terms, and deletion propagation.

### 3.6 Media pipeline
- Media ingestion, metadata extraction, OCR/transcription, model interpretation, and storage are separate stages.
- Preserve asset identity, source, timestamps, order, transformations, and confidence.
- Validate file type, size, duration, frame count, and processing budget before expensive work.
- Make consent, retention, deletion, and processing location clear before upload.
- Failed or unreadable content remains unknown; do not infer missing text or values.

### 3.7 Trust, privacy, and operations
- Data minimization, purpose limitation, explicit consent, retention schedules, export/deletion workflows.
- Separate identity, billing, media, community, market research, and any future regulated financial-service data.
- Encrypt data in transit and at rest; use managed secrets and key rotation.
- Audit privileged actions; minimize sensitive logs and define retention.
- Backups, restore tests, incident response, status reporting, security review, and staged rollout.
- Feature flags and server-side entitlements; never hide safety-critical warnings behind a paywall.

## 4. Canonical cross-product primitives

Introduce only when a real implementation needs them; keep definitions provider-neutral.

- `UserId`, `TenantId`, `WorkspaceId`, `ProductId`
- `RequestId` / correlation ID and idempotency key
- `Locale` independent of market, currency, instrument, and timezone
- `Timestamp` stored in UTC; localized only for presentation
- `SourceProvenance` (provider, source ID/URL, observed time, retrieved time, licence/status)
- `EvidenceReference` and confidence/uncertainty metadata
- `SchemaVersion` and algorithm/model version
- `PermissionScope`, `ConsentRecord`, `AuditEvent`
- `Entitlement` as server-authoritative product/feature access
- `JobStatus` for asynchronous work (queued, running, succeeded, failed, cancelled)

Do not force market-specific concepts such as candles, price units, or trading venues into generic identity/agent contracts.

## 5. Target dependency direction

For each product:

`UI → Application use-cases → Domain contracts`

`Adapters → Domain contracts`

`Backend API → Application services → Domain contracts`

The domain must not depend on Android, Compose, a database vendor, a cloud provider, a search provider, or an AI SDK.

Shared platform capabilities are consumed through interfaces. Product-specific business rules remain owned by the product.

## 6. Suggested repository evolution

Do not perform a broad directory migration during the two-week Gold release window. Move code only when tests protect behavior and the change is necessary.

Target logical layout:

```text
apps/
  android-gold/
  web-gold/                 # later
backend/
  api/                      # later; deployable only when needed
  workers/                  # later; async media/analysis jobs
packages/
  contracts/                # versioned cross-service schemas
  domain/                   # provider-neutral shared primitives
  sdk/                      # later, generated/public SDKs
products/
  gold/
  agent/
  search/
  media/
  social/
docs/
  architecture/
  adr/
```

This is a target map, not an instruction to create empty folders or modules now. The current Android project remains in place until an incremental migration is justified.

## 7. Implementation sequence and gates

### Gate A — First product (current priority)
1. Stabilize the Android shell and approved brand assets.
2. Integrate and validate licensed market-data sources and real historical candles.
3. Build real charting and indicator display.
4. Add evidence-based multi-timeframe analysis, fair-value inputs, and news provenance.
5. Connect media analysis through a secure backend gateway.
6. Verify RTL, accessibility, privacy disclosures, crash behavior, and device smoke tests.
7. Publish a clearly labelled beta APK; no live trade execution.

### Gate B — Platform minimum viable foundation
Start only after Gate A is stable, except for documentation and CI work that has no runtime impact:
1. Versioned API/error conventions and OpenAPI/JSON Schema validation.
2. Backend deployment/secrets/configuration baseline.
3. Identity, sessions, consent, and tenant authorization.
4. AI Gateway and model registry.
5. Agent tool registry and approval/audit workflow.
6. Search provenance and project knowledge.
7. Observability, backups, incident response, and security testing.

### Gate C — New products
Build one product at a time on proven shared capabilities:
1. PADRA Personal Agent.
2. PADRA Search and knowledge workspace.
3. PADRA Media AI.
4. PADRA Academy and moderated Social/research community.
5. PADRA Ventures and Business/Workflow tools.
6. Developer Platform and curated Marketplace.

The order may change only after user validation, feasibility, legal review, and a clear business case.

## 8. Decisions that must not be reversed casually

1. **Gold remains first.** Do not divert the release team into other product implementations.
2. **No speculative microservices.** Modular monolith first; extract only for a measurable reason.
3. **No vendor lock-in.** AI, data, search, storage, and payments sit behind replaceable adapters.
4. **No secrets in clients or source control.**
5. **No cross-product data access by default.** Consent and authorization are explicit.
6. **No unverified claims.** Planned capabilities are labelled planned; demo data is labelled demo.
7. **No unsafe agent autonomy.** Consequential actions require preview and confirmation.
8. **No opaque AI authority.** Deterministic evidence, model interpretation, and uncertainty remain distinguishable.
9. **International by design.** Locale is independent of market configuration; RTL/LTR and timezones are first-class.
10. **Ship vertical slices.** A complete, tested user capability is preferred over many unfinished modules.

## 9. Parallel work policy

Work that may proceed alongside Gold without affecting app performance:
- Maintain this architecture blueprint and concise ADRs.
- Add CI checks for formatting/schema/docs only when they are fast and stable.
- Define provider-independent schemas and test fixtures only when they support an active Gold feature.
- Review licensing, regional availability, privacy, and cost for future providers.

Work that must not run in parallel during the first release:
- Building PADRA Social, Ventures, Marketplace, or a full Personal Agent.
- Introducing backend infrastructure without a Gold requirement.
- Adding heavy Android dependencies for future features.
- Large package/module migrations or UI redesign unrelated to release acceptance.

## 10. Definition of ready for a future shared service

A proposed shared capability is ready to implement only when:
- At least two real product use-cases require it, or one product has a compelling security/operational boundary.
- Owner, data classification, retention, authorization, and failure behavior are documented.
- API schema, compatibility policy, and tests exist.
- Deployment, monitoring, backup, rollback, and incident ownership are defined.
- Operating cost and provider/legal constraints are understood.
