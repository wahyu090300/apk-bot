package com.example.model

import java.util.Calendar
import java.util.TimeZone

enum class MarketPair(
    val code: String,
    val displayName: String,
    val yahooSymbol: String,
    val fallbackSymbol: String?,
    val category: String,
    val decimals: Int,
    val pipSize: Double
) {
    XAUUSD("XAUUSD", "Gold / USD", "GC=F", "XAUUSD=X", "Commodity", 2, 0.1),
    EURUSD("EURUSD", "EUR / USD", "EURUSD=X", null, "Forex Major", 5, 0.0001),
    GBPUSD("GBPUSD", "GBP / USD", "GBPUSD=X", null, "Forex Major", 5, 0.0001),
    USDJPY("USDJPY", "USD / JPY", "USDJPY=X", null, "Forex Major", 3, 0.01),
    AUDUSD("AUDUSD", "AUD / USD", "AUDUSD=X", null, "Forex Major", 5, 0.0001),
    USDCAD("USDCAD", "USD / CAD", "USDCAD=X", null, "Forex Major", 5, 0.0001),
    USDCHF("USDCHF", "USD / CHF", "USDCHF=X", null, "Forex Major", 5, 0.0001),
    NZDUSD("NZDUSD", "NZD / USD", "NZDUSD=X", null, "Forex Major", 5, 0.0001);

    fun formatPrice(price: Double): String = "%.${decimals}f".format(price)

    companion object {
        fun fromCode(code: String): MarketPair = entries.firstOrNull { it.code == code } ?: XAUUSD
    }
}

enum class Timeframe(
    val code: String,
    val label: String,
    val yahooInterval: String,
    val yahooRange: String,
    val needs4HResample: Boolean = false
) {
    M15("M15", "15 Menit", "15m", "15d"),
    H1("H1", "1 Jam", "1h", "2mo"),
    H4("H4", "4 Jam", "1h", "3mo", needs4HResample = true),
    D1("D1", "Harian", "1d", "1y");

    fun lowerTimeframe(): Timeframe? = when (this) {
        D1 -> H4
        H4 -> H1
        H1 -> M15
        M15 -> null
    }

    companion object {
        fun fromCode(code: String): Timeframe = entries.firstOrNull { it.code == code } ?: H1
    }
}

data class Candle(
    val timestampSec: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Long
)

data class BbmaCandle(
    val candle: Candle,
    val bbTop: Double?,
    val bbMid: Double?,
    val bbLow: Double?,
    val ma5High: Double?,   // LWMA 5 High (BBMA Oma Ally)
    val ma5Low: Double?,    // LWMA 5 Low (BBMA Oma Ally)
    val ma10High: Double?,  // LWMA 10 High (BBMA Oma Ally)
    val ma10Low: Double?,   // LWMA 10 Low (BBMA Oma Ally)
    val ema50: Double?      // EMA 50 Close
)

enum class BbmaSetupType(
    val code: String,
    val shortTitle: String,
    val fullTitle: String,
    val definition: String,
    val validationChecklist: List<String>
) {
    CSAK(
        code = "CSAK",
        shortTitle = "Candlestick Arah Kukuh",
        fullTitle = "CSAK — Candlestick Arah Kukuh",
        definition = "Candle yang berhasil close menembus Mid BB sekaligus melewati LWMA 5 dan LWMA 10 High/Low. Menandakan perubahan momentum awal menuju arah baru.",
        validationChecklist = listOf(
            "Body candle close di atas Mid BB + LWMA 5/10 High (Buy) atau di bawah Mid BB + LWMA 5/10 Low (Sell).",
            "Paling kuat jika muncul setelah fase Extreme dan MHV.",
            "Setelah CSAK muncul, tandai zona LWMA 5/10 untuk peluang Re-entry paling valid."
        )
    ),
    CSM(
        code = "CSM",
        shortTitle = "Candlestick Momentum",
        fullTitle = "CSM — Candlestick Momentum",
        definition = "Candle dengan kekuatan penuh yang close menembus Top BB (Buy) atau Low BB (Sell). Menunjukkan dorongan tren dominan sedang berlangsung.",
        validationChecklist = listOf(
            "Body candle close jelas di luar Top BB (Buy) atau di luar Low BB (Sell).",
            "Bollinger Band mulai mengembang (bukan flat/mendatar).",
            "Jangan kejar harga saat candle jauh di luar BB; tunggu pullback ke zona Re-entry LWMA 5/10."
        )
    ),
    REENTRY(
        code = "REENTRY",
        shortTitle = "Area Re-entry Valid",
        fullTitle = "Re-entry — Area Masuk Tren Paling Valid",
        definition = "Setup probabilitas tertinggi di BBMA Oma Ally: setelah CSM atau CSAK muncul, harga melakukan koreksi menyentuh zona LWMA 5/10 tanpa menembus balik Mid BB, lalu menolak searah tren.",
        validationChecklist = listOf(
            "Wajib didahului CSM atau CSAK searah pada 1–8 candle sebelumnya.",
            "Harga retest zona LWMA 5/10 Low (Buy) atau LWMA 5/10 High (Sell) dan close tetap di sisi Mid BB yang benar.",
            "Validitas tertinggi jika dikonfirmasi Multi-Timeframe (MTF) searah di timeframe lebih kecil & EMA 50 mendukung."
        )
    ),
    WAIT(
        code = "WAIT",
        shortTitle = "Tunggu Konfirmasi",
        fullTitle = "WAIT — Pasar Belum Valid / Sideways",
        definition = "Status WAIT muncul saat struktur BBMA tidak memenuhi syarat entry yang sehat, seperti BB mendatar ketat (konsolidasi) atau harga di tengah band tanpa konfirmasi CSAK/CSM/Re-entry.",
        validationChecklist = listOf(
            "Melindungi modal dari whipsaw saat konsolidasi atau menjelang berita besar.",
            "Tunggu candle close membentuk CSAK/CSM baru atau masuk kembali ke zona LWMA 5/10.",
            "Sinyal WAIT tidak dihitung sebagai posisi kalah/menang pada Win Rate."
        )
    );

    companion object {
        fun fromCode(code: String): BbmaSetupType = entries.firstOrNull { it.code == code } ?: WAIT
    }
}

