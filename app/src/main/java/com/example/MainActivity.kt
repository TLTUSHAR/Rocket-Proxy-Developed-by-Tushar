package com.example

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.ConnectionState
import com.example.data.ThemeMode
import com.example.ui.RocketViewModel
import com.example.ui.screens.ConfigScreen
import com.example.ui.screens.DataScreen
import com.example.ui.screens.DeveloperProfileScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.RocketProxyTheme
import com.example.vpn.RocketVpnService

private sealed class RocketRoute(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    data object Home : RocketRoute("home", "Home", Icons.Filled.Home, Icons.Outlined.Home)
    data object Config : RocketRoute("config", "Config", Icons.Filled.Tune, Icons.Outlined.Tune)
    data object Data : RocketRoute("data", "Data", Icons.Filled.Assessment, Icons.Outlined.Assessment)
    data object Settings : RocketRoute("settings", "Settings", Icons.Filled.Settings, Icons.Outlined.Settings)

    companion object {
        val tabs = listOf(Home, Config, Data, Settings)
        const val ROUTE_DEVELOPER = "developer_profile"
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = (application as RocketProxyApp).container.repository
        setContent {
            val viewModel: RocketViewModel = viewModel(factory = RocketViewModel.Factory(repository))
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()
            val darkTheme = when (prefs.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            RocketProxyTheme(darkTheme = darkTheme) {
                var showSplash by rememberSaveable { mutableStateOf(true) }
                Crossfade(
                    targetState = showSplash,
                    animationSpec = tween(durationMillis = 380),
                    label = "splash_crossfade",
                ) { isSplashVisible ->
                    if (isSplashVisible) {
                        SplashScreen(onFinished = { showSplash = false })
                    } else {
                        RocketProxyMainShell(viewModel = viewModel)
                    }
                }
            }
        }
    }
}

@Composable
private fun RocketProxyMainShell(viewModel: RocketViewModel) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val tunnel by viewModel.tunnelState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Tunnel proceeds cleanly whether granted or denied */ }

    val startVpnAction = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        val intent = Intent(context, RocketVpnService::class.java).apply {
            action = RocketVpnService.ACTION_START
        }
        ContextCompat.startForegroundService(context, intent)
    }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            startVpnAction()
        }
    }

    val toggleVpn: () -> Unit = {
        if (tunnel.connectionState == ConnectionState.CONNECTED ||
            tunnel.connectionState == ConnectionState.CONNECTING
        ) {
            val stopIntent = Intent(context, RocketVpnService::class.java).apply {
                action = RocketVpnService.ACTION_STOP
            }
            context.startService(stopIntent)
        } else {
            val prepareIntent = VpnService.prepare(context)
            if (prepareIntent != null) {
                vpnPermissionLauncher.launch(prepareIntent)
            } else {
                startVpnAction()
            }
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val isDetailRoute = currentDestination?.route == RocketRoute.ROUTE_DEVELOPER

    val navigateTab: (RocketRoute) -> Unit = { dest ->
        navController.navigate(dest.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail && !isDetailRoute) {
                    NavigationBar {
                        RocketRoute.tabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_${tab.route}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail && !isDetailRoute) {
                    NavigationRail {
                        RocketRoute.tabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_${tab.route}"),
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = RocketRoute.Home.route,
                    modifier = Modifier.weight(1f),
                ) {
                    composable(RocketRoute.Home.route) {
                        HomeScreen(viewModel = viewModel, onToggleVpn = toggleVpn)
                    }
                    composable(RocketRoute.Config.route) {
                        ConfigScreen(viewModel = viewModel)
                    }
                    composable(RocketRoute.Data.route) {
                        DataScreen(viewModel = viewModel)
                    }
                    composable(RocketRoute.Settings.route) {
                        SettingsScreen(
                            viewModel = viewModel,
                            onOpenDeveloperProfile = {
                                navController.navigate(RocketRoute.ROUTE_DEVELOPER)
                            },
                        )
                    }
                    composable(
                        route = RocketRoute.ROUTE_DEVELOPER,
                        enterTransition = {
                            slideInHorizontally(tween(320)) { it / 3 } + fadeIn(tween(300))
                        },
                        exitTransition = {
                            slideOutHorizontally(tween(260)) { it / 3 } + fadeOut(tween(220))
                        },
                        popEnterTransition = {
                            fadeIn(tween(240))
                        },
                        popExitTransition = {
                            slideOutHorizontally(tween(280)) { it / 3 } + fadeOut(tween(220))
                        },
                    ) {
                        DeveloperProfileScreen(
                            onBack = { navController.popBackStack() },
                            onShowMessage = { msg ->
                                coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                            },
                        )
                    }
                }
            }
        }
    }
}
