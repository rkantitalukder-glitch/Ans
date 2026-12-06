package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.AutoTaskViewModel
import com.example.ui.BottomNavTab
import com.example.ui.screens.ExtensionsScreen
import com.example.ui.screens.KeyAdminScreen
import com.example.ui.screens.RunnerScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.theme.AutoTaskTheme
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
    )
    setContent {
      AutoTaskTheme {
        AutoTaskAppRoot()
      }
    }
  }
}

@Composable
fun AutoTaskAppRoot(viewModel: AutoTaskViewModel = viewModel()) {
  val selectedBottomTab by viewModel.selectedBottomTab.collectAsStateWithLifecycle()
  val activeTabKey by viewModel.activeTabKey.collectAsStateWithLifecycle()
  val isSplitMode by viewModel.isSplitMode.collectAsStateWithLifecycle()
  val isControlExpanded by viewModel.isControlExpanded.collectAsStateWithLifecycle()
  val isLogDrawerExpanded by viewModel.isLogDrawerExpanded.collectAsStateWithLifecycle()
  val zoomedTabKey by viewModel.zoomedTabKey.collectAsStateWithLifecycle()
  val password by viewModel.accountPassword.collectAsStateWithLifecycle()
  val selectedCountry by viewModel.selectedCountry.collectAsStateWithLifecycle()
  val tab1State by viewModel.tab1State.collectAsStateWithLifecycle()
  val tab2State by viewModel.tab2State.collectAsStateWithLifecycle()
  val logs by viewModel.logs.collectAsStateWithLifecycle()
  val vaultAccounts by viewModel.vaultAccounts.collectAsStateWithLifecycle()
  val extensions by viewModel.extensions.collectAsStateWithLifecycle()
  val captchaApiKey by viewModel.captchaSolverApiKey.collectAsStateWithLifecycle()
  val autoSolveCaptcha by viewModel.autoSolveCaptcha.collectAsStateWithLifecycle()
  val totpSecret by viewModel.totpInputSecret.collectAsStateWithLifecycle()
  val totpPreview by viewModel.totpPreview.collectAsStateWithLifecycle()
  val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(toastMessage) {
    val msg = toastMessage
    if (!msg.isNullOrBlank()) {
      snackbarHostState.showSnackbar(msg)
      viewModel.consumeToast()
    }
  }

  if (selectedBottomTab != BottomNavTab.RUNNER && zoomedTabKey == null) {
    BackHandler {
      viewModel.selectBottomTab(BottomNavTab.RUNNER)
    }
  }

  Scaffold(
    containerColor = ObsidianBg,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    bottomBar = {
      AutoTaskBottomBar(
        selectedTab = selectedBottomTab,
        vaultCount = vaultAccounts.size,
        onSelectTab = viewModel::selectBottomTab,
      )
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(ObsidianBg)
        .windowInsetsPadding(WindowInsets.statusBars)
        .padding(innerPadding)
    ) {
      when (selectedBottomTab) {
        BottomNavTab.RUNNER -> {
          RunnerScreen(
            tab1State = tab1State,
            tab2State = tab2State,
            activeTabKey = activeTabKey,
            isSplitMode = isSplitMode,
            isControlExpanded = isControlExpanded,
            isLogDrawerExpanded = isLogDrawerExpanded,
            zoomedTabKey = zoomedTabKey,
            password = password,
            selectedCountry = selectedCountry,
            enabledExtensionCount = extensions.count { it.enabled },
            logs = logs,
            t1WebController = viewModel.t1WebController,
            t2WebController = viewModel.t2WebController,
            onSelectActiveTab = viewModel::selectActiveTab,
            onToggleSplitMode = viewModel::toggleSplitMode,
            onToggleControlExpanded = viewModel::toggleControlExpanded,
            onToggleLogDrawer = viewModel::toggleLogDrawer,
            onPasswordChange = viewModel::updatePassword,
            onSelectCountry = viewModel::selectCountry,
            onStartOrStopTab = viewModel::startOrStopTab,
            onToggleRunBoth = viewModel::toggleRunBoth,
            onWipeTab = viewModel::wipeTab,
            onRotateFingerprint = viewModel::rotateFingerprintOnly,
            onOpenZoom = viewModel::openZoom,
            onCloseZoom = viewModel::closeZoom,
            onNavigateTabUrl = viewModel::navigateTabUrl,
            onReloadTab = viewModel::reloadTab,
            onOpenExtensionsTab = { viewModel.selectBottomTab(BottomNavTab.EXTENSIONS) },
            onClearLogs = viewModel::clearLogs,
          )
        }

        BottomNavTab.VAULT -> {
          VaultScreen(
            accounts = vaultAccounts,
            onDeleteAccount = viewModel::deleteVaultAccount,
            onClearAll = viewModel::clearVault,
            onExportAccountsUri = viewModel::createExportAccountsFileUri,
            onNotify = viewModel::showToast,
          )
        }

        BottomNavTab.EXTENSIONS -> {
          ExtensionsScreen(
            extensions = extensions,
            captchaApiKey = captchaApiKey,
            autoSolveCaptcha = autoSolveCaptcha,
            onInstallFromUri = viewModel::installExtensionFromUri,
            onAddInlineScript = viewModel::addCustomUserscript,
            onToggleExtension = viewModel::toggleExtension,
            onRemoveExtension = viewModel::removeExtension,
            onSaveCaptchaConfig = viewModel::saveCaptchaSolverConfig,
          )
        }

        BottomNavTab.KEY_ADMIN -> {
          KeyAdminScreen(
            tab1State = tab1State,
            tab2State = tab2State,
            totpInputSecret = totpSecret,
            totpPreview = totpPreview,
            onTotpSecretChange = viewModel::updateTotpInputSecret,
            onRotateFingerprint = viewModel::rotateFingerprintOnly,
            onNotify = viewModel::showToast,
          )
        }
      }
    }
  }
}

