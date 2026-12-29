package cz.wifianalyzer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import cz.wifianalyzer.ui.WifiAnalyzerViewModel
import cz.wifianalyzer.ui.about.AboutDialog
import cz.wifianalyzer.ui.channels.ChannelsScreen
import cz.wifianalyzer.ui.connection.ConnectionScreen
import cz.wifianalyzer.ui.history.HistoryCompareScreen
import cz.wifianalyzer.ui.history.HistoryDetailScreen
import cz.wifianalyzer.ui.history.HistoryScreen
import cz.wifianalyzer.ui.networks.NetworksScreen
import cz.wifianalyzer.ui.signal.SignalScreen
import cz.wifianalyzer.ui.theme.WiFiAnalyzerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WiFiAnalyzerTheme {
                WifiAnalyzerApp()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        ViewModelProvider(this)[WifiAnalyzerViewModel::class.java].onAppResumed()
    }
}

sealed class Screen(
    val route: String,
    val titleRes: Int,
    val icon: ImageVector
) {
    data object Networks : Screen("networks", R.string.nav_networks, Icons.Default.Wifi)
    data object Channels : Screen("channels", R.string.nav_channels, Icons.Default.BarChart)
    data object Signal : Screen("signal", R.string.nav_signal, Icons.Default.Timeline)
    data object Connection : Screen("connection", R.string.nav_connection, Icons.Default.Link)
}

val bottomNavItems = listOf(
    Screen.Networks,
    Screen.Channels,
    Screen.Signal,
    Screen.Connection
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WifiAnalyzerApp() {
    val navController = rememberNavController()
    val viewModel: WifiAnalyzerViewModel = viewModel()
    var showAbout by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions.values.all { it }) {
            viewModel.onPermissionsGranted()
        }
    }

    LaunchedEffect(Unit) {
        if (!viewModel.hasRequiredPermissions()) {
            permissionLauncher.launch(viewModel.getRequiredPermissions().toTypedArray())
        } else {
            viewModel.onPermissionsGranted()
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val onHistoryFlow = currentRoute?.startsWith("history") == true

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            if (!onHistoryFlow) {
                TopAppBar(
                    title = { Text(stringResource(R.string.app_name)) },
                    actions = {
                        IconButton(onClick = { navController.navigate("history") }) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = stringResource(R.string.history_open)
                            )
                        }
                        IconButton(onClick = { showAbout = true }) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = stringResource(R.string.about_open)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            }
        },
        bottomBar = {
            if (!onHistoryFlow) {
                NavigationBar {
                    val currentDestination = navBackStackEntry?.destination
                    bottomNavItems.forEach { screen ->
                        val title = stringResource(screen.titleRes)
                        NavigationBarItem(
                            icon = { Icon(screen.icon, contentDescription = title) },
                            label = { Text(title) },
                            selected = currentDestination?.hierarchy?.any { it.route == screen.route } == true,
                            onClick = {
                                navController.navigate(screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Networks.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Screen.Networks.route) {
                NetworksScreen(viewModel = viewModel)
            }
            composable(Screen.Channels.route) {
                ChannelsScreen(viewModel = viewModel)
            }
            composable(Screen.Signal.route) {
                SignalScreen(viewModel = viewModel)
            }
            composable(Screen.Connection.route) {
                ConnectionScreen(viewModel = viewModel)
            }
            composable("history") {
                HistoryScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenSession = { id -> navController.navigate("history/$id") },
                    onCompare = { a, b -> navController.navigate("history/compare/$a/$b") }
                )
            }
            composable(
                route = "history/{id}",
                arguments = listOf(navArgument("id") { type = NavType.LongType })
            ) { entry ->
                HistoryDetailScreen(
                    viewModel = viewModel,
                    sessionId = entry.arguments?.getLong("id") ?: 0L,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(
                route = "history/compare/{first}/{second}",
                arguments = listOf(
                    navArgument("first") { type = NavType.LongType },
                    navArgument("second") { type = NavType.LongType }
                )
            ) { entry ->
                HistoryCompareScreen(
                    viewModel = viewModel,
                    firstId = entry.arguments?.getLong("first") ?: 0L,
                    secondId = entry.arguments?.getLong("second") ?: 0L,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }

    if (showAbout) {
        AboutDialog(onDismiss = { showAbout = false })
    }
}
