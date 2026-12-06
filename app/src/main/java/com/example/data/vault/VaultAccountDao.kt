package com.example.data.vault

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface VaultAccountDao {
  @Query("SELECT * FROM vault_accounts ORDER BY createdAt DESC")
  fun observeAllAccounts(): Flow<List<VaultAccountEntity>>

  @Query("SELECT * FROM vault_accounts ORDER BY createdAt DESC")
  suspend fun getAllAccountsOnce(): List<VaultAccountEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAccount(account: VaultAccountEntity): Long

  @Query("DELETE FROM vault_accounts WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("DELETE FROM vault_accounts")
  suspend fun deleteAll()
}
