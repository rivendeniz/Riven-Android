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
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insert(setting: SettingsEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(settings: List<SettingsEntity>)
    @Update suspend fun update(setting: SettingsEntity)
    @Query("DELETE FROM settings WHERE key = :key") suspend fun delete(key: String)
    @Query("SELECT * FROM settings WHERE key = :key") suspend fun get(key: String): SettingsEntity?
    @Query("SELECT value FROM settings WHERE key = :key") suspend fun getValue(key: String): String?
    @Query("SELECT * FROM settings") fun getAll(): Flow<List<SettingsEntity>>
    @Query("DELETE FROM settings") suspend fun clearAll()
}