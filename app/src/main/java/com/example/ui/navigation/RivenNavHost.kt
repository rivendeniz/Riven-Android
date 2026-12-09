package com.example.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.components.RivenAtmosphericBackdrop
import com.example.ui.screens.accounts.AddAccountScreen
import com.example.ui.screens.accounts.ProfileScreen
import com.example.ui.screens.downloads.DownloadsScreen
import com.example.ui.screens.game.GameSurfaceScreen
import com.example.ui.screens.home.HomeScreen
import com.example.ui.screens.java.JavaSettingsScreen
import com.example.ui.screens.launch.LaunchConsoleScreen
import com.example.ui.screens.modpacks.ModpacksScreen
import com.example.ui.screens.mods.ModsScreen
import com.example.ui.screens.performance.PerformanceScreen
import com.example.ui.screens.security.PinLockScreen
import com.example.ui.screens.security.PinLockViewModel
import com.example.ui.screens.servers.ServersScreen
import com.example.ui.screens.settings.PojavLicenseScreen
import com.example.ui.screens.settings.SettingsScreen
import com.example.ui.screens.splash.SplashScreen
import com.example.ui.screens.tools.ToolsScreen
import com.example.ui.screens.versions.VersionsScreen
import com.example.ui.theme.NeonMagenta

/**
 * Riven Launcher ana navigasyon grafiği ve adaptif gezinme kabuğu.
 * - Kompakt ekranlarda neon hatlı alt gezinme çubuğu (Bottom NavigationBar)
 * - Geniş ekranlarda (tablet/katlanabilir) yan gezinme rayı (NavigationRail)
 * - PIN kilidi, İndirme Yöneticisi, Sunucular ve Araçlar rotaları
 */
