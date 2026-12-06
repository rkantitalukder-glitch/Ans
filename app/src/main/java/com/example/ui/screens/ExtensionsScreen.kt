package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.extensions.BrowserExtension
import com.example.core.extensions.ExtensionManager
import com.example.core.extensions.ExtensionSourceType
import com.example.ui.theme.DangerRed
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
fun ExtensionsScreen(
  extensions: List<BrowserExtension>,
  captchaApiKey: String,
  autoSolveCaptcha: Boolean,
  onInstallFromUri: (android.net.Uri) -> Unit,
  onAddInlineScript: (name: String, description: String, code: String, matchPattern: String) -> Unit,
  onToggleExtension: (String) -> Unit,
  onRemoveExtension: (String) -> Unit,
  onSaveCaptchaConfig: (String, Boolean) -> Unit,
) {
  var showAddScriptDialog by remember { mutableStateOf(false) }
  var apiKeyInput by remember(captchaApiKey) { mutableStateOf(captchaApiKey) }
  var autoSolveToggle by remember(autoSolveCaptcha) { mutableStateOf(autoSolveCaptcha) }

  val filePickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri ->
    if (uri != null) {
      onInstallFromUri(uri)
    }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(ObsidianBg)
      .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Header
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "Lemur Extension Engine",
          color = TextPrimary,
          fontSize = 19.sp,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = "Extensions run synced across both Tab 1 & Tab 2",
          color = TextSecondary,
          fontSize = 12.sp,
        )
      }

      Surface(shape = RoundedCornerShape(10.dp), color = EmeraldContainer) {
        Text(
          text = "${extensions.count { it.enabled }}/${extensions.size} Active",
          color = EmeraldBright,
          fontSize = 11.5.sp,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
      }
    }

    // Load .zip / .crx / .js or Add Script buttons
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Button(
        onClick = {
          filePickerLauncher.launch(
            arrayOf(
              "application/zip",
              "application/x-chrome-extension",
              "application/javascript",
              "text/javascript",
              "*/*",
            )
          )
        },
        colors = ButtonDefaults.buttonColors(
          containerColor = EmeraldPrimary,
          contentColor = ObsidianBg,
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .weight(1f)
          .height(48.dp)
          .testTag("load_extension_file_button"),
      ) {
        Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("Load .zip / .crx / .js", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
      }

      OutlinedButton(
        onClick = { showAddScriptDialog = true },
        border = BorderStroke(1.dp, EmeraldPrimary),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .height(48.dp)
          .testTag("add_custom_script_button"),
      ) {
        Icon(Icons.Rounded.Code, contentDescription = null, tint = EmeraldBright, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(5.dp))
        Text("Add JS", color = EmeraldBright, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
      }
    }

    // Captcha Solver API Key Card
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
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Rounded.Security, contentDescription = null, tint = TelegramBlue, modifier = Modifier.size(18.dp))
            Text("Captcha Solver Bridge (T1 & T2)", color = TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
          }
          Switch(
            checked = autoSolveToggle,
            onCheckedChange = {
              autoSolveToggle = it
              onSaveCaptchaConfig(apiKeyInput, it)
            },
            colors = SwitchDefaults.colors(
              checkedThumbColor = ObsidianBg,
              checkedTrackColor = EmeraldPrimary,
            ),
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          OutlinedTextField(
            value = apiKeyInput,
            onValueChange = { apiKeyInput = it },
            placeholder = { Text("Solver API Key (2Captcha / CapSolver / YesCaptcha)", color = TextSecondary, fontSize = 11.5.sp) },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = EmeraldPrimary,
              unfocusedBorderColor = SurfaceBorder,
              focusedTextColor = TextPrimary,
              unfocusedTextColor = TextPrimary,
              focusedContainerColor = ObsidianBg,
              unfocusedContainerColor = ObsidianBg,
            ),
            modifier = Modifier.weight(1f),
          )
          Button(
            onClick = { onSaveCaptchaConfig(apiKeyInput, autoSolveToggle) },
            colors = ButtonDefaults.buttonColors(containerColor = SurfaceElevated, contentColor = EmeraldBright),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.height(50.dp),
          ) {
            Text("Save", fontWeight = FontWeight.Bold, fontSize = 12.sp)
          }
        }
      }
    }

    // Extension List
    LazyColumn(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(10.dp),
      contentPadding = PaddingValues(bottom = 12.dp),
    ) {
      items(extensions, key = { it.id }) { ext ->
        ExtensionCard(
          ext = ext,
          onToggle = { onToggleExtension(ext.id) },
          onRemove = { onRemoveExtension(ext.id) },
        )
      }
    }
  }

  if (showAddScriptDialog) {
    AddCustomScriptDialog(
      onDismiss = { showAddScriptDialog = false },
      onAdd = { name, desc, code, pattern ->
        onAddInlineScript(name, desc, code, pattern)
        showAddScriptDialog = false
      },
    )
  }
}

