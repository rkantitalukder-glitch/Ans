package com.example.core.webview

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.example.core.extensions.ExtensionManager
import com.example.core.fingerprint.DeviceFingerprint
import com.example.core.fingerprint.FingerprintGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.File
import kotlin.coroutines.resume

class TabWebViewController(
  private val context: Context,
  val tabKey: String,
  private val extensionManager: ExtensionManager,
  initialFingerprint: DeviceFingerprint,
  private val onUrlChanged: (String) -> Unit,
  private val onLog: (String) -> Unit,
  private val onCaptchaDetected: (String) -> Unit,
  private val onPhotoAutoSupplied: () -> Unit,
) {
  private val mainHandler = Handler(Looper.getMainLooper())
  private var webView: WebView? = null
  var fingerprint: DeviceFingerprint = initialFingerprint
    private set

  @Volatile
  var isPageLoading: Boolean = false
    private set

  @Volatile
  var currentUrl: String = "about:blank"
    private set

  @Volatile
  var autoSupplyVerificationPhoto: Boolean = true

  @Volatile
  var onManualFilePickerRequested: ((ValueCallback<Array<Uri>>) -> Unit)? = null

  private val verificationPhotoFile: File by lazy {
    val target = File(context.cacheDir, "verification_upload_${tabKey.lowercase()}.jpg")
    if (!target.exists() || target.length() == 0L) {
      runCatching {
        context.assets.open("verification_photo.jpg").use { input ->
          target.outputStream().use { output -> input.copyTo(output) }
        }
      }
    }
    target
  }

  @SuppressLint("SetJavaScriptEnabled")
  fun getOrCreateWebView(activityContext: Context): WebView {
    webView?.let { existing ->
      (existing.parent as? ViewGroup)?.removeView(existing)
      return existing
    }

    val wv = WebView(activityContext).apply {
      layoutParams = ViewGroup.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT,
      )
      setBackgroundColor(android.graphics.Color.parseColor("#0B111B"))

      if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
        runCatching {
          val profileName = "autotask_profile_${tabKey.lowercase()}"
          ProfileStore.getInstance().getOrCreateProfile(profileName)
          WebViewCompat.setProfile(this, profileName)
        }
      }

      settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = true
        javaScriptCanOpenWindowsAutomatically = true
        setSupportMultipleWindows(false)
        loadWithOverviewMode = true
        useWideViewPort = true
        builtInZoomControls = true
        displayZoomControls = false
        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        cacheMode = WebSettings.LOAD_DEFAULT
        userAgentString = fingerprint.userAgent
      }

      addJavascriptInterface(JsBridge(), "AutoTaskBridge")

      webViewClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
          return false
        }

        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
          super.onPageStarted(view, url, favicon)
          isPageLoading = true
          val safeUrl = url ?: "about:blank"
          currentUrl = safeUrl
          onUrlChanged(safeUrl)
          if (view != null && safeUrl != "about:blank") {
            injectFingerprintAndExtensions(view, safeUrl, atDocumentStart = true)
          }
        }

        override fun onPageFinished(view: WebView?, url: String?) {
          super.onPageFinished(view, url)
          isPageLoading = false
          val safeUrl = url ?: "about:blank"
          currentUrl = safeUrl
          onUrlChanged(safeUrl)
          if (view != null && safeUrl != "about:blank") {
            injectFingerprintAndExtensions(view, safeUrl, atDocumentStart = false)
          }
        }
      }

      webChromeClient = object : WebChromeClient() {
        override fun onShowFileChooser(
          webView: WebView?,
          filePathCallback: ValueCallback<Array<Uri>>?,
          fileChooserParams: FileChooserParams?,
        ): Boolean {
          if (filePathCallback == null) return false

          if (autoSupplyVerificationPhoto) {
            val file = verificationPhotoFile
            if (file.exists() && file.length() > 0L) {
              filePathCallback.onReceiveValue(arrayOf(Uri.fromFile(file)))
              onLog("Auto-supplied verification photo (verification_photo.jpg)")
              onPhotoAutoSupplied()
              return true
            }
          }

          val manualHandler = onManualFilePickerRequested
          if (manualHandler != null) {
            manualHandler.invoke(filePathCallback)
            return true
          }

          filePathCallback.onReceiveValue(null)
          return true
        }
      }
    }

    webView = wv
    return wv
  }

  private fun injectFingerprintAndExtensions(view: WebView, url: String, atDocumentStart: Boolean) {
    val stealthScript = FingerprintGenerator.buildStealthInjectionScript(fingerprint)
    val bridgeScript = extensionManager.buildChromePolyfillBridge(tabKey)
    view.evaluateJavascript(stealthScript, null)
    view.evaluateJavascript(bridgeScript, null)

    val extScripts = extensionManager.getScriptsForUrl(url, atDocumentStart)
    extScripts.forEach { (ext, script) ->
      val wrapped = """
        (function() {
          try {
            ${script.code}
          } catch (e) {
            console.warn('[AutoTask Ext: ${ext.name.replace("'", "")}]', e);
          }
        })();
      """.trimIndent()
      view.evaluateJavascript(wrapped, null)
    }
  }

  fun applyFingerprint(newFingerprint: DeviceFingerprint) {
    fingerprint = newFingerprint
    mainHandler.post {
      webView?.let { wv ->
        wv.settings.userAgentString = newFingerprint.userAgent
        if (currentUrl != "about:blank") {
          wv.evaluateJavascript(FingerprintGenerator.buildStealthInjectionScript(newFingerprint), null)
        }
      }
    }
  }

  suspend fun loadUrlAndWait(url: String, settleMs: Long = 1600L) {
    withContext(Dispatchers.Main) {
      val wv = webView ?: getOrCreateWebView(context)
      isPageLoading = true
      currentUrl = url
      onUrlChanged(url)
      wv.loadUrl(url)
    }

    val deadline = System.currentTimeMillis() + 14_000L
    while (System.currentTimeMillis() < deadline) {
      if (!isPageLoading && currentUrl != "about:blank") break
      delay(150)
    }
    if (settleMs > 0) delay(settleMs)
  }

  suspend fun evaluateJs(script: String): String? = withContext(Dispatchers.Main) {
    val wv = webView ?: return@withContext null
    withTimeoutOrNull(5_000L) {
      suspendCancellableCoroutine { cont ->
        wv.evaluateJavascript(script) { rawResult ->
          if (cont.isActive) {
            cont.resume(rawResult)
          }
        }
      }
    }
  }

  suspend fun reloadWithCurrentFingerprint() {
    withContext(Dispatchers.Main) {
      webView?.let { wv ->
        wv.settings.userAgentString = fingerprint.userAgent
        wv.reload()
      }
    }
    delay(1500)
  }

  suspend fun wipeSession(newFingerprint: DeviceFingerprint) {
    fingerprint = newFingerprint
    withContext(Dispatchers.Main) {
      val wv = webView
      if (wv != null) {
        wv.stopLoading()
        wv.clearHistory()
        wv.clearCache(true)
        wv.clearFormData()
        wv.settings.userAgentString = newFingerprint.userAgent
        wv.loadUrl("about:blank")
      }
      runCatching {
        val cm = if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
          runCatching {
            ProfileStore.getInstance().getProfile("autotask_profile_${tabKey.lowercase()}")?.cookieManager
          }.getOrNull() ?: CookieManager.getInstance()
        } else {
          CookieManager.getInstance()
        }
        cm.removeAllCookies(null)
        cm.flush()
      }
      runCatching {
        WebStorage.getInstance().deleteAllData()
      }
      currentUrl = "about:blank"
      onUrlChanged("about:blank")
    }
    delay(300)
  }

  suspend fun collectCookiesSnapshot(): String = withContext(Dispatchers.Main) {
    val cm = if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
      runCatching {
        ProfileStore.getInstance().getProfile("autotask_profile_${tabKey.lowercase()}")?.cookieManager
      }.getOrNull() ?: CookieManager.getInstance()
    } else {
      CookieManager.getInstance()
    }
    val urls = listOf(
      "https://www.meta.ai",
      "https://auth.meta.com",
      "https://accountscenter.meta.com",
      "https://muse.ai",
    )
    urls.mapNotNull { u ->
      val c = cm.getCookie(u)
      if (!c.isNullOrBlank()) "$u -> $c" else null
    }.joinToString("\n")
  }

  fun destroy() {
    mainHandler.post {
      webView?.destroy()
      webView = null
    }
  }

  private inner class JsBridge {
    @JavascriptInterface
    fun onExtensionMessage(tab: String, payloadJson: String): String {
      val obj = runCatching { JSONObject(payloadJson) }.getOrNull()
      val msgType = obj?.optString("type", "") ?: ""
      if (msgType.isNotBlank()) {
        onLog("[$tab Ext] $msgType")
      }
      return JSONObject().apply { put("ok", true) }.toString()
    }

    @JavascriptInterface
    fun notifyCaptchaDetected(tab: String, url: String) {
      onCaptchaDetected(url)
    }

    @JavascriptInterface
    fun log(msg: String) {
      onLog(msg)
    }
  }
}
