package com.goldai.analyst.media

import com.goldai.analyst.market.Timeframe
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoFrameImageAnalysisTest {

    private fun jpegBytes(size: Int = 2048): ByteArray =
        byteArrayOf(0xff.toByte(), 0xd8.toByte(), 0xff.toByte()) + ByteArray(size) { 0x11 }

    private fun frame(
        offset: Long,
        assetId: String = "asset-1",
        bytes: ByteArray = jpegBytes(),
        mime: String = "image/jpeg"
    ): VideoFramePayload = VideoFramePayload(
        assetId = assetId,
        frameOffsetMillis = offset,
        imageBytes = bytes,
        mimeType = mime
    )

    private class ScriptedGateway(
        private val script: List<(PadraImageInput) -> PadraImageGatewayResult> = emptyList()
    ) : VideoFrameImageAnalysis.VideoFrameImageGateway {
        val calls = mutableListOf<PadraImageInput>()
        override suspend fun analyzeImage(input: PadraImageInput): PadraImageGatewayResult {
            calls += input
            val scripted = script.getOrNull(calls.size - 1)
            return scripted?.invoke(input) ?: testSuccess(input.requestId)
        }
    }

    private fun coordinator(
        gateway: VideoFrameImageAnalysis.VideoFrameImageGateway,
        instrument: String = "XAUUSD",
        timeframe: String = "M5",
        note: String? = null,
        maxFrames: Int = VideoFrameImageAnalysis.DEFAULT_MAX_FRAMES_PER_RUN
    ): VideoFrameImageAnalysis = VideoFrameImageAnalysis(
        gateway = gateway,
        instrument = instrument,
        timeframe = timeframe,
        note = note,
        maxFrames = maxFrames
    )

    @Test
    fun emptyFrameListReportsPreFlightError() {
        val errors = coordinator(ScriptedGateway()).preFlightErrors(emptyList())
        assertTrue(errors.any { it.contains("هیچ فریمی") })
    }

    @Test
    fun framesBeyondRunCapAreDroppedAndCounted() = runBlocking {
        val gateway = ScriptedGateway()
        val frames = (1..15L).map { frame(it * 1000) }
        val outcome = coordinator(gateway).analyze(frames, "seed")
        assertEquals(12, outcome.requestedFrames)
        assertEquals(3, outcome.droppedFrames)
        assertEquals(12, outcome.gatewayCalls)
        assertEquals(12, outcome.succeeded)
        assertEquals(0, outcome.failed)
    }

    @Test
    fun eachFrameBecomesSequentialImageRequestWithUniqueIdsAndMetadata() = runBlocking {
        val gateway = ScriptedGateway()
        val frames = listOf(
            frame(1000, assetId = "asset-1"),
            frame(2000, assetId = "asset-1"),
            frame(3000, assetId = "asset-2")
        )
        val outcome = coordinator(gateway, instrument = "XAUUSD", timeframe = "M5")
            .analyze(frames, "local-123")
        assertEquals(3, gateway.calls.size)
        assertEquals(3, gateway.calls.map { it.requestId }.distinct().size)
        assertTrue(gateway.calls[0].requestId.endsWith("-f0"))
        assertTrue(gateway.calls[1].requestId.endsWith("-f1"))
        assertTrue(gateway.calls[1].requestId.startsWith("local-123"))
        assertTrue(gateway.calls[1].note!!.contains("frame_offset_ms=2000"))
        assertTrue(gateway.calls[1].note!!.contains("asset=asset-1"))
        assertTrue(gateway.calls[2].note!!.contains("asset=asset-2"))
        gateway.calls.forEach {
            assertEquals("XAUUSD", it.instrument)
            assertEquals("M5", it.timeframe)
        }
        assertEquals(0, outcome.droppedFrames)
    }

    @Test
    fun userNoteIsAppendedToFrameNote() = runBlocking {
        val gateway = ScriptedGateway()
        coordinator(gateway, note = "حواس به حمایت باشد").analyze(listOf(frame(500)), "seed")
        assertTrue(gateway.calls[0].note!!.contains("حواس به حمایت باشد"))
    }

    @Test
    fun invalidFrameIsSkippedWithoutGatewayCallAndOthersContinue() = runBlocking {
        val gateway = ScriptedGateway()
        val frames = listOf(
            frame(1000),
            frame(2000, bytes = ByteArray(0)),
            frame(3000)
        )
        val outcome = coordinator(gateway).analyze(frames, "seed")
        assertEquals(2, gateway.calls.size)
        assertEquals(1, outcome.skipped)
        assertTrue(outcome.frames[1].skipped)
        assertNotNull(outcome.frames[1].validationMessage)
        assertEquals(2, outcome.succeeded)
    }

    @Test
    fun oversizedFrameIsSkippedBeforeAnyUpload() = runBlocking {
        val gateway = ScriptedGateway()
        val frames = listOf(frame(1000, bytes = jpegBytes(2 * 1024 * 1024)))
        val outcome = coordinator(gateway).analyze(frames, "seed")
        assertEquals(0, gateway.calls.size)
        assertEquals(1, outcome.skipped)
        assertEquals(0, outcome.succeeded)
    }

    @Test
    fun failedFrameDoesNotAbortRemainingFrames() = runBlocking {
        val gateway = ScriptedGateway(script = listOf(
            { input -> testSuccess(input.requestId) },
            { _ -> PadraImageGatewayResult.Failure("boom", 500) },
            { input -> testSuccess(input.requestId) }
        ))
        val frames = listOf(frame(1000), frame(2000), frame(3000))
        val outcome = coordinator(gateway).analyze(frames, "seed")
        assertEquals(3, gateway.calls.size)
        assertEquals(2, outcome.succeeded)
        assertEquals(1, outcome.failed)
        assertTrue(outcome.frames[1].result is PadraImageGatewayResult.Failure)
    }

    @Test
    fun preFlightFlagsUnsupportedInstrumentAndTimeframe() {
        val errors = coordinator(ScriptedGateway(), instrument = "NOPE", timeframe = "NOPE")
            .preFlightErrors(listOf(frame(1000)))
        assertTrue(errors.any { it.contains("نماد") })
        assertTrue(errors.any { it.contains("تایم‌فریم") })
    }

    @Test
    fun summaryReportsCountsInPersian() = runBlocking {
        val gateway = ScriptedGateway(script = listOf(
            { input -> testSuccess(input.requestId) },
            { _ -> PadraImageGatewayResult.Failure("boom") }
        ))
        val outcome = coordinator(gateway).analyze(listOf(frame(1000), frame(2000)), "seed")
        assertTrue(outcome.summaryFa().contains("موفق"))
        assertTrue(outcome.summaryFa().contains("ناموفق"))
    }

    @Test
    fun backendInstrumentMappingCoversKnownMarketLabels() {
        assertEquals("GOLD18_IR", VideoFrameImageAnalysis.backendInstrumentFor("طلای ۱۸ عیار"))
        assertEquals("MELTED_GOLD_IR", VideoFrameImageAnalysis.backendInstrumentFor("مظنه آب‌شده"))
        assertEquals("XAUUSD", VideoFrameImageAnalysis.backendInstrumentFor("اونس جهانی XAU/USD"))
        assertEquals("UNKNOWN", VideoFrameImageAnalysis.backendInstrumentFor("چیز دیگر"))
    }

    @Test
    fun backendTimeframeCodeCoversAllIntradayAndFallsBackToUnknown() {
        assertEquals("M1", VideoFrameImageAnalysis.backendTimeframeCode(Timeframe.M1))
        assertEquals("M5", VideoFrameImageAnalysis.backendTimeframeCode(Timeframe.M5))
        assertEquals("M10", VideoFrameImageAnalysis.backendTimeframeCode(Timeframe.M10))
        assertEquals("M15", VideoFrameImageAnalysis.backendTimeframeCode(Timeframe.M15))
        assertEquals("M30", VideoFrameImageAnalysis.backendTimeframeCode(Timeframe.M30))
        assertEquals("H1", VideoFrameImageAnalysis.backendTimeframeCode(Timeframe.H1))
        assertEquals("H2", VideoFrameImageAnalysis.backendTimeframeCode(Timeframe.H2))
        assertEquals("UNKNOWN", VideoFrameImageAnalysis.backendTimeframeCode(Timeframe.D1))
    }
}

private fun testSuccess(requestId: String): PadraImageGatewayResult = PadraImageGatewayResult.Success(
    PadraImageAnalysisResponse(
        requestId = requestId,
        generatedAtMillis = 1_000L,
        providers = listOf(
            PadraImageProviderAssessment("OPENAI", "gpt-test", null, JSONObject()),
            PadraImageProviderAssessment("GEMINI", "gemini-test", null, JSONObject())
        ),
        note = "ok"
    )
)
