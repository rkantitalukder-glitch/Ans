package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.automation.AutomationStep
import com.example.automation.AutomationTabEngine
import com.example.core.crypto.TotpGenerator
import com.example.core.crypto.TotpResult
import com.example.core.extensions.BrowserExtension
import com.example.core.extensions.ExtensionManager
import com.example.core.fingerprint.DeviceFingerprint
import com.example.core.fingerprint.FingerprintGenerator
import com.example.core.network.TempMailClient
import com.example.core.webview.TabWebViewController
import com.example.data.vault.VaultAccountEntity
import com.example.data.vault.VaultDatabase
import com.example.data.vault.VaultRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class BottomNavTab {
  RUNNER,
  VAULT,
  EXTENSIONS,
  KEY_ADMIN,
}

data class LogEntry(
  val id: Long,
  val timestamp: String,
  val tabKey: String,
  val message: String,
  val isError: Boolean = false,
)

data class TabUiState(
  val tabKey: String,
  val step: AutomationStep = AutomationStep.IDLE,
  val isRunning: Boolean = false,
  val currentUrl: String = "about:blank",
  val completedCount: Int = 0,
  val fingerprint: DeviceFingerprint,
  val captchaAlert: Boolean = false,
)

class AutoTaskViewModel(application: Application) : AndroidViewModel(application) {
  private val appContext = application.applicationContext
  private val prefs = appContext.getSharedPreferences("autotask_prefs", Context.MODE_PRIVATE)

  val extensionManager = ExtensionManager(appContext)
  private val tempMailClient = TempMailClient()
  private val vaultDao = VaultDatabase.getInstance(appContext).vaultAccountDao()
  private val vaultRepository = VaultRepository(vaultDao)

