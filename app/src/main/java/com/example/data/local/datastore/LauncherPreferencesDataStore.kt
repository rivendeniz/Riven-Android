package com.example.data.local.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.domain.model.LauncherPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Jetpack DataStore kullanarak başlatıcı ayarlarını reaktif biçimde yönetir.
 */
@Singleton
class LauncherPreferencesDataStore @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {

    private object Keys {
        val DYNAMIC_COLOR_ENABLED = booleanPreferencesKey("dynamic_color_enabled")
        val ALLOCATED_RAM_MB = intPreferencesKey("allocated_ram_mb")
        val LAST_PLAYED_VERSION = stringPreferencesKey("last_played_version")
        val SELECTED_LOADER = stringPreferencesKey("selected_loader")
        val CUSTOM_MS_CLIENT_ID = stringPreferencesKey("custom_ms_client_id")
        val ACTIVE_ACCOUNT_ID = stringPreferencesKey("active_account_id")
        val AUTO_GC_OPTIMIZATION = booleanPreferencesKey("auto_gc_optimization")
        val CUSTOM_JVM_ARGS = stringPreferencesKey("custom_jvm_args")
        val SELECTED_JAVA_OVERRIDE = intPreferencesKey("selected_java_override")
        val POJAV_RENDERER = stringPreferencesKey("pojav_renderer")
        val VIRTUAL_CONTROLS_JSON = stringPreferencesKey("virtual_controls_json")
        val ACTIVE_INSTANCE_ID = stringPreferencesKey("active_instance_id")
        val ACTIVE_INSTANCE_DIR = stringPreferencesKey("active_instance_dir")
        val PERFORMANCE_PROFILE = stringPreferencesKey("performance_profile")
        val FPS_OVERLAY_ENABLED = booleanPreferencesKey("fps_overlay_enabled")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val WIFI_ONLY_DOWNLOADS = booleanPreferencesKey("wifi_only_downloads")
    }

    val preferencesFlow: Flow<LauncherPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { prefs ->
            val overrideVal = prefs[Keys.SELECTED_JAVA_OVERRIDE]?.takeIf { it > 0 }
            LauncherPreferences(
                dynamicColorEnabled = prefs[Keys.DYNAMIC_COLOR_ENABLED] ?: false,
                allocatedRamMb = prefs[Keys.ALLOCATED_RAM_MB] ?: 2048,
                lastPlayedVersion = prefs[Keys.LAST_PLAYED_VERSION] ?: "1.21.4",
                selectedLoader = prefs[Keys.SELECTED_LOADER] ?: "Fabric 0.16.10",
                customMicrosoftClientId = prefs[Keys.CUSTOM_MS_CLIENT_ID] ?: "",
                activeAccountId = prefs[Keys.ACTIVE_ACCOUNT_ID],
                autoGcOptimization = prefs[Keys.AUTO_GC_OPTIMIZATION] ?: true,
                customJvmArgs = prefs[Keys.CUSTOM_JVM_ARGS] ?: "",
                selectedJavaOverride = overrideVal,
                pojavRenderer = prefs[Keys.POJAV_RENDERER] ?: "GL4ES",
                virtualControlsJson = prefs[Keys.VIRTUAL_CONTROLS_JSON] ?: "",
                activeInstanceId = prefs[Keys.ACTIVE_INSTANCE_ID] ?: "default",
                activeInstanceDir = prefs[Keys.ACTIVE_INSTANCE_DIR],
                performanceProfile = prefs[Keys.PERFORMANCE_PROFILE] ?: "BALANCED",
                fpsOverlayEnabled = prefs[Keys.FPS_OVERLAY_ENABLED] ?: true,
                appLanguage = prefs[Keys.APP_LANGUAGE] ?: "system",
                wifiOnlyDownloads = prefs[Keys.WIFI_ONLY_DOWNLOADS] ?: false
            )
        }

    suspend fun setDynamicColorEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.DYNAMIC_COLOR_ENABLED] = enabled }
    }

    suspend fun setAllocatedRamMb(ramMb: Int) {
        dataStore.edit { it[Keys.ALLOCATED_RAM_MB] = ramMb.coerceIn(512, 16384) }
    }

    suspend fun setLastPlayedVersion(version: String, loader: String) {
        dataStore.edit {
            it[Keys.LAST_PLAYED_VERSION] = version
            it[Keys.SELECTED_LOADER] = loader
        }
    }

    suspend fun setCustomMicrosoftClientId(clientId: String) {
        dataStore.edit { it[Keys.CUSTOM_MS_CLIENT_ID] = clientId.trim() }
    }

    suspend fun setActiveAccountId(accountId: String?) {
        dataStore.edit {
            if (accountId == null) it.remove(Keys.ACTIVE_ACCOUNT_ID)
            else it[Keys.ACTIVE_ACCOUNT_ID] = accountId
        }
    }

    suspend fun setAutoGcOptimization(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_GC_OPTIMIZATION] = enabled }
    }

    suspend fun setCustomJvmArgs(args: String) {
        dataStore.edit { it[Keys.CUSTOM_JVM_ARGS] = args }
    }

    suspend fun setSelectedJavaOverride(majorVersion: Int?) {
        dataStore.edit {
            if (majorVersion == null || majorVersion <= 0) {
                it.remove(Keys.SELECTED_JAVA_OVERRIDE)
            } else {
                it[Keys.SELECTED_JAVA_OVERRIDE] = majorVersion
            }
        }
    }

    suspend fun setPojavRenderer(rendererId: String) {
        dataStore.edit { it[Keys.POJAV_RENDERER] = rendererId }
    }

    suspend fun setVirtualControlsJson(json: String) {
        dataStore.edit { it[Keys.VIRTUAL_CONTROLS_JSON] = json }
    }

    suspend fun setActiveInstance(instanceId: String, instanceDir: String?) {
        dataStore.edit {
            it[Keys.ACTIVE_INSTANCE_ID] = instanceId
            if (instanceDir.isNullOrBlank()) it.remove(Keys.ACTIVE_INSTANCE_DIR)
            else it[Keys.ACTIVE_INSTANCE_DIR] = instanceDir
        }
    }

    suspend fun setPerformanceProfile(profileId: String) {
        dataStore.edit { it[Keys.PERFORMANCE_PROFILE] = profileId }
    }

    suspend fun setFpsOverlayEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.FPS_OVERLAY_ENABLED] = enabled }
    }

    suspend fun setAppLanguage(languageCode: String) {
        dataStore.edit { it[Keys.APP_LANGUAGE] = languageCode }
    }

    suspend fun setWifiOnlyDownloads(enabled: Boolean) {
        dataStore.edit { it[Keys.WIFI_ONLY_DOWNLOADS] = enabled }
    }
}
