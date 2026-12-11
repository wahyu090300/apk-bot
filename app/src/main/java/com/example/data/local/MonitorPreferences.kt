package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.MarketPair
import com.example.model.Timeframe
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.bbmaDataStore: DataStore<Preferences> by preferencesDataStore(name = "bbma_monitor_prefs")

data class MonitorSettings(
    val isEnabled: Boolean = false,
    val intervalMinutes: Int = 15,
    val timeframeCode: String = Timeframe.H1.code,
    val monitoredPairCodes: Set<String> = setOf(
        MarketPair.XAUUSD.code,
        MarketPair.EURUSD.code,
        MarketPair.GBPUSD.code,
        MarketPair.USDJPY.code
    ),
    val notifyOnWait: Boolean = false,
    val lastScanMillis: Long = 0L,
    val lastScanSummary: String = "Belum ada pemindaian latar belakang."
)

class MonitorPreferences(private val context: Context) {

    private object Keys {
        val IS_ENABLED = booleanPreferencesKey("monitor_enabled")
        val INTERVAL_MINUTES = intPreferencesKey("monitor_interval_minutes")
        val TIMEFRAME_CODE = stringPreferencesKey("monitor_timeframe")
        val MONITORED_PAIRS = stringSetPreferencesKey("monitor_pairs")
        val NOTIFY_ON_WAIT = booleanPreferencesKey("monitor_notify_wait")
        val LAST_SCAN_MILLIS = longPreferencesKey("monitor_last_scan_millis")
        val LAST_SCAN_SUMMARY = stringPreferencesKey("monitor_last_scan_summary")
    }

    val settingsFlow: Flow<MonitorSettings> = context.bbmaDataStore.data.map { prefs ->
        MonitorSettings(
            isEnabled = prefs[Keys.IS_ENABLED] ?: false,
            intervalMinutes = prefs[Keys.INTERVAL_MINUTES] ?: 15,
            timeframeCode = prefs[Keys.TIMEFRAME_CODE] ?: Timeframe.H1.code,
            monitoredPairCodes = prefs[Keys.MONITORED_PAIRS] ?: setOf(
                MarketPair.XAUUSD.code,
                MarketPair.EURUSD.code,
                MarketPair.GBPUSD.code,
                MarketPair.USDJPY.code
            ),
            notifyOnWait = prefs[Keys.NOTIFY_ON_WAIT] ?: false,
            lastScanMillis = prefs[Keys.LAST_SCAN_MILLIS] ?: 0L,
            lastScanSummary = prefs[Keys.LAST_SCAN_SUMMARY] ?: "Belum ada pemindaian latar belakang."
        )
    }

    suspend fun setMonitorEnabled(enabled: Boolean) {
        context.bbmaDataStore.edit { it[Keys.IS_ENABLED] = enabled }
    }

    suspend fun setIntervalMinutes(minutes: Int) {
        context.bbmaDataStore.edit { it[Keys.INTERVAL_MINUTES] = minutes.coerceAtLeast(15) }
    }

    suspend fun setTimeframe(timeframeCode: String) {
        context.bbmaDataStore.edit { it[Keys.TIMEFRAME_CODE] = timeframeCode }
    }

    suspend fun toggleMonitoredPair(pairCode: String) {
        context.bbmaDataStore.edit { prefs ->
            val current = (prefs[Keys.MONITORED_PAIRS] ?: setOf(MarketPair.XAUUSD.code)).toMutableSet()
            if (current.contains(pairCode) && current.size > 1) {
                current.remove(pairCode)
            } else {
                current.add(pairCode)
            }
            prefs[Keys.MONITORED_PAIRS] = current
        }
    }

    suspend fun setNotifyOnWait(notify: Boolean) {
        context.bbmaDataStore.edit { it[Keys.NOTIFY_ON_WAIT] = notify }
    }

    suspend fun recordLastScan(timestampMillis: Long, summary: String) {
        context.bbmaDataStore.edit { prefs ->
            prefs[Keys.LAST_SCAN_MILLIS] = timestampMillis
            prefs[Keys.LAST_SCAN_SUMMARY] = summary
        }
    }
}
