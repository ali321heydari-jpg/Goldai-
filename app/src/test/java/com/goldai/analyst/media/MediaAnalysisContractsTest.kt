package com.goldai.analyst.media

import com.goldai.analyst.market.Timeframe
import org.junit.Assert.*
import org.junit.Test

class MediaAnalysisContractsTest {
    private fun image(id: String = "img-1") = MediaAsset(id, MediaKind.IMAGE, "image/png", 1024L)
    private fun video() = MediaAsset(
        "vid-1", MediaKind.VIDEO, "video/mp4", 2048L, 10_000L,
        listOf(FrameTimestamp(1_000L), FrameTimestamp(5_000L))
    )
    private fun request(vararg assets: MediaAsset) = MediaAnalysisRequest(
        "req-1", assets.toList(), "XAU/USD", Timeframe.M5
    )

    @Test fun acceptsSupportedImageAndVideoAssets() {
        assertNull(image().validationError())
        assertNull(video().validationError())
        assertNull(request(image(), video()).validationError())
    }

    @Test fun rejectsUnsupportedMimeAndOversizedAssets() {
        assertNotNull(image().copy(mimeType = "video/mp4").validationError())
        assertNotNull(video().copy(mimeType = "application/octet-stream").validationError())
        assertNotNull(image().copy(sizeBytes = 30L * 1024 * 1024).validationError())
        assertNotNull(video().copy(sizeBytes = 200L * 1024 * 1024).validationError())
    }

    @Test fun rejectsInvalidVideoDurationAndFrameOrdering() {
        assertNotNull(video().copy(durationMillis = 0L).validationError())
        assertNotNull(video().copy(frameTimestamps = listOf(FrameTimestamp(5_000), FrameTimestamp(1_000))).validationError())
        assertNotNull(video().copy(frameTimestamps = listOf(FrameTimestamp(11_000))).validationError())
    }

    @Test fun requestRejectsEmptyTooManyAndUnsupportedVersion() {
        assertNotNull(request().validationError())
        assertNotNull(request(*(1..6).map { image("i$it") }.toTypedArray()).validationError())
        assertNotNull(request(image()).copy(contractVersion = 2).validationError())
    }

    @Test fun observationsMustReferenceKnownAssetsAndExtractedVideoFrames() {
        val req = request(image(), video())
        val imageObservation = MediaObservation("img-1", null, "نمودار قابل مشاهده است", ObservationConfidence.MEDIUM, "تصویر")
        val frameObservation = MediaObservation("vid-1", 1_000L, "فریم قابل بررسی است", ObservationConfidence.LOW, "فریم ۱ ثانیه")
        assertTrue(imageObservation.isValid(req.assets))
        assertTrue(frameObservation.isValid(req.assets))
        assertFalse(frameObservation.copy(frameOffsetMillis = 2_000L).isValid(req.assets))
        assertFalse(imageObservation.copy(assetId = "unknown").isValid(req.assets))
        assertFalse(imageObservation.copy(description = " ").isValid(req.assets))
    }

    @Test fun resultCannotInventObservationsOrChangeRequestIdentity() {
        val req = request(video())
        val observation = MediaObservation("vid-1", 1_000L, "مشاهده ثبت‌شده", ObservationConfidence.HIGH, "فریم")
        val result = MediaAnalysisResult("req-1", listOf(observation), emptyList(), "padra-backend", "v1")
        assertTrue(result.isValidFor(req))
        assertFalse(result.copy(requestId = "other").isValidFor(req))
        assertFalse(result.copy(observations = listOf(observation.copy(frameOffsetMillis = 2_000L))).isValidFor(req))
        assertFalse(result.copy(provider = "").isValidFor(req))
    }
}
