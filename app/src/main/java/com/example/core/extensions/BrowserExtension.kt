package com.example.core.extensions

enum class ExtensionSourceType {
  BUILT_IN,
  ZIP_OR_CRX,
  USERSCRIPT_JS,
}

data class ExtensionScriptEntry(
  val fileName: String,
  val code: String,
  val runAtDocumentStart: Boolean = false,
  val matchPatterns: List<String> = listOf("<all_urls>"),
)

data class BrowserExtension(
  val id: String,
  val name: String,
  val version: String,
  val description: String,
  val enabled: Boolean = true,
  val sourceType: ExtensionSourceType = ExtensionSourceType.ZIP_OR_CRX,
  val scripts: List<ExtensionScriptEntry> = emptyList(),
  val installedAt: Long = System.currentTimeMillis(),
)
