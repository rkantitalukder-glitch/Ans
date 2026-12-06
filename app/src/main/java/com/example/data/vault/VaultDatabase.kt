package com.example.data.vault

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [VaultAccountEntity::class], version = 1, exportSchema = false)
abstract class VaultDatabase : RoomDatabase() {
  abstract fun vaultAccountDao(): VaultAccountDao

  companion object {
    @Volatile
    private var INSTANCE: VaultDatabase? = null

    fun getInstance(context: Context): VaultDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          VaultDatabase::class.java,
          "autotask_vault.db",
        ).build().also { INSTANCE = it }
      }
    }
  }
}
