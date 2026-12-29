package com.goldai.analyst.market

import com.goldai.analyst.analysis.Candle

/**
 * Aggregates complete, contiguous lower-timeframe candles into a higher timeframe.
 * It never fills missing intervals or invents price movement.
 */
object CandleTimeframeResampler {
    fun resample(
        candles: List<Candle>,
        sourceTimeframe: Timeframe,
        targetTimeframe: Timeframe
    ): List<Candle> {
        require(targetTimeframe.durationMillis > sourceTimeframe.durationMillis) {
            "Target timeframe must be larger than source timeframe."
        }
        require(targetTimeframe.durationMillis % sourceTimeframe.durationMillis == 0L) {
            "Target timeframe must be an integer multiple of source timeframe."
        }
        require(candles.all { it.isValid() }) { "Cannot resample invalid candles." }
        require(candles.zipWithNext().all { (a, b) ->
            b.timestampMillis > a.timestampMillis
        }) { "Candles must be strictly ordered before resampling." }

        val sourceDuration = sourceTimeframe.durationMillis
        val targetDuration = targetTimeframe.durationMillis
        val requiredCount = (targetDuration / sourceDuration).toInt()

        return candles
            .groupBy { Math.floorDiv(it.timestampMillis, targetDuration) * targetDuration }
            .toSortedMap()
            .mapNotNull { (bucketStart, bucket) ->
                val ordered = bucket.sortedBy { it.timestampMillis }
                if (ordered.size != requiredCount) return@mapNotNull null
                val contiguous = ordered.indices.all { index ->
                    ordered[index].timestampMillis == bucketStart + index * sourceDuration
                }
                if (!contiguous) return@mapNotNull null

                val volumes = ordered.map { it.volume }
                Candle(
                    timestampMillis = bucketStart,
                    open = ordered.first().open,
                    high = ordered.maxOf { it.high },
                    low = ordered.minOf { it.low },
                    close = ordered.last().close,
                    volume = if (volumes.all { it != null }) volumes.sumOf { it!! } else null
                )
            }
    }
}
