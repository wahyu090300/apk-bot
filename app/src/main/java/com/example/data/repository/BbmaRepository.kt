package com.example.data.repository

import android.content.Context
import com.example.data.local.BbmaDatabase
import com.example.data.local.MonitorPreferences
import com.example.data.local.MonitorSettings
import com.example.data.local.SignalDao
import com.example.data.local.SignalEntity
import com.example.data.network.YahooFinanceApi
import com.example.domain.BbmaEngine
import com.example.model.BbmaSetupType
import com.example.model.Candle
import com.example.model.LiveScanResult
import com.example.model.MarketPair
import com.example.model.PerformanceStats
import com.example.model.SignalDirection
import com.example.model.SignalOutcome
import com.example.model.Timeframe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class BbmaRepository(
    private val api: YahooFinanceApi,
    private val signalDao: SignalDao,
    val monitorPreferences: MonitorPreferences
) {
    // Only expose real trade signals (BUY/SELL) by default while allowing legacy WAIT cleanup
    val allSignals: Flow<List<SignalEntity>> = signalDao.observeAllSignals()

    val performanceStats: Flow<PerformanceStats> = allSignals.map { list ->
        val tradeSignals = list.filter {
            it.directionCode != SignalDirection.NEUTRAL.name && it.setupTypeCode != BbmaSetupType.WAIT.code
        }
        val neutralWaits = list.size - tradeSignals.size
        val tpCount = tradeSignals.count { it.outcomeCode == SignalOutcome.TP.code }
        val slCount = tradeSignals.count { it.outcomeCode == SignalOutcome.SL.code }
        val openCount = tradeSignals.count { it.outcomeCode == SignalOutcome.WAIT.code }
        val decided = tpCount + slCount
        val winRate = if (decided > 0) (tpCount.toDouble() / decided.toDouble()) * 100.0 else 0.0
        val actionableRr = tradeSignals.filter { it.riskReward > 0.0 }
        val avgRr = if (actionableRr.isNotEmpty()) {
            actionableRr.sumOf { it.riskReward } / actionableRr.size
        } else 0.0

        PerformanceStats(
            totalSignals = tradeSignals.size,
            tpCount = tpCount,
            slCount = slCount,
            openCount = openCount,
            neutralWaitCount = neutralWaits,
            winRatePercent = winRate,
            averageRiskReward = avgRr
        )
    }

    val monitorSettings: Flow<MonitorSettings> = monitorPreferences.settingsFlow

    suspend fun fetchAndAnalyze(
        pair: MarketPair,
        timeframe: Timeframe,
        recordSignal: Boolean = true,
        includeMtfValidation: Boolean = true
    ): Result<LiveScanResult> = withContext(Dispatchers.IO) {
        runCatching {
            val rawCandles = fetchCandlesWithFallback(pair, timeframe)
            if (rawCandles.isEmpty()) {
                throw IllegalStateException("Data pasar untuk ${pair.code} sedang tidak tersedia.")
            }

            val finalCandles = if (timeframe.needs4HResample) {
                BbmaEngine.resampleTo4H(rawCandles)
            } else {
                rawCandles
            }

            val bbmaCandles = BbmaEngine.calculateIndicators(finalCandles)

            // Optional lower-timeframe fetch for Multi-Timeframe (MTF) Re-entry confirmation
            val lowerTf = timeframe.lowerTimeframe()
            val lowerBbmaCandles = if (includeMtfValidation && lowerTf != null) {
                runCatching {
                    val rawLower = fetchCandlesWithFallback(pair, lowerTf)
                    val resampledLower = if (lowerTf.needs4HResample) {
                        BbmaEngine.resampleTo4H(rawLower)
                    } else rawLower
                    BbmaEngine.calculateIndicators(resampledLower)
                }.getOrNull()
            } else null

            val result = BbmaEngine.evaluateSignal(
                pair = pair,
                timeframe = timeframe,
                bbmaCandles = bbmaCandles,
                lowerTfCandles = lowerBbmaCandles
            )

            // Resolve pending open signals for this pair using accurate candleTimestampSec
            resolvePendingSignalsForPair(pair, finalCandles)

            if (recordSignal) {
                persistActionableSignalIfNew(result)
            }

            result
        }
    }

    /**
     * Checks ALL pending (Open/WAIT) trade signals across all pairs against fresh intraday
     * candles (15m / 1h) so TP/SL hits are recorded accurately and Win Rate updates immediately.
     */
    suspend fun evaluateAllPendingSignals(): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            // Also purge noisy legacy non-signal WAIT rows so stats stay crystal clear
            signalDao.deleteNeutralWaitLogs()
            val pending = signalDao.getPendingWaitSignals()
            if (pending.isEmpty()) return@runCatching 0

            var resolvedCount = 0
            val byPair = pending.groupBy { MarketPair.fromCode(it.pairCode) }
            val now = System.currentTimeMillis()

            for ((pair, signals) in byPair) {
                val candles1h = fetchCandlesWithFallback(pair, Timeframe.H1)
                val candles15m = runCatching { fetchCandlesWithFallback(pair, Timeframe.M15) }.getOrNull().orEmpty()
                val checkSeries = if (candles15m.size >= 20) candles15m else candles1h

                for (sig in signals) {
                    val relevantCandles = if (sig.timeframeCode == Timeframe.M15.code && candles15m.isNotEmpty()) {
                        candles15m
                    } else {
                        candles1h.ifEmpty { checkSeries }
                    }
                    val outcome = BbmaEngine.checkOutcomeAgainstCandles(
                        direction = SignalDirection.fromCode(sig.directionCode),
                        stopLoss = sig.stopLoss,
                        takeProfit = sig.takeProfit,
                        signalCandleTimestampSec = sig.candleTimestampSec,
                        candles = relevantCandles
                    )
                    if (outcome != null && outcome != SignalOutcome.WAIT) {
                        signalDao.updateOutcome(sig.id, outcome.code, now)
                        resolvedCount++
                    }
                }
            }
            resolvedCount
        }
    }

    /**
     * Runs a genuine non-repainting BBMA backtest on real historical Yahoo Finance candles
     * for [pair] & [timeframe] and saves verified TP/SL/Open outcomes into Signal History.
     */
    suspend fun syncHistoricalBacktest(
        pair: MarketPair,
        timeframe: Timeframe
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            signalDao.deleteNeutralWaitLogs()
            val rawCandles = fetchCandlesWithFallback(pair, timeframe)
            if (rawCandles.size < 35) {
                throw IllegalStateException("Data historis ${pair.code} (${timeframe.code}) tidak cukup untuk validasi.")
            }
            val finalCandles = if (timeframe.needs4HResample) {
                BbmaEngine.resampleTo4H(rawCandles)
            } else {
                rawCandles
            }
            val bbmaCandles = BbmaEngine.calculateIndicators(finalCandles)
            val backtested = BbmaEngine.runHistoricalBacktest(pair, timeframe, bbmaCandles, maxSignals = 12)

            var added = 0
            val now = System.currentTimeMillis()
            for (item in backtested) {
                val existing = signalDao.findDuplicateSignal(
                    pairCode = pair.code,
                    timeframeCode = timeframe.code,
                    candleTs = item.candleTimestampSec,
                    directionCode = item.direction.name
                )
                if (existing == null) {
                    signalDao.insertSignal(
                        SignalEntity(
                            pairCode = pair.code,
                            timeframeCode = timeframe.code,
                            setupTypeCode = item.setupType.code,
                            directionCode = item.direction.name,
                            entryPrice = item.entryPrice,
                            stopLoss = item.stopLoss,
                            takeProfit = item.takeProfit,
                            riskReward = item.riskReward,
                            outcomeCode = item.outcome.code,
                            reasonSummary = item.reasonSummary,
                            candleTimestampSec = item.candleTimestampSec,
                            createdAtMillis = item.candleTimestampSec * 1000L,
                            resolvedAtMillis = if (item.outcome != SignalOutcome.WAIT) now else null
                        )
                    )
                    added++
                } else if (existing.outcomeCode == SignalOutcome.WAIT.code && item.outcome != SignalOutcome.WAIT) {
                    signalDao.updateOutcome(existing.id, item.outcome.code, now)
                }
            }
            added
        }
    }

    private suspend fun resolvePendingSignalsForPair(pair: MarketPair, candles: List<Candle>) {
        val pending = signalDao.getPendingWaitSignals().filter { it.pairCode == pair.code }
        val now = System.currentTimeMillis()
        for (sig in pending) {
            val outcome = BbmaEngine.checkOutcomeAgainstCandles(
                direction = SignalDirection.fromCode(sig.directionCode),
                stopLoss = sig.stopLoss,
                takeProfit = sig.takeProfit,
                signalCandleTimestampSec = sig.candleTimestampSec,
                candles = candles
            )
            if (outcome != null && outcome != SignalOutcome.WAIT) {
                signalDao.updateOutcome(sig.id, outcome.code, now)
            }
        }
    }

    private suspend fun fetchCandlesWithFallback(pair: MarketPair, timeframe: Timeframe): List<Candle> {
        val primary = runCatching {
            parseChartResponse(pair.yahooSymbol, timeframe)
        }.getOrNull().orEmpty()

        if (primary.size >= 25 || pair.fallbackSymbol == null) {
            return primary
        }
        return runCatching {
            parseChartResponse(pair.fallbackSymbol, timeframe)
        }.getOrElse { primary }
    }

    private suspend fun parseChartResponse(symbol: String, timeframe: Timeframe): List<Candle> {
        val response = api.getChart(
            symbol = symbol,
            interval = timeframe.yahooInterval,
            range = timeframe.yahooRange
        )
        val result = response.chart?.result?.firstOrNull() ?: return emptyList()
        val timestamps = result.timestamp ?: return emptyList()
        val quote = result.indicators?.quote?.firstOrNull() ?: return emptyList()

        val opens = quote.open.orEmpty()
        val highs = quote.high.orEmpty()
        val lows = quote.low.orEmpty()
        val closes = quote.close.orEmpty()
        val volumes = quote.volume.orEmpty()

        val candles = ArrayList<Candle>(timestamps.size)
        for (i in timestamps.indices) {
            val o = opens.getOrNull(i)
            val h = highs.getOrNull(i)
            val l = lows.getOrNull(i)
            val c = closes.getOrNull(i)
            if (o != null && h != null && l != null && c != null && o > 0.0 && h >= l) {
                candles.add(
                    Candle(
                        timestampSec = timestamps[i],
                        open = o,
                        high = h,
                        low = l,
                        close = c,
                        volume = volumes.getOrNull(i) ?: 0L
                    )
                )
            }
        }
        return candles
    }

    /**
     * Persists ONLY genuine actionable BBMA trade signals (CSAK, CSM, REENTRY).
     * Non-signal WAIT states are intentionally NOT recorded as fake open trades so
     * Total Sinyal, Win Rate, and TP/SL counters remain 100% credible.
     */
    private suspend fun persistActionableSignalIfNew(scan: LiveScanResult) {
        if (scan.setupType == BbmaSetupType.WAIT || scan.direction == SignalDirection.NEUTRAL) {
            return
        }

        val duplicate = signalDao.findDuplicateSignal(
            pairCode = scan.pair.code,
            timeframeCode = scan.timeframe.code,
            candleTs = scan.candleTimestampSec,
            directionCode = scan.direction.name
        )
        if (duplicate != null) return

        signalDao.insertSignal(
            SignalEntity(
                pairCode = scan.pair.code,
                timeframeCode = scan.timeframe.code,
                setupTypeCode = scan.setupType.code,
                directionCode = scan.direction.name,
                entryPrice = scan.entryPrice,
                stopLoss = scan.stopLoss,
                takeProfit = scan.takeProfit,
                riskReward = scan.riskReward,
                outcomeCode = SignalOutcome.WAIT.code,
                reasonSummary = scan.reasonSummary,
                candleTimestampSec = scan.candleTimestampSec,
                createdAtMillis = scan.candleTimestampSec * 1000L
            )
        )
    }

    suspend fun cleanupNeutralWaitLogs(): Int = withContext(Dispatchers.IO) {
        signalDao.deleteNeutralWaitLogs()
    }

    suspend fun updateSignalOutcome(signalId: Long, outcome: SignalOutcome) {
        val resolvedAt = if (outcome == SignalOutcome.WAIT) null else System.currentTimeMillis()
        signalDao.updateOutcome(signalId, outcome.code, resolvedAt)
    }

    suspend fun deleteSignal(signalId: Long) {
        signalDao.deleteById(signalId)
    }

    suspend fun clearHistory() {
        signalDao.clearAll()
    }

    companion object {
        @Volatile
        private var INSTANCE: BbmaRepository? = null

        fun getInstance(context: Context): BbmaRepository {
            return INSTANCE ?: synchronized(this) {
                val appCtx = context.applicationContext
                val db = BbmaDatabase.getInstance(appCtx)
                BbmaRepository(
                    api = YahooFinanceApi.create(),
                    signalDao = db.signalDao(),
                    monitorPreferences = MonitorPreferences(appCtx)
                ).also { INSTANCE = it }
            }
        }
    }
}
