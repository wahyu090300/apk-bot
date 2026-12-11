package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.CandlestickChart
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.outlined.CandlestickChart
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.components.SetupEducationSheet
import com.example.ui.screens.EducationScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.MonitorScreen
import com.example.ui.screens.ScannerScreen
import com.example.ui.theme.BbmaProTheme
import com.example.ui.viewmodel.BbmaViewModel
import com.example.worker.NotificationHelper
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
object ScannerRoute

@Serializable
object HistoryRoute

@Serializable
object MonitorRoute

@Serializable
object EducationRoute

private data class NavDestinationItem(
    val route: Any,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NotificationHelper.ensureChannel(this)
        enableEdgeToEdge()
        setContent {
            BbmaProTheme {
                BbmaProApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BbmaProApp(
    viewModel: BbmaViewModel = viewModel()
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val scannerState by viewModel.scannerState.collectAsStateWithLifecycle()
    val historySignals by viewModel.filteredSignals.collectAsStateWithLifecycle()
    val historyUiState by viewModel.historyUiState.collectAsStateWithLifecycle()
    val performanceStats by viewModel.performanceStats.collectAsStateWithLifecycle()
    val monitorSettings by viewModel.monitorSettings.collectAsStateWithLifecycle()
    val tvBotConfig by viewModel.tvBotConfig.collectAsStateWithLifecycle()
    val activeTooltip by viewModel.tooltipSetup.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val destinations = remember {
        listOf(
            NavDestinationItem(
                route = ScannerRoute,
                labelRes = R.string.nav_scanner,
                selectedIcon = Icons.Filled.CandlestickChart,
                unselectedIcon = Icons.Outlined.CandlestickChart,
                testTag = "nav_scanner"
            ),
            NavDestinationItem(
                route = HistoryRoute,
                labelRes = R.string.nav_history,
                selectedIcon = Icons.Filled.History,
                unselectedIcon = Icons.Outlined.History,
                testTag = "nav_history"
            ),
            NavDestinationItem(
                route = MonitorRoute,
                labelRes = R.string.nav_monitor,
                selectedIcon = Icons.Filled.CloudSync,
                unselectedIcon = Icons.Outlined.CloudSync,
                testTag = "nav_monitor"
            ),
            NavDestinationItem(
                route = EducationRoute,
                labelRes = R.string.nav_education,
                selectedIcon = Icons.Filled.MenuBook,
                unselectedIcon = Icons.Outlined.MenuBook,
                testTag = "nav_education"
            )
        )
    }

    fun navigateTo(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    activeTooltip?.let { setupType ->
        SetupEducationSheet(
            setupType = setupType,
            onDismiss = viewModel::dismissTooltip
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = stringResource(id = R.string.app_name),
                            style = MaterialTheme.typography.titleLarge
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = { navigateTo(EducationRoute) },
                            modifier = Modifier.testTag("topbar_education_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                                contentDescription = "Cara Membaca Sinyal"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar {
                        destinations.forEach { item ->
                            val selected = currentDestination?.hasRoute(item.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(id = item.labelRes)
                                    )
                                },
                                label = { Text(text = stringResource(id = item.labelRes)) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        destinations.forEach { item ->
                            val selected = currentDestination?.hasRoute(item.route::class) == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(id = item.labelRes)
                                    )
                                },
                                label = { Text(text = stringResource(id = item.labelRes)) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = ScannerRoute,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 920.dp)
                    ) {
                        composable<ScannerRoute> {
                            ScannerScreen(
                                state = scannerState,
                                onSelectPair = viewModel::selectPair,
                                onSelectTimeframe = viewModel::selectTimeframe,
                                onRefreshPair = viewModel::refreshCurrentPair,
                                onScanAllPairs = viewModel::scanAllPairs,
                                onTooltipClick = viewModel::openTooltip,
                                onToggleIndicator = viewModel::toggleIndicatorVisibility
                            )
                        }
                        composable<HistoryRoute> {
                            HistoryScreen(
                                signals = historySignals,
                                stats = performanceStats,
                                uiState = historyUiState,
                                selectedPair = scannerState.selectedPair,
                                selectedTimeframe = scannerState.selectedTimeframe,
                                onOutcomeFilterChange = viewModel::setOutcomeFilter,
                                onPairFilterChange = viewModel::setPairFilter,
                                onEvaluatePending = viewModel::evaluateAllPendingSignals,
                                onRunBacktest = viewModel::runRealMarketBacktest,
                                onUpdateOutcome = viewModel::updateSignalOutcome,
                                onDeleteSignal = viewModel::deleteSignal,
                                onClearAll = viewModel::clearHistory,
                                onTooltipClick = viewModel::openTooltip
                            )
                        }
                        composable<MonitorRoute> {
                            MonitorScreen(
                                settings = monitorSettings,
                                tvBotConfig = tvBotConfig,
                                onUpdateTvBotConfig = viewModel::updateTvBotConfig,
                                onToggleMonitor = viewModel::toggleBackgroundMonitor,
                                onSelectInterval = viewModel::setMonitorInterval,
                                onSelectTimeframe = viewModel::setMonitorTimeframe,
                                onTogglePair = viewModel::toggleMonitoredPair,
                                onToggleNotifyWait = viewModel::setNotifyOnWait,
                                onTriggerInstantScan = viewModel::triggerInstantBackgroundScan,
                                onShowMessage = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            )
                        }
                        composable<EducationRoute> {
                            EducationScreen()
                        }
                    }
                }
            }
        }
    }
}
