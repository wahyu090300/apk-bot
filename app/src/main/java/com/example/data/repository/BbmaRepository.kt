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
    val allSignals: Flow<List<SignalEntity>> = signalDao.observeAllSignals()

    val performanceStats: Flow<PerformanceStats> = allSignals.map { list ->
        val tpCount = list.count { it.outcomeCode == SignalOutcome.TP.code }
        val slCount = list.count { it.outcomeCode == SignalOutcome.SL.code }
        val waitCount = list.count { it.outcomeCode == SignalOutcome.WAIT.code }
        val decided = tpCount + slCount
        val winRate = if (decided > 0) (tpCount.toDouble() / decided.toDouble()) * 100.0 else 0.0
        val actionable = list.filter { it.riskReward > 0.0 }
        val avgRr = if (actionable.isNotEmpty()) actionable.sumOf { it.riskReward } / actionable.size else 0.0
        PerformanceStats(
            totalSignals = list.size,
            tpCount = tpCount,
            slCount = slCount,
            waitCount = waitCount,
            winRatePercent = winRate,
            averageRiskReward = avgRr
        )
    }

    val monitorSettings: Flow<MonitorSettings> = monitorPreferences.settingsFlow

    suspend fun fetchAndAnalyze(
        pair: MarketPair,
        timeframe: Timeframe,
        recordSignal: Boolean = true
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
            val result = BbmaEngine.evaluateSignal(pair, timeframe, bbmaCandles)

            // Resolve any pending WAIT signals for this pair using fresh real market candles
            val pending = signalDao.getPendingWaitSignals().filter { it.pairCode == pair.code }
            val now = System.currentTimeMillis()
            for (sig in pending) {
                val outcome = BbmaEngine.checkOutcomeAgainstCandles(
                    direction = SignalDirection.fromCode(sig.directionCode),
                    stopLoss = sig.stopLoss,
                    takeProfit = sig.takeProfit,
                    createdAtMillis = sig.createdAtMillis,
                    candles = finalCandles
                )
                if (outcome != null && outcome != SignalOutcome.WAIT) {
                    signalDao.updateOutcome(sig.id, outcome.code, now)
                }
            }

            if (recordSignal) {
                persistSignalIfNew(result)
            }

            result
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

    private suspend fun persistSignalIfNew(scan: LiveScanResult) {
        val latest = signalDao.getLatestForPairAndTimeframe(scan.pair.code, scan.timeframe.code)
        val isDuplicateCandle = latest != null &&
            latest.candleTimestampSec == scan.candleTimestampSec &&
            latest.setupTypeCode == scan.setupType.code &&
            latest.directionCode == scan.direction.name

        if (isDuplicateCandle) return

        // Always record actionable signals (CSAK, CSM, REENTRY), and record WAIT if latest isn't already WAIT
        val shouldInsert = scan.setupType != BbmaSetupType.WAIT ||
            latest == null ||
            latest.setupTypeCode != BbmaSetupType.WAIT.code

        if (shouldInsert) {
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
                    createdAtMillis = scan.fetchedAtMillis
                )
            )
        }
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