@Composable
private fun AutoTaskBottomBar(
  selectedTab: BottomNavTab,
  vaultCount: Int,
  onSelectTab: (BottomNavTab) -> Unit,
) {
  Surface(
    color = SurfaceDark,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column {
      HorizontalDivider(thickness = 1.dp, color = SurfaceBorder)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .windowInsetsPadding(WindowInsets.navigationBars)
          .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        BottomBarItem(
          label = "Runner",
          selectedIcon = Icons.Rounded.PlayCircle,
          unselectedIcon = Icons.Outlined.PlayCircle,
          selected = selectedTab == BottomNavTab.RUNNER,
          onClick = { onSelectTab(BottomNavTab.RUNNER) },
          testTag = "nav_runner",
          modifier = Modifier.weight(1f),
        )
        BottomBarItem(
          label = if (vaultCount > 0) "Vault ($vaultCount)" else "Vault",
          selectedIcon = Icons.Rounded.Inventory2,
          unselectedIcon = Icons.Outlined.Inventory2,
          selected = selectedTab == BottomNavTab.VAULT,
          onClick = { onSelectTab(BottomNavTab.VAULT) },
          testTag = "nav_vault",
          modifier = Modifier.weight(1f),
        )
        BottomBarItem(
          label = "Extensions",
          selectedIcon = Icons.Rounded.Extension,
          unselectedIcon = Icons.Outlined.Extension,
          selected = selectedTab == BottomNavTab.EXTENSIONS,
          onClick = { onSelectTab(BottomNavTab.EXTENSIONS) },
          testTag = "nav_extensions",
          modifier = Modifier.weight(1f),
        )
        BottomBarItem(
          label = "Key Admin",
          selectedIcon = Icons.Rounded.AdminPanelSettings,
          unselectedIcon = Icons.Outlined.AdminPanelSettings,
          selected = selectedTab == BottomNavTab.KEY_ADMIN,
          onClick = { onSelectTab(BottomNavTab.KEY_ADMIN) },
          testTag = "nav_key_admin",
          modifier = Modifier.weight(1f),
        )
      }
    }
  }
}

@Composable
private fun BottomBarItem(
  label: String,
  selectedIcon: ImageVector,
  unselectedIcon: ImageVector,
  selected: Boolean,
  onClick: () -> Unit,
  testTag: String,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .heightIn(min = 52.dp)
      .clip(RoundedCornerShape(12.dp))
      .testTag(testTag)
      .clickable(onClick = onClick)
      .padding(vertical = 4.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(3.dp),
  ) {
    Box(
      modifier = Modifier
        .clip(RoundedCornerShape(16.dp))
        .background(if (selected) EmeraldContainer else androidx.compose.ui.graphics.Color.Transparent)
        .padding(horizontal = 16.dp, vertical = 4.dp),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = if (selected) selectedIcon else unselectedIcon,
        contentDescription = label,
        tint = if (selected) EmeraldPrimary else TextSecondary,
        modifier = Modifier.size(21.dp),
      )
    }
    Text(
      text = label,
      color = if (selected) EmeraldBright else TextSecondary,
      fontSize = 11.sp,
      fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
      maxLines = 1,
    )
  }
}
