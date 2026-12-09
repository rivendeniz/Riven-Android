package com.example

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.navigation.RivenNavHost
import com.example.ui.screens.settings.SettingsViewModel
import com.example.ui.theme.AppLocaleManager
import com.example.ui.theme.RivenLauncherTheme
import dagger.hilt.android.AndroidEntryPoint

/**
 * Riven Launcher tek aktiviteli (Single-Activity) Compose giriş noktası.
 * Edge-to-Edge koyu sistem çubukları, çoklu dil (TR/EN) ve Hilt bağımlılık enjeksiyonunu yapılandırır.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            val settingsViewModel: SettingsViewModel = hiltViewModel()
            val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(settingsState.preferences.appLanguage) {
                val lang = settingsState.preferences.appLanguage
                if (lang != AppLocaleManager.LANG_SYSTEM) {
                    AppLocaleManager.applyLanguage(this@MainActivity, lang)
                }
            }

            RivenLauncherTheme(
                darkTheme = true,
                dynamicColor = settingsState.preferences.dynamicColorEnabled
            ) {
                RivenNavHost(
                    onLanguageChanged = {
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                            recreate()
                        }
                    }
                )
            }
        }
    }
}
