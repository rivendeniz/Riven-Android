package com.riven.amethyst.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Entity(tableName = "settings")
@Serializable
data class SettingsEntity(
    @PrimaryKey
    val key: String,

    val value: String, // JSON string for complex values

    val updatedAt: Long = System.currentTimeMillis()
) {
    companion object {
        // Setting keys
        const val KEY_THEME = "theme"
        const val KEY_ACCENT_COLOR = "accent_color"
        const val KEY_LANGUAGE = "language"
        const val KEY_GAME_THEME = "game_theme" // "auto", "day", "night"
        const val KEY_UI_GLASS_OPACITY = "ui_glass_opacity"
        const val KEY_UI_HUD = "ui_hud"
        const val KEY_NOTIFICATIONS_ENABLED = "notifications_enabled"
        const val KEY_AUTO_UPDATE = "auto_update"
        const val KEY_CURSEFORGE_API_KEY = "curseforge_api_key"
        const val KEY_MICROSOFT_CLIENT_ID = "microsoft_client_id"
        const val KEY_JAVA_PATH = "java_path"
        const val KEY_DEFAULT_RAM = "default_ram"
        const val KEY_DEFAULT_LOADER = "default_loader"
        const val KEY_SHOW_CONSOLE = "show_console"
        const val KEY_TOUCH_CONTROLS = "touch_controls"
        const val KEY_GYRO_ENABLED = "gyro_enabled"
        const val KEY_VIRTUAL_MOUSE = "virtual_mouse"
        const val KEY_RENDERER = "renderer" // "auto", "gles3", "vulkan", "angle"
        const val KEY_USE_ANGLE = "use_angle"
        const val KEY_FORCE_GLES = "force_gles"
    }
}