@Composable
private fun ExtensionCard(
  ext: BrowserExtension,
  onToggle: () -> Unit,
  onRemove: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = SurfaceDark,
    border = BorderStroke(1.dp, if (ext.enabled) EmeraldPrimary.copy(alpha = 0.5f) else SurfaceBorder),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (ext.enabled) EmeraldContainer else SurfaceElevated,
        modifier = Modifier.size(40.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Extension,
          contentDescription = null,
          tint = if (ext.enabled) EmeraldBright else TextSecondary,
          modifier = Modifier.padding(9.dp),
        )
      }

      Column(modifier = Modifier.weight(1f)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = ext.name,
            color = TextPrimary,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "v${ext.version}",
            color = EmeraldBright,
            fontSize = 10.5.sp,
            fontFamily = FontFamily.Monospace,
          )
        }
        Text(
          text = ext.description,
          color = TextSecondary,
          fontSize = 11.5.sp,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "${ext.scripts.size} script(s) • Active on T1 & T2",
          color = TelegramBlue,
          fontSize = 10.5.sp,
          fontWeight = FontWeight.Medium,
        )
      }

      Switch(
        checked = ext.enabled,
        onCheckedChange = { onToggle() },
        colors = SwitchDefaults.colors(
          checkedThumbColor = ObsidianBg,
          checkedTrackColor = EmeraldPrimary,
        ),
      )

      if (ext.sourceType != ExtensionSourceType.BUILT_IN && ext.id != ExtensionManager.BUILTIN_CAPTCHA_EXT_ID) {
        IconButton(onClick = onRemove, modifier = Modifier.size(34.dp)) {
          Icon(Icons.Rounded.Delete, contentDescription = "Remove Extension", tint = DangerRed, modifier = Modifier.size(18.dp))
        }
      }
    }
  }
}

@Composable
private fun AddCustomScriptDialog(
  onDismiss: () -> Unit,
  onAdd: (name: String, description: String, code: String, matchPattern: String) -> Unit,
) {
  var name by remember { mutableStateOf("") }
  var matchPattern by remember { mutableStateOf("<all_urls>") }
  var code by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = SurfaceDark,
    title = {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Rounded.Add, contentDescription = null, tint = EmeraldBright)
        Text("Add Userscript / Extension JS", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Extension Name", fontSize = 12.sp) },
          placeholder = { Text("e.g. Custom Captcha Solver") },
          singleLine = true,
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = EmeraldPrimary,
            unfocusedBorderColor = SurfaceBorder,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
          ),
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = matchPattern,
          onValueChange = { matchPattern = it },
          label = { Text("URL Match Pattern", fontSize = 12.sp) },
          singleLine = true,
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = EmeraldPrimary,
            unfocusedBorderColor = SurfaceBorder,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
          ),
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = code,
          onValueChange = { code = it },
          label = { Text("JavaScript Code", fontSize = 12.sp) },
          placeholder = { Text("// Runs automatically on T1 and T2") },
          minLines = 4,
          maxLines = 7,
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = EmeraldPrimary,
            unfocusedBorderColor = SurfaceBorder,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
          ),
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      TextButton(
        onClick = {
          if (code.isNotBlank()) {
            onAdd(name.ifBlank { "Custom JS Extension" }, "Injected on T1 & T2", code, matchPattern)
          }
        }
      ) {
        Text("Install to T1 & T2", color = EmeraldBright, fontWeight = FontWeight.Bold)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel", color = TextSecondary)
      }
    },
  )
}
