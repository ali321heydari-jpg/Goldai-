package com.goldai.analyst.market

import com.goldai.analyst.analysis.Candle
import org.junit.Assert.*
import org.junit.Test

class CandleTimeframeResamplerTest {
    private fun candle(
        time: Long,
        open: Double,
        high: Double,
        low: Double,
        close: Double,
        volume: Double? = null
    ) = Candle(time, open, high, low, close, volume)

    @Test fun aggregatesCompleteM5CandlesIntoM10WithoutInventingPrices() {
        val source = listOf(
            candle(0L, 100.0, 103.0, 99.0, 102.0, 10.0),
            candle(300_000L, 102.0, 105.0, 101.0, 104.0, 20.0),
            candle(600_000L, 104.0, 106.0, 103.0, 105.0, 30.0),
            candle(900_000L, 105.0, 107.0, 102.0, 103.0, 40.0)
        )

        val result = CandleTimeframeResampler.resample(source, Timeframe.M5, Timeframe.M10)

        assertEquals(2, result.size)
        assertEquals(0L, result[0].timestampMillis)
        assertEquals(100.0, result[0].open, 0.0)
        assertEquals(105.0, result[0].high, 0.0)
        assertEquals(99.0, result[0].low, 0.0)
        assertEquals(104.0, result[0].close, 0.0)
        assertEquals(30.0, result[0].volume!!, 0.0)
        assertEquals(600_000L, result[1].timestampMillis)
    }

    @Test fun skipsIncompleteOrGappedAggregationBuckets() {
        val source = listOf(
            candle(0L, 100.0, 102.0, 99.0, 101.0),
            candle(300_000L, 101.0, 103.0, 100.0, 102.0),
            candle(600_000L, 102.0, 104.0, 101.0, 103.0),
            candle(1_200_000L, 103.0, 105.0, 102.0, 104.0)
        )

        val result = CandleTimeframeResampler.resample(source, Timeframe.M5, Timeframe.M10)

        assertEquals(1, result.size)
        assertEquals(0L, result.single().timestampMillis)
    }

    @Test fun aggregatesTwoHourlyCandlesIntoH2() {
        val source = listOf(
            candle(0L, 2_000.0, 2_010.0, 1_995.0, 2_005.0),
            candle(3_600_000L, 2_005.0, 2_020.0, 2_000.0, 2_015.0)
        )

        val result = CandleTimeframeResampler.resample(source, Timeframe.H1, Timeframe.H2)

        assertEquals(1, result.size)
        assertEquals(2_000.0, result.single().open, 0.0)
        assertEquals(2_020.0, result.single().high, 0.0)
        assertEquals(1_995.0, result.single().low, 0.0)
        assertEquals(2_015.0, result.single().close, 0.0)
    }

    @Test fun volumeIsUnknownWhenAnySourceCandleHasNoVolume() {
        val source = listOf(
            candle(0L, 100.0, 102.0, 99.0, 101.0, 5.0),
            candle(300_000L, 101.0, 103.0, 100.0, 102.0, null)
        )

        val result = CandleTimeframeResampler.resample(source, Timeframe.M5, Timeframe.M10)

        assertNull(result.single().volume)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnorderedSourceCandles() {
        CandleTimeframeResampler.resample(
            listOf(
                candle(300_000L, 101.0, 103.0, 100.0, 102.0),
                candle(0L, 100.0, 102.0, 99.0, 101.0)
            ),
            Timeframe.M5,
            Timeframe.M10
        )
    }
}
