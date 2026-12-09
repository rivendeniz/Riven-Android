package com.example.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.db.entity.ModpackInstanceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ModpackInstanceDao {

    @Query("SELECT * FROM modpack_instances ORDER BY installedAt DESC")
    fun observeAllInstances(): Flow<List<ModpackInstanceEntity>>

    @Query("SELECT * FROM modpack_instances WHERE id = :id LIMIT 1")
    suspend fun getInstanceById(id: String): ModpackInstanceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInstance(entity: ModpackInstanceEntity)

    @Query("DELETE FROM modpack_instances WHERE id = :id")
    suspend fun deleteInstanceById(id: String)
}
