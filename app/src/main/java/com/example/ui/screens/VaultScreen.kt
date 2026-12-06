package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.crypto.TotpGenerator
import com.example.data.vault.VaultAccountEntity
import com.example.ui.theme.DangerRed
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@Composable
fun VaultScreen(
  accounts: List<VaultAccountEntity>,
  onDeleteAccount: (Long) -> Unit,
  onClearAll: () -> Unit,
  onExportAccountsUri: suspend () -> android.net.Uri?,
  onNotify: (String) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var inspectCookiesFor by remember { mutableStateOf<VaultAccountEntity?>(null) }
  var confirmClearDialog by remember { mutableStateOf(false) }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(ObsidianBg)
      .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column {
        Text(
          text = "Account Vault",
          color = TextPrimary,
          fontSize = 19.sp,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = "${accounts.size} verified Meta/Muse credentials & cookies stored",
          color = TextSecondary,
          fontSize = 12.sp,
        )
      }

      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Button(
          onClick = {
            scope.launch {
              val uri = onExportAccountsUri()
              if (uri == null) {
                onNotify("Vault is empty")
                return@launch
              }
              val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
              }
              context.startActivity(Intent.createChooser(shareIntent, "Export meta_ai_accounts.txt"))
            }
          },
          enabled = accounts.isNotEmpty(),
          colors = ButtonDefaults.buttonColors(
            containerColor = EmeraldPrimary,
            contentColor = ObsidianBg,
          ),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.testTag("export_vault_button"),
        ) {
          Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(5.dp))
          Text("Export", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
        }

        if (accounts.isNotEmpty()) {
          IconButton(
            onClick = { confirmClearDialog = true },
            modifier = Modifier.testTag("clear_vault_button"),
          ) {
            Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear Vault", tint = DangerRed)
          }
        }
      }
    }

    if (accounts.isEmpty()) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .weight(1f),
        contentAlignment = Alignment.Center,
      ) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = SurfaceDark,
          border = BorderStroke(1.dp, SurfaceBorder),
          modifier = Modifier.padding(16.dp),
        ) {
          Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Inventory2,
              contentDescription = null,
              tint = EmeraldBright,
              modifier = Modifier.size(36.dp),
            )
            Text(
              text = "No Accounts in Vault Yet",
              color = TextPrimary,
              fontSize = 15.sp,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "Completed Meta & Muse accounts with 2FA TOTP secrets and session cookies are saved here automatically.",
              color = TextSecondary,
              fontSize = 12.5.sp,
            )
          }
        }
      }
    } else {
      LazyColumn(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 12.dp),
      ) {
        items(accounts, key = { it.id }) { acc ->
          VaultAccountCard(
            account = acc,
            onCopy = { label, value ->
              val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
              cm.setPrimaryClip(ClipData.newPlainText(label, value))
              onNotify("Copied $label")
            },
            onInspectCookies = { inspectCookiesFor = acc },
            onDelete = { onDeleteAccount(acc.id) },
          )
        }
      }
    }
  }

  inspectCookiesFor?.let { acc ->
    AlertDialog(
      onDismissRequest = { inspectCookiesFor = null },
      containerColor = SurfaceDark,
      title = {
        Text("Session Cookies (${acc.tabKey})", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
      },
      text = {
        Text(
          text = acc.cookies.ifBlank { "No cookies captured for this entry." },
          color = TextSecondary,
          fontSize = 11.sp,
          fontFamily = FontFamily.Monospace,
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("cookies", acc.cookies))
            onNotify("Copied cookies")
            inspectCookiesFor = null
          }
        ) {
          Text("Copy Cookies", color = EmeraldBright)
        }
      },
      dismissButton = {
        TextButton(onClick = { inspectCookiesFor = null }) {
          Text("Close", color = TextSecondary)
        }
      },
    )
  }

  if (confirmClearDialog) {
    AlertDialog(
      onDismissRequest = { confirmClearDialog = false },
      containerColor = SurfaceDark,
      title = { Text("Clear All Vault Records?", color = TextPrimary) },
      text = { Text("This removes all ${accounts.size} saved accounts permanently.", color = TextSecondary) },
      confirmButton = {
        TextButton(onClick = {
          onClearAll()
          confirmClearDialog = false
        }) {
          Text("Delete All", color = DangerRed)
        }
      },
      dismissButton = {
        TextButton(onClick = { confirmClearDialog = false }) {
          Text("Cancel", color = TextSecondary)
        }
      },
    )
  }
}

@Composable
private fun VaultAccountCard(
  account: VaultAccountEntity,
  onCopy: (String, String) -> Unit,
  onInspectCookies: () -> Unit,
  onDelete: () -> Unit,
) {
  val liveTotp = remember(account.totpSecret) {
    if (account.totpSecret.isNotBlank()) TotpGenerator.generateTotp(account.totpSecret) else null
  }

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = SurfaceDark,
    border = BorderStroke(1.dp, SurfaceBorder),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.weight(1f),
        ) {
          Surface(shape = RoundedCornerShape(6.dp), color = EmeraldContainer) {
            Text(
              text = account.tabKey,
              color = EmeraldBright,
              fontSize = 10.5.sp,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
          }
          Text(
            text = account.email.ifBlank { account.phone },
            color = TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Row {
          IconButton(onClick = onInspectCookies, modifier = Modifier.size(34.dp)) {
            Icon(Icons.Rounded.Cookie, contentDescription = "Cookies", tint = EmeraldBright, modifier = Modifier.size(17.dp))
          }
          IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = DangerRed, modifier = Modifier.size(17.dp))
          }
        }
      }

      Text(
        text = "User: ${account.username} | Pass: ${account.password} | DOB: ${account.dob}",
        color = TextSecondary,
        fontSize = 11.5.sp,
        fontFamily = FontFamily.Monospace,
      )
      Text(
        text = "2FA Phone (${account.countryCode}): ${account.phone.ifBlank { "N/A" }} | ${account.deviceModel} (${account.macAddress})",
        color = TextSecondary,
        fontSize = 11.sp,
        fontFamily = FontFamily.Monospace,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = SurfaceElevated,
          border = BorderStroke(1.dp, SurfaceBorder),
          modifier = Modifier
            .weight(1f)
            .clickable {
              onCopy(
                "Account",
                "${account.email} | ${account.password} | ${account.username} | ${account.phone} | TOTP: ${account.totpSecret}",
              )
            },
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
          ) {
            Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = EmeraldBright, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
            Text("Copy Full Info", color = TextPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
          }
        }

        if (liveTotp != null) {
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = EmeraldContainer,
            border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.45f)),
            modifier = Modifier.clickable { onCopy("TOTP OTP", liveTotp.code) },
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(Icons.Rounded.Key, contentDescription = null, tint = EmeraldBright, modifier = Modifier.size(14.dp))
              Text(
                text = "OTP ${liveTotp.code}",
                color = EmeraldBright,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
              )
            }
          }
        }
      }
    }
  }
}
