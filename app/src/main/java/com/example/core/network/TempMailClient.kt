package com.example.core.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.security.SecureRandom
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

data class TempMailInbox(
  val email: String,
  val token: String = "",
)

class TempMailClient {
  private val client = OkHttpClient.Builder()
    .connectTimeout(10, TimeUnit.SECONDS)
    .readTimeout(12, TimeUnit.SECONDS)
    .writeTimeout(10, TimeUnit.SECONDS)
    .build()

  private val random = SecureRandom()
  private val nonce = AtomicInteger(0)
  private val usedEmails = mutableSetOf<String>()

  private val domains = listOf(
    "mailto.plus",
    "fexpost.com",
    "fexbox.org",
    "mailbox.in.ua",
    "rover.info",
    "fextemp.com",
    "any.pink",
    "merepost.com",
  )

  private fun createRandomLocalPart(): String {
    val letters = "abcdefghijklmnopqrstuvwxyz"
    val chars = "abcdefghijklmnopqrstuvwxyz0123456789"
    val n = nonce.incrementAndGet() % 1679616
    val ts = System.currentTimeMillis().toString(36).takeLast(4)
    val sb = StringBuilder("meta")
    sb.append(letters[random.nextInt(letters.length)])
    sb.append(ts)
    sb.append(n.toString(36).padStart(2, '0'))
    repeat(8) {
      sb.append(chars[random.nextInt(chars.length)])
    }
    return sb.toString()
  }

  suspend fun generateRandomEmail(): TempMailInbox = withContext(Dispatchers.IO) {
    val startIdx = random.nextInt(domains.size)
    var lastError: Exception? = null

    for (i in domains.indices) {
      val domain = domains[(startIdx + i) % domains.size]
      var email = "${createRandomLocalPart()}@$domain"
      var guard = 0
      while (usedEmails.contains(email.lowercase()) && guard < 10) {
        email = "${createRandomLocalPart()}@$domain"
        guard++
      }

      try {
        val ids = getInboxMailIds(email, "")
        if (ids.isNotEmpty() && i < 4) {
          continue
        }
        usedEmails.add(email.lowercase())
        return@withContext TempMailInbox(email = email, token = "")
      } catch (e: Exception) {
        lastError = e
      }
    }

    // Fallback to generating a fresh inbox even if network check had transient issue
    val fallbackDomain = domains[startIdx]
    val fallbackEmail = "${createRandomLocalPart()}@$fallbackDomain"
    usedEmails.add(fallbackEmail.lowercase())
    if (lastError != null) {
      // Logless fallback; caller still receives usable address or retries
    }
    TempMailInbox(email = fallbackEmail, token = "")
  }

  suspend fun getInboxMailIds(email: String, token: String = ""): List<String> = withContext(Dispatchers.IO) {
    val encodedEmail = URLEncoder.encode(email, "UTF-8")
    val encodedToken = URLEncoder.encode(token, "UTF-8")
    val url = "$BASE_URL/api/mails?email=$encodedEmail&limit=20&epin=$encodedToken"
    val jsonStr = executeGet(url, token) ?: return@withContext emptyList()
    val list = extractMailArray(jsonStr)
    val ids = mutableListOf<String>()
    for (i in 0 until list.length()) {
      val obj = list.optJSONObject(i) ?: continue
      val id = obj.opt("mail_id") ?: obj.opt("id") ?: obj.opt("_id")
      if (id != null && id != JSONObject.NULL) {
        ids.add(id.toString())
      }
    }
    ids
  }

