package com.goldai.analyst.media

import org.json.JSONObject
import kotlin.math.roundToInt

/**
 * Pure, Android-free Persian renderer for the two provider assessments returned by the
 * /v1/analyze-image gateway contract. It is tolerant of every optional field and always ends
 * with the standing educational disclaimer. It never emits buy/sell instructions, entries,
 * stop-loss or take-profit — the disclaimer states this explicitly on every output.
 */
object PadraImageAssessmentFormatter {

    private const val DISCLAIMER =
        "خوانش تصویری است: قیمت زنده، قطعیت بسته‌شدن کندل‌ها و شرایط کلان را اثبات نمی‌کند و سیگنال خرید/فروش یا حد سود/ضرر نیست."

    private const val PRICE_NOT_READABLE = "قیمت خوانایی در تصویر یافت نشد."

    private val trendLabels = mapOf(
        "UP" to "صعودی",
        "DOWN" to "نزولی",
        "RANGE" to "رنج",
        "UNCLEAR" to "نامشخص"
    )

    /** Backend timeframe code → Persian label used in the report (نامشخص fallback). */
    fun timeframeLabel(code: String): String = when (code) {
        "M1" -> "۱ دقیقه"
        "M5" -> "۵ دقیقه"
        "M10" -> "۱۰ دقیقه"
        "M15" -> "۱۵ دقیقه"
        "M30" -> "۳۰ دقیقه"
        "H1" -> "۱ ساعت"
        "H2" -> "۲ ساعت"
        else -> "نامشخص"
    }

    /**
     * Renders one provider result as Persian lines for the media analysis card.
     * [error] and [assessment] follow [com.goldai.analyst.media.PadraImageProviderAssessment].
     */
    fun format(
        provider: String,
        modelVersion: String?,
        error: String?,
        assessment: JSONObject?
    ): List<String> {
        val lines = mutableListOf<String>()
        val header = provider +
            (modelVersion?.takeIf { it.isNotBlank() }?.let { " (مدل $it)" } ?: "")
        when {
            !error.isNullOrBlank() ->
                lines.add("$header: خطا در دریافت ارزیابی — ${error.trim()}")
            assessment == null ->
                lines.add("$header: ارزیابی ارائه نشد.")
            else -> {
                lines.add("$header:")
                trendLabels[assessment.optString("trend")]?.let {
                    lines.add("روند دیده‌شده در تصویر: $it")
                }
                assessment.optString("instrumentGuess")
                    .takeIf { it.isNotBlank() && it != "UNKNOWN" }
                    ?.let { lines.add("نماد حدس‌زده‌شده: $it") }
                assessment.optString("timeframeGuess")
                    .takeIf { it.isNotBlank() && it != "UNKNOWN" }
                    ?.let { lines.add("تایم‌فریم حدس‌زده‌شده: ${timeframeLabel(it)}") }
                val priceText = assessment.optString("visiblePriceText").takeIf { it.isNotBlank() }
                lines.add(
                    if (priceText != null) "قیمت خوانا در تصویر: $priceText" else PRICE_NOT_READABLE
                )
                stringList(assessment, "observations", 8).forEach {
                    lines.add("• $it")
                }
                levelList(assessment, 6).forEach {
                    lines.add(it)
                }
                stringList(assessment, "uncertainties", 6).forEach {
                    lines.add("؟ عدم قطعیت: $it")
                }
                stringList(assessment, "missingContext", 6).forEach {
                    lines.add("— داده ناقص: $it")
                }
            }
        }
        lines.add(DISCLAIMER)
        return lines
    }

    /** Reads a bounded string array field; entries are trimmed and blanks dropped. */
    private fun stringList(assessment: JSONObject, key: String, cap: Int): List<String> {
        val array = assessment.optJSONArray(key) ?: return emptyList()
        return (0 until array.length())
            .mapNotNull { index -> array.optString(index).trim().takeIf { it.isNotBlank() } }
            .take(cap)
    }

    /** Renders possibleLevels objects as single Persian lines with confidence in Persian digits. */
    private fun levelList(assessment: JSONObject, cap: Int): List<String> {
        val array = assessment.optJSONArray("possibleLevels") ?: return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            val level = array.optJSONObject(index) ?: return@mapNotNull null
            val label = level.optString("label").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val parts = buildList {
                add("سطح احتمالی: $label")
                level.optString("priceText").takeIf { it.isNotBlank() }?.let { add(it) }
                val confidence = if (level.has("confidence") && !level.isNull("confidence"))
                    level.optDouble("confidence").takeIf { it.isFinite() } else null
                if (confidence != null) {
                    val percent = if (confidence in 0.0..1.0)
                        (confidence * 100).roundToInt().coerceIn(0, 100).toString()
                    else confidence.toString()
                    add("اطمینان: ${toPersianDigits(percent)}٪")
                }
            }
            parts.joinToString(" — ")
        }.take(cap)
    }

    /** ASCII digits → Persian digits, for every number the report shows to the user. */
    private fun toPersianDigits(value: String): String = buildString {
        value.forEach { char ->
            append(if (char in '0'..'9') ('۰' + (char - '0')) else char)
        }
    }
}
