package com.ibnushaq.netpulse

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ibnushaq.netpulse.ui.NetPulseViewModel
import com.ibnushaq.netpulse.ui.screens.OverviewScreen
import com.ibnushaq.netpulse.ui.screens.SettingsScreen
import com.ibnushaq.netpulse.ui.screens.StatsScreen
import com.ibnushaq.netpulse.ui.theme.LocalNetPulseColors
import com.ibnushaq.netpulse.ui.theme.NetPulseTheme

private enum class NetPulseTab(val label: String, val icon: ImageVector) {
    OVERVIEW("Beranda", Icons.Rounded.Speed),
    STATS("Statistik", Icons.Rounded.BarChart),
    SETTINGS("Pengaturan", Icons.Rounded.Tune)
}

class MainActivity : ComponentActivity() {
    private val viewModel: NetPulseViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            NetPulseTheme(themeMode = state.themeMode) {
                NetPulseRootScreen(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun NetPulseRootScreen(viewModel: NetPulseViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = LocalNetPulseColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var currentTab by rememberSaveable { mutableStateOf(NetPulseTab.OVERVIEW) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        // Start safe background monitor regardless of whether user shows the notification
        viewModel.setBackgroundMonitorEnabled(true)
    }

    val toggleBackgroundMonitor: (Boolean) -> Unit = { enabled ->
        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                viewModel.setBackgroundMonitorEnabled(true)
            }
        } else {
            viewModel.setBackgroundMonitorEnabled(enabled)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onResume()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp
            ) {
                NetPulseTab.entries.forEach { tab ->
                    val selected = tab == currentTab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { currentTab = tab },
                        icon = {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label
                            )
                        },
                        label = {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = colors.wifi,
                            selectedTextColor = colors.wifi,
                            indicatorColor = colors.wifi.copy(alpha = 0.16f),
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Crossfade(targetState = currentTab, label = "tabCrossfade") { tab ->
                when (tab) {
                    NetPulseTab.OVERVIEW -> OverviewScreen(
                        state = state,
                        onRefresh = { viewModel.refreshStats() },
                        onCycleTheme = viewModel::cycleThemeMode
                    )
                    NetPulseTab.STATS -> StatsScreen(
                        state = state,
                        onSelectPeriod = viewModel::selectPeriod,
                        onSelectFilter = viewModel::selectFilter,
                        onSelectBucket = viewModel::selectBucket,
                        onRefresh = { viewModel.refreshStats() }
                    )
                    NetPulseTab.SETTINGS -> SettingsScreen(
                        state = state,
                        onToggleBackgroundMonitor = toggleBackgroundMonitor,
                        onToggleAutoStart = viewModel::setAutoStartOnBoot,
                        onSetThemeMode = viewModel::setThemeMode,
                        onResetHistory = viewModel::resetHistory
                    )
                }
            }
        }
    }
}
