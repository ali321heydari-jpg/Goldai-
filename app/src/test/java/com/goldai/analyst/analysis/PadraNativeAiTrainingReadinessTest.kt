package com.goldai.analyst.analysis

import org.junit.Assert.*
import org.junit.Test

class PadraNativeAiTrainingReadinessTest {
    private fun manifest() = PadraTrainingDatasetManifest(
        datasetId = "sample-market-regimes", version = "1.0.0",
        sourceDescription = "Documented historical OHLC source", sourcePermission = "Permission documented",
        instrument = "XAU_USD", timeframe = "5m", timestampBasis = "UTC",
        firstTimestampMillis = 1_000L, lastTimestampMillis = 10_000L, candleCount = 100,
        missingDataPolicy = "Reject malformed rows; preserve gaps", labelPolicy = "Independent past-only regime review",
        collectionRevision = "git:abc123", trainCount = 60, validationCount = 15,
        heldOutTestCount = 15, embargoCount = 10
    )
    @Test fun completeManifestIsEligible() { assertTrue(manifest().isTrainingEligible) }
    @Test fun manifestRequiresPermissionAndChronologicalRange() {
        val invalid = manifest().copy(sourcePermission = "", lastTimestampMillis = 1_000L)
        assertFalse(invalid.isTrainingEligible); assertTrue(invalid.validationErrors().size >= 2)
    }
    @Test fun manifestRejectsSplitLargerThanDataset() {
        val invalid = manifest().copy(trainCount = 90, validationCount = 20)
        assertTrue(invalid.validationErrors().any { it.contains("بیشتر") })
    }
    @Test fun metadataOnlyContractCannotMarkNativeAiReady() {
        val evidence = PadraNativeAiReleaseEvidence(null, null, null, false, false, null)
        assertFalse(evidence.isReady); assertEquals(6, evidence.readinessErrors().size)
    }
    @Test fun readyRequiresAllReleaseEvidence() {
        val digest = "a".repeat(64)
        val evidence = PadraNativeAiReleaseEvidence(digest, digest, "litert-2.x", true, true, manifest())
        assertTrue(evidence.isReady)
    }
    @Test fun invalidManifestBlocksReadinessEvenWithModelFiles() {
        val digest = "b".repeat(64)
        val evidence = PadraNativeAiReleaseEvidence(digest, digest, "litert-2.x", true, true, manifest().copy(sourcePermission = ""))
        assertFalse(evidence.isReady)
    }
}
