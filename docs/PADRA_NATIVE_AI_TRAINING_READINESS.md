# PADRA Native AI — Training Data and Release Gate

## Current finding

The repository already contains a deterministic, past-only market-regime baseline (MarketRegimeClassifier) and chronological evaluation utilities (MarketRegimeEvaluation). They are useful baselines, not a learned neural model. The baseline explicitly reports that its labels are threshold-based and not calibrated probabilities.

## Dataset requirements

A real training run must have a manifest recording source and documented permission/licensing basis; instrument, timeframe, timestamp basis and observed date range; candle count and missing-data policy; independent label policy and code revision; chronological train/validation/held-out-test counts and embargo count.

No sample candles or labels are fabricated in this repository. Imported CSV data must retain source metadata and be checked for gaps, duplicates, invalid OHLC values, mixed instruments and mixed timeframes before entering a training dataset.

## Split and evaluation

Do not shuffle time-series rows. Split chronologically, use an embargo at partition boundaries where overlapping windows could leak information, and keep the held-out test period untouched until model selection is complete. Compare the learned model against the existing deterministic regime baseline. Report per-class precision/recall/F1, macro-F1, coverage, calibration and performance by instrument/timeframe.

## Release gate

PadraNativeAiReleaseEvidence prevents the component from being marked READY unless all of the following exist: a SHA-256-identified model artifact; a separately identified normalization artifact; a recorded runtime version; successful real on-device inference; a passed held-out chronological evaluation; and a valid provenance manifest.

A passing unit test of these metadata checks does not itself mean a model exists. The status remains NOT_INSTALLED / MODEL_ARTIFACT_MISSING until the real artifact and device inference are present.

## Android inference runtime

Google's current LiteRT Android documentation recommends the CompiledModel API. For a smaller app where Google Play services are available, its LiteRT runtime is a candidate; a bundled runtime is preferable only when deployment constraints require it. Select and implement one only after the actual model format, target devices and distribution constraints are confirmed. Initialize off the main thread and reuse model/buffer instances.

References:
- https://developers.google.com/edge/litert/android
- https://developers.google.com/edge/litert/overview
