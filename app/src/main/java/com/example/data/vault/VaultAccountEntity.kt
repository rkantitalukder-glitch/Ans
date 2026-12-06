package com.example.data.vault

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "vault_accounts")
data class VaultAccountEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val tabKey: String,
  val email: String,
  val password: String,
  val username: String,
  val fullName: String,
  val dob: String,
  val phone: String,
  val countryCode: String,
  val totpSecret: String,
  val cookies: String,
  val deviceModel: String,
  val macAddress: String,
  val status: String = "Verified",
  val createdAt: Long = System.currentTimeMillis(),
)