  val vaultAccounts: StateFlow<List<VaultAccountEntity>> = vaultRepository.accounts.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = emptyList(),
  )

  val extensions: StateFlow<List<BrowserExtension>> = extensionManager.extensions
  val captchaSolverApiKey: StateFlow<String> = extensionManager.captchaSolverApiKey
  val autoSolveCaptcha: StateFlow<Boolean> = extensionManager.autoSolveCaptcha

  private val _selectedBottomTab = MutableStateFlow(BottomNavTab.RUNNER)
  val selectedBottomTab: StateFlow<BottomNavTab> = _selectedBottomTab.asStateFlow()

  private val _activeTabKey = MutableStateFlow("T1")
  val activeTabKey: StateFlow<String> = _activeTabKey.asStateFlow()

  private val _isSplitMode = MutableStateFlow(true)
  val isSplitMode: StateFlow<Boolean> = _isSplitMode.asStateFlow()

  private val _isControlExpanded = MutableStateFlow(true)
  val isControlExpanded: StateFlow<Boolean> = _isControlExpanded.asStateFlow()

  private val _isLogDrawerExpanded = MutableStateFlow(false)
  val isLogDrawerExpanded: StateFlow<Boolean> = _isLogDrawerExpanded.asStateFlow()

  private val _zoomedTabKey = MutableStateFlow<String?>(null)
  val zoomedTabKey: StateFlow<String?> = _zoomedTabKey.asStateFlow()

  private val _accountPassword = MutableStateFlow(prefs.getString("account_password", "") ?: "")
  val accountPassword: StateFlow<String> = _accountPassword.asStateFlow()

  private val _selectedCountry = MutableStateFlow(prefs.getString("selected_country", "BD") ?: "BD")
  val selectedCountry: StateFlow<String> = _selectedCountry.asStateFlow()

  private val _tab1State = MutableStateFlow(
    TabUiState(
      tabKey = "T1",
      fingerprint = FingerprintGenerator.generateForTab("T1"),
    )
  )
  val tab1State: StateFlow<TabUiState> = _tab1State.asStateFlow()

  private val _tab2State = MutableStateFlow(
    TabUiState(
      tabKey = "T2",
      fingerprint = FingerprintGenerator.generateForTab(
        tabKey = "T2",
        avoidModel = _tab1State.value.fingerprint.deviceModel,
        avoidMac = _tab1State.value.fingerprint.macAddress,
      ),
    )
  )
  val tab2State: StateFlow<TabUiState> = _tab2State.asStateFlow()

  private val _logs = MutableStateFlow<List<LogEntry>>(emptyList())
  val logs: StateFlow<List<LogEntry>> = _logs.asStateFlow()

  private val _toastMessage = MutableStateFlow<String?>(null)
  val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

  // Key Admin live TOTP tool state
  private val _totpInputSecret = MutableStateFlow("")
  val totpInputSecret: StateFlow<String> = _totpInputSecret.asStateFlow()

  private val _totpPreview = MutableStateFlow<TotpResult?>(null)
  val totpPreview: StateFlow<TotpResult?> = _totpPreview.asStateFlow()

  private var logSeq = 0L
  private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

  val t1WebController: TabWebViewController = createWebController("T1") { updater ->
    _tab1State.update(updater)
  }

  val t2WebController: TabWebViewController = createWebController("T2") { updater ->
    _tab2State.update(updater)
  }

  private val t1Engine = createEngine("T1", t1WebController) { updater ->
    _tab1State.update(updater)
  }

  private val t2Engine = createEngine("T2", t2WebController) { updater ->
    _tab2State.update(updater)
  }

  init {
    // Live 1-second TOTP ticker for Key Admin screen
    viewModelScope.launch {
      while (true) {
        val secret = _totpInputSecret.value
        if (secret.isNotBlank()) {
          _totpPreview.value = TotpGenerator.generateTotp(secret)
        } else {
          _totpPreview.value = null
        }
        delay(1000)
      }
    }
  }

  private fun createWebController(
    tabKey: String,
    updateState: ((TabUiState) -> TabUiState) -> Unit,
  ): TabWebViewController {
    val initialFp = if (tabKey == "T1") _tab1State.value.fingerprint else _tab2State.value.fingerprint
    return TabWebViewController(
      context = appContext,
      tabKey = tabKey,
      extensionManager = extensionManager,
      initialFingerprint = initialFp,
      onUrlChanged = { url -> updateState { it.copy(currentUrl = url) } },
      onLog = { msg -> appendLog(tabKey, msg) },
      onCaptchaDetected = { _ -> updateState { it.copy(captchaAlert = true) } },
      onPhotoAutoSupplied = { appendLog(tabKey, "[$tabKey] Verification photo uploaded automatically.") },
    )
  }

  private fun createEngine(
    tabKey: String,
    controller: TabWebViewController,
    updateState: ((TabUiState) -> TabUiState) -> Unit,
  ): AutomationTabEngine {
    return AutomationTabEngine(
      tabKey = tabKey,
      webController = controller,
      tempMailClient = tempMailClient,
      vaultRepository = vaultRepository,
      onStepChanged = { step -> updateState { it.copy(step = step) } },
      onFingerprintChanged = { fp -> updateState { it.copy(fingerprint = fp) } },
      onLog = { msg -> appendLog(tabKey, msg) },
      onCycleCompleted = { updateState { it.copy(completedCount = it.completedCount + 1) } },
      onRunningChanged = { running -> updateState { it.copy(isRunning = running) } },
      onCaptchaAlert = { alert -> updateState { it.copy(captchaAlert = alert) } },
    )
  }

  fun selectBottomTab(tab: BottomNavTab) {
    _selectedBottomTab.value = tab
  }

  fun selectActiveTab(tabKey: String) {
    _activeTabKey.value = tabKey
  }

  fun toggleSplitMode() {
    _isSplitMode.value = !_isSplitMode.value
  }

  fun toggleControlExpanded() {
    _isControlExpanded.value = !_isControlExpanded.value
  }

  fun toggleLogDrawer() {
    _isLogDrawerExpanded.value = !_isLogDrawerExpanded.value
  }

  fun openZoom(tabKey: String) {
    _zoomedTabKey.value = tabKey
  }

  fun closeZoom() {
    _zoomedTabKey.value = null
  }

  fun updatePassword(newPassword: String) {
    _accountPassword.value = newPassword
    prefs.edit().putString("account_password", newPassword).apply()
  }

  fun selectCountry(code: String) {
    _selectedCountry.value = code
    prefs.edit().putString("selected_country", code).apply()
  }

  fun startOrStopTab(tabKey: String) {
    val engine = if (tabKey == "T1") t1Engine else t2Engine
    if (engine.isRunning()) {
      engine.stop()
      return
    }
    val pw = _accountPassword.value.trim()
    if (pw.length < 6) {
      _toastMessage.value = "Enter an account password (min 6 chars)"
      return
    }
    engine.start(viewModelScope, pw, _selectedCountry.value)
  }

  fun toggleRunBoth() {
    val bothRunning = _tab1State.value.isRunning || _tab2State.value.isRunning
    if (bothRunning) {
      t1Engine.stop()
      t2Engine.stop()
      return
    }
    val pw = _accountPassword.value.trim()
    if (pw.length < 6) {
      _toastMessage.value = "Enter an account password (min 6 chars)"
      return
    }
    t1Engine.start(viewModelScope, pw, _selectedCountry.value)
    t2Engine.start(viewModelScope, pw, _selectedCountry.value)
  }

  fun wipeTab(tabKey: String) {
    val engine = if (tabKey == "T1") t1Engine else t2Engine
    if (engine.isRunning()) {
      engine.stop()
    }
    val controller = if (tabKey == "T1") t1WebController else t2WebController
    val otherFp = if (tabKey == "T1") _tab2State.value.fingerprint else _tab1State.value.fingerprint
    val currentFp = controller.fingerprint
    val nextFp = FingerprintGenerator.generateForTab(
      tabKey = tabKey,
      avoidModel = otherFp.deviceModel,
      avoidMac = currentFp.macAddress,
      rotationCount = currentFp.rotationCount + 1,
    )
    viewModelScope.launch {
      controller.wipeSession(nextFp)
      if (tabKey == "T1") {
        _tab1State.update { it.copy(fingerprint = nextFp, currentUrl = "about:blank", step = AutomationStep.IDLE, captchaAlert = false) }
      } else {
        _tab2State.update { it.copy(fingerprint = nextFp, currentUrl = "about:blank", step = AutomationStep.IDLE, captchaAlert = false) }
      }
      appendLog(tabKey, "[$tabKey] Wiped cookies/storage & rotated to ${nextFp.deviceModel} | MAC ${nextFp.macAddress}")
    }
  }

  fun rotateFingerprintOnly(tabKey: String) {
    val controller = if (tabKey == "T1") t1WebController else t2WebController
    val currentFp = controller.fingerprint
    val nextFp = FingerprintGenerator.generateForTab(
      tabKey = tabKey,
      avoidModel = currentFp.deviceModel,
      avoidMac = currentFp.macAddress,
      rotationCount = currentFp.rotationCount + 1,
    )
    controller.applyFingerprint(nextFp)
    if (tabKey == "T1") {
      _tab1State.update { it.copy(fingerprint = nextFp) }
    } else {
      _tab2State.update { it.copy(fingerprint = nextFp) }
    }
    appendLog(tabKey, "[$tabKey] Fingerprint rotated: ${nextFp.deviceModel} | MAC ${nextFp.macAddress}")
  }

  fun navigateTabUrl(tabKey: String, url: String) {
    val normalized = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
    val controller = if (tabKey == "T1") t1WebController else t2WebController
    viewModelScope.launch {
      controller.loadUrlAndWait(normalized, 600)
    }
  }

  fun reloadTab(tabKey: String) {
    val controller = if (tabKey == "T1") t1WebController else t2WebController
    viewModelScope.launch {
      controller.reloadWithCurrentFingerprint()
    }
  }

  fun installExtensionFromUri(uri: Uri) {
    viewModelScope.launch {
      val res = extensionManager.installFromUri(uri)
      res.onSuccess { ext ->
        _toastMessage.value = "Loaded extension: ${ext.name} (Active on T1 & T2)"
        appendLog("EXT", "Installed extension '${ext.name}' v${ext.version} -> Active on T1 & T2")
      }.onFailure { err ->
        _toastMessage.value = err.message ?: "Failed to load extension"
        appendLog("EXT", "Extension load error: ${err.message}", isError = true)
      }
    }
  }

  fun addCustomUserscript(name: String, description: String, code: String, matchPattern: String) {
    extensionManager.addInlineUserscript(name, description, code, matchPattern)
    _toastMessage.value = "Added script '$name' to T1 & T2"
  }

  fun toggleExtension(id: String) = extensionManager.toggleExtension(id)

  fun removeExtension(id: String) = extensionManager.removeExtension(id)

  fun saveCaptchaSolverConfig(apiKey: String, autoSolve: Boolean) {
    extensionManager.setCaptchaSolverConfig(apiKey, autoSolve)
    _toastMessage.value = "Captcha Solver settings saved"
  }

  fun updateTotpInputSecret(secret: String) {
    _totpInputSecret.value = secret
    _totpPreview.value = if (secret.isNotBlank()) TotpGenerator.generateTotp(secret) else null
  }

  fun deleteVaultAccount(id: Long) {
    viewModelScope.launch { vaultRepository.deleteAccount(id) }
  }

  fun clearVault() {
    viewModelScope.launch { vaultRepository.clearAll() }
  }

  suspend fun createExportAccountsFileUri(): Uri? = withContext(Dispatchers.IO) {
    val text = vaultRepository.exportAsText()
    if (text.isBlank()) return@withContext null
    val exportFile = File(appContext.cacheDir, "meta_ai_accounts.txt")
    exportFile.writeText(text)
    FileProvider.getUriForFile(
      appContext,
      "${appContext.packageName}.fileprovider",
      exportFile,
    )
  }

  fun clearLogs() {
    _logs.value = emptyList()
  }

  fun showToast(message: String) {
    _toastMessage.value = message
  }

  fun consumeToast() {
    _toastMessage.value = null
  }

  private fun appendLog(tabKey: String, message: String, isError: Boolean = false) {
    val entry = LogEntry(
      id = ++logSeq,
      timestamp = timeFormat.format(Date()),
      tabKey = tabKey,
      message = message,
      isError = isError || message.contains("error", ignoreCase = true) || message.contains("denied", ignoreCase = true),
    )
    _logs.update { current ->
      (current + entry).takeLast(160)
    }
  }

  override fun onCleared() {
    t1Engine.stop()
    t2Engine.stop()
    t1WebController.destroy()
    t2WebController.destroy()
    super.onCleared()
  }
}
