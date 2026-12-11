package com.example

import com.example.domain.BbmaEngine
import com.example.domain.PineScriptGenerator
import com.example.domain.TradingViewBotConfig
import com.example.model.BbmaSetupType
import com.example.model.Candle
import com.example.model.MarketPair
import com.example.model.SignalDirection
import com.example.model.SignalOutcome
import com.example.model.Timeframe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BbmaEngineTest {

    @Test
    fun resampleTo4H_aggregatesFourHourlyCandlesCorrectly() {
        val baseBucket = 1000L * 14_400L
        val hourly = listOf(
            Candle(baseBucket + 0L, 1.1000, 1.1020, 1.0990, 1.1010, 100),
            Candle(baseBucket + 3600L, 1.1010, 1.1050, 1.1000, 1.1030, 150),
            Candle(baseBucket + 7200L, 1.1030, 1.1040, 1.0980, 1.0995, 120),
            Candle(baseBucket + 10800L, 1.0995, 1.1060, 1.0990, 1.1045, 200)
        )

        val resampled = BbmaEngine.resampleTo4H(hourly)
        assertEquals(1, resampled.size)
        val bar = resampled.first()
        assertEquals(1.1000, bar.open, 1e-6)
        assertEquals(1.1060, bar.high, 1e-6)
        assertEquals(1.0980, bar.low, 1e-6)
        assertEquals(1.1045, bar.close, 1e-6)
        assertEquals(570L, bar.volume)
    }

    @Test
    fun calculateIndicators_computesBb20Lwma5Lwma10AndEma50() {
        val candles = (0 until 60).map { i ->
            val price = 2600.0 + i * 0.5
            Candle(
                timestampSec = 1_700_000_000L + i * 3600L,
                open = price - 0.3,
                high = price + 1.0,
                low = price - 1.0,
                close = price,
                volume = 1000L
            )
        }

        val indicators = BbmaEngine.calculateIndicators(candles)
        assertEquals(60, indicators.size)
        assertNull(indicators[10].bbMid)
        assertNotNull(indicators[19].bbMid)
        assertNotNull(indicators[19].ma5High)
        assertNotNull(indicators[19].ma10Low)
        assertNull(indicators[48].ema50)
        assertNotNull(indicators[49].ema50)
        assertTrue((indicators.last().bbTop ?: 0.0) > (indicators.last().bbMid ?: 0.0))
    }

    @Test
    fun evaluateSignal_returnsWaitWhenBollingerBandsTightlyFlat() {
        val candles = (0 until 55).map { i ->
            Candle(
                timestampSec = 1_700_000_000L + i * 3600L,
                open = 1.0800,
                high = 1.0802,
                low = 1.0798,
                close = 1.0800 + if (i % 2 == 0) 0.0001 else -0.0001,
                volume = 100L
            )
        }
        val bbma = BbmaEngine.calculateIndicators(candles)
        val result = BbmaEngine.evaluateSignal(MarketPair.EURUSD, Timeframe.H1, bbma)
        assertEquals(BbmaSetupType.WAIT, result.setupType)
        assertEquals(SignalDirection.NEUTRAL, result.direction)
    }

    @Test
    fun checkOutcomeAgainstCandles_detectsTpAndSlChronologicallyUsingCandleTimestamp() {
        val signalCandleSec = 1_700_000_000L
        val candlesTpFirst = listOf(
            Candle(1_700_003_600L, 2650.0, 2665.0, 2648.0, 2662.0, 100),
            Candle(1_700_007_200L, 2662.0, 2664.0, 2630.0, 2635.0, 100)
        )
        val tpOutcome = BbmaEngine.checkOutcomeAgainstCandles(
            direction = SignalDirection.BUY,
            stopLoss = 2640.0,
            takeProfit = 2660.0,
            signalCandleTimestampSec = signalCandleSec,
            candles = candlesTpFirst
        )
        assertEquals(SignalOutcome.TP, tpOutcome)

        val candlesSlFirst = listOf(
            Candle(1_700_003_600L, 2650.0, 2652.0, 2638.0, 2639.0, 100)
        )
        val slOutcome = BbmaEngine.checkOutcomeAgainstCandles(
            direction = SignalDirection.BUY,
            stopLoss = 2640.0,
            takeProfit = 2660.0,
            signalCandleTimestampSec = signalCandleSec,
            candles = candlesSlFirst
        )
        assertEquals(SignalOutcome.SL, slOutcome)
    }

    @Test
    fun pineScriptGenerator_includesNonRepaintingLwmaAndMtfRules() {
        val script = PineScriptGenerator.generate(
            TradingViewBotConfig(htfTimeframe = "240", riskReward = 2.5)
        )
        assertTrue(script.contains("//@version=6"))
        assertTrue(script.contains("ta.wma(high, 5)"))
        assertTrue(script.contains("barstate.isconfirmed"))
        assertTrue(script.contains("lookahead=barmerge.lookahead_off"))
        assertTrue(script.contains("2.5"))
    }
}
