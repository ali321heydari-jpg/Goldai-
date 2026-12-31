package com.goldai.analyst.analysis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Test

class PadraNativeAiRuntimeContractTest {
    private fun metadata(
        artifactDigest: String? = "a".repeat(64),
        trainedAtMillis: Long? = 1_700_000_000_000L,
        tasks: Set<AiTask> = setOf(AiTask.CHART_IMAGE_REVIEW)
    ) = PadraNativeAiMetadata(
        modelId = "padra-native-educational",
        modelVersion = "0.1.0",
        runtimeVersion = "android-local-0.1",
        artifactDigest = artifactDigest,
        trainedAtMillis = trainedAtMillis,
        supportedTasks = tasks,
        isLocallyExecutable = true
    )

    @Test
    fun validMetadataPassesContract() {
        assertNull(metadata().validationError())
    }

    @Test
    fun missingArtifactDigestIsAllowedBeforeArtifactPackaging() {
        assertNull(metadata(artifactDigest = null).validationError())
    }

    @Test
    fun malformedArtifactDigestIsRejected() {
        assertNotNull(metadata(artifactDigest = "not-a-sha256").validationError())
    }

    @Test
    fun negativeTrainingTimestampIsRejected() {
        assertNotNull(metadata(trainedAtMillis = -1L).validationError())
    }

    @Test
    fun emptyTaskSetIsRejected() {
        assertNotNull(metadata(tasks = emptySet()).validationError())
    }

    @Test
    fun blankModelIdentityIsRejected() {
        assertNotNull(metadata().copy(modelId = " ").validationError())
        assertNotNull(metadata().copy(modelVersion = "").validationError())
        assertNotNull(metadata().copy(runtimeVersion = "").validationError())
    }

    @Test
    fun healthStatesRemainExplicit() {
        assertEquals(
            PadraNativeAiAvailability.MODEL_ARTIFACT_MISSING,
            PadraNativeAiAvailability.valueOf("MODEL_ARTIFACT_MISSING")
        )
        assertEquals(
            PadraNativeAiAvailability.READY,
            PadraNativeAiAvailability.valueOf("READY")
        )
    }
}
