package com.example.core.extensions

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import java.util.zip.ZipInputStream

class ExtensionManager(private val context: Context) {

  private val prefs = context.getSharedPreferences("autotask_extensions", Context.MODE_PRIVATE)
  private val extensionsRoot = File(context.filesDir, "extensions").apply { mkdirs() }

  private val _extensions = MutableStateFlow<List<BrowserExtension>>(emptyList())
  val extensions: StateFlow<List<BrowserExtension>> = _extensions.asStateFlow()

  private val _captchaSolverApiKey = MutableStateFlow(prefs.getString("captcha_solver_api_key", "") ?: "")
  val captchaSolverApiKey: StateFlow<String> = _captchaSolverApiKey.asStateFlow()

  private val _autoSolveCaptcha = MutableStateFlow(prefs.getBoolean("auto_solve_captcha", true))
  val autoSolveCaptcha: StateFlow<Boolean> = _autoSolveCaptcha.asStateFlow()

  init {
    loadSavedExtensions()
  }

  fun setCaptchaSolverConfig(apiKey: String, autoSolve: Boolean) {
    val clean = apiKey.trim()
    prefs.edit()
      .putString("captcha_solver_api_key", clean)
      .putBoolean("auto_solve_captcha", autoSolve)
      .apply()
    _captchaSolverApiKey.value = clean
    _autoSolveCaptcha.value = autoSolve
  }

  private fun loadSavedExtensions() {
    val raw = prefs.getString("installed_extensions_json", null)
    val loaded = mutableListOf<BrowserExtension>()

    if (!raw.isNullOrBlank()) {
      runCatching {
        val arr = JSONArray(raw)
        for (i in 0 until arr.length()) {
          val obj = arr.getJSONObject(i)
          val id = obj.getString("id")
          val scriptsArr = obj.optJSONArray("scripts") ?: JSONArray()
          val scripts = mutableListOf<ExtensionScriptEntry>()
          for (j in 0 until scriptsArr.length()) {
            val sObj = scriptsArr.getJSONObject(j)
            val fileName = sObj.getString("fileName")
            val scriptFile = File(File(extensionsRoot, id), fileName)
            val code = if (scriptFile.exists()) scriptFile.readText() else sObj.optString("inlineCode", "")
            val matchesArr = sObj.optJSONArray("matches") ?: JSONArray().put("<all_urls>")
            val matches = List(matchesArr.length()) { idx -> matchesArr.optString(idx, "<all_urls>") }
            if (code.isNotBlank()) {
              scripts.add(
                ExtensionScriptEntry(
                  fileName = fileName,
                  code = code,
                  runAtDocumentStart = sObj.optBoolean("runAtDocumentStart", false),
                  matchPatterns = matches,
                )
              )
            }
          }
          loaded.add(
            BrowserExtension(
              id = id,
              name = obj.getString("name"),
              version = obj.optString("version", "1.0.0"),
              description = obj.optString("description", ""),
              enabled = obj.optBoolean("enabled", true),
              sourceType = runCatching {
                ExtensionSourceType.valueOf(obj.optString("sourceType", "ZIP_OR_CRX"))
              }.getOrDefault(ExtensionSourceType.ZIP_OR_CRX),
              scripts = scripts,
              installedAt = obj.optLong("installedAt", System.currentTimeMillis()),
            )
          )
        }
      }
    }

    if (loaded.none { it.id == BUILTIN_CAPTCHA_EXT_ID }) {
      loaded.add(0, createBuiltInCaptchaSolverExtension())
    }

    _extensions.value = loaded
    persistExtensions(loaded)
  }

