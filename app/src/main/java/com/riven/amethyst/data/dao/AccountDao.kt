package com.riven.amethyst.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.riven.amethyst.data.entity.AccountEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(account: AccountEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(accounts: List<AccountEntity>)

    @Update
    suspend fun update(account: AccountEntity)

    @Query("DELETE FROM accounts WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM accounts")
    suspend fun deleteAll()

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun getById(id: String): AccountEntity?

    @Query("SELECT * FROM accounts ORDER BY isPrimary DESC, lastUsed DESC")
    fun getAll(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE type = :type ORDER BY lastUsed DESC")
    fun getByType(type: String): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE isPrimary = 1 LIMIT 1")
    suspend fun getPrimary(): AccountEntity?

    @Query("SELECT * FROM accounts WHERE username = :username AND type = :type")
    suspend fun getByUsername(username: String, type: String): AccountEntity?

    @Query("UPDATE accounts SET isPrimary = CASE WHEN id = :id THEN 1 ELSE 0 END")
    suspend fun setPrimary(id: String)

    @Query("UPDATE accounts SET lastUsed = :timestamp WHERE id = :id")
    suspend fun updateLastUsed(id: String, timestamp: Long)

    @Query("SELECT COUNT(*) FROM accounts WHERE type = 'microsoft'")
    suspend fun getMicrosoftCount(): Int

    @Query("SELECT COUNT(*) FROM accounts WHERE type = 'offline'")
    suspend fun getOfflineCount(): Int
}