enum class SignalDirection(val label: String) {
    BUY("BUY"),
    SELL("SELL"),
    NEUTRAL("WAIT");

    companion object {
        fun fromCode(code: String): SignalDirection = entries.firstOrNull { it.name == code } ?: NEUTRAL
    }
}

enum class SignalOutcome(val code: String, val label: String) {
    WAIT("WAIT", "Berjalan (Open)"),
    TP("TP", "Take Profit"),
    SL("SL", "Stop Loss");

    companion object {
        fun fromCode(code: String): SignalOutcome = entries.firstOrNull { it.code == code } ?: WAIT
    }
}

data class MtfValidationInfo(
    val lowerTimeframe: Timeframe,
    val isConfirmed: Boolean,
    val detail: String
)

data class LiveScanResult(
    val pair: MarketPair,
    val timeframe: Timeframe,
    val currentPrice: Double,
    val priceChangePercent: Double,
    val candles: List<BbmaCandle>,
    val setupType: BbmaSetupType,
    val direction: SignalDirection,
    val entryPrice: Double,
    val stopLoss: Double,
    val takeProfit: Double,
    val riskReward: Double,
    val reentryZoneLow: Double? = null,
    val reentryZoneHigh: Double? = null,
    val mtfValidation: MtfValidationInfo? = null,
    val validityScore: Int = 0, // 0..100 confluence score
    val reasonSummary: String,
    val cautionNotice: String?,
    val candleTimestampSec: Long,
    val fetchedAtMillis: Long
)

data class BacktestSignalSummary(
    val candleTimestampSec: Long,
    val setupType: BbmaSetupType,
    val direction: SignalDirection,
    val entryPrice: Double,
    val stopLoss: Double,
    val takeProfit: Double,
    val riskReward: Double,
    val outcome: SignalOutcome,
    val reasonSummary: String
)

data class PerformanceStats(
    val totalSignals: Int = 0,       // Actionable trade signals (CSAK / CSM / REENTRY)
    val tpCount: Int = 0,
    val slCount: Int = 0,
    val openCount: Int = 0,          // Actionable signals still running (WAIT outcome)
    val neutralWaitCount: Int = 0,   // Legacy or non-trade WAIT logs
    val winRatePercent: Double = 0.0,
    val averageRiskReward: Double = 0.0
)

data class MarketSessionStatus(
    val activeSessions: List<String>,
    val liquidityLabel: String,
    val isHighLiquidity: Boolean,
    val isWeekendClosed: Boolean,
    val guidanceMessage: String
)

object MarketSessionHelper {
    fun currentStatus(nowMillis: Long = System.currentTimeMillis()): MarketSessionStatus {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = nowMillis
        }
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        val utcHour = cal.get(Calendar.HOUR_OF_DAY)

        val isWeekend = dayOfWeek == Calendar.SATURDAY ||
            (dayOfWeek == Calendar.SUNDAY && utcHour < 22) ||
            (dayOfWeek == Calendar.FRIDAY && utcHour >= 22)

        if (isWeekend) {
            return MarketSessionStatus(
                activeSessions = listOf("Pasar Tutup (Akhir Pekan)"),
                liquidityLabel = "Pasar Libur",
                isHighLiquidity = false,
                isWeekendClosed = true,
                guidanceMessage = "Pasar Forex & Spot Gold tutup hingga Senin 05:00 WIB. Data menampilkan penutupan candle terakhir."
            )
        }

        val active = buildList {
            if (utcHour >= 22 || utcHour < 7) add("Sydney")
            if (utcHour in 0..8) add("Tokyo")
            if (utcHour in 7..15) add("London")
            if (utcHour in 12..20) add("New York")
        }.ifEmpty { listOf("Transisi Sesi") }

        val isOverlap = utcHour in 12..15
        val isLondonOrNy = utcHour in 7..20
        val isRollover = utcHour in 21..22

        return when {
            isOverlap -> MarketSessionStatus(
                activeSessions = active,
                liquidityLabel = "Likuiditas Puncak (London–NY)",
                isHighLiquidity = true,
                isWeekendClosed = false,
                guidanceMessage = "Volume & pergerakan tren paling optimal, namun waspadai rilis berita USD/EUR berdampak tinggi."
            )
            isRollover -> MarketSessionStatus(
                activeSessions = active,
                liquidityLabel = "Likuiditas Rendah (Rollover)",
                isHighLiquidity = false,
                isWeekendClosed = false,
                guidanceMessage = "Jeda pergantian hari bank: spread cenderung melebar. Sebaiknya abaikan sinyal M15 sementara."
            )
            isLondonOrNy -> MarketSessionStatus(
                activeSessions = active,
                liquidityLabel = "Likuiditas Sehat",
                isHighLiquidity = true,
                isWeekendClosed = false,
                guidanceMessage = "Sesi aktif dengan struktur BBMA yang lebih konsisten."
            )
            else -> MarketSessionStatus(
                activeSessions = active,
                liquidityLabel = "Sesi Asia (Range Sempit)",
                isHighLiquidity = false,
                isWeekendClosed = false,
                guidanceMessage = "Volatilitas cenderung lebih tenang; perhatikan batas BB Top/Low agar tidak terjebak sideways."
            )
        }
    }
}
