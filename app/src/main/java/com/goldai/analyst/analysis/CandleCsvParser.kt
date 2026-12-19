package com.goldai.analyst.analysis

import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException
import java.util.Locale

/**
 * Strict, dependency-free CSV import for user-supplied historical candles.
 *
 * Supported timestamp formats: Unix epoch milliseconds or ISO-8601 with an
 * explicit UTC offset (for example 2026-12-20T10:15:00Z).
 * Supported delimiters: comma or semicolon. Decimal separator is always dot.
 * The parser rejects the whole file on any malformed data row; it never sorts,
 * repairs, fills, or silently drops market observations.
 */
data class CandleCsvParseResult(
    val candles: List<Candle>,
    val errors: List<String>,
    val warnings: List<String>
) {
    val isSuccess: Boolean get() = errors.isEmpty() && candles.isNotEmpty()
}

object CandleCsvParser {
    private val aliases = mapOf(
        "timestamp" to setOf("timestamp", "time", "datetime", "date", "timestamp_ms", "time_ms"),
        "open" to setOf("open", "o"),
        "high" to setOf("high", "h"),
        "low" to setOf("low", "l"),
        "close" to setOf("close", "c"),
        "volume" to setOf("volume", "vol", "v")
    )

    fun parse(csv: String, maximumRows: Int = 200_000): CandleCsvParseResult {
        if (maximumRows <= 0) return failure("حداکثر تعداد ردیف باید مثبت باشد.")
        if (csv.isBlank()) return failure("فایل CSV خالی است.")
        if (csv.length > 25_000_000) return failure("حجم متن CSV از سقف ۲۵ مگابایت بیشتر است.")

        val normalized = csv.removePrefix("\uFEFF")
        val lines = normalized.lineSequence().toList()
        val headerIndex = lines.indexOfFirst { it.isNotBlank() }
        if (headerIndex < 0) return failure("سطر عنوان CSV پیدا نشد.")

        val headerLine = lines[headerIndex]
        val delimiter = detectDelimiter(headerLine) ?: return failure("جداکننده CSV قابل تشخیص نیست؛ از کاما یا سمی‌کالن استفاده کن.")
        val header = splitCsvLine(headerLine, delimiter)
            ?: return failure("ساختار نقل‌قول در سطر عنوان نامعتبر است.")
        val normalizedHeaders = header.map { it.trim().removeSurrounding("\"").lowercase(Locale.ROOT) }
        val indexes = mutableMapOf<String, Int>()
        for ((field, accepted) in aliases) {
            val matches = normalizedHeaders.withIndex().filter { it.value in accepted }
            if (matches.size > 1) return failure("ستون $field بیش از یک بار تعریف شده است.")
            if (matches.size == 1) indexes[field] = matches.single().index
        }
        val required = listOf("timestamp", "open", "high", "low", "close")
        val missing = required.filter { it !in indexes }
        if (missing.isNotEmpty()) return failure("ستون‌های ضروری موجود نیستند: ${missing.joinToString(", ")}")

        val candles = ArrayList<Candle>()
        val errors = mutableListOf<String>()
        for (lineIndex in headerIndex + 1 until lines.size) {
            val raw = lines[lineIndex]
            if (raw.isBlank()) continue
            if (candles.size >= maximumRows) {
                errors += "تعداد ردیف‌ها از سقف مجاز $maximumRows بیشتر است."
                break
            }
            val cells = splitCsvLine(raw, delimiter)
            if (cells == null) {
                errors += "سطر ${lineIndex + 1}: ساختار نقل‌قول نامعتبر است."
                continue
            }
            fun cell(field: String): String? = indexes[field]?.let { cells.getOrNull(it)?.trim() }
            val timestamp = parseTimestamp(cell("timestamp"))
            val open = cell("open")?.toDoubleOrNull()
            val high = cell("high")?.toDoubleOrNull()
            val low = cell("low")?.toDoubleOrNull()
            val close = cell("close")?.toDoubleOrNull()
            val volumeText = cell("volume")
            val volume = if (volumeText == null || volumeText.isBlank()) null else volumeText.toDoubleOrNull()

            if (timestamp == null || open == null || high == null || low == null || close == null ||
                (volumeText != null && volumeText.isNotBlank() && volume == null)
            ) {
                errors += "سطر ${lineIndex + 1}: زمان یا مقدار عددی نامعتبر/ناقص است."
                continue
            }
            val candle = Candle(timestamp, open, high, low, close, volume)
            if (!candle.isValid()) {
                errors += "سطر ${lineIndex + 1}: مقادیر OHLCV از نظر دامنه یا ترتیب معتبر نیستند."
                continue
            }
            if (candles.isNotEmpty() && timestamp <= candles.last().timestampMillis) {
                errors += "سطر ${lineIndex + 1}: زمان کندل تکراری یا نامرتب است؛ فایل مرتب‌سازی خودکار نمی‌شود."
                continue
            }
            candles += candle
        }
        if (candles.isEmpty() && errors.isEmpty()) errors += "هیچ ردیف داده‌ای در فایل وجود ندارد."
        return if (errors.isEmpty()) CandleCsvParseResult(
            candles.toList(), emptyList(),
            listOf("داده‌ها فقط از فایل کاربر خوانده شده‌اند؛ کامل بودن تاریخچه و بسته بودن کندل‌ها باید جداگانه بررسی شود.")
        ) else CandleCsvParseResult(emptyList(), errors, emptyList())
    }

    private fun parseTimestamp(value: String?): Long? {
        val text = value?.trim().orEmpty()
        if (text.isEmpty()) return null
        text.toLongOrNull()?.let { return it.takeIf { timestamp -> timestamp >= 0L } }
        return try {
            OffsetDateTime.parse(text).toInstant().toEpochMilli()
        } catch (_: DateTimeParseException) {
            try {
                Instant.parse(text).toEpochMilli()
            } catch (_: DateTimeParseException) {
                null
            }
        }
    }

    private fun detectDelimiter(header: String): Char? {
        val commas = countOutsideQuotes(header, ',')
        val semicolons = countOutsideQuotes(header, ';')
        return when {
            commas == 0 && semicolons == 0 -> null
            commas >= semicolons -> ','
            else -> ';'
        }
    }

    private fun countOutsideQuotes(line: String, delimiter: Char): Int {
        var quoted = false
        var count = 0
        var i = 0
        while (i < line.length) {
            if (line[i] == '"') {
                if (quoted && i + 1 < line.length && line[i + 1] == '"') i++
                else quoted = !quoted
            } else if (!quoted && line[i] == delimiter) count++
            i++
        }
        return count
    }

    private fun splitCsvLine(line: String, delimiter: Char): List<String>? {
        val cells = mutableListOf<String>()
        val current = StringBuilder()
        var quoted = false
        var i = 0
        while (i < line.length) {
            val char = line[i]
            when {
                char == '"' && quoted && i + 1 < line.length && line[i + 1] == '"' -> {
                    current.append('"'); i++
                }
                char == '"' -> quoted = !quoted
                char == delimiter && !quoted -> {
                    cells += current.toString(); current.setLength(0)
                }
                else -> current.append(char)
            }
            i++
        }
        if (quoted) return null
        cells += current.toString()
        return cells
    }

    private fun failure(message: String) = CandleCsvParseResult(emptyList(), listOf(message), emptyList())
}
