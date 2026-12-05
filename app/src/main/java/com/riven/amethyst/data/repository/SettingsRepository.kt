package com.riven.amethyst.data.repository

import com.riven.amethyst.data.dao.SettingsDao
import com.riven.amethyst.data.entity.SettingsEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SettingsRepository(private val dao: SettingsDao) {
    suspend fun set(key: String, value: String) { dao.insert(SettingsEntity(key, value)) }
    suspend fun get(key: String): String? = dao.getValue(key)
    suspend fun getOrDefault(key: String, default: String): String = dao.getValue(key) ?: default
    suspend fun remove(key: String) { dao.delete(key) }
    fun getAll(): Flow<List<SettingsEntity>> = dao.getAll()

    suspend fun getString(key: String, default: String = ""): String = getOrDefault(key, default)
    suspend fun setString(key: String, value: String) { set(key, value) }
    suspend fun getInt(key: String, default: Int = 0): Int = getOrDefault(key, default.toString()).toIntOrNull() ?: default
    suspend fun setInt(key: String, value: Int) { set(key, value.toString()) }
    suspend fun getBoolean(key: String, default: Boolean = false): Boolean = getOrDefault(key, default.toString()).toBooleanStrictOrNull() ?: default
    suspend fun setBoolean(key: String, value: Boolean) { set(key, value.toString()) }

    suspend fun getTheme(): String = getOrDefault(SettingsEntity.KEY_THEME, "aqua")
    suspend fun setTheme(t: String) { set(SettingsEntity.KEY_THEME, t) }
    suspend fun getAccentColor(): String = getOrDefault(SettingsEntity.KEY_ACCENT_COLOR, "#22d3ee")
    suspend fun setAccentColor(c: String) { set(SettingsEntity.KEY_ACCENT_COLOR, c) }
    suspend fun getLanguage(): String = getOrDefault(SettingsEntity.KEY_LANGUAGE, "tr")
    suspend fun setLanguage(l: String) { set(SettingsEntity.KEY_LANGUAGE, l) }
    suspend fun getGameTheme(): String = getOrDefault(SettingsEntity.KEY_GAME_THEME, "auto")
    suspend fun setGameTheme(t: String) { set(SettingsEntity.KEY_GAME_THEME, t) }
    suspend fun getUiGlassOpacity(): Int = getInt(SettingsEntity.KEY_UI_GLASS_OPACITY, 62)
    suspend fun setUiGlassOpacity(o: Int) { setInt(SettingsEntity.KEY_UI_GLASS_OPACITY, o.coerceIn(0, 100)) }
    suspend fun getUiHud(): Boolean = getBoolean(SettingsEntity.KEY_UI_HUD, true)
    suspend fun setUiHud(e: Boolean) { setBoolean(SettingsEntity.KEY_UI_HUD, e) }
    suspend fun getNotificationsEnabled(): Boolean = getBoolean(SettingsEntity.KEY_NOTIFICATIONS_ENABLED, true)
    suspend fun setNotificationsEnabled(e: Boolean) { setBoolean(SettingsEntity.KEY_NOTIFICATIONS_ENABLED, e) }
    suspend fun getAutoUpdate(): Boolean = getBoolean(SettingsEntity.KEY_AUTO_UPDATE, true)
    suspend fun setAutoUpdate(e: Boolean) { setBoolean(SettingsEntity.KEY_AUTO_UPDATE, e) }
    suspend fun getCurseforgeApiKey(): String? = get(SettingsEntity.KEY_CURSEFORGE_API_KEY)
    suspend fun setCurseforgeApiKey(k: String?) = k?.let { set(SettingsEntity.KEY_CURSEFORGE_API_KEY, it) } ?: remove(SettingsEntity.KEY_CURSEFORGE_API_KEY)
    suspend fun getMicrosoftClientId(): String? = get(SettingsEntity.KEY_MICROSOFT_CLIENT_ID)
    suspend fun setMicrosoftClientId(i: String?) = i?.let { set(SettingsEntity.KEY_MICROSOFT_CLIENT_ID, it) } ?: remove(SettingsEntity.KEY_MICROSOFT_CLIENT_ID)
    suspend fun getDefaultRam(): Int = getInt(SettingsEntity.KEY_DEFAULT_RAM, 2048)
    suspend fun setDefaultRam(r: Int) { setInt(SettingsEntity.KEY_DEFAULT_RAM, r) }
    suspend fun getDefaultLoader(): String = getOrDefault(SettingsEntity.KEY_DEFAULT_LOADER, "fabric")
    suspend fun setDefaultLoader(l: String) { set(SettingsEntity.KEY_DEFAULT_LOADER, l) }
    suspend fun getShowConsole(): Boolean = getBoolean(SettingsEntity.KEY_SHOW_CONSOLE, false)
    suspend fun setShowConsole(s: Boolean) { setBoolean(SettingsEntity.KEY_SHOW_CONSOLE, s) }
    suspend fun getTouchControls(): Boolean = getBoolean(SettingsEntity.KEY_TOUCH_CONTROLS, true)
    suspend fun setTouchControls(e: Boolean) { setBoolean(SettingsEntity.KEY_TOUCH_CONTROLS, e) }
    suspend fun getGyroEnabled(): Boolean = getBoolean(SettingsEntity.KEY_GYRO_ENABLED, false)
    suspend fun setGyroEnabled(e: Boolean) { setBoolean(SettingsEntity.KEY_GYRO_ENABLED, e) }
    suspend fun getVirtualMouse(): Boolean = getBoolean(SettingsEntity.KEY_VIRTUAL_MOUSE, false)
    suspend fun setVirtualMouse(e: Boolean) { setBoolean(SettingsEntity.KEY_VIRTUAL_MOUSE, e) }
    suspend fun getRenderer(): String = getOrDefault(SettingsEntity.KEY_RENDERER, "auto")
    suspend fun setRenderer(r: String) { set(SettingsEntity.KEY_RENDERER, r) }
    suspend fun getUseAngle(): Boolean = getBoolean(SettingsEntity.KEY_USE_ANGLE, false)
    suspend fun setUseAngle(e: Boolean) { setBoolean(SettingsEntity.KEY_USE_ANGLE, e) }
}