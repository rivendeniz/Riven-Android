package com.example.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.db.entity.SavedServerEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedServerDao {

    @Query("SELECT * FROM saved_servers ORDER BY createdAt DESC")
    fun observeServers(): Flow<List<SavedServerEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertServer(server: SavedServerEntity)

    @Query("UPDATE saved_servers SET lastPingMs = :pingMs, lastCheckedAt = :checkedAt WHERE id = :id")
    suspend fun updatePing(id: String, pingMs: Long?, checkedAt: Long)

    @Query("DELETE FROM saved_servers WHERE id = :id")
    suspend fun deleteServer(id: String)
}