  private fun persistExtensions(list: List<BrowserExtension>) {
    val arr = JSONArray()
    list.forEach { ext ->
      val extDir = File(extensionsRoot, ext.id).apply { mkdirs() }
      val scriptsArr = JSONArray()
      ext.scripts.forEach { script ->
        File(extDir, script.fileName).writeText(script.code)
        scriptsArr.put(
          JSONObject().apply {
            put("fileName", script.fileName)
            put("runAtDocumentStart", script.runAtDocumentStart)
            put("matches", JSONArray(script.matchPatterns))
          }
        )
      }
      arr.put(
        JSONObject().apply {
          put("id", ext.id)
          put("name", ext.name)
          put("version", ext.version)
          put("description", ext.description)
          put("enabled", ext.enabled)
          put("sourceType", ext.sourceType.name)
          put("installedAt", ext.installedAt)
          put("scripts", scriptsArr)
        }
      )
    }
    prefs.edit().putString("installed_extensions_json", arr.toString()).apply()
  }

  fun toggleExtension(id: String) {
    val updated = _extensions.value.map {
      if (it.id == id) it.copy(enabled = !it.enabled) else it
    }
    _extensions.value = updated
    persistExtensions(updated)
  }

  fun removeExtension(id: String) {
    if (id == BUILTIN_CAPTCHA_EXT_ID) return
    File(extensionsRoot, id).deleteRecursively()
    val updated = _extensions.value.filterNot { it.id == id }
    _extensions.value = updated
    persistExtensions(updated)
  }

  fun addInlineUserscript(name: String, description: String, code: String, matchPattern: String = "<all_urls>") {
    val id = "js_" + UUID.randomUUID().toString().take(8)
    val ext = BrowserExtension(
      id = id,
      name = name.ifBlank { "Custom Script" },
      version = "1.0.0",
      description = description.ifBlank { "User-added JavaScript extension" },
      enabled = true,
      sourceType = ExtensionSourceType.USERSCRIPT_JS,
      scripts = listOf(
        ExtensionScriptEntry(
          fileName = "content.js",
          code = code,
          runAtDocumentStart = false,
          matchPatterns = listOf(matchPattern.ifBlank { "<all_urls>" }),
        )
      ),
    )
    val updated = _extensions.value + ext
    _extensions.value = updated
    persistExtensions(updated)
  }

