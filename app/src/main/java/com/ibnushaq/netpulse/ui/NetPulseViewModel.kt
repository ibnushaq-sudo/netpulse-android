package com.ibnushaq.netpulse.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ibnushaq.netpulse.NetPulseApp
import com.ibnushaq.netpulse.data.AppUsagePeriod
import com.ibnushaq.netpulse.data.BucketAggregator
import com.ibnushaq.netpulse.data.NetPulseUiState
import com.ibnushaq.netpulse.data.NetworkFilter
import com.ibnushaq.netpulse.data.StatsPeriod
import com.ibnushaq.netpulse.data.ThemeMode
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
            hasUsagePermission = repository.hasUsageStatsPermission(),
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
        startPeriodicStatsRefresh()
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

    private fun startPeriodicStatsRefresh() {
        viewModelScope.launch {
            while (isActive) {
                refreshStats(includeApps = _uiState.value.appUsageList.isEmpty())
                delay(15_000L)
            }
        }
    }

    fun onResume() {
        val granted = repository.hasUsageStatsPermission()
        val wasGranted = _uiState.value.hasUsagePermission
        _uiState.update { it.copy(hasUsagePermission = granted) }
        if (granted && (!wasGranted || _uiState.value.lastUpdatedMs == 0L)) {
            refreshStats(includeApps = true)
        } else if (granted) {
            refreshStats(includeApps = false)
        }
    }

    fun refreshStats(includeApps: Boolean = true) {
        val hasPerm = repository.hasUsageStatsPermission()
        _uiState.update { it.copy(hasUsagePermission = hasPerm) }
        if (!hasPerm) return

        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true, errorMessage = null) }
            try {
                val bundle = repository.loadAllStats()
                _uiState.update { state ->
                    state.copy(
                        isRefreshing = false,
                        lastUpdatedMs = System.currentTimeMillis(),
                        todaySummary = bundle.todaySummary,
                        hourlyBuckets = bundle.hourly,
                        dailyBuckets = bundle.daily,
                        weeklyBuckets = bundle.weekly
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isRefreshing = false,
                        errorMessage = "Gagal memuat statistik jaringan."
                    )
                }
            }
        }

        if (includeApps) {
            loadAppUsage(_uiState.value.selectedAppPeriod)
        }
    }

    fun loadAppUsage(period: AppUsagePeriod = _uiState.value.selectedAppPeriod) {
        val hasPerm = repository.hasUsageStatsPermission()
        if (!hasPerm) {
            _uiState.update { it.copy(hasUsagePermission = false, isLoadingApps = false) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(selectedAppPeriod = period, isLoadingApps = true) }
            try {
                val list = repository.loadAppUsage(period)
                _uiState.update {
                    it.copy(
                        appUsageList = list,
                        isLoadingApps = false
                    )
                }
            } catch (_: Exception) {
                _uiState.update { it.copy(isLoadingApps = false) }
            }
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

    fun selectAppFilter(filter: NetworkFilter) {
        _uiState.update { it.copy(selectedAppFilter = filter) }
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
