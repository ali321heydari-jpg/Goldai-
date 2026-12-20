package com.goldai.analyst.analysis

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Locale

/**
 * Stable fingerprint of the parsed candle sequence, not of the original CSV bytes.
 * Uses exact IEEE-754 bit patterns and preserves row order and missing-volume state.
 */
object DatasetFingerprintEngine {
    fun sha256(candles: List<Candle>): String? {
        if (candles.isEmpty() || candles.any { !it.isValid() } ||
            candles.zipWithNext().any { (a, b) -> b.timestampMillis <= a.timestampMillis }
        ) return null

        val canonical = buildString {
            append("PADRA-CANDLE-DATASET-v1\n")
            candles.forEach { candle ->
                append(candle.timestampMillis).append('|')
                append(java.lang.Double.doubleToRawLongBits(candle.open)).append('|')
                append(java.lang.Double.doubleToRawLongBits(candle.high)).append('|')
                append(java.lang.Double.doubleToRawLongBits(candle.low)).append('|')
                append(java.lang.Double.doubleToRawLongBits(candle.close)).append('|')
                append(candle.volume?.let { java.lang.Double.doubleToRawLongBits(it).toString() } ?: "NULL")
                append('\n')
            }
        }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(canonical.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString("") { "%02x".format(Locale.ROOT, it.toInt() and 0xff) }
    }
}
