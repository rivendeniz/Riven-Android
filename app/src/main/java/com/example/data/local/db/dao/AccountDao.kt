package com.example.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.data.local.db.entity.AccountEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {

    @Query("SELECT * FROM accounts ORDER BY isActive DESC, lastUsedAt DESC")
    fun observeAllAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE isActive = 1 LIMIT 1")
    fun observeActiveAccount(): Flow<AccountEntity?>

    @Query("SELECT * FROM accounts WHERE id = :accountId LIMIT 1")
    suspend fun getAccountById(accountId: String): AccountEntity?

    @Query("SELECT * FROM accounts ORDER BY lastUsedAt DESC LIMIT 1")
    suspend fun getMostRecentAccount(): AccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccount(account: AccountEntity)

    @Query("UPDATE accounts SET isActive = 0")
    suspend fun deactivateAllAccounts()

    @Query("UPDATE accounts SET isActive = 1, lastUsedAt = :now WHERE id = :accountId")
    suspend fun activateAccount(accountId: String, now: Long)

    @Transaction
    suspend fun upsertAndActivate(account: AccountEntity) {
        deactivateAllAccounts()
        upsertAccount(account.copy(isActive = true))
    }

    @Transaction
    suspend fun switchActiveAccount(accountId: String, now: Long) {
        deactivateAllAccounts()
        activateAccount(accountId, now)
    }

    @Query("UPDATE accounts SET playTimeMinutes = playTimeMinutes + :addedMinutes, lastUsedAt = :now WHERE id = :accountId")
    suspend fun addPlayTime(accountId: String, addedMinutes: Long, now: Long)

    @Query("DELETE FROM accounts WHERE id = :accountId")
    suspend fun deleteAccountById(accountId: String)
}
