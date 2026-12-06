package com.example.core.crypto

import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.pow

data class TotpResult(
  val code: String,
  val remainingSeconds: Int,
  val normalizedSecret: String,
)

object TotpGenerator {
  private const val BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

  fun extractSecretFromText(raw: String): String {
    val trimmed = raw.trim()
    val otpAuthMatch = Regex("[?&]secret=([A-Za-z2-7=\\s-]+)", RegexOption.IGNORE_CASE).find(trimmed)
    val candidate = otpAuthMatch?.groupValues?.get(1) ?: trimmed
    return candidate
      .uppercase()
      .replace(Regex("[^A-Z2-7]"), "")
  }

  fun decodeBase32(secret: String): ByteArray {
    val clean = extractSecretFromText(secret)
    if (clean.isEmpty()) return ByteArray(0)

    var buffer = 0
    var bitsLeft = 0
    val out = ArrayList<Byte>(clean.length * 5 / 8)

    for (ch in clean) {
      val value = BASE32_ALPHABET.indexOf(ch)
      if (value < 0) continue
      buffer = (buffer shl 5) or value
      bitsLeft += 5
      if (bitsLeft >= 8) {
        bitsLeft -= 8
        out.add(((buffer shr bitsLeft) and 0xFF).toByte())
      }
    }
    return out.toByteArray()
  }

  fun generateTotp(
    secret: String,
    timeMillis: Long = System.currentTimeMillis(),
    periodSeconds: Int = 30,
    digits: Int = 6,
  ): TotpResult? {
    val normalized = extractSecretFromText(secret)
    val keyBytes = decodeBase32(normalized)
    if (keyBytes.isEmpty()) return null

    val epochSeconds = timeMillis / 1000L
    val counter = epochSeconds / periodSeconds
    val remaining = (periodSeconds - (epochSeconds % periodSeconds)).toInt()

    val counterBytes = ByteArray(8)
    var c = counter
    for (i in 7 downTo 0) {
      counterBytes[i] = (c and 0xFFL).toByte()
      c = c shr 8
    }

    val mac = Mac.getInstance("HmacSHA1")
    mac.init(SecretKeySpec(keyBytes, "HmacSHA1"))
    val hash = mac.doFinal(counterBytes)

    val offset = hash[hash.size - 1].toInt() and 0x0F
    val binary =
      ((hash[offset].toInt() and 0x7F) shl 24) or
        ((hash[offset + 1].toInt() and 0xFF) shl 16) or
        ((hash[offset + 2].toInt() and 0xFF) shl 8) or
        (hash[offset + 3].toInt() and 0xFF)

    val mod = 10.0.pow(digits.toDouble()).toInt()
    val otp = (binary % mod).toString().padStart(digits, '0')
    return TotpResult(
      code = otp,
      remainingSeconds = remaining,
      normalizedSecret = normalized,
    )
  }
}