  suspend fun waitForCode(
    email: String,
    token: String = "",
    timeoutMs: Long = 120_000L,
    excludeIds: Set<String> = emptySet(),
    shouldAbort: () -> Boolean = { false },
    onStatus: (String) -> Unit = {},
  ): String? = withContext(Dispatchers.IO) {
    val deadline = System.currentTimeMillis() + timeoutMs
    val checkedNoCodeIds = mutableSetOf<String>()

    while (System.currentTimeMillis() < deadline) {
      if (shouldAbort()) return@withContext null

      try {
        val encodedEmail = URLEncoder.encode(email, "UTF-8")
        val encodedToken = URLEncoder.encode(token, "UTF-8")
        val url = "$BASE_URL/api/mails?email=$encodedEmail&limit=20&epin=$encodedToken"
        val body = executeGet(url, token)
        if (!body.isNullOrBlank()) {
          val arr = extractMailArray(body)
          val items = (0 until arr.length())
            .mapNotNull { arr.optJSONObject(it) }
            .sortedByDescending { obj ->
              obj.optLong("mail_id", obj.optLong("id", 0L))
            }

          for (item in items) {
            if (shouldAbort()) return@withContext null
            val mailId = (item.opt("mail_id") ?: item.opt("id") ?: item.opt("_id"))?.toString()
            if (mailId != null && (excludeIds.contains(mailId) || checkedNoCodeIds.contains(mailId))) {
              continue
            }

            val detail = if (mailId != null) {
              fetchMailDetail(mailId, token, email) ?: item
            } else {
              item
            }

            val code = extractSixDigitCode(detail)
            if (code != null) {
              onStatus("OTP $code received from $email")
              return@withContext code
            } else if (mailId != null) {
              checkedNoCodeIds.add(mailId)
            }
          }
        }
      } catch (_: Exception) {
        // Retry on next poll
      }

      val remaining = deadline - System.currentTimeMillis()
      if (remaining <= 0) break
      val step = minOf(3000L + random.nextInt(700), remaining)
      var elapsed = 0L
      while (elapsed < step) {
        if (shouldAbort()) return@withContext null
        val slice = minOf(250L, step - elapsed)
        delay(slice)
        elapsed += slice
      }
    }

    null
  }

  private fun fetchMailDetail(mailId: String, token: String, email: String): JSONObject? {
    val encodedId = URLEncoder.encode(mailId, "UTF-8")
    val encodedEmail = URLEncoder.encode(email, "UTF-8")
    val encodedToken = URLEncoder.encode(token, "UTF-8")
    val url = "$BASE_URL/api/mails/$encodedId?email=$encodedEmail&epin=$encodedToken"
    val raw = executeGet(url, token) ?: return null
    return runCatching { JSONObject(raw) }.getOrNull()
  }

  private fun executeGet(url: String, token: String): String? {
    val reqBuilder = Request.Builder()
      .url(url)
      .header("Accept", "application/json")
      .header("X-Requested-With", "XMLHttpRequest")
    if (token.isNotBlank()) {
      reqBuilder.header("X-Epin", token)
    }
    client.newCall(reqBuilder.build()).execute().use { resp ->
      if (!resp.isSuccessful) {
        throw IllegalStateException("HTTP ${resp.code}")
      }
      return resp.body?.string()
    }
  }

  private fun extractMailArray(rawJson: String): JSONArray {
    val trimmed = rawJson.trim()
    if (trimmed.startsWith("[")) {
      return runCatching { JSONArray(trimmed) }.getOrDefault(JSONArray())
    }
    val obj = runCatching { JSONObject(trimmed) }.getOrNull() ?: return JSONArray()
    return obj.optJSONArray("mail_list")
      ?: obj.optJSONArray("mails")
      ?: obj.optJSONArray("list")
      ?: JSONArray()
  }

  fun extractSixDigitCode(mail: JSONObject): String? {
    return extractSixDigitCodeFromFields(
      subject = mail.optString("subject", ""),
      text = mail.optString("text", ""),
      body = mail.optString("body", ""),
      html = mail.optString("html", ""),
    )
  }

  fun extractSixDigitCodeFromFields(
    subject: String = "",
    text: String = "",
    body: String = "",
    html: String = "",
  ): String? {
    val fields = listOf(subject, text, body, stripHtml(html))

    val contextualRegex = Regex(
      "(?:code(?:\\s+is)?|otp|verification|confirm(?:ation)?|fb[-:\\s]|pin)[:\\s#-]*(\\d{6})\\b",
      RegexOption.IGNORE_CASE,
    )
    val hexColorRegex = Regex("#[0-9a-fA-F]{6}\\b")
    val sixDigitRegex = Regex("\\b\\d{6}\\b")

    for (raw in fields) {
      if (raw.isBlank()) continue
      val decoded = raw
        .replace("&nbsp;", " ", ignoreCase = true)
        .replace("&amp;", "&", ignoreCase = true)

      val ctxMatch = contextualRegex.find(decoded)
      if (ctxMatch != null) {
        return ctxMatch.groupValues[1]
      }
      val stripped = hexColorRegex.replace(decoded, " ")
      val plainMatch = sixDigitRegex.find(stripped)
      if (plainMatch != null) {
        return plainMatch.value
      }
    }
    return null
  }

  private fun stripHtml(html: String): String {
    if (html.isBlank()) return ""
    return html
      .replace(Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), " ")
      .replace(Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), " ")
      .replace(Regex("<[^>]*>"), " ")
      .replace(Regex("\\s+"), " ")
      .trim()
  }

  companion object {
    private const val BASE_URL = "https://tempmail.plus"
  }
}
