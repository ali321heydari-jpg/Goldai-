package com.goldai.analyst.analysis

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Fixed-range volume profile estimated from OHLCV bars.
 *
 * Since ordinary candles do not contain trade-by-price data, each candle's
 * volume is distributed uniformly across its high-low interval. This is an
 * approximation, not exchange-level bid/ask or tick volume-at-price data.
 */
data class VolumeProfileLevel(
    val index: Int,
    val priceLow: Double,
    val priceHigh: Double,
    val volume: Double
)

data class FixedRangeVolumeProfile(
    val rangeStartMillis: Long,
    val rangeEndMillis: Long,
    val levels: List<VolumeProfileLevel>,
    val pointOfControl: Double,
    val valueAreaLow: Double,
    val valueAreaHigh: Double,
    val totalVolume: Double,
    val valueAreaPercent: Double
) {
    fun isValid(): Boolean =
        rangeStartMillis >= 0L && rangeEndMillis >= rangeStartMillis &&
            levels.isNotEmpty() && levels.all {
                it.priceLow.isFinite() && it.priceHigh.isFinite() &&
                    it.priceLow < it.priceHigh && it.volume.isFinite() && it.volume >= 0.0
            } &&
            pointOfControl.isFinite() && valueAreaLow.isFinite() &&
            valueAreaHigh.isFinite() && valueAreaLow <= valueAreaHigh &&
            totalVolume.isFinite() && totalVolume > 0.0 &&
            valueAreaPercent in 0.0..1.0
}

object FixedRangeVolumeProfileCalculator {
    fun calculate(
        candles: List<Candle>,
        rangeStartMillis: Long,
        rangeEndMillis: Long,
        numberOfRows: Int = 24,
        valueAreaPercent: Double = 0.70
    ): FixedRangeVolumeProfile? {
        if (rangeStartMillis < 0L || rangeEndMillis < rangeStartMillis ||
            numberOfRows !in 2..200 || !valueAreaPercent.isFinite() ||
            valueAreaPercent <= 0.0 || valueAreaPercent > 1.0 ||
            candles.isEmpty() || candles.any { !it.isValid() } ||
            candles.zipWithNext().any { (a, b) -> b.timestampMillis <= a.timestampMillis }
        ) return null

        val selected = candles.filter {
            it.timestampMillis in rangeStartMillis..rangeEndMillis
        }
        if (selected.isEmpty() || selected.any { it.volume == null } ||
            selected.any { it.volume!! <= 0.0 }
        ) return null

        val minPrice = selected.minOf { it.low }
        val maxPrice = selected.maxOf { it.high }
        if (maxPrice <= minPrice) return null

        val rowSize = (maxPrice - minPrice) / numberOfRows
        val volumes = DoubleArray(numberOfRows)

        selected.forEach { candle ->
            val volume = candle.volume!!
            val candleRange = candle.high - candle.low
            if (candleRange <= 0.0) {
                val index = floor((candle.close - minPrice) / rowSize)
                    .toInt().coerceIn(0, numberOfRows - 1)
                volumes[index] += volume
            } else {
                val first = floor((candle.low - minPrice) / rowSize)
                    .toInt().coerceIn(0, numberOfRows - 1)
                val last = floor((candle.high - minPrice) / rowSize)
                    .toInt().coerceIn(0, numberOfRows - 1)
                for (index in first..last) {
                    val binLow = minPrice + index * rowSize
                    val binHigh = binLow + rowSize
                    val overlap = max(0.0, min(candle.high, binHigh) - max(candle.low, binLow))
                    if (overlap > 0.0) volumes[index] += volume * overlap / candleRange
                }
            }
        }

        val total = volumes.sum()
        if (!total.isFinite() || total <= 0.0) return null
        val pocIndex = volumes.indices.maxByOrNull { volumes[it] } ?: return null

        var lowIndex = pocIndex
        var highIndex = pocIndex
        var accumulated = volumes[pocIndex]
        val target = total * valueAreaPercent
        while (accumulated < target && (lowIndex > 0 || highIndex < numberOfRows - 1)) {
            val below = if (lowIndex > 0) volumes[lowIndex - 1] else Double.NEGATIVE_INFINITY
            val above = if (highIndex < numberOfRows - 1) volumes[highIndex + 1] else Double.NEGATIVE_INFINITY
            if (above >= below && highIndex < numberOfRows - 1) {
                highIndex++
                accumulated += volumes[highIndex]
            } else if (lowIndex > 0) {
                lowIndex--
                accumulated += volumes[lowIndex]
            } else break
        }

        val levels = volumes.indices.map { index ->
            VolumeProfileLevel(
                index,
                minPrice + index * rowSize,
                if (index == numberOfRows - 1) maxPrice else minPrice + (index + 1) * rowSize,
                volumes[index]
            )
        }
        return FixedRangeVolumeProfile(
            rangeStartMillis, rangeEndMillis, levels,
            (levels[pocIndex].priceLow + levels[pocIndex].priceHigh) / 2.0,
            levels[lowIndex].priceLow,
            levels[highIndex].priceHigh,
            total, valueAreaPercent
        )
    }
}
