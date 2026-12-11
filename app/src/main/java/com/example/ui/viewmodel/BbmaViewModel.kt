package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.MonitorSettings
import com.example.data.local.SignalEntity
import com.example.data.repository.BbmaRepository
import com.example.model.BbmaSetupType
import com.example.model.LiveScanResult
import com.example.model.MarketPair
import com.example.model.MarketSessionHelper
import com.example.model.MarketSessionStatus
import com.example.model.PerformanceStats
import com.example.model.SignalOutcome
import com.example.model.Timeframe
import com.example.worker.MonitorScheduler
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ScannerUiState(
    val selectedPair: MarketPair = MarketPair.XAUUSD,
    val selectedTimeframe: Timeframe = Timeframe.H1,
    val currentScan: LiveScanResult? = null,
    val quickScans: Map<MarketPair, LiveScanResult> = emptyMap(),
    val isLoading: Boolean = false,
    val isScanningAll: Boolean = false,
    val errorMessage: String? = null,
    val sessionStatus: MarketSessionStatus = MarketSessionHelper.currentStatus(),
    val showBbBands: Boolean = true,
    val showMa5: Boolean = true,
    val showMa10: Boolean = true,
    val showEma50: Boolean = true
)

data class HistoryFilterState(
    val outcomeFilter: SignalOutcome? = null,
    val pairFilter: MarketPair? = null
)

class BbmaViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = BbmaRepository.getInstance(application)

    private val _scannerState = MutableStateFlow(ScannerUiState())
    val scannerState: StateFlow<ScannerUiState> = _scannerState.asStateFlow()

    private val _historyFilter = MutableStateFlow(HistoryFilterState())
    val historyFilter: StateFlow<HistoryFilterState> = _historyFilter.asStateFlow()

    private val _tooltipSetup = MutableStateFlow<BbmaSetupType?>(null)
    val tooltipSetup: StateFlow<BbmaSetupType?> = _tooltipSetup.asStateFlow()

    val performanceStats: StateFlow<PerformanceStats> = repository.performanceStats
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PerformanceStats())

    val filteredSignals: StateFlow<List<SignalEntity>> = combine(
        repository.allSignals,
        _historyFilter
    ) { signals, filter ->
        signals.filter { sig ->
            val matchOutcome = filter.outcomeFilter == null || sig.outcomeCode == filter.outcomeFilter.code
            val matchPair = filter.pairFilter == null || sig.pairCode == filter.pairFilter.code
            matchOutcome && matchPair
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val monitorSettings: StateFlow<MonitorSettings> = repository.monitorSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MonitorSettings())

    init {
        refreshCurrentPair()
    }

    fun selectPair(pair: MarketPair) {
        _scannerState.update { it.copy(selectedPair = pair, errorMessage = null) }
        refreshCurrentPair()
    }

    fun selectTimeframe(timeframe: Timeframe) {
        _scannerState.update { it.copy(selectedTimeframe = timeframe, errorMessage = null) }
        refreshCurrentPair()
    }

    fun toggleIndicatorVisibility(
        bb: Boolean? = null,
        ma5: Boolean? = null,
        ma10: Boolean? = null,
        ema50: Boolean? = null
    ) {
        _scannerState.update { state ->
            state.copy(
                showBbBands = bb ?: state.showBbBands,
                showMa5 = ma5 ?: state.showMa5,
                showMa10 = ma10 ?: state.showMa10,
                showEma50 = ema50 ?: state.showEma50
            )
        }
    }

    fun refreshCurrentPair() {
        val pair = _scannerState.value.selectedPair
        val timeframe = _scannerState.value.selectedTimeframe
        viewModelScope.launch {
            _scannerState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                    sessionStatus = MarketSessionHelper.currentStatus()
                )
            }
            val result = repository.fetchAndAnalyze(pair, timeframe, recordSignal = true)
            result.fold(
                onSuccess = { scan ->
                    _scannerState.update { state ->
                        val updatedMap = state.quickScans.toMutableMap().apply { put(pair, scan) }
                        state.copy(
                            currentScan = scan,
                            quickScans = updatedMap,
                            isLoading = false,
                            errorMessage = null
                        )
                    }
                },
                onFailure = { error ->
                    _scannerState.update { state ->
                        state.copy(
                            isLoading = false,
                            errorMessage = error.localizedMessage
                                ?: "Gagal memuat data pasar. Periksa koneksi internet Anda."
                        )
                    }
                }
            )
        }
    }

    fun scanAllPairs() {
        val timeframe = _scannerState.value.selectedTimeframe
        val currentPair = _scannerState.value.selectedPair
        viewModelScope.launch {
            _scannerState.update {
                it.copy(
                    isScanningAll = true,
                    sessionStatus = MarketSessionHelper.currentStatus()
                )
            }
            val results = MarketPair.entries.map { pair ->
                async {
                    pair to repository.fetchAndAnalyze(pair, timeframe, recordSignal = true)
                }
            }.awaitAll()

            val updatedMap = _scannerState.value.quickScans.toMutableMap()
            var latestSelectedScan = _scannerState.value.currentScan
            var anySuccess = false

            for ((pair, res) in results) {
                res.onSuccess { scan ->
                    anySuccess = true
                    updatedMap[pair] = scan
                    if (pair == currentPair) {
                        latestSelectedScan = scan
                    }
                }
            }

            _scannerState.update { state ->
                state.copy(
                    quickScans = updatedMap,
                    currentScan = latestSelectedScan,
                    isScanningAll = false,
                    errorMessage = if (!anySuccess) {
                        "Semua permintaan API pasar gagal. Periksa koneksi internet Anda."
                    } else null
                )
            }
        }
    }

    fun openTooltip(setupType: BbmaSetupType) {
        _tooltipSetup.value = setupType
    }

    fun dismissTooltip() {
        _tooltipSetup.value = null
    }

    fun setOutcomeFilter(outcome: SignalOutcome?) {
        _historyFilter.update { it.copy(outcomeFilter = outcome) }
    }

    fun setPairFilter(pair: MarketPair?) {
        _historyFilter.update { it.copy(pairFilter = pair) }
    }

    fun updateSignalOutcome(signalId: Long, outcome: SignalOutcome) {
        viewModelScope.launch {
            repository.updateSignalOutcome(signalId, outcome)
        }
    }

    fun deleteSignal(signalId: Long) {
        viewModelScope.launch {
            repository.deleteSignal(signalId)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
        }
    }

    fun toggleBackgroundMonitor(enabled: Boolean) {
        viewModelScope.launch {
            repository.monitorPreferences.setMonitorEnabled(enabled)
            val app = getApplication<Application>()
            if (enabled) {
                MonitorScheduler.schedulePeriodicScan(app, monitorSettings.value.intervalMinutes)
            } else {
                MonitorScheduler.cancelPeriodicScan(app)
            }
        }
    }

    fun setMonitorInterval(minutes: Int) {
        viewModelScope.launch {
            repository.monitorPreferences.setIntervalMinutes(minutes)
            if (monitorSettings.value.isEnabled) {
                MonitorScheduler.schedulePeriodicScan(getApplication(), minutes)
            }
        }
    }

    fun setMonitorTimeframe(timeframe: Timeframe) {
        viewModelScope.launch {
            repository.monitorPreferences.setTimeframe(timeframe.code)
        }
    }

    fun toggleMonitoredPair(pair: MarketPair) {
        viewModelScope.launch {
            repository.monitorPreferences.toggleMonitoredPair(pair.code)
        }
    }

    fun setNotifyOnWait(notify: Boolean) {
        viewModelScope.launch {
            repository.monitorPreferences.setNotifyOnWait(notify)
        }
    }

    fun triggerInstantBackgroundScan() {
        MonitorScheduler.triggerInstantScan(getApplication())
    }
}
