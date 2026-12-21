package com.goldai.analyst.market

import com.goldai.analyst.analysis.Candle

/**
 * In-memory canonical store for independent instrument/timeframe datasets.
 *
 * A provider adapter must normalize and validate its payload before calling
 * [replace]. A rejected update never overwrites the last accepted snapshot.
 * This class does not persist data or claim that a source is live.
 */
data class MarketDatasetKey(
    val instrument: Instrument,
    val timeframe: Timeframe
)

data class MarketDatasetSnapshot(
    val key: MarketDatasetKey,
    val candles: List<Candle>,
    val source: String,
    val observedAtMillis: Long,
    val receivedAtMillis: Long,
    val allCandlesClosed: Boolean
)

enum class DatasetWriteStatus {
    ACCEPTED,
    REJECTED_EMPTY,
    REJECTED_INVALID_CANDLE,
    REJECTED_ORDER,
    REJECTED_FUTURE_TIMESTAMP,
    REJECTED_METADATA
}

data class DatasetWriteResult(
    val status: DatasetWriteStatus,
    val snapshot: MarketDatasetSnapshot? = null
) {
    val accepted: Boolean get() = status == DatasetWriteStatus.ACCEPTED
}

/**
 * Small deterministic registry. Keep provider networking, polling and Android
 * lifecycle outside this class so it can be tested without Android runtime.
 */
class MarketDatasetRegistry {
    private val datasets = linkedMapOf<MarketDatasetKey, MarketDatasetSnapshot>()

    @Synchronized
    fun replace(
        key: MarketDatasetKey,
        candles: List<Candle>,
        source: String,
        observedAtMillis: Long,
        receivedAtMillis: Long,
        nowMillis: Long,
        allCandlesClosed: Boolean
    ): DatasetWriteResult {
        if (candles.isEmpty()) return DatasetWriteResult(DatasetWriteStatus.REJECTED_EMPTY)
        if (source.isBlank() || observedAtMillis < 0L || receivedAtMillis < observedAtMillis ||
            nowMillis < receivedAtMillis
        ) return DatasetWriteResult(DatasetWriteStatus.REJECTED_METADATA)
        if (candles.any { !it.isValid() }) {
            return DatasetWriteResult(DatasetWriteStatus.REJECTED_INVALID_CANDLE)
        }
        if (candles.zipWithNext().any { (left, right) ->
                right.timestampMillis <= left.timestampMillis
            }
        ) return DatasetWriteResult(DatasetWriteStatus.REJECTED_ORDER)
        if (candles.any { it.timestampMillis > nowMillis }) {
            return DatasetWriteResult(DatasetWriteStatus.REJECTED_FUTURE_TIMESTAMP)
        }

        val immutableCandles = candles.toList()
        val snapshot = MarketDatasetSnapshot(
            key = key,
            candles = immutableCandles,
            source = source.trim(),
            observedAtMillis = observedAtMillis,
            receivedAtMillis = receivedAtMillis,
            allCandlesClosed = allCandlesClosed
        )
        datasets[key] = snapshot
        return DatasetWriteResult(DatasetWriteStatus.ACCEPTED, snapshot)
    }

    @Synchronized
    fun get(key: MarketDatasetKey): MarketDatasetSnapshot? = datasets[key]

    @Synchronized
    fun remove(key: MarketDatasetKey): MarketDatasetSnapshot? = datasets.remove(key)

    @Synchronized
    fun keys(): Set<MarketDatasetKey> = datasets.keys.toSet()
}
