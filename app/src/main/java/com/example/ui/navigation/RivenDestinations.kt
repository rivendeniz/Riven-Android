package com.example.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.R
import kotlinx.serialization.Serializable

/**
 * Navigation Compose için tip güvenli @Serializable rota anahtarları.
 */
@Serializable
data object SplashRoute

@Serializable
data object PinLockRoute

@Serializable
data object HomeRoute

@Serializable
data object VersionsRoute

@Serializable
data object ModsRoute

@Serializable
data object ModpacksRoute

@Serializable
data object SettingsRoute

@Serializable
data object ProfileRoute

@Serializable
data object AddAccountRoute

@Serializable
data object JavaSettingsRoute

@Serializable
data class LaunchConsoleRoute(
    val versionId: String,
    val serverHost: String? = null,
    val serverPort: Int = 25565
)

@Serializable
data class GameSurfaceRoute(val versionId: String)

@Serializable
data object PojavLicenseRoute

@Serializable
data object PerformanceRoute

@Serializable
data object DownloadsRoute

@Serializable
data object ServersRoute

@Serializable
data object ToolsRoute

/**
 * Alt gezinme çubuğu (Bottom Navigation) ve yan gezinme rayı (NavigationRail) sekmeleri.
 */
enum class BottomNavTab(
    @StringRes val labelRes: Int,
    val label: String,
    val route: Any,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME(
        labelRes = R.string.nav_home,
        label = "Ana",
        route = HomeRoute,
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_tab_home"
    ),
    VERSIONS(
        labelRes = R.string.nav_versions,
        label = "Sürümler",
        route = VersionsRoute,
        selectedIcon = Icons.Filled.Layers,
        unselectedIcon = Icons.Outlined.Layers,
        testTag = "nav_tab_versions"
    ),
    MODS(
        labelRes = R.string.nav_mods,
        label = "Modlar",
        route = ModsRoute,
        selectedIcon = Icons.Filled.Extension,
        unselectedIcon = Icons.Outlined.Extension,
        testTag = "nav_tab_mods"
    ),
    MODPACKS(
        labelRes = R.string.nav_modpacks,
        label = "Modpackler",
        route = ModpacksRoute,
        selectedIcon = Icons.Filled.Inventory2,
        unselectedIcon = Icons.Outlined.Inventory2,
        testTag = "nav_tab_modpacks"
    ),
    SETTINGS(
        labelRes = R.string.nav_settings,
        label = "Ayarlar",
        route = SettingsRoute,
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_tab_settings"
    )
}
