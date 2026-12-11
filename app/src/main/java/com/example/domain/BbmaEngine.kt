package com.example.domain

import com.example.model.BbmaCandle
import com.example.model.BbmaSetupType
import com.example.model.Candle
import com.example.model.LiveScanResult
import com.example.model.MarketPair
import com.example.model.MarketSessionHelper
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

            val ma5High = if (i >= 4) sorted.subList(i - 4, i + 1).sumOf { it.high } / 5.0 else null
            val ma5Low = if (i >= 4) sorted.subList(i - 4, i + 1).sumOf { it.low } / 5.0 else null
            val ma10High = if (i >= 9) sorted.subList(i - 9, i + 1).sumOf { it.high } / 10.0 else null
            val ma10Low = if (i >= 9) sorted.subList(i - 9, i + 1).sumOf { it.low } / 10.0 else null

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

    fun evaluateSignal(
        pair: MarketPair,
        timeframe: Timeframe,
        bbmaCandles: List<BbmaCandle>,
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
                reasonSummary = "Data candle belum mencukupi untuk menghitung Bollinger Band 20 dan MA5/10.",
                cautionNotice = "Menunggu minimal 25 candle historis.",
                candleTimestampSec = bbmaCandles.lastOrNull()?.candle?.timestampSec ?: (nowMillis / 1000L),
                fetchedAtMillis = nowMillis
            )
        }

        // Analyze the latest completed candle (index size - 2) for reliable close confirmation,
        // fallback to last if market snapshot aligns closely.
        val evalIndex = (bbmaCandles.size - 2).coerceAtLeast(20)
        val curr = bbmaCandles[evalIndex]
        val prev = bbmaCandles[evalIndex - 1]
        val latest = bbmaCandles.last()

        val bbTop = curr.bbTop ?: currentPrice
        val bbMid = curr.bbMid ?: currentPrice
        val bbLow = curr.bbLow ?: currentPrice
        val ma5H = curr.ma5High ?: currentPrice
        val ma5L = curr.ma5Low ?: currentPrice
        val ma10H = curr.ma10High ?: currentPrice
        val ma10L = curr.ma10Low ?: currentPrice
        val ema50 = curr.ema50 ?: bbMid

        val bbWidth = bbTop - bbLow
        val minSpreadThreshold = pair.pipSize * when (timeframe) {
            Timeframe.M15 -> 12.0
            Timeframe.H1 -> 22.0
            Timeframe.H4 -> 40.0
            Timeframe.D1 -> 75.0
        }

        val sessionStatus = MarketSessionHelper.currentStatus(nowMillis)
        val cautionList = mutableListOf<String>()
        if (!sessionStatus.isHighLiquidity && timeframe == Timeframe.M15) {
            cautionList.add("Likuiditas sesi rendah (${sessionStatus.liquidityLabel}); sinyal M15 lebih rentan fakeout.")
        }
        if (bbWidth < minSpreadThreshold) {
            return LiveScanResult(
                pair = pair,
                timeframe = timeframe,
                currentPrice = latest.candle.close,
                priceChangePercent = changePct,
                candles = bbmaCandles,
                setupType = BbmaSetupType.WAIT,
                direction = SignalDirection.NEUTRAL,
                entryPrice = latest.candle.close,
                stopLoss = latest.candle.close,
                takeProfit = latest.candle.close,
                riskReward = 0.0,
                reasonSummary = "Bollinger Band menyempit (sideways/konsolidasi ketat). Pasar belum menunjukkan ekspansi arah yang aman.",
                cautionNotice = "Status WAIT aktif untuk menghindari whipsaw di area flat BB.",
                candleTimestampSec = curr.candle.timestampSec,
                fetchedAtMillis = nowMillis
            )
        }

        val recentWindow = bbmaCandles.subList(max(20, evalIndex - 6), evalIndex)
        val hadRecentBullMomentum = recentWindow.any { bar ->
            val top = bar.bbTop ?: Double.MAX_VALUE
            val mid = bar.bbMid ?: Double.MAX_VALUE
            val m5h = bar.ma5High ?: Double.MAX_VALUE
            bar.candle.close > top || (bar.candle.open < mid && bar.candle.close > mid && bar.candle.close > m5h)
        }
        val hadRecentBearMomentum = recentWindow.any { bar ->
            val low = bar.bbLow ?: Double.MIN_VALUE
            val mid = bar.bbMid ?: Double.MIN_VALUE
            val m5l = bar.ma5Low ?: Double.MIN_VALUE
            bar.candle.close < low || (bar.candle.open > mid && bar.candle.close < mid && bar.candle.close < m5l)
        }

        val minStopDistance = pair.pipSize * when (timeframe) {
            Timeframe.M15 -> 10.0
            Timeframe.H1 -> 18.0
            Timeframe.H4 -> 35.0
            Timeframe.D1 -> 60.0
        }

        // 1. Check REENTRY BUY / SELL (highest probability trend continuation)
        val reentryBuy = hadRecentBullMomentum &&
            curr.candle.low <= max(ma5L, ma10L) &&
            curr.candle.close > curr.candle.open &&
            curr.candle.close >= bbMid &&
            curr.candle.close >= ema50 * 0.999

        val reentrySell = hadRecentBearMomentum &&
            curr.candle.high >= min(ma5H, ma10H) &&
            curr.candle.close < curr.candle.open &&
            curr.candle.close <= bbMid &&
            curr.candle.close <= ema50 * 1.001

        // 2. Check CSM (Candlestick Momentum)
        val csmBuy = curr.candle.close > bbTop && curr.candle.close > curr.candle.open && curr.candle.close > ema50
        val csmSell = curr.candle.close < bbLow && curr.candle.close < curr.candle.open && curr.candle.close < ema50

        // 3. Check CSAK (Candlestick Arah Kukuh)
        val csakBuy = prev.candle.close <= (prev.bbMid ?: prev.candle.close) &&
            curr.candle.close > bbMid &&
            curr.candle.close > ma5H &&
            curr.candle.close > ma10H &&
            curr.candle.close > curr.candle.open

        val csakSell = prev.candle.close >= (prev.bbMid ?: prev.candle.close) &&
            curr.candle.close < bbMid &&
            curr.candle.close < ma5L &&
            curr.candle.close < ma10L &&
            curr.candle.close < curr.candle.open

        val swingLow = bbmaCandles.subList(max(0, evalIndex - 6), evalIndex + 1).minOf { it.candle.low }
        val swingHigh = bbmaCandles.subList(max(0, evalIndex - 6), evalIndex + 1).maxOf { it.candle.high }

        val candidate: Triple<BbmaSetupType, SignalDirection, String>? = when {
            reentryBuy -> Triple(
                BbmaSetupType.REENTRY,
                SignalDirection.BUY,
                "Harga retest area MA5/MA10 Low setelah momentum naik, memantul bullish di atas Mid BB & EMA50."
            )
            reentrySell -> Triple(
                BbmaSetupType.REENTRY,
                SignalDirection.SELL,
                "Harga retest area MA5/MA10 High setelah momentum turun, menolak bearish di bawah Mid BB & EMA50."
            )
            csakBuy -> Triple(
                BbmaSetupType.CSAK,
                SignalDirection.BUY,
                "Candle bullish close menembus Mid BB serta MA5 & MA10 High secara kukuh."
            )
            csakSell -> Triple(
                BbmaSetupType.CSAK,
                SignalDirection.SELL,
                "Candle bearish close menembus Mid BB serta MA5 & MA10 Low secara kukuh."
            )
            csmBuy -> Triple(
                BbmaSetupType.CSM,
                SignalDirection.BUY,
                "Candlestick Momentum bullish close di luar Top BB; tren naik aktif (ideal tunggu pullback ringan ke MA5)."
            )
            csmSell -> Triple(
                BbmaSetupType.CSM,
                SignalDirection.SELL,
                "Candlestick Momentum bearish close di luar Low BB; tekanan turun aktif (ideal tunggu pullback ringan ke MA5)."
            )
            else -> null
        }

        if (candidate == null) {
            return LiveScanResult(
                pair = pair,
                timeframe = timeframe,
                currentPrice = latest.candle.close,
                priceChangePercent = changePct,
                candles = bbmaCandles,
                setupType = BbmaSetupType.WAIT,
                direction = SignalDirection.NEUTRAL,
                entryPrice = latest.candle.close,
                stopLoss = latest.candle.close,
                takeProfit = latest.candle.close,
                riskReward = 0.0,
                reasonSummary = "Posisi candle berada di antara Mid BB dan batas MA5/10 tanpa konfirmasi CSAK, CSM, atau Reentry yang bersih.",
                cautionNotice = cautionList.firstOrNull() ?: "Tunggu penutupan candle berikutnya untuk konfirmasi arah yang jelas.",
                candleTimestampSec = curr.candle.timestampSec,
                fetchedAtMillis = nowMillis
            )
        }

        val (setupType, direction, baseReason) = candidate
        val entry = latest.candle.close

        val sl: Double
        val tp: Double
        if (direction == SignalDirection.BUY) {
            val rawSl = min(swingLow - pair.pipSize * 3.0, min(ma10L, bbLow))
            sl = if (entry - rawSl < minStopDistance) entry - minStopDistance else rawSl
            val risk = abs(entry - sl)
            val structuralTp = max(bbTop + bbWidth * 0.25, entry + risk * 2.0)
            tp = structuralTp
        } else {
            val rawSl = max(swingHigh + pair.pipSize * 3.0, max(ma10H, bbTop))
            sl = if (rawSl - entry < minStopDistance) entry + minStopDistance else rawSl
            val risk = abs(sl - entry)
            val structuralTp = min(bbLow - bbWidth * 0.25, entry - risk * 2.0)
            tp = structuralTp
        }

        val risk = abs(entry - sl)
        val reward = abs(tp - entry)
        val rr = if (risk > 0.0) reward / risk else 0.0

        if (rr < 1.5) {
            return LiveScanResult(
                pair = pair,
                timeframe = timeframe,
                currentPrice = entry,
                priceChangePercent = changePct,
                candles = bbmaCandles,
                setupType = BbmaSetupType.WAIT,
                direction = SignalDirection.NEUTRAL,
                entryPrice = entry,
                stopLoss = sl,
                takeProfit = tp,
                riskReward = rr,
                reasonSummary = "Terdeteksi pola ${setupType.code}, namun rasio Risk:Reward (${"%.2f".format(rr)}) di bawah standar aman 1:1.5.",
                cautionNotice = "Filter manajemen risiko menahan sinyal menjadi WAIT.",
                candleTimestampSec = curr.candle.timestampSec,
                fetchedAtMillis = nowMillis
            )
        }

        if ((direction == SignalDirection.BUY && entry < ema50) ||
            (direction == SignalDirection.SELL && entry > ema50)
        ) {
            cautionList.add("Harga berlawanan dengan EMA 50; kelola ukuran lot lebih konservatif.")
        }

        return LiveScanResult(
            pair = pair,
            timeframe = timeframe,
            currentPrice = entry,
            priceChangePercent = changePct,
            candles = bbmaCandles,
            setupType = setupType,
            direction = direction,
            entryPrice = entry,
            stopLoss = sl,
            takeProfit = tp,
            riskReward = rr,
            reasonSummary = baseReason,
            cautionNotice = cautionList.firstOrNull(),
            candleTimestampSec = curr.candle.timestampSec,
            fetchedAtMillis = nowMillis
        )
    }

    fun checkOutcomeAgainstCandles(
        direction: SignalDirection,
        stopLoss: Double,
        takeProfit: Double,
        createdAtMillis: Long,
        candles: List<Candle>
    ): SignalOutcome? {
        if (direction == SignalDirection.NEUTRAL) return null
        val createdSec = createdAtMillis / 1000L
        val subsequent = candles.filter { it.timestampSec > createdSec }.sortedBy { it.timestampSec }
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
}
