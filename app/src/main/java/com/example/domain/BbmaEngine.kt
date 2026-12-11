package com.example.domain

import com.example.model.BacktestSignalSummary
import com.example.model.BbmaCandle
import com.example.model.BbmaSetupType
import com.example.model.Candle
import com.example.model.LiveScanResult
import com.example.model.MarketPair
import com.example.model.MarketSessionHelper
import com.example.model.MtfValidationInfo
import com.example.model.SignalDirection
import com.example.model.SignalOutcome
import com.example.model.Timeframe
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object BbmaEngine {

    fun resampleTo4H(hourlyCandles: List<Candle>): List<Candle> {
        if (hourlyCandles.isEmpty()) return emptyList()
        val bucketSec = 4L * 3600L
        return hourlyCandles
            .sortedBy { it.timestampSec }
            .groupBy { it.timestampSec / bucketSec }
            .toSortedMap()
            .values
            .map { group ->
                Candle(
                    timestampSec = group.first().timestampSec,
                    open = group.first().open,
                    high = group.maxOf { it.high },
                    low = group.minOf { it.low },
                    close = group.last().close,
                    volume = group.sumOf { it.volume }
                )
            }
    }

    /**
     * Calculates official BBMA Oma Ally indicators:
     * - Bollinger Bands (20, SD 2.0, SMA Close)
     * - LWMA 5 High & LWMA 5 Low (Linear Weighted Moving Average)
     * - LWMA 10 High & LWMA 10 Low (Linear Weighted Moving Average)
     * - EMA 50 Close
     */
    fun calculateIndicators(candles: List<Candle>): List<BbmaCandle> {
        if (candles.isEmpty()) return emptyList()
        val sorted = candles.sortedBy { it.timestampSec }
        val result = ArrayList<BbmaCandle>(sorted.size)

        val emaMultiplier = 2.0 / (50.0 + 1.0)
        var currentEma50: Double? = null

        for (i in sorted.indices) {
            val c = sorted[i]

            val bbMid: Double?
            val bbTop: Double?
            val bbLow: Double?
            if (i >= 19) {
                val window = sorted.subList(i - 19, i + 1)
                val mean = window.sumOf { it.close } / 20.0
                val variance = window.sumOf { (it.close - mean) * (it.close - mean) } / 20.0
                val stdDev = sqrt(variance)
                bbMid = mean
                bbTop = mean + 2.0 * stdDev
                bbLow = mean - 2.0 * stdDev
            } else {
                bbMid = null
                bbTop = null
                bbLow = null
            }

            val ma5High = computeLwma(sorted, i, 5) { it.high }
            val ma5Low = computeLwma(sorted, i, 5) { it.low }
            val ma10High = computeLwma(sorted, i, 10) { it.high }
            val ma10Low = computeLwma(sorted, i, 10) { it.low }

            currentEma50 = when {
                i < 49 -> null
                i == 49 -> sorted.subList(0, 50).sumOf { it.close } / 50.0
                else -> (c.close - (currentEma50 ?: c.close)) * emaMultiplier + (currentEma50 ?: c.close)
            }

            result.add(
                BbmaCandle(
                    candle = c,
                    bbTop = bbTop,
                    bbMid = bbMid,
                    bbLow = bbLow,
                    ma5High = ma5High,
                    ma5Low = ma5Low,
                    ma10High = ma10High,
                    ma10Low = ma10Low,
                    ema50 = currentEma50
                )
            )
        }
        return result
    }

    private inline fun computeLwma(
        candles: List<Candle>,
        endIndex: Int,
        period: Int,
        selector: (Candle) -> Double
    ): Double? {
        if (endIndex < period - 1) return null
        var weightedSum = 0.0
        val weightDenom = (period * (period + 1)) / 2.0
        for (offset in 0 until period) {
            val weight = (offset + 1).toDouble()
            weightedSum += selector(candles[endIndex - period + 1 + offset]) * weight
        }
        return weightedSum / weightDenom
    }

    private data class CandidateSignal(
        val setupType: BbmaSetupType,
        val direction: SignalDirection,
        val entryPrice: Double,
        val stopLoss: Double,
        val takeProfit: Double,
        val riskReward: Double,
        val reentryZoneLow: Double?,
        val reentryZoneHigh: Double?,
        val validityScore: Int,
        val reasonSummary: String,
        val candleTimestampSec: Long
    )

    /**
     * Non-repainting evaluation anchored strictly on closed candle [evalIndex].
     * Never uses unstable live tick prices to compute entry/SL/TP so refreshing
     * will not randomly flip a valid Re-entry into WAIT.
     */
    private fun evaluateAtClosedIndex(
        pair: MarketPair,
        timeframe: Timeframe,
        bbmaCandles: List<BbmaCandle>,
        evalIndex: Int
    ): CandidateSignal? {
        if (evalIndex < 20 || evalIndex >= bbmaCandles.size) return null
        val curr = bbmaCandles[evalIndex]
        val prev = bbmaCandles[evalIndex - 1]

        val bbTop = curr.bbTop ?: return null
        val bbMid = curr.bbMid ?: return null
        val bbLow = curr.bbLow ?: return null
        val ma5H = curr.ma5High ?: return null
        val ma5L = curr.ma5Low ?: return null
        val ma10H = curr.ma10High ?: return null
        val ma10L = curr.ma10Low ?: return null
        val ema50 = curr.ema50 ?: bbMid

        val bbWidth = bbTop - bbLow
        val minSpreadThreshold = pair.pipSize * when (timeframe) {
            Timeframe.M15 -> 10.0
            Timeframe.H1 -> 18.0
            Timeframe.H4 -> 34.0
            Timeframe.D1 -> 65.0
        }
        if (bbWidth < minSpreadThreshold) return null

        val lookbackStart = max(20, evalIndex - 8)
        val recentWindow = bbmaCandles.subList(lookbackStart, evalIndex)

        val hadBullCsm = recentWindow.any { bar ->
            val top = bar.bbTop ?: Double.MAX_VALUE
            bar.candle.close > top && bar.candle.close > bar.candle.open
        }
        val hadBullCsak = recentWindow.any { bar ->
            val mid = bar.bbMid ?: Double.MAX_VALUE
            val m5h = bar.ma5High ?: Double.MAX_VALUE
            val m10h = bar.ma10High ?: Double.MAX_VALUE
            bar.candle.open <= mid && bar.candle.close > mid && bar.candle.close > m5h && bar.candle.close > m10h
        }
        val hadBearCsm = recentWindow.any { bar ->
            val low = bar.bbLow ?: Double.MIN_VALUE
            bar.candle.close < low && bar.candle.close < bar.candle.open
        }
        val hadBearCsak = recentWindow.any { bar ->
            val mid = bar.bbMid ?: Double.MIN_VALUE
            val m5l = bar.ma5Low ?: Double.MIN_VALUE
            val m10l = bar.ma10Low ?: Double.MIN_VALUE
            bar.candle.open >= mid && bar.candle.close < mid && bar.candle.close < m5l && bar.candle.close < m10l
        }

        // 1. Official BBMA Re-entry Buy / Sell (anchored to closed candle + LWMA 5/10 zone)
        val buyZoneHigh = max(ma5L, ma10L)
        val buyZoneLow = min(ma5L, ma10L)
        val reentryBuy = (hadBullCsm || hadBullCsak) &&
            curr.candle.low <= buyZoneHigh &&
            curr.candle.close >= bbMid &&
            curr.candle.close >= buyZoneLow &&
            (curr.candle.close >= curr.candle.open || (curr.candle.close - curr.candle.low) > (curr.candle.high - curr.candle.close))

        val sellZoneHigh = max(ma5H, ma10H)
        val sellZoneLow = min(ma5H, ma10H)
        val reentrySell = (hadBearCsm || hadBearCsak) &&
            curr.candle.high >= sellZoneLow &&
            curr.candle.close <= bbMid &&
            curr.candle.close <= sellZoneHigh &&
            (curr.candle.close <= curr.candle.open || (curr.candle.high - curr.candle.close) > (curr.candle.close - curr.candle.low))

        // 2. CSAK (Candlestick Arah Kukuh)
        val prevMid = prev.bbMid ?: prev.candle.close
        val csakBuy = prev.candle.close <= prevMid &&
            curr.candle.close > bbMid &&
            curr.candle.close > ma5H &&
            curr.candle.close > ma10H &&
            curr.candle.close > curr.candle.open

        val csakSell = prev.candle.close >= prevMid &&
            curr.candle.close < bbMid &&
            curr.candle.close < ma5L &&
            curr.candle.close < ma10L &&
            curr.candle.close < curr.candle.open

        // 3. CSM (Candlestick Momentum)
        val csmBuy = curr.candle.close > bbTop && curr.candle.close > curr.candle.open
        val csmSell = curr.candle.close < bbLow && curr.candle.close < curr.candle.open

        val setupAndDir: Triple<BbmaSetupType, SignalDirection, String>? = when {
            reentryBuy -> Triple(
                BbmaSetupType.REENTRY,
                SignalDirection.BUY,
                buildString {
                    append("Re-entry BUY Valid: harga retest zona LWMA 5/10 Low setelah ")
                    append(if (hadBullCsm) "CSM" else "CSAK")
                    append(" bullish dan close terjaga di atas Mid BB.")
                }
            )
            reentrySell -> Triple(
                BbmaSetupType.REENTRY,
                SignalDirection.SELL,
                buildString {
                    append("Re-entry SELL Valid: harga retest zona LWMA 5/10 High setelah ")
                    append(if (hadBearCsm) "CSM" else "CSAK")
                    append(" bearish dan close terjaga di bawah Mid BB.")
                }
            )
            csakBuy -> Triple(
                BbmaSetupType.CSAK,
                SignalDirection.BUY,
                "CSAK BUY: candle close kukuh menembus Mid BB serta LWMA 5 & 10 High."
            )
            csakSell -> Triple(
                BbmaSetupType.CSAK,
                SignalDirection.SELL,
                "CSAK SELL: candle close kukuh menembus Mid BB serta LWMA 5 & 10 Low."
            )
            csmBuy -> Triple(
                BbmaSetupType.CSM,
                SignalDirection.BUY,
                "CSM BUY: candlestick momentum close di luar Top BB (tunggu pullback ke zona LWMA 5/10 Low untuk entry optimal)."
            )
            csmSell -> Triple(
                BbmaSetupType.CSM,
                SignalDirection.SELL,
                "CSM SELL: candlestick momentum close di luar Low BB (tunggu pullback ke zona LWMA 5/10 High untuk entry optimal)."
            )
            else -> null
        }

        val (setupType, direction, reason) = setupAndDir ?: return null

        // Fixed entry anchored strictly to the closed signal candle close (non-repainting!)
        val entry = curr.candle.close
        val swingWindow = bbmaCandles.subList(max(0, evalIndex - 5), evalIndex + 1)
        val swingLow = swingWindow.minOf { it.candle.low }
        val swingHigh = swingWindow.maxOf { it.candle.high }

        val minStopDistance = pair.pipSize * when (timeframe) {
            Timeframe.M15 -> 10.0
            Timeframe.H1 -> 18.0
            Timeframe.H4 -> 32.0
            Timeframe.D1 -> 55.0
        }
        val maxStopDistance = pair.pipSize * when (timeframe) {
            Timeframe.M15 -> 35.0
            Timeframe.H1 -> 65.0
            Timeframe.H4 -> 130.0
            Timeframe.D1 -> 240.0
        }

        val sl: Double
        val tp: Double
        val targetRr = if (setupType == BbmaSetupType.REENTRY) 2.2 else 2.0

        if (direction == SignalDirection.BUY) {
            val structuralSl = min(swingLow - pair.pipSize * 2.0, min(ma10L, bbMid - bbWidth * 0.28))
            val rawRisk = (entry - structuralSl).coerceIn(minStopDistance, maxStopDistance)
            sl = entry - rawRisk
            tp = entry + rawRisk * targetRr
        } else {
            val structuralSl = max(swingHigh + pair.pipSize * 2.0, max(ma10H, bbMid + bbWidth * 0.28))
            val rawRisk = (structuralSl - entry).coerceIn(minStopDistance, maxStopDistance)
            sl = entry + rawRisk
            tp = entry - rawRisk * targetRr
        }

        val risk = abs(entry - sl)
        val reward = abs(tp - entry)
        val rr = if (risk > 0.0) reward / risk else 0.0

        val emaAligned = (direction == SignalDirection.BUY && entry >= ema50) ||
            (direction == SignalDirection.SELL && entry <= ema50)

        var score = when (setupType) {
            BbmaSetupType.REENTRY -> 70
            BbmaSetupType.CSAK -> 62
            BbmaSetupType.CSM -> 58
            BbmaSetupType.WAIT -> 0
        }
        if (emaAligned) score += 15
        if (setupType == BbmaSetupType.REENTRY && ((direction == SignalDirection.BUY && hadBullCsm) || (direction == SignalDirection.SELL && hadBearCsm))) {
            score += 10
        }

        val zoneLow = if (direction == SignalDirection.BUY) buyZoneLow else sellZoneLow
        val zoneHigh = if (direction == SignalDirection.BUY) buyZoneHigh else sellZoneHigh

        return CandidateSignal(
            setupType = setupType,
            direction = direction,
            entryPrice = entry,
            stopLoss = sl,
            takeProfit = tp,
            riskReward = rr,
            reentryZoneLow = zoneLow,
            reentryZoneHigh = zoneHigh,
            validityScore = score.coerceIn(0, 95),
            reasonSummary = reason,
            candleTimestampSec = curr.candle.timestampSec
        )
    }

    /**
     * Evaluates the live chart strictly on confirmed closed candles (anti-repainting)
     * and checks up to the last 2 closed candles so a valid active Re-entry zone does NOT
     * vanish immediately when a new candle opens while price is still inside the valid zone.
     */
    fun evaluateSignal(
        pair: MarketPair,
        timeframe: Timeframe,
        bbmaCandles: List<BbmaCandle>,
        lowerTfCandles: List<BbmaCandle>? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): LiveScanResult {
        val currentPrice = bbmaCandles.lastOrNull()?.candle?.close ?: 0.0
        val prevClose = bbmaCandles.getOrNull(bbmaCandles.size - 2)?.candle?.close ?: currentPrice
        val changePct = if (prevClose != 0.0) ((currentPrice - prevClose) / prevClose) * 100.0 else 0.0

        if (bbmaCandles.size < 25) {
            return LiveScanResult(
                pair = pair,
                timeframe = timeframe,
                currentPrice = currentPrice,
                priceChangePercent = changePct,
                candles = bbmaCandles,
                setupType = BbmaSetupType.WAIT,
                direction = SignalDirection.NEUTRAL,
                entryPrice = currentPrice,
                stopLoss = currentPrice,
                takeProfit = currentPrice,
                riskReward = 0.0,
                reasonSummary = "Data candle belum mencukupi untuk menghitung Bollinger Band 20 dan LWMA 5/10.",
                cautionNotice = "Menunggu minimal 25 candle historis.",
                candleTimestampSec = bbmaCandles.lastOrNull()?.candle?.timestampSec ?: (nowMillis / 1000L),
                fetchedAtMillis = nowMillis
            )
        }

        val lastClosedIdx = bbmaCandles.size - 2
        val latestCandle = bbmaCandles.last().candle

        // Check latest closed candle first; if neutral, check 1 candle earlier ONLY if still active (not invalidated)
        var candidate = evaluateAtClosedIndex(pair, timeframe, bbmaCandles, lastClosedIdx)
        if (candidate == null && lastClosedIdx - 1 >= 20) {
            val prevCandidate = evaluateAtClosedIndex(pair, timeframe, bbmaCandles, lastClosedIdx - 1)
            if (prevCandidate != null && isStillActiveZone(prevCandidate, bbmaCandles[lastClosedIdx].candle, latestCandle)) {
                candidate = prevCandidate.copy(
                    reasonSummary = "${prevCandidate.reasonSummary} (Zona masih aktif & belum menyentuh SL/TP)."
                )
            }
        }

        val sessionStatus = MarketSessionHelper.currentStatus(nowMillis)
        val cautionList = mutableListOf<String>()
        if (!sessionStatus.isHighLiquidity && timeframe == Timeframe.M15) {
            cautionList.add("Likuiditas sesi rendah (${sessionStatus.liquidityLabel}); sinyal M15 lebih rentan fakeout.")
        }

        if (candidate == null) {
            val curr = bbmaCandles[lastClosedIdx]
            val bbWidth = (curr.bbTop ?: 0.0) - (curr.bbLow ?: 0.0)
            val isTight = bbWidth < pair.pipSize * when (timeframe) {
                Timeframe.M15 -> 10.0
                Timeframe.H1 -> 18.0
                Timeframe.H4 -> 34.0
                Timeframe.D1 -> 65.0
            }
            return LiveScanResult(
                pair = pair,
                timeframe = timeframe,
                currentPrice = currentPrice,
                priceChangePercent = changePct,
                candles = bbmaCandles,
                setupType = BbmaSetupType.WAIT,
                direction = SignalDirection.NEUTRAL,
                entryPrice = currentPrice,
                stopLoss = currentPrice,
                takeProfit = currentPrice,
                riskReward = 0.0,
                reasonSummary = if (isTight) {
                    "Bollinger Band menyempit (sideways ketat). Pasar belum menunjukkan ekspansi arah yang aman."
                } else {
                    "Candle penutupan terakhir berada di area netral tanpa konfirmasi CSAK, CSM, atau Re-entry LWMA 5/10."
                },
                cautionNotice = cautionList.firstOrNull()
                    ?: "Tunggu candle berikutnya close untuk konfirmasi non-repainting.",
                candleTimestampSec = curr.candle.timestampSec,
                fetchedAtMillis = nowMillis
            )
        }

        // Optional Multi-Timeframe (MTF) confirmation on Lower Timeframe
        val lowerTf = timeframe.lowerTimeframe()
        val mtfInfo = if (lowerTf != null && !lowerTfCandles.isNullOrEmpty() && lowerTfCandles.size >= 25) {
            evaluateMtfConfluence(lowerTf, lowerTfCandles, candidate.direction)
        } else {
            null
        }

        val finalScore = (candidate.validityScore + if (mtfInfo?.isConfirmed == true) 10 else 0).coerceAtMost(98)

        val currEma50 = bbmaCandles[lastClosedIdx].ema50
        if (currEma50 != null && (
                (candidate.direction == SignalDirection.BUY && candidate.entryPrice < currEma50) ||
                    (candidate.direction == SignalDirection.SELL && candidate.entryPrice > currEma50)
                )
        ) {
            cautionList.add("Harga berlawanan dengan EMA 50; pastikan konfirmasi MTF mendukung sebelum masuk.")
        }

        return LiveScanResult(
            pair = pair,
            timeframe = timeframe,
            currentPrice = currentPrice,
            priceChangePercent = changePct,
            candles = bbmaCandles,
            setupType = candidate.setupType,
            direction = candidate.direction,
            entryPrice = candidate.entryPrice,
            stopLoss = candidate.stopLoss,
            takeProfit = candidate.takeProfit,
            riskReward = candidate.riskReward,
            reentryZoneLow = candidate.reentryZoneLow,
            reentryZoneHigh = candidate.reentryZoneHigh,
            mtfValidation = mtfInfo,
            validityScore = finalScore,
            reasonSummary = candidate.reasonSummary,
            cautionNotice = cautionList.firstOrNull(),
            candleTimestampSec = candidate.candleTimestampSec,
            fetchedAtMillis = nowMillis
        )
    }

    private fun isStillActiveZone(
        candidate: CandidateSignal,
        nextClosed: Candle,
        liveCandle: Candle
    ): Boolean {
        val bars = listOf(nextClosed, liveCandle)
        return if (candidate.direction == SignalDirection.BUY) {
            bars.none { it.low <= candidate.stopLoss || it.high >= candidate.takeProfit }
        } else {
            bars.none { it.high >= candidate.stopLoss || it.low <= candidate.takeProfit }
        }
    }

    private fun evaluateMtfConfluence(
        lowerTf: Timeframe,
        lowerCandles: List<BbmaCandle>,
        htfDirection: SignalDirection
    ): MtfValidationInfo {
        val recent = lowerCandles.takeLast(6).dropLast(1) // last 5 closed LTF bars
        val confirmed = recent.any { bar ->
            val mid = bar.bbMid ?: return@any false
            val m5h = bar.ma5High ?: return@any false
            val m5l = bar.ma5Low ?: return@any false
            if (htfDirection == SignalDirection.BUY) {
                bar.candle.close > mid && bar.candle.close > m5h
            } else {
                bar.candle.close < mid && bar.candle.close < m5l
            }
        }
        val detail = if (confirmed) {
            "Terkonfirmasi di ${lowerTf.code}: candle close searah menembus Mid BB & LWMA 5."
        } else {
            "Belum ada konfirmasi CSAK/Momentum searah di ${lowerTf.code} — tunggu konfirmasi entry."
        }
        return MtfValidationInfo(lowerTf, confirmed, detail)
    }

    /**
     * Checks TP/SL hits strictly using candles AFTER the signal candle timestamp.
     */
    fun checkOutcomeAgainstCandles(
        direction: SignalDirection,
        stopLoss: Double,
        takeProfit: Double,
        signalCandleTimestampSec: Long,
        candles: List<Candle>
    ): SignalOutcome? {
        if (direction == SignalDirection.NEUTRAL) return null
        val subsequent = candles
            .filter { it.timestampSec > signalCandleTimestampSec }
            .sortedBy { it.timestampSec }

        for (c in subsequent) {
            if (direction == SignalDirection.BUY) {
                if (c.low <= stopLoss) return SignalOutcome.SL
                if (c.high >= takeProfit) return SignalOutcome.TP
            } else if (direction == SignalDirection.SELL) {
                if (c.high >= stopLoss) return SignalOutcome.SL
                if (c.low <= takeProfit) return SignalOutcome.TP
            }
        }
        return null
    }

    /**
     * Runs a genuine non-repainting historical backtest across real fetched OHLC candles
     * so the user can see verified past BBMA setups & their real TP/SL outcomes.
     */
    fun runHistoricalBacktest(
        pair: MarketPair,
        timeframe: Timeframe,
        bbmaCandles: List<BbmaCandle>,
        maxSignals: Int = 15
    ): List<BacktestSignalSummary> {
        if (bbmaCandles.size < 35) return emptyList()
        val rawCandles = bbmaCandles.map { it.candle }
        val results = mutableListOf<BacktestSignalSummary>()
        var nextAllowedIndex = 22

        val lastIndex = bbmaCandles.size - 2
        var i = 22
        while (i <= lastIndex) {
            if (i < nextAllowedIndex) {
                i++
                continue
            }
            val candidate = evaluateAtClosedIndex(pair, timeframe, bbmaCandles, i)
            if (candidate != null) {
                // Walk forward bar-by-bar to find exact resolution bar
                var resolvedOutcome = SignalOutcome.WAIT
                var resolvedAtIndex = lastIndex
                for (j in (i + 1)..lastIndex) {
                    val c = rawCandles[j]
                    val hit = if (candidate.direction == SignalDirection.BUY) {
                        when {
                            c.low <= candidate.stopLoss -> SignalOutcome.SL
                            c.high >= candidate.takeProfit -> SignalOutcome.TP
                            else -> null
                        }
                    } else {
                        when {
                            c.high >= candidate.stopLoss -> SignalOutcome.SL
                            c.low <= candidate.takeProfit -> SignalOutcome.TP
                            else -> null
                        }
                    }
                    if (hit != null) {
                        resolvedOutcome = hit
                        resolvedAtIndex = j
                        break
                    }
                }
                results.add(
                    BacktestSignalSummary(
                        candleTimestampSec = candidate.candleTimestampSec,
                        setupType = candidate.setupType,
                        direction = candidate.direction,
                        entryPrice = candidate.entryPrice,
                        stopLoss = candidate.stopLoss,
                        takeProfit = candidate.takeProfit,
                        riskReward = candidate.riskReward,
                        outcome = resolvedOutcome,
                        reasonSummary = candidate.reasonSummary
                    )
                )
                // Avoid overlapping duplicate entries while previous trade is still open
                nextAllowedIndex = max(i + 3, resolvedAtIndex + 1)
            }
            i++
        }
        return results.takeLast(maxSignals).reversed()
    }
}
