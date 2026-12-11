package com.example.domain

data class TradingViewBotConfig(
    val htfTimeframe: String = "60",        // "15", "60", "240", "D"
    val riskReward: Double = 2.0,           // 1.5, 2.0, 2.5, 3.0
    val requireEma50Filter: Boolean = true,
    val requireMtfConfluence: Boolean = true,
    val showReentryZoneBox: Boolean = true,
    val includeTelegramWebhookJson: Boolean = true
)

object PineScriptGenerator {

    fun generate(config: TradingViewBotConfig): String {
        val htfLabel = when (config.htfTimeframe) {
            "15" -> "15"
            "60" -> "60"
            "240" -> "240"
            "D" -> "D"
            else -> "60"
        }
        val rrStr = "%.1f".format(java.util.Locale.US, config.riskReward)

        return """
//@version=6
indicator("BBMA Pro Oma Ally — Valid Re-entry & Alert Bot", overlay=true, max_boxes_count=100, max_lines_count=200)

// ==========================================
// 1. INPUT KONFIGURASI BBMA OMA ALLY
// ==========================================
bbLen       = input.int(20, "BB Period", minval=5)
bbMult      = input.float(2.0, "BB StdDev", step=0.1)
emaTrendLen = input.int(50, "EMA Trend Filter", minval=10)
htfTf       = input.timeframe("$htfLabel", "Higher Timeframe (MTF Validasi)")
rrTarget    = input.float($rrStr, "Target Risk : Reward", minval=1.2, step=0.1)
useEma50    = input.bool(${config.requireEma50Filter}, "Filter Searah EMA 50")
useMtf      = input.bool(${config.requireMtfConfluence}, "Wajib Konfluensi MTF (Anti Fakeout)")
showZone    = input.bool(${config.showReentryZoneBox}, "Tampilkan Zona Re-entry LWMA 5/10")

// ==========================================
// 2. INDIKATOR RESMI BBMA (LWMA + BB + EMA50)
// ==========================================
bbMid   = ta.sma(close, bbLen)
bbDev   = bbMult * ta.stdev(close, bbLen)
bbTop   = bbMid + bbDev
bbLow   = bbMid - bbDev

ma5Hi   = ta.wma(high, 5)
ma5Lo   = ta.wma(low, 5)
ma10Hi  = ta.wma(high, 10)
ma10Lo  = ta.wma(low, 10)
ema50   = ta.ema(close, emaTrendLen)

plot(bbTop,  "Top BB",     color=color.new(#0EA5E9, 25), linewidth=1)
plot(bbMid,  "Mid BB",     color=color.new(#F59E0B, 10), linewidth=2)
plot(bbLow,  "Low BB",     color=color.new(#0EA5E9, 25), linewidth=1)
plot(ma5Hi,  "LWMA 5 Hi",  color=color.new(#EC4899, 20), linewidth=1)
plot(ma5Lo,  "LWMA 5 Lo",  color=color.new(#14B8A6, 20), linewidth=1)
plot(ma10Hi, "LWMA 10 Hi", color=color.new(#A855F7, 35), linewidth=1)
plot(ma10Lo, "LWMA 10 Lo", color=color.new(#6366F1, 35), linewidth=1)
plot(ema50,  "EMA 50",     color=color.new(#F97316, 0),  linewidth=2)

// ==========================================
// 3. DETEKSI STRUKTUR BBMA (NON-REPAINTING)
// ==========================================
confirmed = barstate.isconfirmed

// CSAK (Candlestick Arah Kukuh)
csakBuy  = confirmed and close[1] <= bbMid[1] and close > bbMid and close > ma5Hi and close > ma10Hi and close > open
csakSell = confirmed and close[1] >= bbMid[1] and close < bbMid and close < ma5Lo and close < ma10Lo and close < open

// CSM (Candlestick Momentum)
csmBuy   = confirmed and close > bbTop and close > open
csmSell  = confirmed and close < bbLow and close < open

// Riwayat Momentum / Arah 8 candle terakhir
hadBullSetup = ta.barssince(csmBuy or csakBuy) >= 1 and ta.barssince(csmBuy or csakBuy) <= 8
hadBearSetup = ta.barssince(csmSell or csakSell) >= 1 and ta.barssince(csmSell or csakSell) <= 8

// Konfluensi Multi-Timeframe (Non-Repainting)
htfBull = request.security(syminfo.tickerid, htfTf, close[1] > ta.sma(close[1], 20), lookahead=barmerge.lookahead_off)
htfBear = request.security(syminfo.tickerid, htfTf, close[1] < ta.sma(close[1], 20), lookahead=barmerge.lookahead_off)

// Filter Trend & MTF
bullFilter = (not useEma50 or close >= ema50) and (not useMtf or htfBull)
bearFilter = (not useEma50 or close <= ema50) and (not useMtf or htfBear)

// AREA RE-ENTRY VALID (Retest LWMA 5/10 tanpa close menembus Mid BB)
zoneBuyHi  = math.max(ma5Lo, ma10Lo)
zoneBuyLo  = math.min(ma5Lo, ma10Lo)
zoneSellHi = math.max(ma5Hi, ma10Hi)
zoneSellLo = math.min(ma5Hi, ma10Hi)

reentryBuy  = confirmed and hadBullSetup and bullFilter and low <= zoneBuyHi and close >= bbMid and close >= zoneBuyLo and close >= open
reentrySell = confirmed and hadBearSetup and bearFilter and high >= zoneSellLo and close <= bbMid and close <= zoneSellHi and close <= open

// ==========================================
// 4. MANAJEMEN RISIKO & TRACKING TP / SL OTOMATIS
// ==========================================
var int   activeDir = 0
var float activeSL  = na
var float activeTP  = na
var int   tpCount   = 0
var int   slCount   = 0

// Evaluasi hasil TP / SL posisi aktif pada setiap candle
if activeDir == 1
    if low <= activeSL
        slCount += 1
        activeDir := 0
    else if high >= activeTP
        tpCount += 1
        activeDir := 0
else if activeDir == -1
    if high >= activeSL
        slCount += 1
        activeDir := 0
    else if low <= activeTP
        tpCount += 1
        activeDir := 0

swingLow  = ta.lowest(low, 6)
swingHigh = ta.highest(high, 6)

if reentryBuy and activeDir == 0
    risk      = math.max(close - swingLow, syminfo.mintick * 50)
    activeDir := 1
    activeSL  := close - risk
    activeTP  := close + risk * rrTarget
    if showZone
        box.new(bar_index - 1, zoneBuyHi, bar_index + 6, zoneBuyLo, border_color=color.new(#10B981, 20), bgcolor=color.new(#10B981, 82))
    line.new(bar_index, activeTP, bar_index + 8, activeTP, color=#10B981, style=line.style_dashed)
    line.new(bar_index, activeSL, bar_index + 8, activeSL, color=#EF4444, style=line.style_dashed)

if reentrySell and activeDir == 0
    risk      = math.max(swingHigh - close, syminfo.mintick * 50)
    activeDir := -1
    activeSL  := close + risk
    activeTP  := close - risk * rrTarget
    if showZone
        box.new(bar_index - 1, zoneSellHi, bar_index + 6, zoneSellLo, border_color=color.new(#EF4444, 20), bgcolor=color.new(#EF4444, 82))
    line.new(bar_index, activeTP, bar_index + 8, activeTP, color=#10B981, style=line.style_dashed)
    line.new(bar_index, activeSL, bar_index + 8, activeSL, color=#EF4444, style=line.style_dashed)

// Label Sinyal di Chart
plotshape(reentryBuy,  "Re-entry BUY",  shape.labelup,   location.belowbar, #10B981, text="RE-BUY",  textcolor=color.white, size=size.small)
plotshape(reentrySell, "Re-entry SELL", shape.labeldown, location.abovebar, #EF4444, text="RE-SELL", textcolor=color.white, size=size.small)
plotshape(csakBuy,     "CSAK BUY",      shape.triangleup,   location.belowbar, #0EA5E9, size=size.tiny)
plotshape(csakSell,    "CSAK SELL",     shape.triangledown, location.abovebar, #0EA5E9, size=size.tiny)

// ==========================================
// 5. TABEL STATISTIK WIN RATE LIVE DI CHART
// ==========================================
var table statsTbl = table.new(position.top_right, 2, 4, bgcolor=color.new(#0B1118, 12), border_width=1, border_color=color.new(#334155, 40))
if barstate.islast
    decided = tpCount + slCount
    winRate = decided > 0 ? (tpCount * 100.0 / decided) : 0.0
    table.cell(statsTbl, 0, 0, "BBMA Pro Stats", text_color=color.white, text_size=size.small)
    table.cell(statsTbl, 1, 0, syminfo.ticker,   text_color=#F59E0B,     text_size=size.small)
    table.cell(statsTbl, 0, 1, "Win Rate",       text_color=color.silver, text_size=size.small)
    table.cell(statsTbl, 1, 1, str.tostring(winRate, "#.1") + "%", text_color=#10B981, text_size=size.small)
    table.cell(statsTbl, 0, 2, "TP / SL",        text_color=color.silver, text_size=size.small)
    table.cell(statsTbl, 1, 2, str.tostring(tpCount) + " / " + str.tostring(slCount), text_color=color.white, text_size=size.small)
    table.cell(statsTbl, 0, 3, "Target R:R",     text_color=color.silver, text_size=size.small)
    table.cell(statsTbl, 1, 3, "1:" + str.tostring(rrTarget, "#.1"), text_color=#38BDF8, text_size=size.small)

// ==========================================
// 6. BOT ALERT 24/7 TRADINGVIEW (WEBHOOK / TELEGRAM)
// ==========================================
alertcondition(reentryBuy,  "BBMA Re-entry BUY Valid",  "BBMA RE-ENTRY BUY Valid di {{ticker}} ({{interval}}) Harga: {{close}}")
alertcondition(reentrySell, "BBMA Re-entry SELL Valid", "BBMA RE-ENTRY SELL Valid di {{ticker}} ({{interval}}) Harga: {{close}}")
${if (config.includeTelegramWebhookJson) """
if reentryBuy
    alert('{"pair":"' + syminfo.ticker + '","tf":"' + timeframe.period + '","setup":"REENTRY","action":"BUY","entry":' + str.tostring(close) + ',"sl":' + str.tostring(activeSL) + ',"tp":' + str.tostring(activeTP) + '}', alert.freq_once_per_bar_close)
if reentrySell
    alert('{"pair":"' + syminfo.ticker + '","tf":"' + timeframe.period + '","setup":"REENTRY","action":"SELL","entry":' + str.tostring(close) + ',"sl":' + str.tostring(activeSL) + ',"tp":' + str.tostring(activeTP) + '}', alert.freq_once_per_bar_close)
""" else ""}
""".trimIndent()
    }
}
