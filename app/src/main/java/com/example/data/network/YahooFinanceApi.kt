package com.example.data.network

import com.squareup.moshi.JsonClass
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class YahooChartResponse(
    val chart: ChartContainer?
)

@JsonClass(generateAdapter = true)
data class ChartContainer(
    val result: List<ChartResult>?,
    val error: ChartError?
)

@JsonClass(generateAdapter = true)
data class ChartError(
    val code: String?,
    val description: String?
)

@JsonClass(generateAdapter = true)
data class ChartResult(
    val meta: ChartMeta?,
    val timestamp: List<Long>?,
    val indicators: Indicators?
)

@JsonClass(generateAdapter = true)
data class ChartMeta(
    val symbol: String?,
    val regularMarketPrice: Double?,
    val chartPreviousClose: Double?
)

@JsonClass(generateAdapter = true)
data class Indicators(
    val quote: List<QuoteSeries>?
)

@JsonClass(generateAdapter = true)
data class QuoteSeries(
    val open: List<Double?>?,
    val high: List<Double?>?,
    val low: List<Double?>?,
    val close: List<Double?>?,
    val volume: List<Long?>?
)

interface YahooFinanceApi {
    @GET("v8/finance/chart/{symbol}")
    suspend fun getChart(
        @Path("symbol") symbol: String,
        @Query("interval") interval: String,
        @Query("range") range: String
    ): YahooChartResponse

    companion object {
        private const val BASE_URL = "https://query1.finance.yahoo.com/"

        fun create(): YahooFinanceApi {
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
            val client = OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .addInterceptor { chain ->
                    val request = chain.request().newBuilder()
                        .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
                        .header("Accept", "application/json")
                        .build()
                    chain.proceed(request)
                }
                .addInterceptor(logging)
                .build()

            return Retrofit.Builder()
                .baseUrl(BASE_URL)
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create())
                .build()
                .create(YahooFinanceApi::class.java)
        }
    }
}
