package com.ibnushaq.netpulse.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ibnushaq.netpulse.NetPulseApp
import com.ibnushaq.netpulse.data.BucketAggregator
import com.ibnushaq.netpulse.data.NetPulseUiState
import com.ibnushaq.netpulse.data.NetworkFilter
import com.ibnushaq.netpulse.data.StatsPeriod
import com.ibnushaq.netpulse.data.ThemeMode
import com.ibnushaq.netpulse.service.TrafficMonitorService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class NetPulseViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as NetPulseApp
    private val localStore = app.localStore
    private val trafficMonitor = app.trafficMonitor
    private val repository = app.statsRepository

    private val _uiState = MutableStateFlow(
        NetPulseUiState(
            isBackgroundMonitorEnabled = localStore.isBackgroundMonitorEnabled(),
            autoStartOnBoot = localStore.isAutoStartOnBoot(),
            trackingSinceMs = localStore.getTrackingSinceMs(),
            themeMode = localStore.getThemeMode(),
            hourlyBuckets = BucketAggregator.aggregateIntoSlots(
                BucketAggregator.buildHourlySlots(System.currentTimeMillis()),
                emptyList(),
                emptyList()
            ),
            dailyBuckets = BucketAggregator.aggregateIntoSlots(
                BucketAggregator.buildDailySlots(System.currentTimeMillis()),
                emptyList(),
                emptyList()
            ),
            weeklyBuckets = BucketAggregator.aggregateIntoSlots(
                BucketAggregator.buildWeeklySlots(System.currentTimeMillis()),
                emptyList(),
                emptyList()
            )
        )
    )
    val uiState: StateFlow<NetPulseUiState> = _uiState.asStateFlow()

    init {
        startLiveTrafficCollection()
        observeServiceStatus()
        startPeriodicStatsRefresh()
        if (localStore.isBackgroundMonitorEnabled()) {
            TrafficMonitorService.start(app)
        }
    }

    private fun startLiveTrafficCollection() {
        viewModelScope.launch {
            trafficMonitor.observeLiveTraffic(intervalMs = 1000L).collect { snapshot ->
                _uiState.update { state ->
                    state.copy(live = snapshot)
                }
            }
        }
    }

    private fun observeServiceStatus() {
        viewModelScope.launch {
            trafficMonitor.serviceRunning.collect { running ->
                _uiState.update { it.copy(isServiceRunning = running) }
            }
        }
    }

    private fun startPeriodicStatsRefresh() {
        viewModelScope.launch {
            // Load immediately on startup, then refresh every 5s so charts stay lively
            while (isActive) {
                refreshStats()
                delay(5_000L)
            }
        }
    }

    fun onResume() {
        refreshStats()
    }

    fun refreshStats() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            try {
                val bundle = repository.loadAllStats()
                _uiState.update { state ->
                    state.copy(
                        isRefreshing = false,
                        lastUpdatedMs = System.currentTimeMillis(),
                        todaySummary = bundle.todaySummary,
                        monthTotalWifi = bundle.monthWifi,
                        monthTotalMobile = bundle.monthMobile,
                        trackingSinceMs = bundle.trackingSinceMs,
                        hourlyBuckets = bundle.hourly,
                        dailyBuckets = bundle.daily,
                        weeklyBuckets = bundle.weekly
                    )
                }
            } catch (_: Exception) {
                _uiState.update { it.copy(isRefreshing = false) }
            }
        }
    }

    fun setBackgroundMonitorEnabled(enabled: Boolean) {
        localStore.setBackgroundMonitorEnabled(enabled)
        _uiState.update { it.copy(isBackgroundMonitorEnabled = enabled) }
        if (enabled) {
            TrafficMonitorService.start(app)
        } else {
            TrafficMonitorService.stop(app)
        }
    }

    fun setAutoStartOnBoot(enabled: Boolean) {
        localStore.setAutoStartOnBoot(enabled)
        _uiState.update { it.copy(autoStartOnBoot = enabled) }
    }

    fun resetHistory() {
        viewModelScope.launch {
            repository.resetAllHistory()
            trafficMonitor.captureAndRecordSample()
            refreshStats()
        }
    }

    fun selectPeriod(period: StatsPeriod) {
        _uiState.update {
            it.copy(
                selectedPeriod = period,
                selectedBucketIndex = null
            )
        }
    }

    fun selectFilter(filter: NetworkFilter) {
        _uiState.update { it.copy(selectedFilter = filter) }
    }

    fun selectBucket(index: Int?) {
        _uiState.update { state ->
            val next = if (state.selectedBucketIndex == index) null else index
            state.copy(selectedBucketIndex = next)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        localStore.setThemeMode(mode)
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun cycleThemeMode() {
        val next = when (_uiState.value.themeMode) {
            ThemeMode.DARK -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.SYSTEM
            ThemeMode.SYSTEM -> ThemeMode.DARK
        }
        setThemeMode(next)
    }
}
