package com.goldai.analyst.media

import org.junit.Assert.*
import org.junit.Test

class PadraImageAnalysisGatewayClientTest {
    private val pngSignature = byteArrayOf(
        0x89.toByte(), 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a
    )

    private fun input(
        bytes: ByteArray = pngSignature + byteArrayOf(1, 2, 3),
        mime: String = "image/png"
    ) = PadraImageInput(
        bytes = bytes,
        mimeType = mime,
        instrument = "XAUUSD",
        timeframe = "M5",
        note = "بررسی آموزشی"
    )

    @Test fun acceptsPngWithMatchingSignature() {
        assertNull(input().validationError())
    }

    @Test fun rejectsMimeSignatureMismatchAndUnsupportedFormats() {
        assertNotNull(input(mime = "image/jpeg").validationError())
        assertNotNull(input(mime = "image/gif").validationError())
        assertNotNull(input(bytes = byteArrayOf(1, 2, 3)).validationError())
    }

    @Test fun rejectsOversizedImagesAndInvalidMetadata() {
        assertNotNull(input(bytes = ByteArray(PadraImageInput.MAX_IMAGE_BYTES + 1) { 1 }).validationError())
        assertNotNull(input().copy(instrument = "BTCUSD").validationError())
        assertNotNull(input().copy(timeframe = "M2").validationError())
        assertNotNull(input().copy(requestId = " ").validationError())
        assertNotNull(input().copy(note = "x".repeat(1_001)).validationError())
    }

    @Test fun acceptsSupportedJpegAndWebpSignatures() {
        val jpeg = byteArrayOf(0xff.toByte(), 0xd8.toByte(), 0xff.toByte(), 0x00)
        val webp = "RIFF".toByteArray() + byteArrayOf(0, 0, 0, 0) + "WEBP".toByteArray()
        assertNull(input(jpeg, "image/jpeg").validationError())
        assertNull(input(webp, "image/webp").validationError())
    }
}