  suspend fun installFromUri(uri: Uri): Result<BrowserExtension> = withContext(Dispatchers.IO) {
    runCatching {
      val displayName = resolveDisplayName(uri) ?: "extension_${System.currentTimeMillis()}"
      val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        ?: throw IllegalStateException("Cannot read selected extension file")

      val extId = "ext_" + UUID.randomUUID().toString().take(8)

      if (displayName.endsWith(".js", ignoreCase = true) || isPlainTextScript(bytes)) {
        val code = bytes.toString(Charsets.UTF_8)
        val cleanName = displayName.substringBeforeLast('.').ifBlank { "Custom JS Extension" }
        val ext = BrowserExtension(
          id = extId,
          name = cleanName,
          version = "1.0.0",
          description = "Loaded .js browser extension script (Active on T1 & T2)",
          enabled = true,
          sourceType = ExtensionSourceType.USERSCRIPT_JS,
          scripts = listOf(
            ExtensionScriptEntry(
              fileName = "script.js",
              code = code,
              runAtDocumentStart = false,
              matchPatterns = listOf("<all_urls>"),
            )
          ),
        )
        val updated = _extensions.value + ext
        _extensions.value = updated
        persistExtensions(updated)
        return@runCatching ext
      }

      val zipBytes = stripCrxHeaderIfNeeded(bytes)
      val fileMap = mutableMapOf<String, ByteArray>()
      ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
        var entry = zis.nextEntry
        while (entry != null) {
          if (!entry.isDirectory) {
            val normalizedName = entry.name.replace("\\", "/").removePrefix("./")
            if (!normalizedName.contains("..")) {
              fileMap[normalizedName] = zis.readBytes()
            }
          }
          zis.closeEntry()
          entry = zis.nextEntry
        }
      }

      val manifestEntry = fileMap.entries.firstOrNull {
        it.key.equals("manifest.json", ignoreCase = true) ||
          it.key.endsWith("/manifest.json", ignoreCase = true)
      }

      if (manifestEntry == null) {
        // Fallback: bundle any .js files found inside archive
        val jsFiles = fileMap.filterKeys { it.endsWith(".js", ignoreCase = true) }
        if (jsFiles.isEmpty()) {
          throw IllegalArgumentException("Invalid .zip/.crx: missing manifest.json or .js content scripts")
        }
        val scripts = jsFiles.entries.mapIndexed { idx, (path, data) ->
          ExtensionScriptEntry(
            fileName = "bundle_${idx}_${path.substringAfterLast('/')}",
            code = data.toString(Charsets.UTF_8),
            runAtDocumentStart = false,
            matchPatterns = listOf("<all_urls>"),
          )
        }
        val ext = BrowserExtension(
          id = extId,
          name = displayName.substringBeforeLast('.'),
          version = "1.0.0",
          description = "Unpacked JS bundle (${scripts.size} scripts)",
          enabled = true,
          sourceType = ExtensionSourceType.ZIP_OR_CRX,
          scripts = scripts,
        )
        val updated = _extensions.value + ext
        _extensions.value = updated
        persistExtensions(updated)
        return@runCatching ext
      }

      val rootPrefix = manifestEntry.key.substringBeforeLast("manifest.json", "")
      val manifestJson = JSONObject(manifestEntry.value.toString(Charsets.UTF_8))
      val name = manifestJson.optString("name", displayName.substringBeforeLast('.'))
        .takeUnless { it.startsWith("__MSG_") } ?: displayName.substringBeforeLast('.')
      val version = manifestJson.optString("version", "1.0.0")
      val description = manifestJson.optString("description", "Chrome/Lemur MV3 Extension")
        .takeUnless { it.startsWith("__MSG_") } ?: "Chrome/Lemur Extension"

      val scripts = mutableListOf<ExtensionScriptEntry>()
      val csArr = manifestJson.optJSONArray("content_scripts")
      if (csArr != null) {
        for (i in 0 until csArr.length()) {
          val csObj = csArr.getJSONObject(i)
          val runAtStart = csObj.optString("run_at", "document_idle") == "document_start"
          val matchesArr = csObj.optJSONArray("matches") ?: JSONArray().put("<all_urls>")
          val matches = List(matchesArr.length()) { idx -> matchesArr.optString(idx, "<all_urls>") }
          val jsArr = csObj.optJSONArray("js") ?: continue
          for (j in 0 until jsArr.length()) {
            val relPath = jsArr.optString(j).removePrefix("/")
            val lookupKey = rootPrefix + relPath
            val jsBytes = fileMap[lookupKey] ?: fileMap[relPath]
            if (jsBytes != null) {
              scripts.add(
                ExtensionScriptEntry(
                  fileName = "cs_${i}_${j}_${relPath.substringAfterLast('/')}",
                  code = jsBytes.toString(Charsets.UTF_8),
                  runAtDocumentStart = runAtStart,
                  matchPatterns = matches,
                )
              )
            }
          }
        }
      }

      // If extension has no content_scripts (e.g., popup/background-only or single helper js), collect root js files
      if (scripts.isEmpty()) {
        fileMap.entries
          .filter { it.key.endsWith(".js", ignoreCase = true) }
          .take(8)
          .forEachIndexed { idx, (path, data) ->
            scripts.add(
              ExtensionScriptEntry(
                fileName = "ext_${idx}_${path.substringAfterLast('/')}",
                code = data.toString(Charsets.UTF_8),
                runAtDocumentStart = false,
                matchPatterns = listOf("<all_urls>"),
              )
            )
          }
      }

      val ext = BrowserExtension(
        id = extId,
        name = name,
        version = version,
        description = description,
        enabled = true,
        sourceType = ExtensionSourceType.ZIP_OR_CRX,
        scripts = scripts,
      )
      val updated = _extensions.value + ext
      _extensions.value = updated
      persistExtensions(updated)
      ext
    }
  }

  private fun stripCrxHeaderIfNeeded(bytes: ByteArray): ByteArray {
    // Check "Cr24" magic bytes
    if (bytes.size >= 16 &&
      bytes[0] == 'C'.code.toByte() &&
      bytes[1] == 'r'.code.toByte() &&
      bytes[2] == '2'.code.toByte() &&
      bytes[3] == '4'.code.toByte()
    ) {
      val version = ByteBuffer.wrap(bytes, 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
      if (version == 2 && bytes.size >= 16) {
        val pubLen = ByteBuffer.wrap(bytes, 8, 4).order(ByteOrder.LITTLE_ENDIAN).int
        val sigLen = ByteBuffer.wrap(bytes, 12, 4).order(ByteOrder.LITTLE_ENDIAN).int
        val offset = 16 + pubLen + sigLen
        if (offset in 16 until bytes.size) {
          return bytes.copyOfRange(offset, bytes.size)
        }
      } else if (version == 3 && bytes.size >= 12) {
        val headerSize = ByteBuffer.wrap(bytes, 8, 4).order(ByteOrder.LITTLE_ENDIAN).int
        val offset = 12 + headerSize
        if (offset in 12 until bytes.size) {
          return bytes.copyOfRange(offset, bytes.size)
        }
      }
    }
    return bytes
  }

  private fun isPlainTextScript(bytes: ByteArray): Boolean {
    if (bytes.size < 4) return false
    // PK zip header check
    return !(bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()) &&
      !(bytes[0] == 'C'.code.toByte() && bytes[1] == 'r'.code.toByte())
  }

  private fun resolveDisplayName(uri: Uri): String? {
    return context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
      val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
      if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
    }
  }

  fun buildChromePolyfillBridge(tabKey: String): String {
    val apiKeyEscaped = _captchaSolverApiKey.value.replace("'", "\\'")
    val autoSolve = _autoSolveCaptcha.value
    return """
      (function() {
        if (!window.chrome) window.chrome = {};
        if (!window.chrome.runtime) {
          window.chrome.runtime = {
            id: 'autotask-lemur-bridge-$tabKey',
            getURL: function(path) { return 'https://extension.local/' + (path || ''); },
            sendMessage: function(msg, cb) {
              try {
                if (window.AutoTaskBridge && typeof window.AutoTaskBridge.onExtensionMessage === 'function') {
                  var res = window.AutoTaskBridge.onExtensionMessage('$tabKey', JSON.stringify(msg || {}));
                  if (typeof cb === 'function') {
                    try { cb(JSON.parse(res || '{}')); } catch (e) { cb({}); }
                  }
                }
              } catch (e) {}
            },
            onMessage: {
              _listeners: [],
              addListener: function(fn) { if (typeof fn === 'function') this._listeners.push(fn); }
            }
          };
        }
        if (!window.chrome.storage) {
          var prefix = '__autotask_ext_store_' + '$tabKey' + '_';
          window.chrome.storage = {
            local: {
              get: function(keys, cb) {
                var out = {};
                try {
                  var keyList = Array.isArray(keys) ? keys : (typeof keys === 'string' ? [keys] : Object.keys(keys || {}));
                  keyList.forEach(function(k) {
                    var raw = localStorage.getItem(prefix + k);
                    if (raw !== null) {
                      try { out[k] = JSON.parse(raw); } catch (e) { out[k] = raw; }
                    }
                  });
                } catch (e) {}
                if (typeof cb === 'function') cb(out);
                return Promise.resolve(out);
              },
              set: function(obj, cb) {
                try {
                  Object.keys(obj || {}).forEach(function(k) {
                    localStorage.setItem(prefix + k, JSON.stringify(obj[k]));
                  });
                } catch (e) {}
                if (typeof cb === 'function') cb();
                return Promise.resolve();
              }
            }
          };
        }
        window.__AUTOTASK_CAPTCHA_CONFIG__ = {
          apiKey: '$apiKeyEscaped',
          autoSolve: $autoSolve,
          tabKey: '$tabKey'
        };
      })();
    """.trimIndent()
  }

  fun getScriptsForUrl(url: String, atDocumentStart: Boolean): List<Pair<BrowserExtension, ExtensionScriptEntry>> {
    val result = mutableListOf<Pair<BrowserExtension, ExtensionScriptEntry>>()
    for (ext in _extensions.value) {
      if (!ext.enabled) continue
      for (script in ext.scripts) {
        if (script.runAtDocumentStart == atDocumentStart && matchesAnyPattern(url, script.matchPatterns)) {
          result.add(ext to script)
        }
      }
    }
    return result
  }

  private fun matchesAnyPattern(url: String, patterns: List<String>): Boolean {
    if (patterns.isEmpty()) return true
    val lowerUrl = url.lowercase()
    return patterns.any { pat ->
      val p = pat.trim().lowercase()
      if (p == "<all_urls>" || p == "*" || p == "*://*/*") {
        true
      } else {
        val regexStr = p
          .replace(".", "\\.")
          .replace("*", ".*")
        runCatching { Regex(regexStr).containsMatchIn(lowerUrl) }.getOrDefault(false)
      }
    }
  }

  private fun createBuiltInCaptchaSolverExtension(): BrowserExtension {
    val solverJs = """
      (function() {
        if (window.__autoTaskCaptchaHelperActive) return;
        window.__autoTaskCaptchaHelperActive = true;

        function tryAutoClickCheckbox() {
          try {
            var boxes = document.querySelectorAll(
              'input[type="checkbox"], [role="checkbox"], .recaptcha-checkbox-border, #recaptcha-anchor, [aria-label*="human" i], [aria-label*="robot" i]'
            );
            boxes.forEach(function(el) {
              var rect = el.getBoundingClientRect();
              if (rect.width > 0 && rect.height > 0 && !el.checked && el.getAttribute('aria-checked') !== 'true') {
                var txt = (el.innerText || el.getAttribute('aria-label') || '').toLowerCase();
                if (txt.includes('robot') || txt.includes('human') || el.id === 'recaptcha-anchor' || el.className.includes('recaptcha')) {
                  el.click();
                }
              }
            });
          } catch (e) {}
        }

        function detectCaptchaPresence() {
          try {
            var body = ((document.body && document.body.innerText) || '').toLowerCase();
            var hasIframe = !!document.querySelector(
              'iframe[src*="recaptcha" i], iframe[src*="arkose" i], iframe[src*="funcaptcha" i], iframe[src*="hcaptcha" i], iframe[src*="turnstile" i], iframe[title*="captcha" i]'
            );
            var hasText = body.includes('human verification') ||
              body.includes('security check') ||
              body.includes('confirm you\'re human') ||
              body.includes('i\'m not a robot') ||
              body.includes('captcha');
            if ((hasIframe || hasText) && window.AutoTaskBridge) {
              window.AutoTaskBridge.notifyCaptchaDetected(window.__AUTOTASK_CAPTCHA_CONFIG__ ? window.__AUTOTASK_CAPTCHA_CONFIG__.tabKey : 'T1', window.location.href);
            }
          } catch (e) {}
        }

        setInterval(function() {
          if (window.__AUTOTASK_CAPTCHA_CONFIG__ && window.__AUTOTASK_CAPTCHA_CONFIG__.autoSolve) {
            tryAutoClickCheckbox();
          }
          detectCaptchaPresence();
        }, 1800);
      })();
    """.trimIndent()

    return BrowserExtension(
      id = BUILTIN_CAPTCHA_EXT_ID,
      name = "Auto Captcha & Anti-Bot Helper",
      version = "2.1.0",
      description = "Detects Arkose/reCAPTCHA/hCaptcha challenges and hooks checkbox & solver events on T1 & T2.",
      enabled = true,
      sourceType = ExtensionSourceType.BUILT_IN,
      scripts = listOf(
        ExtensionScriptEntry(
          fileName = "captcha_helper.js",
          code = solverJs,
          runAtDocumentStart = false,
          matchPatterns = listOf("<all_urls>"),
        )
      ),
    )
  }

  companion object {
    const val BUILTIN_CAPTCHA_EXT_ID = "builtin_captcha_helper"
  }
}
