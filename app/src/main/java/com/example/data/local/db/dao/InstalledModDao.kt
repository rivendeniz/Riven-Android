package com.example.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.db.entity.InstalledModEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface InstalledModDao {

    @Query("SELECT * FROM installed_mods ORDER BY installedAt DESC")
    fun observeAllInstalledMods(): Flow<List<InstalledModEntity>>

    @Query("SELECT * FROM installed_mods WHERE instanceId = :instanceId ORDER BY installedAt DESC")
    fun observeModsForInstance(instanceId: String): Flow<List<InstalledModEntity>>

    @Query("SELECT * FROM installed_mods WHERE instanceId = :instanceId")
    suspend fun getModsForInstance(instanceId: String): List<InstalledModEntity>

    @Query("SELECT * FROM installed_mods WHERE projectId = :projectId AND instanceId = :instanceId LIMIT 1")
    suspend fun findByProjectInInstance(projectId: String, instanceId: String): InstalledModEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMod(entity: InstalledModEntity)

    @Query("DELETE FROM installed_mods WHERE id = :modId")
    suspend fun deleteModById(modId: String)

    @Query("DELETE FROM installed_mods WHERE instanceId = :instanceId")
    suspend fun deleteModsByInstance(instanceId: String)
}
