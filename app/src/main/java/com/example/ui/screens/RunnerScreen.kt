package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.identity.PhoneAndIdentityGenerator
import com.example.core.webview.TabWebViewController
import com.example.ui.LogEntry
import com.example.ui.TabUiState
import com.example.ui.theme.DangerContainer
import com.example.ui.theme.DangerRed
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LogBg
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TelegramBlue
import com.example.ui.theme.TelegramBlueDark
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber

@Composable
fun RunnerScreen(
  tab1State: TabUiState,
  tab2State: TabUiState,
  activeTabKey: String,
  isSplitMode: Boolean,
  isControlExpanded: Boolean,
  isLogDrawerExpanded: Boolean,
  zoomedTabKey: String?,
  password: String,
  selectedCountry: String,
  enabledExtensionCount: Int,
  logs: List<LogEntry>,
  t1WebController: TabWebViewController,
  t2WebController: TabWebViewController,
  onSelectActiveTab: (String) -> Unit,
  onToggleSplitMode: () -> Unit,
  onToggleControlExpanded: () -> Unit,
  onToggleLogDrawer: () -> Unit,
  onPasswordChange: (String) -> Unit,
  onSelectCountry: (String) -> Unit,
  onStartOrStopTab: (String) -> Unit,
  onToggleRunBoth: () -> Unit,
  onWipeTab: (String) -> Unit,
  onRotateFingerprint: (String) -> Unit,
  onOpenZoom: (String) -> Unit,
  onCloseZoom: () -> Unit,
  onNavigateTabUrl: (String, String) -> Unit,
  onReloadTab: (String) -> Unit,
  onOpenExtensionsTab: () -> Unit,
  onClearLogs: () -> Unit,
) {
  val context = LocalContext.current
  val activeTabState = if (activeTabKey == "T1") tab1State else tab2State
  val anyRunning = tab1State.isRunning || tab2State.isRunning

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(ObsidianBg)
  ) {
    Column(
      modifier = Modifier
        .weight(1f)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      // 1. Official Channel Banner (matching screenshot)
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = SurfaceDark,
        border = BorderStroke(1.dp, TelegramBlueDark),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Box(
            modifier = Modifier
              .size(38.dp)
              .clip(CircleShape)
              .background(TelegramBlue),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.Send,
              contentDescription = "Channel Icon",
              tint = Color.White,
              modifier = Modifier.size(19.dp),
            )
          }

          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "AutoTask Official Channel",
              color = TextPrimary,
              fontSize = 14.sp,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "t.me/rsmarketin",
              color = TelegramBlue,
              fontSize = 12.sp,
              maxLines = 1,
            )
          }

          Surface(
            shape = RoundedCornerShape(10.dp),
            color = TelegramBlue,
            modifier = Modifier
              .heightIn(min = 38.dp)
              .testTag("join_channel_button")
              .clickable {
                runCatching {
                  context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/rsmarketin"))
                  )
                }
              },
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = "Join Channel",
                tint = Color.White,
                modifier = Modifier.size(15.dp),
              )
              Text(
                text = "Join",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        }
      }

      // 2. Tab 1 / Tab 2 Switcher + 2x Run Row
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TabSelectorPill(
          title = "Tab 1",
          tabState = tab1State,
          isSelected = activeTabKey == "T1",
          onClick = { onSelectActiveTab("T1") },
          modifier = Modifier
            .weight(1f)
            .testTag("tab1_selector"),
        )
        TabSelectorPill(
          title = "Tab 2",
          tabState = tab2State,
          isSelected = activeTabKey == "T2",
          onClick = { onSelectActiveTab("T2") },
          modifier = Modifier
            .weight(1f)
            .testTag("tab2_selector"),
        )

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = if (anyRunning) DangerRed else EmeraldPrimary,
          modifier = Modifier
            .heightIn(min = 52.dp)
            .testTag("run_both_button")
            .clickable { onToggleRunBoth() },
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
          ) {
            Icon(
              imageVector = if (anyRunning) Icons.Rounded.Stop else Icons.Rounded.Bolt,
              contentDescription = if (anyRunning) "Stop Both" else "Run Both",
              tint = if (anyRunning) Color.White else ObsidianBg,
              modifier = Modifier.size(17.dp),
            )
            Text(
              text = if (anyRunning) "Stop 2x" else "2x Run",
              color = if (anyRunning) Color.White else ObsidianBg,
              fontSize = 11.5.sp,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }

      // 3. Active Tab Control Panel Card (matching screenshot)
      ActiveTabControlCard(
        tabState = activeTabState,
        isSplitMode = isSplitMode,
        isExpanded = isControlExpanded,
        password = password,
        selectedCountry = selectedCountry,
        enabledExtensionCount = enabledExtensionCount,
        onToggleSplit = onToggleSplitMode,
        onToggleExpand = onToggleControlExpanded,
        onPasswordChange = onPasswordChange,
        onSelectCountry = onSelectCountry,
        onStartOrStop = { onStartOrStopTab(activeTabState.tabKey) },
        onWipe = { onWipeTab(activeTabState.tabKey) },
        onRotateFingerprint = { onRotateFingerprint(activeTabState.tabKey) },
        onOpenExtensions = onOpenExtensionsTab,
      )

      // 4. Isolated Browser WebView Cards (Split T1 & T2, or Focused Tab)
      if (isSplitMode) {
        BrowserWebViewPane(
          tabState = tab1State,
          webController = t1WebController,
          paneHeightDp = 230,
          onRunOrStop = { onStartOrStopTab("T1") },
          onWipe = { onWipeTab("T1") },
          onZoom = { onOpenZoom("T1") },
        )
        BrowserWebViewPane(
          tabState = tab2State,
          webController = t2WebController,
          paneHeightDp = 230,
          onRunOrStop = { onStartOrStopTab("T2") },
          onWipe = { onWipeTab("T2") },
          onZoom = { onOpenZoom("T2") },
        )
      } else {
        val focusedController = if (activeTabKey == "T1") t1WebController else t2WebController
        BrowserWebViewPane(
          tabState = activeTabState,
          webController = focusedController,
          paneHeightDp = 390,
          onRunOrStop = { onStartOrStopTab(activeTabState.tabKey) },
          onWipe = { onWipeTab(activeTabState.tabKey) },
          onZoom = { onOpenZoom(activeTabState.tabKey) },
        )
      }
    }

    // 5. Expandable T1/T2 Log Drawer Bar (matching screenshot bottom log strip)
    LogDrawerSection(
      activeTabKey = activeTabKey,
      logs = logs,
      isExpanded = isLogDrawerExpanded,
      onToggle = onToggleLogDrawer,
      onClear = onClearLogs,
    )
  }

  // Fullscreen Zoom Interactive Browser Modal
  if (zoomedTabKey != null) {
    val zoomedState = if (zoomedTabKey == "T1") tab1State else tab2State
    val zoomedController = if (zoomedTabKey == "T1") t1WebController else t2WebController
    ZoomBrowserModal(
      tabState = zoomedState,
      webController = zoomedController,
      enabledExtensionCount = enabledExtensionCount,
      onDismiss = onCloseZoom,
      onNavigate = { url -> onNavigateTabUrl(zoomedTabKey, url) },
      onReload = { onReloadTab(zoomedTabKey) },
      onRotateFingerprint = { onRotateFingerprint(zoomedTabKey) },
      onOpenExtensions = {
        onCloseZoom()
        onOpenExtensionsTab()
      },
    )
  }
}

