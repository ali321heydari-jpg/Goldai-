package com.goldai.analyst.media

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PadraImageAssessmentFormatterTest {

    private val disclaimer =
        "این سیگنال فقط آموزشی و اطلاع‌رسانی است: از روی تصویر برآورد شده، قیمت زنده را اثبات نمی‌کند، " +
            "سفارشی ثبت نمی‌کند و باید پیش از هر تصمیم با دادهٔ زنده، تایم‌فریم بالاتر و مدیریت ریسک تأیید شود."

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

    // ---------- signal block (informational BUY/SELL/WAIT with SL/TP estimates) ----------

    private fun buyResult(): MediaSignalSynthesizer.MediaSignalResult {
        val unit = MediaSignalSynthesizer.synthesizeUnit(
            listOf(
                JSONObject().put("trend", "UP").put("visiblePriceText", "2350.00")
                    .put(
                        "possibleLevels", JSONArray()
                            .put(JSONObject().put("label", "حمایت").put("priceText", "2338.00"))
                            .put(JSONObject().put("label", "مقاومت").put("priceText", "2366.00"))
                            .put(JSONObject().put("label", "مقاومت").put("priceText", "2380.00"))
                    )
            )
        )
        return MediaSignalSynthesizer.aggregate(listOf(unit))
    }

    @Test
    fun `signal block renders buy verdict with sl and tp in persian digits`() {
        val lines = PadraImageAssessmentFormatter.formatSignalBlock(buyResult(), "XAUUSD")
        assertTrue(lines.contains("── سیگنال اطلاع‌رسانی جمع‌بندی‌شده ──"))
        assertTrue(lines.contains("جهت نهایی: خرید"))
        assertTrue(lines.contains("استراتژی: ادامهٔ روند صعودی پس از اصلاح"))
        assertTrue(lines.any { it.startsWith("قیمت مرجع (ورود فرضی): ۲٬۳۵۰٫۰۰ دلار/اونس") })
        assertTrue(lines.any { it.startsWith("حد ضرر: ۲٬۳۳۲٫۱۳") })
        assertTrue(lines.any { it.startsWith("حد سود اول: ۲٬۳۶۶٫۰۰") })
        assertTrue(lines.any { it.startsWith("حد سود دوم: ۲٬۳۸۰٫۰۰") })
        assertTrue(lines.any { it.startsWith("نسبت سود به ضرر: ۰") })
        assertTrue(lines.none { it.startsWith("حد ضرر: 2") || it.startsWith("حد سود اول: 2") || it.startsWith("قیمت مرجع: 2") })
        assertEquals(disclaimer, lines.last())
    }

    @Test
    fun `signal block for wait shows abstention reasons without levels`() {
        val waiting = MediaSignalSynthesizer.synthesizeUnit(listOf(JSONObject().put("trend", "UNCLEAR")))
        val result = MediaSignalSynthesizer.aggregate(listOf(waiting))
        val lines = PadraImageAssessmentFormatter.formatSignalBlock(result, "GOLD18_IR")
        assertTrue(lines.contains("جهت نهایی: انتظار"))
        assertTrue(lines.any { it.startsWith("— دلیل صرف‌نظر: ") })
        assertTrue(lines.none { it.startsWith("حد ضرر:") })
        assertEquals(disclaimer, lines.last())
    }

    @Test
    fun `signal block renders validation errors instead of invalid levels`() {
        val broken = MediaSignalSynthesizer.MediaSignalResult(
            direction = MediaSignalSynthesizer.MediaSignalDirection.BUY,
            strategyLabel = "تست", referencePrice = 100.0, stopLoss = 101.0,
            takeProfit1 = 102.0, takeProfit2 = 103.0, riskRewardRatio = 1.0,
            levelsBasis = "تست", agreementSummary = "تست", evidence = emptyList(),
            conflictingEvidence = emptyList(), abstentionReasons = emptyList(),
            unitCount = 1, actionableCount = 1, disclaimer = MediaSignalSynthesizer.DISCLAIMER
        )
        val lines = PadraImageAssessmentFormatter.formatSignalBlock(broken, "XAUUSD")
        assertTrue(lines.any { it.contains("سیگنال معتبر نیست") })
        assertTrue(lines.none { it.startsWith("حد ضرر:") })
        assertEquals(disclaimer, lines.last())
    }

    @Test
    fun `unit labels follow the instrument code`() {
        assertEquals("دلار/اونس", PadraImageAssessmentFormatter.unitLabel("XAUUSD"))
        assertEquals("تومان/گرم", PadraImageAssessmentFormatter.unitLabel("MELTED_GOLD_IR"))
        assertEquals("", PadraImageAssessmentFormatter.unitLabel("UNKNOWN"))
    }
}
