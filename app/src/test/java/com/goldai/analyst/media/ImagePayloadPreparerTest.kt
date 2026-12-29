package com.goldai.analyst.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImagePayloadPreparerTest {

    @Test
    fun `encodeToFit returns the first ladder step that fits`() {
        val calls = mutableListOf<Int>()
        val bytes = ImagePayloadPreparer.encodeToFit(
            encoder = { quality ->
                calls.add(quality)
                if (quality == 90) ByteArray(3_000) else ByteArray(100)
            },
            maxBytes = 1_000
        )
        assertEquals(listOf(90, 80), calls)
        assertEquals(100, bytes?.size)
    }

    @Test
    fun `encodeToFit never returns an oversized payload`() {
        val bytes = ImagePayloadPreparer.encodeToFit(
            encoder = { ByteArray(5_000) },
            maxBytes = 1_000
        )
        assertNull(bytes)
    }

    @Test
    fun `encodeToFit tolerates encoder exception per step and continues`() {
        val bytes = ImagePayloadPreparer.encodeToFit(
            encoder = { quality ->
                if (quality == 90) throw IllegalStateException("encoder exploded")
                ByteArray(40)
            },
            maxBytes = 1_000
        )
        assertEquals(40, bytes?.size)
    }

    @Test
    fun `encodeToFit default budget matches the gateway image contract`() {
        // Contract: identical to PadraImageInput.MAX_IMAGE_BYTES (2 MiB) — verified by review.
        assertEquals(2 * 1024 * 1024, ImagePayloadPreparer.MAX_IMAGE_PAYLOAD_BYTES)
        assertEquals(3, ImagePayloadPreparer.MAX_IMAGES_PER_RUN)
        assertTrue(ImagePayloadPreparer.qualityLadder.first() == 90 && ImagePayloadPreparer.qualityLadder.last() == 20)
        assertTrue(ImagePayloadPreparer.qualityLadder == ImagePayloadPreparer.qualityLadder.sortedDescending())
    }

    @Test
    fun `instrumentCode maps the three UI labels to backend codes with UNKNOWN fallback`() {
        assertEquals("XAUUSD", ImagePayloadPreparer.instrumentCode("اونس جهانی XAU/USD"))
        assertEquals("MELTED_GOLD_IR", ImagePayloadPreparer.instrumentCode(" مظنه آب‌شده "))
        assertEquals("GOLD18_IR", ImagePayloadPreparer.instrumentCode("طلای ۱۸ عیار"))
        assertEquals("UNKNOWN", ImagePayloadPreparer.instrumentCode("چیزی دیگر"))
        assertEquals(ImagePayloadPreparer.SUPPORTED_INSTRUMENTS, setOf("اونس جهانی XAU/USD", "مظنه آب‌شده", "طلای ۱۸ عیار"))
    }

    @Test
    fun `timeframeCode maps all UI labels to backend codes with UNKNOWN fallback`() {
        assertEquals("M1", ImagePayloadPreparer.timeframeCode("۱ دقیقه"))
        assertEquals("M5", ImagePayloadPreparer.timeframeCode("۵ دقیقه"))
        assertEquals("M10", ImagePayloadPreparer.timeframeCode("۱۰ دقیقه"))
        assertEquals("M15", ImagePayloadPreparer.timeframeCode("۱۵ دقیقه"))
        assertEquals("M30", ImagePayloadPreparer.timeframeCode("۳۰ دقیقه"))
        assertEquals("H1", ImagePayloadPreparer.timeframeCode("۱ ساعت"))
        assertEquals("H2", ImagePayloadPreparer.timeframeCode("۲ ساعت"))
        assertEquals("UNKNOWN", ImagePayloadPreparer.timeframeCode("هفته"))
        ImagePayloadPreparer.SUPPORTED_TIMEFRAMES.forEach { label ->
            assertTrue(ImagePayloadPreparer.timeframeCode(label) != "UNKNOWN")
        }
        // The mapped codes must exactly equal the backend /v1/analyze-image instrument allow-list (minus UNKNOWN).
        assertEquals(
            setOf("XAUUSD", "MELTED_GOLD_IR", "GOLD18_IR"),
            ImagePayloadPreparer.SUPPORTED_INSTRUMENTS.map { ImagePayloadPreparer.instrumentCode(it) }.toSet()
        )
    }
}
