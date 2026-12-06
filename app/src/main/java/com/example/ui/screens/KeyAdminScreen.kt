package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.crypto.TotpResult
import com.example.ui.TabUiState
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TelegramBlue
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun KeyAdminScreen(
  tab1State: TabUiState,
  tab2State: TabUiState,
  totpInputSecret: String,
  totpPreview: TotpResult?,
  onTotpSecretChange: (String) -> Unit,
  onRotateFingerprint: (String) -> Unit,
  onNotify: (String) -> Unit,
) {
  val context = LocalContext.current

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(ObsidianBg)
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(
      text = "Key Admin & 2FA Authenticator",
      color = TextPrimary,
      fontSize = 19.sp,
      fontWeight = FontWeight.Bold,
    )

    // 1. Live TOTP 2FA Code Generator Card
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = SurfaceDark,
      border = BorderStroke(1.dp, SurfaceBorder),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(Icons.Rounded.Key, contentDescription = null, tint = EmeraldBright, modifier = Modifier.size(19.dp))
          Text("Authenticator 6-Digit OTP Generator", color = TextPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
        }

        OutlinedTextField(
          value = totpInputSecret,
          onValueChange = onTotpSecretChange,
          label = { Text("Paste 2FA Secret Key (Base32 or otpauth://)", fontSize = 12.sp) },
          placeholder = { Text("JBSWY3DPEHPK3PXP", fontFamily = FontFamily.Monospace) },
          singleLine = true,
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = EmeraldPrimary,
            unfocusedBorderColor = SurfaceBorder,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            focusedContainerColor = ObsidianBg,
            unfocusedContainerColor = ObsidianBg,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("totp_secret_input"),
        )

        if (totpPreview != null) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = EmeraldContainer,
            border = BorderStroke(1.dp, EmeraldPrimary),
            modifier = Modifier
              .fillMaxWidth()
              .clickable {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("TOTP", totpPreview.code))
                onNotify("Copied OTP ${totpPreview.code}")
              },
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column {
                Text(
                  text = totpPreview.code.chunked(3).joinToString(" "),
                  color = EmeraldBright,
                  fontSize = 26.sp,
                  fontWeight = FontWeight.ExtraBold,
                  fontFamily = FontFamily.Monospace,
                )
                Text(
                  text = "Refreshes in ${totpPreview.remainingSeconds}s • Tap to copy",
                  color = TextPrimary,
                  fontSize = 11.sp,
                )
              }
              Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy OTP", tint = EmeraldBright)
            }
          }
        }
      }
    }

    // 2. Isolated Device Fingerprint & MAC Inspector (T1 & T2)
    FingerprintAdminCard(
      tabState = tab1State,
      onRotate = { onRotateFingerprint("T1") },
    )
    FingerprintAdminCard(
      tabState = tab2State,
      onRotate = { onRotateFingerprint("T2") },
    )

    // 3. Engine Capabilities Summary
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = SurfaceDark,
      border = BorderStroke(1.dp, SurfaceBorder),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier.padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = TelegramBlue, modifier = Modifier.size(22.dp))
        Column {
          Text("Multi-Profile Anti-Bot Isolation Active", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
          Text(
            text = "T1 & T2 run isolated cookie jars, randomized mobile Chrome User-Agents, WebGL/Canvas spoofing, and auto verification photo injection.",
            color = TextSecondary,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
          )
        }
      }
    }
  }
}

@Composable
private fun FingerprintAdminCard(
  tabState: TabUiState,
  onRotate: () -> Unit,
) {
  val fp = tabState.fingerprint
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = SurfaceDark,
    border = BorderStroke(1.dp, SurfaceBorder),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
          Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = EmeraldBright, modifier = Modifier.size(18.dp))
          Text(
            text = "${tabState.tabKey} Device Identity (Rotations: ${fp.rotationCount})",
            color = TextPrimary,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
          )
        }

        Button(
          onClick = onRotate,
          colors = ButtonDefaults.buttonColors(containerColor = SurfaceElevated, contentColor = EmeraldBright),
          shape = RoundedCornerShape(9.dp),
          modifier = Modifier.height(34.dp),
        ) {
          Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
          Spacer(Modifier.width(4.dp))
          Text("Rotate", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
        }
      }

      Text(
        text = "Device: ${fp.deviceBrand} ${fp.deviceModel} (Android ${fp.androidVersion}, Chrome ${fp.chromeFullVersion})",
        color = TextSecondary,
        fontSize = 11.5.sp,
      )
      Text(
        text = "MAC: ${fp.macAddress} • GPU: ${fp.webglRenderer}",
        color = EmeraldBright,
        fontSize = 11.sp,
        fontFamily = FontFamily.Monospace,
      )
      Text(
        text = "UA: ${fp.userAgent}",
        color = TextSecondary,
        fontSize = 10.5.sp,
        fontFamily = FontFamily.Monospace,
      )
    }
  }
}
