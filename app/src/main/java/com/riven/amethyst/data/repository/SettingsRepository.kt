package com.riven.amethyst.data.repository

import com.riven.amethyst.data.dao.SettingsDao
import com.riven.amethyst.data.entity.SettingsEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SettingsRepository(private val dao: SettingsDao) {

    suspend fun set(key: String, value: String) {
        val entity = SettingsEntity(key = key, value = value)
        dao.insert(entity)
    }

    suspend fun get(key: String): String? {
        return dao.getValue(key)
    }

    suspend fun getOrDefault(key: String, default: String): String {
        return dao.getValue(key) ?: default
    }

    suspend fun remove(key: String) {
        dao.delete(key)
    }

    fun getAll(): Flow<List<SettingsEntity>> {
        return dao.getAll()
    }

    suspend fun clearAll() {
        dao.clearAll()
    }

    // Typed getters/setters
    suspend fun getString(key: String, default: String = ""): String {
        return getOrDefault(key, default)
    }

    suspend fun setString(key: String, value: String) {
        set(key, value)
    }

    suspend fun getInt(key: String, default: Int = 0): Int {
        return getOrDefault(key, default.toString()).toIntOrNull() ?: default
    }

    suspend fun setInt(key: String, value: Int) {
        set(key, value.toString())
    }

    suspend fun getLong(key: String, default: Long = 0L): Long {
        return getOrDefault(key, default.toString()).toLongOrNull() ?: default
    }

    suspend fun setLong(key: String, value: Long) {
        set(key, value.toString())
    }

    suspend fun getBoolean(key: String, default: Boolean = false): Boolean {
        return getOrDefault(key, default.toString()).toBooleanOrNull() ?: default
    }

    suspend fun setBoolean(key: String, value: Boolean) {
        set(key, value.toString())
    }

    // Predefined settings with defaults
    suspend fun getTheme(): String = getOrDefault(SettingsEntity.KEY_THEME, "aqua")
    suspend fun setTheme(theme: String) = set(SettingsEntity.KEY_THEME, theme)

    suspend fun getAccentColor(): String = getOrDefault(SettingsEntity.KEY_ACCENT_COLOR, "#22d3ee")
    suspend fun setAccentColor(color: String) = set(SettingsEntity.KEY_ACCENT_COLOR, color)

    suspend fun getLanguage(): String = getOrDefault(SettingsEntity.KEY_LANGUAGE, "tr")
    suspend fun setLanguage(lang: String) = set(SettingsEntity.KEY_LANGUAGE, lang)

    suspend fun getGameTheme(): String = getOrDefault(SettingsEntity.KEY_GAME_THEME, "auto")
    suspend fun setGameTheme(theme: String) = set(SettingsEntity.KEY_GAME_THEME, theme)

    suspend fun getUiGlassOpacity(): Int = getInt(SettingsEntity.KEY_UI_GLASS_OPACITY, 62)
    suspend fun setUiGlassOpacity(opacity: Int) = setInt(SettingsEntity.KEY_UI_GLASS_OPACITY, opacity.coerceIn(0, 100))

    suspend fun getUiHud(): Boolean = getBoolean(SettingsEntity.KEY_UI_HUD, true)
    suspend fun setUiHud(enabled: Boolean) = setBoolean(SettingsEntity.KEY_UI_HUD, enabled)

    suspend fun getNotificationsEnabled(): Boolean = getBoolean(SettingsEntity.KEY_NOTIFICATIONS_ENABLED, true)
    suspend fun setNotificationsEnabled(enabled: Boolean) = setBoolean(SettingsEntity.KEY_NOTIFICATIONS_ENABLED, enabled)

    suspend fun getAutoUpdate(): Boolean = getBoolean(SettingsEntity.KEY_AUTO_UPDATE, true)
    suspend fun setAutoUpdate(enabled: Boolean) = setBoolean(SettingsEntity.KEY_AUTO_UPDATE, enabled)

    suspend fun getCurseforgeApiKey(): String? = get(SettingsEntity.KEY_CURSEFORGE_API_KEY)
    suspend fun setCurseforgeApiKey(key: String?) = key?.let { set(SettingsEntity.KEY_CURSEFORGE_API_KEY, it) } ?: remove(SettingsEntity.KEY_CURSEFORGE_API_KEY)

    suspend fun getMicrosoftClientId(): String? = get(SettingsEntity.KEY_MICROSOFT_CLIENT_ID)
    suspend fun setMicrosoftClientId(id: String?) = id?.let { set(SettingsEntity.KEY_MICROSOFT_CLIENT_ID, it) } ?: remove(SettingsEntity.KEY_MICROSOFT_CLIENT_ID)

    suspend fun getDefaultRam(): Int = getInt(SettingsEntity.KEY_DEFAULT_RAM, 2048)
    suspend fun setDefaultRam(ram: Int) = setInt(SettingsEntity.KEY_DEFAULT_RAM, ram)

    suspend fun getDefaultLoader(): String = getOrDefault(SettingsEntity.KEY_DEFAULT_LOADER, "fabric")
    suspend fun setDefaultLoader(loader: String) = set(SettingsEntity.KEY_DEFAULT_LOADER, loader)

    suspend fun getShowConsole(): Boolean = getBoolean(SettingsEntity.KEY_SHOW_CONSOLE, false)
    suspend fun setShowConsole(show: Boolean) = setBoolean(SettingsEntity.KEY_SHOW_CONSOLE, show)

    suspend fun getTouchControls(): Boolean = getBoolean(SettingsEntity.KEY_TOUCH_CONTROLS, true)
    suspend fun setTouchControls(enabled: Boolean) = setBoolean(SettingsEntity.KEY_TOUCH_CONTROLS, enabled)

    suspend fun getGyroEnabled(): Boolean = getBoolean(SettingsEntity.KEY_GYRO_ENABLED, false)
    suspend fun setGyroEnabled(enabled: Boolean) = setBoolean(SettingsEntity.KEY_GYRO_ENABLED, enabled)

    suspend fun getVirtualMouse(): Boolean = getBoolean(SettingsEntity.KEY_VIRTUAL_MOUSE, false)
    suspend fun setVirtualMouse(enabled: Boolean) = setBoolean(SettingsEntity.KEY_VIRTUAL_MOUSE, enabled)

    suspend fun getRenderer(): String = getOrDefault(SettingsEntity.KEY_RENDERER, "auto")
    suspend fun setRenderer(renderer: String) = set(SettingsEntity.KEY_RENDERER, renderer)

    suspend fun getUseAngle(): Boolean = getBoolean(SettingsEntity.KEY_USE_ANGLE, false)
    suspend fun setUseAngle(enabled: Boolean) = setBoolean(SettingsEntity.KEY_USE_ANGLE, enabled)
}