@Composable
private fun TabSelectorPill(
  title: String,
  tabState: TabUiState,
  isSelected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = if (isSelected) SurfaceElevated else SurfaceDark,
    border = BorderStroke(
      width = if (isSelected) 1.5.dp else 1.dp,
      color = if (isSelected) EmeraldPrimary.copy(alpha = 0.7f) else SurfaceBorder,
    ),
    modifier = modifier
      .heightIn(min = 52.dp)
      .clickable(onClick = onClick),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        modifier = Modifier.weight(1f),
      ) {
        Box(
          modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(
              when {
                tabState.captchaAlert -> WarningAmber
                tabState.isRunning -> EmeraldPrimary
                else -> TextSecondary
              }
            )
        )
        Column {
          Text(
            text = title,
            color = TextPrimary,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = tabState.step.label,
            color = if (tabState.isRunning) EmeraldBright else TextSecondary,
            fontSize = 10.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      Box(
        modifier = Modifier
          .clip(CircleShape)
          .background(if (isSelected) EmeraldContainer else SurfaceBorder)
          .padding(horizontal = 7.dp, vertical = 2.dp),
      ) {
        Text(
          text = tabState.completedCount.toString(),
          color = if (isSelected) EmeraldBright else TextSecondary,
          fontSize = 11.sp,
          fontWeight = FontWeight.Bold,
        )
      }
    }
  }
}

