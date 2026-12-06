package com.example

import com.example.core.crypto.TotpGenerator
import com.example.core.fingerprint.FingerprintGenerator
import com.example.core.identity.PhoneAndIdentityGenerator
import com.example.core.network.TempMailClient
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

  @Test
  fun fingerprintsAreDistinctPerTab() {
    val fp1 = FingerprintGenerator.generateForTab("T1")
    val fp2 = FingerprintGenerator.generateForTab("T2", avoidModel = fp1.deviceModel, avoidMac = fp1.macAddress)
    assertNotEquals(fp1.macAddress, fp2.macAddress)
    assertNotEquals(fp1.deviceModel, fp2.deviceModel)
    assertTrue(fp1.userAgent.contains("Mobile"))
    assertTrue(fp2.userAgent.contains("Mobile"))
  }

  @Test
  fun loginPriorityGeneratesCaUsOrJpPhoneAndGmailFallback() {
    val phone = PhoneAndIdentityGenerator.generateLoginPriorityPhone()
    assertTrue(phone.country.code in listOf("CA", "US", "JP"))
    assertTrue(phone.fullE164.startsWith("+"))

    val gmail = PhoneAndIdentityGenerator.generateRandomGmail()
    assertTrue(gmail.endsWith("@gmail.com"))
  }

  @Test
  fun totpGeneratorComputesKnownRfc6238Vector() {
    // Base32 "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ" = "12345678901234567890"
    val res = TotpGenerator.generateTotp("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ", timeMillis = 59_000L)
    assertNotNull(res)
    assertEquals("287082", res?.code)
  }

  @Test
  fun tempMailExtractsSixDigitOtpCode() {
    val client = TempMailClient()
    val code = client.extractSixDigitCodeFromFields(
      subject = "Your Muse verification code",
      text = "Use code 492817 to confirm your account.",
    )
    assertEquals("492817", code)
  }
}
