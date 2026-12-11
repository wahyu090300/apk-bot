package com.example.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.repository.BbmaRepository
import com.example.model.BbmaSetupType
import com.example.model.MarketPair
import com.example.model.Timeframe
import kotlinx.coroutines.flow.first

class BbmaMonitorWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val repository = BbmaRepository.getInstance(applicationContext)
        val settings = repository.monitorSettings.first()
        val timeframe = Timeframe.fromCode(settings.timeframeCode)
        val pairs = settings.monitoredPairCodes.map { MarketPair.fromCode(it) }.ifEmpty {
            listOf(MarketPair.XAUUSD, MarketPair.EURUSD)
        }

        var successCount = 0
        val foundSignals = mutableListOf<String>()

        for (pair in pairs) {
            val scanResult = repository.fetchAndAnalyze(pair, timeframe, recordSignal = true)
            scanResult.onSuccess { scan ->
                successCount++
                val isActionable = scan.setupType != BbmaSetupType.WAIT
                if (isActionable) {
                    foundSignals.add("${pair.code}:${scan.setupType.code}-${scan.direction.label}")
                    NotificationHelper.showSignalNotification(applicationContext, scan)
                } else if (settings.notifyOnWait) {
                    NotificationHelper.showSignalNotification(applicationContext, scan)
                }
            }
        }

        val now = System.currentTimeMillis()
        val summary = if (successCount == 0) {
            "Gagal terhubung ke API pasar; akan mencoba ulang otomatis."
        } else if (foundSignals.isEmpty()) {
            "Memindai $successCount pair (${timeframe.code}): Semua pair berstatus WAIT."
        } else {
            "Sinyal terdeteksi (${timeframe.code}): ${foundSignals.joinToString(", ")}"
        }
        repository.monitorPreferences.recordLastScan(now, summary)

        return if (successCount > 0) Result.success() else Result.retry()
    }
}
