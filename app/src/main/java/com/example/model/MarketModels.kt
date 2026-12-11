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
    M15("M15", "15 Menit", "15m", "5d"),
    H1("H1", "1 Jam", "1h", "1mo"),
    H4("H4", "4 Jam", "1h", "3mo", needs4HResample = true),
    D1("D1", "Harian", "1d", "1y");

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
    val ma5High: Double?,
    val ma5Low: Double?,
    val ma10High: Double?,
    val ma10Low: Double?,
    val ema50: Double?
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
        definition = "Candle yang berhasil close menembus Mid BB sekaligus melewati MA5 dan MA10 High/Low. Menandakan perubahan momentum awal menuju arah baru.",
        validationChecklist = listOf(
            "Body candle close di atas Mid BB + MA5/10 High (Buy) atau di bawah Mid BB + MA5/10 Low (Sell).",
            "Paling kuat jika muncul setelah fase Extreme dan MHV.",
            "Konfirmasi terbaik menunggu pullback Reentry ke area MA5/MA10 sebelum masuk posisi penuh."
        )
    ),
    CSM(
        code = "CSM",
        shortTitle = "Candlestick Momentum",
        fullTitle = "CSM — Candlestick Momentum",
        definition = "Candle dengan kekuatan penuh yang close menembus Top BB (Buy) atau Low BB (Sell). Menunjukkan dorongan tren dominan sedang berlangsung.",
        validationChecklist = listOf(
            "Body candle close jelas di luar Top BB (Buy) atau di luar Low BB (Sell).",
            "BB mulai mengembang (tidak mendatar/flat).",
            "Jangan kejar harga saat candle sudah terlalu jauh; tunggu Reentry di MA5/MA10."
        )
    ),
    REENTRY(
        code = "REENTRY",
        shortTitle = "Setup Reentry Tren",
        fullTitle = "Reentry — Peluang Masuk Mengikuti Tren",
        definition = "Setup paling aman dalam BBMA Oma Ally: harga melakukan koreksi menyentuh area MA5/MA10 setelah muncul CSAK atau CSM, lalu memantul kembali searah tren utama.",
        validationChecklist = listOf(
            "Wajib didahului CSAK atau CSM searah pada beberapa candle sebelumnya.",
            "Harga retest area MA5/MA10 Low (Buy) atau MA5/MA10 High (Sell) tanpa menembus balik Mid BB.",
            "Didukung konfluensi arah EMA 50 untuk akurasi dan rasio Risk:Reward optimal."
        )
    ),
    WAIT(
        code = "WAIT",
        shortTitle = "Tunggu Konfirmasi",
        fullTitle = "WAIT — Pasar Belum Valid / Berisiko",
        definition = "Status WAIT muncul saat struktur BBMA tidak memenuhi syarat entry yang sehat, seperti pasar sideways sempit (BB flat), sinyal saling bertentangan, atau rasio Risk:Reward di bawah 1:1.5.",
        validationChecklist = listOf(
            "Melindungi modal dari whipsaw saat konsolidasi atau menjelang berita besar.",
            "Tunggu hingga muncul CSAK atau CSM baru yang menutup jelas di luar area Mid/Outer BB.",
            "Dalam trading profesional, tidak mengambil posisi (WAIT) juga merupakan keputusan posisi."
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
    WAIT("WAIT", "WAIT / Proses"),
    TP("TP", "Take Profit"),
    SL("SL", "Stop Loss");

    companion object {
        fun fromCode(code: String): SignalOutcome = entries.firstOrNull { it.code == code } ?: WAIT
    }
}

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
    val reasonSummary: String,
    val cautionNotice: String?,
    val candleTimestampSec: Long,
    val fetchedAtMillis: Long
)

data class PerformanceStats(
    val totalSignals: Int = 0,
    val tpCount: Int = 0,
    val slCount: Int = 0,
    val waitCount: Int = 0,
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
