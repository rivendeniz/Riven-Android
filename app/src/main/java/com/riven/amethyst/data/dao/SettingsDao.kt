package com.riven.amethyst.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.riven.amethyst.data.entity.SettingsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SettingsDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(setting: SettingsEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(settings: List<SettingsEntity>)

    @Update
    suspend fun update(setting: SettingsEntity)

    @Query("DELETE FROM settings WHERE key = :key")
    suspend fun delete(key: String)

    @Query("SELECT * FROM settings WHERE key = :key")
    suspend fun get(key: String): SettingsEntity?

    @Query("SELECT value FROM settings WHERE key = :key")
    suspend fun getValue(key: String): String?

    @Query("SELECT * FROM settings")
    fun getAll(): Flow<List<SettingsEntity>>

    @Query("DELETE FROM settings")
    suspend fun clearAll()

    // Convenience methods for common settings
    @Query("SELECT value FROM settings WHERE key = 'theme'")
    suspend fun getTheme(): String?

    @Query("SELECT value FROM settings WHERE key = 'accent_color'")
    suspend fun getAccentColor(): String?

    @Query("SELECT value FROM settings WHERE key = 'language'")
    suspend fun getLanguage(): String?

    @Query("SELECT value FROM settings WHERE key = 'game_theme'")
    suspend fun getGameTheme(): String?

    @Query("SELECT value FROM settings WHERE key = 'ui_glass_opacity'")
    suspend fun getUiGlassOpacity(): String?

    @Query("SELECT value FROM settings WHERE key = 'ui_hud'")
    suspend fun getUiHud(): String?

    @Query("SELECT value FROM settings WHERE key = 'notifications_enabled'")
    suspend fun getNotificationsEnabled(): String?

    @Query("SELECT value FROM settings WHERE key = 'curseforge_api_key'")
    suspend fun getCurseforgeApiKey(): String?

    @Query("SELECT value FROM settings WHERE key = 'microsoft_client_id'")
    suspend fun getMicrosoftClientId(): String?

    @Query("SELECT value FROM settings WHERE key = 'default_ram'")
    suspend fun getDefaultRam(): String?

    @Query("SELECT value FROM settings WHERE key = 'renderer'")
    suspend fun getRenderer(): String?

    @Query("SELECT value FROM settings WHERE key = 'use_angle'")
    suspend fun getUseAngle(): String?
}