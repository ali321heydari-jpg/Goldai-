# ADR-0001: Modular Monolith First, Extract Services by Evidence

- Status: Accepted
- Date: 2026-12-19
- Scope: PADRA platform and first-party products

## Context

PADRA is intended to grow from Padra Gold AI Analyst into a multi-product international ecosystem. The first product is still in active development with a limited delivery window and constrained engineering resources. Premature microservices would add deployment, networking, observability, security, and operational work before there are independent product workloads to justify them.

## Decision

1. Keep the current Gold Android application stable and ship it before starting other product implementations.
2. Define clean domain/application/adapter boundaries and versioned contracts before sharing capabilities.
3. Start future backend capabilities as a modular monolith with clear internal module ownership.
4. Extract a capability into an independently deployed service only when independent scaling, security/legal isolation, availability, team ownership, or release cadence provides a measurable benefit.
5. Keep AI, market data, search, storage, and payment providers behind replaceable adapters.
6. Do not create empty modules, placeholder services, or heavy runtime dependencies solely to signal future readiness.

## Consequences

### Positive
- Less operational overhead and faster first-product delivery.
- Shared contracts can evolve without binding product domains to vendors.
- Service extraction remains possible without committing to distributed systems prematurely.
- The architecture supports separate products and clients while preserving product ownership.

### Trade-offs
- The initial backend may need careful internal boundaries to avoid a monolith becoming tightly coupled.
- Extraction later requires contract tests, observability, and explicit data ownership.
- Some capabilities must remain duplicated at the edge until a genuine shared service exists.

## Guardrails

- Every cross-boundary contract is versioned and tested.
- No client contains provider secrets or authoritative entitlement checks.
- Tenant and user data are isolated; cross-product access is permissioned.
- Agent actions with external consequences require preview, explicit authorization, verification, and audit.
- Product plans are not represented as implemented features.

## Implementation timing

Documentation and low-cost CI improvements may proceed alongside Gold. Runtime platform services and other product implementations wait until Gold's release gate is stable, unless a specific Gold requirement justifies them.

See [PADRA Platform Foundation](../platform/PADRA_PLATFORM_FOUNDATION.md) for the detailed capability map and phased implementation plan.
