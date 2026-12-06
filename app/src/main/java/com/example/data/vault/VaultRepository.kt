package com.example.data.vault

import kotlinx.coroutines.flow.Flow

class VaultRepository(private val dao: VaultAccountDao) {
  val accounts: Flow<List<VaultAccountEntity>> = dao.observeAllAccounts()

  suspend fun saveAccount(account: VaultAccountEntity): Long = dao.insertAccount(account)

  suspend fun deleteAccount(id: Long) = dao.deleteById(id)

  suspend fun clearAll() = dao.deleteAll()

  suspend fun exportAsText(): String {
    val list = dao.getAllAccountsOnce()
    if (list.isEmpty()) return ""
    return list.joinToString("\n") { acc ->
      buildString {
        append(acc.email)
        append(" | ")
        append(acc.password)
        append(" | ")
        append(acc.username)
        append(" | DOB: ")
        append(acc.dob)
        append(" | ")
        append(acc.countryCode)
        append(" 2FA: ")
        append(acc.phone)
        if (acc.totpSecret.isNotBlank()) {
          append(" | TOTP: ")
          append(acc.totpSecret)
        }
        if (acc.cookies.isNotBlank()) {
          append(" | COOKIES: ")
          append(acc.cookies.take(180))
        }
      }
    } + "\n"
  }
}
