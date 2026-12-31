# PADRA Native AI — Foundation & Z.ai Implementation Brief

Status: foundation contract added; trained model and production inference runtime are **not yet present or verified**.

## Product architecture (four independent components)
1. PADRA deterministic analysis engine — existing Kotlin calculations and indicator/structure logic.
2. PADRA Native AI — a distinct locally executable model with its own artifact, runtime, version, health and evaluation.
3. External AI provider A (OpenAI gateway).
4. External AI provider B (Gemini gateway).

Do not rename the deterministic engine as AI. Do not remove, merge, silently disable or replace any of the four components.

## New contract
`PadraNativeAiRuntime` defines a local runtime boundary. `PadraNativeAiMetadata` requires model ID/version, runtime version, optional SHA-256 artifact digest, training timestamp, supported tasks and local-execution declaration. `PadraNativeAiHealth` exposes explicit availability states. A model is not READY merely because an adapter or enum exists.

## Required implementation by Z.ai
1. Inspect the complete repository and current branch before editing.
2. Implement a genuinely separate PADRA-owned model/runtime. Choose a small on-device inference format compatible with Android; document the model architecture, source/training dataset provenance, license, preprocessing, tokenizer/feature schema, artifact size, quantization and inference dependencies.
3. Do not fabricate training, evaluation, model weights, benchmark results or availability. If no suitable trained artifact exists, report that blocker and provide reproducible training/evaluation steps; never label a stub or rules engine as a trained AI.
4. Implement a dedicated adapter for `AiProviderMode.PADRA_LOCAL` using `PadraNativeAiRuntime`, while keeping external providers independently configurable.
5. Keep all four components separately selectable, observable and fault-isolated. One provider failing must not silently impersonate another.
6. Make model outputs auditable: request ID, model/runtime version, data snapshot timestamp, evidence IDs, limitations, latency and availability. Reject stale/mismatched evidence and malformed outputs.
7. Add deterministic tests for missing model artifact, unsupported task, invalid metadata/digest, inference exception, timeout, malformed output, stale input and provider isolation.
8. Add an evaluation harness with held-out, time-ordered datasets and leakage checks. Report task-specific metrics and limitations. Do not claim model quality from a few hand-picked examples.
9. Keep inference local; no API secrets in APK or repository. External AI credentials remain server-side.
10. Update the canonical handoff and status docs with exact files, model artifact provenance, tests, CI and remaining blockers.

## Safe product boundary
PADRA Native AI is for educational chart interpretation, evidence summarization, indicator explanations, data-quality diagnostics, scenario comparison and model disagreement explanations. It must not produce personalized executable trade instructions, orders, brokerage actions or money movement. Keep the existing read-only market-data architecture.

## Z.ai change permissions
Z.ai may refactor and improve analysis explanations, indicators, data validation, UI presentation and provider orchestration when supported by tests. It must preserve HivaEx, XAU/USD, CSV workflows, existing data adapters and all four independent components. No destructive rewrites, PR merges, releases, or secret commits. Work on this branch and open a reviewable PR.

## Acceptance criteria
- A real model artifact exists and its digest is verified.
- Runtime executes offline on a supported Android device.
- Health state accurately distinguishes missing artifact/runtime from READY.
- PADRA_LOCAL is proven independent from TechnicalAnalysisEngine and both external providers.
- Tests and on-device inference evidence are recorded.
- Documentation never describes a scaffold as a completed AI model.


## Current repository progress (2026-12-29)
- Added `PadraNativeAiRuntime.kt`: independent runtime interface, model metadata, artifact-digest validation and explicit health states.
- Added `PadraNativeAiRuntimeContractTest.kt`: metadata validation and health-state contract tests.
- This is a tested-contract target, not a trained model. No model artifact, inference engine, or on-device inference result is claimed yet.
- Z.ai may continue from this branch, replace/extend the runtime implementation and improve educational analysis components, provided the four-component separation and compatibility rules above are preserved.
- Next technical milestone: select a genuinely supported Android on-device inference runtime, add a versioned feature/input-output schema, supply a licensed and provenance-documented trained model artifact, then verify offline inference and held-out evaluation on device.
