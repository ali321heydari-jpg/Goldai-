# PADRA Native AI — Model Contract v1

## Runtime decision

Use **Google LiteRT 2.x CompiledModel API** as the first Android inference-runtime candidate. The official Android guidance identifies CompiledModel as the modern API for CPU/GPU/NPU inference and retains the older Interpreter API for compatibility. Do not add a runtime dependency until a real compatible model artifact and a buildable adapter are ready; this avoids shipping an unused dependency.

References:
- https://developers.google.com/edge/litert/android
- https://developers.google.com/edge/litert/overview

## Model task

The independent PADRA model classifies chart context for educational explanation:
- TRENDING
- RANGING
- HIGH_VOLATILITY
- UNCERTAIN

It does not output buy/sell instructions, entries, targets, stops, or order actions. It is separate from the deterministic TechnicalAnalysisEngine and from the OpenAI/Gemini provider adapters.

## Tensor contract v1

- Input tensor: `chart_features`, shape `[1, 12]`, float32.
- Output tensor: `market_regime`, shape `[1, 4]`, float32 probabilities.
- Output class order: TRENDING, RANGING, HIGH_VOLATILITY, UNCERTAIN.
- Feature order is frozen in `PadraNativeAiModelContract.featureNames`.
- Feature values must be normalized using training-set statistics packaged with the model; no normalization statistics may be fitted on evaluation/test data.
- Output probabilities must be finite, in [0,1], and sum to 1 within tolerance.
- Every output must retain the exact input data timestamp.

## Required training and acceptance gates

1. Build a documented, legally usable, provenance-tracked candle dataset. Record market, source, timeframe, collection window, missing-data policy and license/permission.
2. Define labels independently of future data leakage. Split chronologically into train, validation and held-out test periods.
3. Fit preprocessing only on the training partition; package the exact feature order and normalization parameters.
4. Compare against simple baselines and report per-class precision/recall, macro-F1, calibration, confusion matrix, and performance by market/timeframe.
5. Export a compatible LiteRT artifact and record SHA-256, model version, training code revision, dataset manifest, label policy, quantization and runtime version.
6. Verify real on-device inference on supported Android hardware, including CPU fallback, cold/warm latency, memory use, malformed inputs and stale timestamps.
7. Do not mark the Native AI as READY until the artifact is present, digest-verified, runtime-loaded and inference tests pass.

## Current implementation status

The Kotlin input/output schema and validation tests are implemented. There are still no trained weights, normalization artifact, LiteRT dependency, runtime adapter, or on-device inference result. Therefore PADRA Native AI remains NOT_INSTALLED / MODEL_ARTIFACT_MISSING, not READY.