@Composable
private fun ActiveTabControlCard(
  tabState: TabUiState,
  isSplitMode: Boolean,
  isExpanded: Boolean,
  password: String,
  selectedCountry: String,
  enabledExtensionCount: Int,
  onToggleSplit: () -> Unit,
  onToggleExpand: () -> Unit,
  onPasswordChange: (String) -> Unit,
  onSelectCountry: (String) -> Unit,
  onStartOrStop: () -> Unit,
  onWipe: () -> Unit,
  onRotateFingerprint: () -> Unit,
  onOpenExtensions: () -> Unit,
) {
  var passwordVisible by remember { mutableStateOf(false) }

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = SurfaceDark,
    border = BorderStroke(1.dp, SurfaceBorder),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      // Header row
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = EmeraldContainer,
          border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.45f)),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Fingerprint,
              contentDescription = null,
              tint = EmeraldBright,
              modifier = Modifier.size(13.dp),
            )
            Text(
              text = tabState.tabKey,
              color = EmeraldBright,
              fontSize = 11.5.sp,
              fontWeight = FontWeight.Bold,
            )
          }
        }

        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = tabState.step.label,
            color = TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = tabState.currentUrl,
            color = TextSecondary,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Surface(
          shape = RoundedCornerShape(10.dp),
          color = if (isSplitMode) EmeraldContainer else SurfaceElevated,
          border = BorderStroke(1.dp, if (isSplitMode) EmeraldPrimary else SurfaceBorder),
          modifier = Modifier
            .heightIn(min = 36.dp)
            .testTag("split_mode_toggle")
            .clickable(onClick = onToggleSplit),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.ViewAgenda,
              contentDescription = "Split View",
              tint = if (isSplitMode) EmeraldBright else TextSecondary,
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = "Split",
              color = if (isSplitMode) EmeraldBright else TextSecondary,
              fontSize = 12.sp,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }

        IconButton(
          onClick = onToggleExpand,
          modifier = Modifier.size(36.dp),
        ) {
          Icon(
            imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = "Toggle Controls",
            tint = TextSecondary,
          )
        }
      }

      AnimatedVisibility(visible = isExpanded) {
        Column(
          modifier = Modifier.padding(top = 12.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          // Outlined Emerald Password Input
          OutlinedTextField(
            value = password,
            onValueChange = onPasswordChange,
            label = {
              Text(
                text = "Account Password (min 6 chars)",
                color = EmeraldBright,
                fontSize = 12.sp,
              )
            },
            leadingIcon = {
              Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = "Password",
                tint = EmeraldBright,
              )
            },
            trailingIcon = {
              IconButton(onClick = { passwordVisible = !passwordVisible }) {
                Icon(
                  imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                  contentDescription = "Toggle password visibility",
                  tint = TextSecondary,
                )
              }
            },
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = EmeraldPrimary,
              unfocusedBorderColor = EmeraldPrimary.copy(alpha = 0.65f),
              focusedTextColor = TextPrimary,
              unfocusedTextColor = TextPrimary,
              cursorColor = EmeraldPrimary,
              focusedContainerColor = ObsidianBg,
              unfocusedContainerColor = ObsidianBg,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("account_password_input"),
          )

          // Country Selector Chips Row
          LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 2.dp),
          ) {
            items(PhoneAndIdentityGenerator.supportedCountries) { country ->
              val isSelected = selectedCountry == country.code
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isSelected) EmeraldContainer else SurfaceElevated,
                border = BorderStroke(
                  1.dp,
                  if (isSelected) EmeraldPrimary else SurfaceBorder,
                ),
                modifier = Modifier
                  .heightIn(min = 38.dp)
                  .testTag("country_chip_${country.code}")
                  .clickable { onSelectCountry(country.code) },
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                  if (country.code == "ALL") {
                    Icon(
                      imageVector = Icons.Rounded.Language,
                      contentDescription = null,
                      tint = TelegramBlue,
                      modifier = Modifier.size(15.dp),
                    )
                  }
                  Text(
                    text = country.chipLabel,
                    color = if (isSelected) EmeraldBright else TextPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                  )
                }
              }
            }
          }

          // Compact Fingerprint + MAC + Extension status bar
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = ObsidianBg,
              border = BorderStroke(1.dp, SurfaceBorder),
              modifier = Modifier
                .weight(1f)
                .clickable(onClick = onRotateFingerprint),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Fingerprint,
                  contentDescription = "Rotate Fingerprint",
                  tint = EmeraldBright,
                  modifier = Modifier.size(14.dp),
                )
                Text(
                  text = "${tabState.fingerprint.deviceModel} • ${tabState.fingerprint.macAddress}",
                  color = TextSecondary,
                  fontSize = 10.5.sp,
                  fontFamily = FontFamily.Monospace,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }

            Surface(
              shape = RoundedCornerShape(8.dp),
              color = EmeraldContainer.copy(alpha = 0.65f),
              border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.45f)),
              modifier = Modifier
                .testTag("open_extensions_chip")
                .clickable(onClick = onOpenExtensions),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Extension,
                  contentDescription = "Extensions",
                  tint = EmeraldBright,
                  modifier = Modifier.size(14.dp),
                )
                Text(
                  text = "$enabledExtensionCount Ext",
                  color = EmeraldBright,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }
          }

          // Start Tab + Wipe Action Row
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Button(
              onClick = onStartOrStop,
              shape = RoundedCornerShape(12.dp),
              colors = ButtonDefaults.buttonColors(
                containerColor = if (tabState.isRunning) DangerRed else EmeraldPrimary,
                contentColor = if (tabState.isRunning) Color.White else ObsidianBg,
              ),
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("start_active_tab_button"),
            ) {
              Icon(
                imageVector = if (tabState.isRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(19.dp),
              )
              Spacer(Modifier.width(6.dp))
              Text(
                text = if (tabState.isRunning) "Stop ${tabState.tabKey}" else "Start Tab ${tabState.tabKey.removePrefix("T")}",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
              )
            }

            Surface(
              shape = RoundedCornerShape(12.dp),
              color = SurfaceElevated,
              border = BorderStroke(1.dp, SurfaceBorder),
              modifier = Modifier
                .height(48.dp)
                .testTag("wipe_active_tab_button")
                .clickable(onClick = onWipe),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.CleaningServices,
                  contentDescription = "Wipe Tab",
                  tint = EmeraldBright,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = "Wipe ${tabState.tabKey}",
                  color = TextPrimary,
                  fontSize = 13.sp,
                  fontWeight = FontWeight.Medium,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun BrowserWebViewPane(
  tabState: TabUiState,
  webController: TabWebViewController,
  paneHeightDp: Int,
  onRunOrStop: () -> Unit,
  onWipe: () -> Unit,
  onZoom: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = SurfaceDark,
    border = BorderStroke(
      1.dp,
      when {
        tabState.captchaAlert -> WarningAmber
        tabState.isRunning -> EmeraldPrimary.copy(alpha = 0.65f)
        else -> SurfaceBorder
      },
    ),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column {
      // Pane Header
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .background(SurfaceDark)
          .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Box(
          modifier = Modifier
            .size(7.dp)
            .clip(CircleShape)
            .background(
              when {
                tabState.captchaAlert -> WarningAmber
                tabState.isRunning -> EmeraldPrimary
                else -> TextSecondary
              }
            )
        )
        Text(
          text = "${tabState.tabKey} • ${tabState.step.label}",
          color = TextPrimary,
          fontSize = 12.sp,
          fontWeight = FontWeight.Medium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )

        Box(
          modifier = Modifier
            .clip(CircleShape)
            .background(EmeraldContainer)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        ) {
          Text(
            text = tabState.completedCount.toString(),
            color = EmeraldBright,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
          )
        }

        MiniPillButton(
          label = if (tabState.isRunning) "Stop" else "Run",
          bgColor = if (tabState.isRunning) DangerContainer else EmeraldContainer,
          textColor = if (tabState.isRunning) DangerRed else EmeraldBright,
          onClick = onRunOrStop,
          testTag = "pane_run_${tabState.tabKey}",
        )
        MiniPillButton(
          label = "Wipe",
          bgColor = SurfaceElevated,
          textColor = TextSecondary,
          onClick = onWipe,
          testTag = "pane_wipe_${tabState.tabKey}",
        )
        MiniPillButton(
          label = "Zoom",
          bgColor = SurfaceElevated,
          textColor = TextPrimary,
          onClick = onZoom,
          testTag = "pane_zoom_${tabState.tabKey}",
        )
      }

      // Captcha Alert strip if active
      if (tabState.captchaAlert) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .background(WarningAmber.copy(alpha = 0.16f))
            .clickable(onClick = onZoom)
            .padding(horizontal = 10.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "Human Verification / Captcha active — tap Zoom to solve if needed",
            color = WarningAmber,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
          )
          Text(
            text = "Open Zoom",
            color = TextPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
          )
        }
      }

      // Real WebView Container + Browser Ready Card
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(paneHeightDp.dp)
          .background(ObsidianBg)
          .padding(horizontal = 6.dp, vertical = 6.dp)
          .clip(RoundedCornerShape(10.dp)),
      ) {
        AndroidView(
          factory = { ctx ->
            FrameLayout(ctx).apply {
              layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
              )
              addView(webController.getOrCreateWebView(ctx))
            }
          },
          update = { container ->
            val wv = webController.getOrCreateWebView(container.context)
            if (wv.parent !== container) {
              container.removeAllViews()
              container.addView(wv)
            }
          },
          modifier = Modifier.fillMaxSize(),
        )

        if (tabState.currentUrl == "about:blank") {
          Box(
            modifier = Modifier
              .fillMaxSize()
              .background(ObsidianBg),
            contentAlignment = Alignment.Center,
          ) {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = SurfaceDark,
              border = BorderStroke(1.dp, SurfaceBorder),
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
            ) {
              Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Box(
                    modifier = Modifier
                      .size(9.dp)
                      .clip(CircleShape)
                      .background(EmeraldPrimary),
                  )
                  Text(
                    text = "Browser Ready",
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                  )
                }
                Text(
                  text = "Enter password, select 2FA country, and tap Start to begin Meta AI automation.",
                  color = TextSecondary,
                  fontSize = 12.sp,
                  lineHeight = 17.sp,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun MiniPillButton(
  label: String,
  bgColor: Color,
  textColor: Color,
  onClick: () -> Unit,
  testTag: String,
) {
  Surface(
    shape = RoundedCornerShape(8.dp),
    color = bgColor,
    border = BorderStroke(1.dp, SurfaceBorder),
    modifier = Modifier
      .heightIn(min = 28.dp)
      .testTag(testTag)
      .clickable(onClick = onClick),
  ) {
    Box(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = label,
        color = textColor,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
      )
    }
  }
}

@Composable
private fun LogDrawerSection(
  activeTabKey: String,
  logs: List<LogEntry>,
  isExpanded: Boolean,
  onToggle: () -> Unit,
  onClear: () -> Unit,
) {
  val filtered = remember(logs, activeTabKey) {
    logs.filter { it.tabKey == activeTabKey || it.tabKey == "EXT" }.reversed()
  }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .background(SurfaceDark)
      .border(1.dp, SurfaceBorder),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 42.dp)
        .testTag("log_drawer_toggle")
        .clickable(onClick = onToggle)
        .padding(horizontal = 14.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Terminal,
          contentDescription = "Logs",
          tint = EmeraldBright,
          modifier = Modifier.size(16.dp),
        )
        Text(
          text = "$activeTabKey LOG",
          color = TextSecondary,
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
          fontFamily = FontFamily.Monospace,
        )
        Box(
          modifier = Modifier
            .clip(CircleShape)
            .background(EmeraldContainer)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        ) {
          Text(
            text = filtered.size.toString(),
            color = EmeraldBright,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
          )
        }
      }

      Row(verticalAlignment = Alignment.CenterVertically) {
        if (isExpanded && filtered.isNotEmpty()) {
          IconButton(onClick = onClear, modifier = Modifier.size(32.dp)) {
            Icon(
              imageVector = Icons.Rounded.DeleteSweep,
              contentDescription = "Clear Logs",
              tint = TextSecondary,
              modifier = Modifier.size(17.dp),
            )
          }
        }
        Icon(
          imageVector = if (isExpanded) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
          contentDescription = "Expand Logs",
          tint = TextSecondary,
        )
      }
    }

    AnimatedVisibility(visible = isExpanded) {
      LazyColumn(
        modifier = Modifier
          .fillMaxWidth()
          .height(170.dp)
          .background(LogBg)
          .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        if (filtered.isEmpty()) {
          item {
            Text(
              text = "Waiting for $activeTabKey automation events...",
              color = TextSecondary,
              fontSize = 11.5.sp,
              fontFamily = FontFamily.Monospace,
            )
          }
        } else {
          items(filtered, key = { it.id }) { entry ->
            Text(
              text = "[${entry.timestamp}] ${entry.message}",
              color = if (entry.isError) DangerRed else EmeraldBright.copy(alpha = 0.9f),
              fontSize = 11.sp,
              fontFamily = FontFamily.Monospace,
              lineHeight = 15.sp,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ZoomBrowserModal(
  tabState: TabUiState,
  webController: TabWebViewController,
  enabledExtensionCount: Int,
  onDismiss: () -> Unit,
  onNavigate: (String) -> Unit,
  onReload: () -> Unit,
  onRotateFingerprint: () -> Unit,
  onOpenExtensions: () -> Unit,
) {
  BackHandler { onDismiss() }
  var urlInput by remember(tabState.currentUrl) {
    mutableStateOf(if (tabState.currentUrl == "about:blank") "https://www.meta.ai" else tabState.currentUrl)
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      color = ObsidianBg,
      modifier = Modifier.fillMaxSize(),
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        // Lemur-style Browser Toolbar
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceDark)
            .padding(horizontal = 10.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = EmeraldContainer,
          ) {
            Text(
              text = tabState.tabKey,
              color = EmeraldBright,
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            )
          }

          OutlinedTextField(
            value = urlInput,
            onValueChange = { urlInput = it },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { onNavigate(urlInput) }),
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

          IconButton(onClick = onReload) {
            Icon(Icons.Rounded.Refresh, contentDescription = "Reload", tint = TextPrimary)
          }
          IconButton(onClick = onOpenExtensions) {
            Icon(
              Icons.Rounded.Extension,
              contentDescription = "Extensions ($enabledExtensionCount)",
              tint = EmeraldBright,
            )
          }
          IconButton(onClick = onDismiss) {
            Icon(Icons.Rounded.Close, contentDescription = "Close Zoom", tint = TextPrimary)
          }
        }

        // Fingerprint info ribbon
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceElevated)
            .clickable(onClick = onRotateFingerprint)
            .padding(horizontal = 12.dp, vertical = 5.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "${tabState.fingerprint.deviceModel} | MAC ${tabState.fingerprint.macAddress} | $enabledExtensionCount Ext Active",
            color = TextSecondary,
            fontSize = 10.5.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          Text(
            text = "Rotate",
            color = EmeraldBright,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
          )
        }

        // Fullscreen WebView
        AndroidView(
          factory = { ctx ->
            FrameLayout(ctx).apply {
              layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
              )
              addView(webController.getOrCreateWebView(ctx))
            }
          },
          update = { container ->
            val wv = webController.getOrCreateWebView(container.context)
            if (wv.parent !== container) {
              container.removeAllViews()
              container.addView(wv)
            }
          },
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
        )
      }
    }
  }
}
