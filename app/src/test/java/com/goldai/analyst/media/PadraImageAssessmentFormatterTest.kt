package com.goldai.analyst.media

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PadraImageAssessmentFormatterTest {

    private val disclaimer =
        "خوانش تصویری است: قیمت زنده، قطعیت بسته‌شدن کندل‌ها و شرایط کلان را اثبات نمی‌کند و سیگنال خرید/فروش یا حد سود/ضرر نیست."

    private fun fullAssessment(): JSONObject {
        val levels = JSONArray()
            .put(JSONObject().put("label", "مقاومت").put("priceText", "۲٬۳۵۰").put("confidence", 0.8))
            .put(JSONObject().put("label", "حمایت").put("priceText", JSONObject.NULL).put("confidence", 0.55))
        return JSONObject()
            .put("trend", "UP")
            .put("instrumentGuess", "XAUUSD")
            .put("timeframeGuess", "M15")
            .put("visiblePriceText", "۲٬۳۴۷")
            .put("observations", JSONArray().put("کانال صعودی کوتاه‌مدت").put(" Volume کم"))
            .put("possibleLevels", levels)
            .put("uncertainties", JSONArray().put("سبک نمودار مشخص نیست"))
            .put("missingContext", JSONArray().put("وضعیت کلان‌اقتصاد"))
    }

    @Test
    fun `format renders trend instrument timeframe and price lines`() {
        val lines = PadraImageAssessmentFormatter.format(
            provider = "OPENAI", modelVersion = "gpt-4o-mini", error = null,
            assessment = fullAssessment()
        )
        assertTrue(lines.contains("OPENAI (مدل gpt-4o-mini):"))
        assertTrue(lines.contains("روند دیده‌شده در تصویر: صعودی"))
        assertTrue(lines.contains("نماد حدس‌زده‌شده: XAUUSD"))
        assertTrue(lines.contains("تایم‌فریم حدس‌زده‌شده: ۱۵ دقیقه"))
        assertTrue(lines.contains("قیمت خوانا در تصویر: ۲٬۳۴۷"))
        assertEquals(disclaimer, lines.last())
    }

    @Test
    fun `format hides UNKNOWN guesses and maps every timeframe code`() {
        val assessment = fullAssessment()
            .put("instrumentGuess", "UNKNOWN")
            .put("timeframeGuess", "UNKNOWN")
        val lines = PadraImageAssessmentFormatter.format("GEMINI", null, null, assessment)
        assertTrue(lines.none { it.startsWith("نماد حدس‌زده‌شده") })
        assertTrue(lines.none { it.startsWith("تایم‌فریم حدس‌زده‌شده") })
        assertEquals("۱ دقیقه", PadraImageAssessmentFormatter.timeframeLabel("M1"))
        assertEquals("۵ دقیقه", PadraImageAssessmentFormatter.timeframeLabel("M5"))
        assertEquals("۱۰ دقیقه", PadraImageAssessmentFormatter.timeframeLabel("M10"))
        assertEquals("۱۵ دقیقه", PadraImageAssessmentFormatter.timeframeLabel("M15"))
        assertEquals("۳۰ دقیقه", PadraImageAssessmentFormatter.timeframeLabel("M30"))
        assertEquals("۱ ساعت", PadraImageAssessmentFormatter.timeframeLabel("H1"))
        assertEquals("۲ ساعت", PadraImageAssessmentFormatter.timeframeLabel("H2"))
        assertEquals("نامشخص", PadraImageAssessmentFormatter.timeframeLabel("D1"))
        assertEquals(disclaimer, lines.last())
    }

    @Test
    fun `format renders bullets uncertainties and missing context`() {
        val lines = PadraImageAssessmentFormatter.format("OPENAI", null, null, fullAssessment())
        assertTrue(lines.contains("• کانال صعودی کوتاه‌مدت"))
        assertTrue(lines.contains("• Volume کم"))
        assertTrue(lines.contains("؟ عدم قطعیت: سبک نمودار مشخص نیست"))
        assertTrue(lines.contains("— داده ناقص: وضعیت کلان‌اقتصاد"))
        assertEquals(disclaimer, lines.last())
    }

    @Test
    fun `format renders level confidence in Persian digits`() {
        val lines = PadraImageAssessmentFormatter.format("OPENAI", null, null, fullAssessment())
        assertTrue(lines.contains("سطح احتمالی: مقاومت — ۲٬۳۵۰ — اطمینان: ۸۰٪"))
        assertTrue(lines.contains("سطح احتمالی: حمایت — اطمینان: ۵۵٪"))
        assertTrue(lines.none { it.contains("80%") || it.contains("0.8") })
        assertEquals(disclaimer, lines.last())
    }

    @Test
    fun `format appends the disclaimer to the error block too`() {
        val lines = PadraImageAssessmentFormatter.format(
            provider = "OPENAI", modelVersion = "gpt-4o-mini",
            error = " provider HTTP 429 ", assessment = null
        )
        assertEquals(2, lines.size)
        assertEquals("OPENAI (مدل gpt-4o-mini): خطا در دریافت ارزیابی — provider HTTP 429", lines[0])
        assertEquals(disclaimer, lines[1])
    }

    @Test
    fun `format handles missing assessment and unreadable price honestly`() {
        val lines = PadraImageAssessmentFormatter.format("GEMINI", null, null, null)
        assertEquals(listOf("GEMINI: ارزیابی ارائه نشد.", disclaimer), lines)
        val withoutPrice = fullAssessment().put("visiblePriceText", JSONObject.NULL)
        val rendered = PadraImageAssessmentFormatter.format("GEMINI", null, null, withoutPrice)
        assertTrue(rendered.contains("قیمت خوانایی در تصویر یافت نشد."))
    }

    @Test
    fun `format tolerates partial and malformed optional fields`() {
        val assessment = JSONObject()
            .put("trend", "DOWN")
            .put("observations", JSONArray().put("").put("فقط یک مشاهدهٔ معتبر"))
            .put("possibleLevels", JSONArray().put("not-an-object").put(JSONObject().put("confidence", 0.9)))
            .put("uncertainties", JSONArray())
            .put("missingContext", "not-an-array")
        val lines = PadraImageAssessmentFormatter.format("OPENAI", " ", null, assessment)
        assertTrue(lines.contains("OPENAI:"))
        assertTrue(lines.contains("روند دیده‌شده در تصویر: نزولی"))
        assertTrue(lines.contains("• فقط یک مشاهدهٔ معتبر"))
        assertTrue(lines.contains("قیمت خوانایی در تصویر یافت نشد."))
        assertTrue(lines.none { it.startsWith("سطح احتمالی") || it.startsWith("؟") || it.startsWith("—") })
        assertEquals(disclaimer, lines.last())
    }
}