@Composable
fun RivenNavHost(
    onLanguageChanged: (String) -> Unit = {}
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val pinLockViewModel: PinLockViewModel = hiltViewModel()

    val isTopLevelTab = currentDestination?.let { dest ->
        BottomNavTab.entries.any { tab -> dest.hasRoute(tab.route::class) }
    } ?: false

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        RivenAtmosphericBackdrop {
            Scaffold(
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onBackground,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (isTopLevelTab && !useNavigationRail) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                                                NeonMagenta.copy(alpha = 0.45f),
                                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)
                                            )
                                        )
                                    )
                            )
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.94f),
                                tonalElevation = 0.dp,
                                windowInsets = WindowInsets.navigationBars
                            ) {
                                BottomNavTab.entries.forEach { tab ->
                                    val selected = currentDestination.hierarchy.any {
                                        it.hasRoute(tab.route::class)
                                    }
                                    val labelText = stringResource(tab.labelRes)

                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = {
                                            navController.navigate(tab.route) {
                                                popUpTo(navController.graph.findStartDestination().id) {
                                                    saveState = true
                                                }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = labelText
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = labelText,
                                                maxLines = 1
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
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
                    if (isTopLevelTab && useNavigationRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.85f),
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            BottomNavTab.entries.forEach { tab ->
                                val selected = currentDestination.hierarchy.any {
                                    it.hasRoute(tab.route::class)
                                }
                                val labelText = stringResource(tab.labelRes)

                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = labelText
                                        )
                                    },
                                    label = { Text(labelText) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = SplashRoute,
                        modifier = Modifier.fillMaxSize(),
                        enterTransition = {
                            fadeIn(animationSpec = tween(250)) + slideIntoContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.Start,
                                animationSpec = tween(250),
                                initialOffset = { it / 16 }
                            )
                        },
                        exitTransition = {
                            fadeOut(animationSpec = tween(200))
                        },
                        popEnterTransition = {
                            fadeIn(animationSpec = tween(250))
                        },
                        popExitTransition = {
                            fadeOut(animationSpec = tween(200))
                        }
                    ) {
                        composable<SplashRoute>(
                            enterTransition = { fadeIn(tween(150)) },
                            exitTransition = { fadeOut(tween(300)) }
                        ) {
                            SplashScreen(
                                onSplashFinished = {
                                    val target = if (pinLockViewModel.isPinEnabled()) {
                                        PinLockRoute
                                    } else {
                                        HomeRoute
                                    }
                                    navController.navigate(target) {
                                        popUpTo<SplashRoute> { inclusive = true }
                                    }
                                }
                            )
                        }

                        composable<PinLockRoute> {
                            PinLockScreen(
                                onUnlocked = {
                                    navController.navigate(HomeRoute) {
                                        popUpTo<PinLockRoute> { inclusive = true }
                                    }
                                }
                            )
                        }

                        composable<HomeRoute> {
                            HomeScreen(
                                onNavigateToProfile = { navController.navigate(ProfileRoute) },
                                onNavigateToAddAccount = { navController.navigate(AddAccountRoute) },
                                onNavigateToVersions = {
                                    navController.navigate(VersionsRoute) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onNavigateToMods = {
                                    navController.navigate(ModsRoute) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onNavigateToModpacks = {
                                    navController.navigate(ModpacksRoute) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onNavigateToLaunchConsole = { versionId ->
                                    navController.navigate(LaunchConsoleRoute(versionId))
                                },
                                onNavigateToPerformance = {
                                    navController.navigate(PerformanceRoute)
                                },
                                onNavigateToDownloads = {
                                    navController.navigate(DownloadsRoute)
                                },
                                onNavigateToServers = {
                                    navController.navigate(ServersRoute)
                                },
                                onNavigateToTools = {
                                    navController.navigate(ToolsRoute)
                                }
                            )
                        }

                        composable<VersionsRoute> {
                            VersionsScreen(
                                onLaunchVersion = { versionId ->
                                    navController.navigate(LaunchConsoleRoute(versionId))
                                }
                            )
                        }

                        composable<ModsRoute> {
                            ModsScreen()
                        }

                        composable<ModpacksRoute> {
                            ModpacksScreen(
                                onLaunchInstance = { versionId ->
                                    navController.navigate(LaunchConsoleRoute(versionId))
                                }
                            )
                        }

                        composable<SettingsRoute> {
                            SettingsScreen(
                                onNavigateToProfile = { navController.navigate(ProfileRoute) },
                                onNavigateToAddAccount = { navController.navigate(AddAccountRoute) },
                                onNavigateToJavaSettings = { navController.navigate(JavaSettingsRoute) },
                                onNavigateToLicense = { navController.navigate(PojavLicenseRoute) },
                                onNavigateToPerformance = { navController.navigate(PerformanceRoute) },
                                onNavigateToDownloads = { navController.navigate(DownloadsRoute) },
                                onNavigateToServers = { navController.navigate(ServersRoute) },
                                onNavigateToTools = { navController.navigate(ToolsRoute) },
                                onLanguageChanged = onLanguageChanged
                            )
                        }

                        composable<DownloadsRoute> {
                            DownloadsScreen(
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<ServersRoute> {
                            ServersScreen(
                                onBack = { navController.popBackStack() },
                                onQuickJoin = { versionId, host, port ->
                                    navController.navigate(
                                        LaunchConsoleRoute(
                                            versionId = versionId,
                                            serverHost = host,
                                            serverPort = port
                                        )
                                    )
                                }
                            )
                        }

                        composable<ToolsRoute> {
                            ToolsScreen(
                                onBack = { navController.popBackStack() },
                                onNavigateToJavaSettings = { navController.navigate(JavaSettingsRoute) },
                                onNavigateToPerformance = { navController.navigate(PerformanceRoute) },
                                onNavigateToMods = {
                                    navController.navigate(ModsRoute) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            )
                        }

                        composable<PerformanceRoute> {
                            PerformanceScreen(
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<JavaSettingsRoute> {
                            JavaSettingsScreen(
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<PojavLicenseRoute> {
                            PojavLicenseScreen(
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<LaunchConsoleRoute> {
                            LaunchConsoleScreen(
                                onBack = { navController.popBackStack() },
                                onNavigateToAddAccount = { navController.navigate(AddAccountRoute) },
                                onOpenGameSurface = { versionId ->
                                    navController.navigate(GameSurfaceRoute(versionId))
                                },
                                onNavigateToJavaSettings = { navController.navigate(JavaSettingsRoute) },
                                onNavigateToPerformance = { navController.navigate(PerformanceRoute) },
                                onNavigateToMods = {
                                    navController.navigate(ModsRoute) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            )
                        }

                        composable<GameSurfaceRoute> {
                            GameSurfaceScreen(
                                onBack = { navController.popBackStack() },
                                onNavigateToLicense = { navController.navigate(PojavLicenseRoute) }
                            )
                        }

                        composable<ProfileRoute> {
                            ProfileScreen(
                                onBack = { navController.popBackStack() },
                                onNavigateToAddAccount = { navController.navigate(AddAccountRoute) }
                            )
                        }

                        composable<AddAccountRoute> {
                            AddAccountScreen(
                                onBack = { navController.popBackStack() },
                                onAccountAdded = {
                                    navController.navigate(ProfileRoute) {
                                        popUpTo<AddAccountRoute> { inclusive = true }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
