package com.riven.amethyst.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.riven.amethyst.data.entity.InstanceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface InstanceDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(instance: InstanceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(instances: List<InstanceEntity>)

    @Update
    suspend fun update(instance: InstanceEntity)

    @Query("DELETE FROM instances WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM instances")
    suspend fun deleteAll()

    @Query("SELECT * FROM instances WHERE id = :id")
    suspend fun getById(id: String): InstanceEntity?

    @Query("SELECT * FROM instances WHERE showInLauncher = 1 ORDER BY lastPlayed DESC, name ASC")
    fun getAllVisible(): Flow<List<InstanceEntity>>

    @Query("SELECT * FROM instances ORDER BY lastPlayed DESC, name ASC")
    fun getAll(): Flow<List<InstanceEntity>>

    @Query("SELECT * FROM instances WHERE isFavorite = 1 ORDER BY lastPlayed DESC")
    fun getFavorites(): Flow<List<InstanceEntity>>

    @Query("SELECT COUNT(*) FROM instances")
    suspend fun getCount(): Int

    @Query("UPDATE instances SET lastPlayed = :timestamp, playTime = playTime + :playTime WHERE id = :id")
    suspend fun updatePlayStats(id: String, timestamp: Long, playTime: Long)

    @Query("UPDATE instances SET modCount = :count WHERE id = :id")
    suspend fun updateModCount(id: String, count: Int)

    @Query("UPDATE instances SET resourcePackCount = :count WHERE id = :id")
    suspend fun updateResourcePackCount(id: String, count: Int)

    @Query("UPDATE instances SET shaderCount = :count WHERE id = :id")
    suspend fun updateShaderCount(id: String, count: Int)

    @Query("UPDATE instances SET worldCount = :count WHERE id = :id")
    suspend fun updateWorldCount(id: String, count: Int)

    @Query("UPDATE instances SET serversJson = :json WHERE id = :id")
    suspend fun updateServers(id: String, json: String)

    @Query("SELECT * FROM instances WHERE mcVersion = :version")
    suspend fun getByVersion(version: String): List<InstanceEntity>

    @Query("SELECT * FROM instances WHERE loader = :loader")
    suspend fun getByLoader(loader: String): List<InstanceEntity>
}