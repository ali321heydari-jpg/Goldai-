# PADRA Research Intelligence — Product and Technical Specification

Updated: 2026-12-21
Status: approved design direction; not yet implemented as a running service.

## Purpose

This document defines three connected first-party capabilities:
1. PADRA Research Memory — an auditable record of observations, model assessments and later outcomes.
2. AI Adjudication Lab — controlled comparison of OpenAI, Gemini and deterministic PADRA evidence.
3. Market Regime Classifier — a narrow PADRA-owned model that labels historical market conditions.

These capabilities support research, explanation and quality evaluation. They do not generate executable trade instructions or place orders.

## System relationship

Canonical market snapshot
  -> deterministic PADRA feature/evidence pipeline
  -> regime classification
  -> independent provider assessments
  -> adjudication and abstention
  -> immutable research-memory record
  -> later outcome attachment and evaluation

The regime label is contextual metadata, not a directional forecast. Provider consensus is not ground truth. Research memory stores both successful and unsuccessful assessments without rewriting history.

## 1. PADRA Research Memory

### Record types

- MarketSnapshotRef: instrument, timeframe, source ID, source unit, observed/received timestamps, freshness, candle finality, dataset hash and schema version.
- FeatureSnapshot: deterministic feature names/values, calculation version, input snapshot hash and provenance references.
- RegimeAssessment: regime label, probability vector if calibrated, model/version, feature window, generated time and limitations.
- ProviderAssessment: provider/model version, request ID, response timestamp, data-as-of timestamp, normalized assessment, cited evidence IDs and limitations.
- AdjudicationRecord: accepted/rejected/abstained state, rule version, disagreement summary and reasons.
- OutcomeRecord: evaluation horizon, outcome definition, later observation window, data source, result and censoring/missing-data state.
- EvaluationRun: dataset version, code/config hash, split definition, metrics and report artifact reference.

### Integrity rules

- Append-only: corrections create superseding records; never silently edit prior forecasts or outcomes.
- Every record has a stable ID, creation time, schema version and provenance.
- Store references and hashes where possible; avoid copying unnecessary raw data.
- Separate observed facts, deterministic calculations, model interpretations and later outcomes.
- Never treat an unavailable or stale observation as a valid outcome.
- Retention, deletion, user privacy and provider terms must be defined before production storage.
- Research memory must not learn from a future outcome before the relevant evaluation window closes.

### Initial scope

Start with local development fixtures and historical replay records. Add a durable backend store only after authentication, authorization, privacy, retention and backup policies are approved.

## 2. AI Adjudication Lab

### Inputs

- One versioned canonical snapshot and evidence bundle.
- Deterministic PADRA calculations.
- OpenAI and Gemini outputs normalized to the same schema.
- Optional PADRA-local model output when a real inference adapter exists.

### Evaluation dimensions

- Schema validity and request/data timestamp match.
- Evidence grounding: each cited evidence ID must exist in the supplied bundle.
- Agreement and disagreement by assessment dimension.
- Contradiction and missing-data coverage.
- Abstention correctness when evidence is insufficient.
- Calibration only after confidence values are empirically calibrated.
- Latency, failure rate and cost per completed research task.

### Decision policy

- Keep provider outputs separate; do not average prose or confidence scores.
- Deterministic PADRA facts outrank model-generated claims about calculated values.
- A provider disagreement is surfaced, not hidden.
- Missing provider, invalid evidence, stale timestamps or ambiguous input results in explicit abstention.
- Majority agreement is recorded as agreement, not proof of correctness.
- The lab must retain per-provider outputs for later scoring against matured outcomes.

### UI concept

A comparison workspace with columns for PADRA deterministic evidence, OpenAI, Gemini and adjudication. Each claim can be expanded to show source candle/time, supporting evidence, counter-evidence, limitations and validation status.

## 3. Market Regime Classifier

### First narrow task

Classify a completed historical window into descriptive states:
- TRENDING: persistent directional movement under a predeclared trend-efficiency criterion.
- RANGING: low directional efficiency and repeated mean reversion within a bounded range.
- HIGH_VOLATILITY: realized range/volatility elevated relative to a trailing, past-only baseline.
- LOW_VOLATILITY: realized range/volatility subdued relative to a trailing, past-only baseline.
- UNCLASSIFIED: insufficient, invalid, conflicting or out-of-distribution data.

The first four labels may overlap conceptually. The implementation must therefore either define a documented precedence rule or use a multi-label target. Do not force mutually exclusive classes without evidence that the taxonomy is coherent.

### Candidate deterministic features

- Rolling realized range and ATR-normalized range.
- Directional efficiency over fixed historical windows.
- EMA slope normalized by ATR.
- Return dispersion and range compression/expansion.
- ADX only if independently implemented and validated.
- Volume/profile features only where volume provenance and semantics are reliable.

All features must be computed from data available at the classification timestamp. No centered windows or future candles.

### Label protocol

- Define windows and thresholds before inspecting holdout results.
- Prefer deterministic, reproducible weak labels for the baseline, followed by human-reviewed samples.
- Record annotator guideline version and ambiguous cases.
- Permit UNCLASSIFIED; do not force a label when evidence is weak.
- Measure inter-annotator agreement on reviewed samples.
- Do not use future returns as direct regime labels; future data may be used only for separately defined outcome evaluation after the label timestamp.

### Dataset and validation

- Preserve instrument, timeframe, source, unit, candle finality and dataset lineage.
- Split chronologically into train, validation and untouched test periods; add a gap/embargo at boundaries at least as large as the maximum feature/label horizon.
- Keep instruments or market periods grouped where needed to prevent near-duplicate leakage.
- Use walk-forward evaluation and a final out-of-time holdout.
- Compare against simple deterministic rules and majority-class baselines.
- Report per-class precision/recall/F1, macro-F1, confusion matrix, calibration where applicable, coverage/abstention, stability by instrument/timeframe/regime and drift.
- Evaluate false transitions and label persistence; avoid noisy regime flicker.
- No training run is authorized until lawful data provenance/licensing and a sufficient sample are established.

### Deployment gate

A model is not PADRA_LOCAL merely because a provider enum exists. It becomes a PADRA-owned classifier only when reproducible weights/artifact, dataset lineage, training code/config, evaluation report, model card and tested inference adapter are committed and versioned.

## Delivery sequence

1. Finalize schema and evidence bundle versions.
2. Build Research Memory as an append-only local/replay ledger.
3. Add adjudication fixtures and scoring tests using mocked provider responses.
4. Implement deterministic regime labels and a baseline evaluator.
5. Curate a licensed historical dataset and manually review a sample.
6. Train a narrow classifier only if the baseline and data volume justify it.
7. Add backend persistence and UI after security/privacy gates.
8. Add PADRA-local inference only after reproducible out-of-time evaluation.

## Acceptance criteria

- Every stored assessment can be reconstructed from a versioned input snapshot and code/model versions.
- No historical assessment is overwritten when later outcomes arrive.
- Provider disagreement and abstention are visible and testable.
- Regime labels are reproducible, timestamp-safe and leakage-tested.
- Evaluation reports include baselines, per-class metrics and an untouched temporal holdout.
- No feature is described as implemented until code, tests and runtime evidence exist.

## Current implementation status

All three capabilities are design additions only. The repository currently has no durable Research Memory service, no adjudication UI/lab, no trained regime classifier and no PADRA-local inference adapter.
