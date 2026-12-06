package com.example.core.identity

import java.security.SecureRandom

data class CountryPhoneConfig(
  val code: String,
  val name: String,
  val dialCode: String,
  val chipLabel: String,
)

data class GeneratedPhone(
  val country: CountryPhoneConfig,
  val nationalNumber: String,
  val fullE164: String,
)

data class DobValue(
  val month: Int,
  val day: Int,
  val year: Int,
) {
  fun formatted(): String = "%02d/%02d/%04d".format(month, day, year)
}

object PhoneAndIdentityGenerator {
  private val random = SecureRandom()

  val supportedCountries = listOf(
    CountryPhoneConfig("ALL", "All (42)", "+1", "All (42)"),
    CountryPhoneConfig("US", "United States", "+1", "US +1"),
    CountryPhoneConfig("CA", "Canada", "+1", "CA +1"),
    CountryPhoneConfig("JP", "Japan", "+81", "JP +81"),
    CountryPhoneConfig("BD", "Bangladesh", "+880", "BD +880"),
    CountryPhoneConfig("IN", "India", "+91", "IN +91"),
    CountryPhoneConfig("PK", "Pakistan", "+92", "PK +92"),
    CountryPhoneConfig("NP", "Nepal", "+977", "NP +977"),
    CountryPhoneConfig("GB", "United Kingdom", "+44", "GB +44"),
  )

  private val loginPriorityCountries = listOf("CA", "US", "JP")

  private val usAreaCodes = listOf(
    "201", "202", "206", "212", "213", "214", "305", "310", "312", "347",
    "404", "415", "469", "512", "617", "646", "702", "713", "718", "818",
    "917", "929",
  )

  private val caAreaCodes = listOf(
    "416", "437", "647", "514", "438", "604", "778", "403", "587", "613",
    "905", "289", "519", "204", "306", "902",
  )

  private val firstNames = listOf(
    "Liam", "Noah", "Ethan", "Mason", "Logan", "Lucas", "Oliver", "Elijah",
    "Caleb", "Owen", "Julian", "Daniel", "Nathan", "Henry", "Leo", "Jack",
    "Maya", "Aria", "Nora", "Elena", "Clara", "Hannah", "Grace", "Chloe",
  )

  private val lastNames = listOf(
    "Carter", "Brooks", "Parker", "Miller", "Turner", "Reed", "Hayes", "Pierce",
    "Bennett", "Foster", "Morgan", "Cooper", "Howard", "Ward", "Gray", "Price",
  )

  fun findConfig(code: String): CountryPhoneConfig {
    val upper = code.trim().uppercase()
    return supportedCountries.firstOrNull { it.code == upper } ?: supportedCountries[1]
  }

  /**
   * Step 3 requirement: On Meta AI login page, first try a random phone from Canada, US, or Japan.
   */
  fun generateLoginPriorityPhone(preferredCountryCode: String? = null): GeneratedPhone {
    val code = if (preferredCountryCode != null && preferredCountryCode.uppercase() in loginPriorityCountries) {
      preferredCountryCode.uppercase()
    } else {
      loginPriorityCountries[random.nextInt(loginPriorityCountries.size)]
    }
    return generatePhoneForCountry(code)
  }

  fun generatePhoneForCountry(countryCode: String): GeneratedPhone {
    val normalized = countryCode.trim().uppercase()
    val effectiveCode = when (normalized) {
      "ALL" -> listOf("US", "CA", "JP", "BD", "IN", "PK")[random.nextInt(6)]
      else -> normalized
    }
    val config = findConfig(effectiveCode)

    val national = when (effectiveCode) {
      "US" -> {
        val area = usAreaCodes[random.nextInt(usAreaCodes.size)]
        val ex = "${2 + random.nextInt(8)}${2 + random.nextInt(7)}${random.nextInt(10)}"
        val sub = (1000 + random.nextInt(9000)).toString()
        "$area$ex$sub"
      }
      "CA" -> {
        val area = caAreaCodes[random.nextInt(caAreaCodes.size)]
        val ex = "${2 + random.nextInt(8)}${2 + random.nextInt(7)}${random.nextInt(10)}"
        val sub = (1000 + random.nextInt(9000)).toString()
        "$area$ex$sub"
      }
      "JP" -> {
        val prefix = listOf("90", "80", "70")[random.nextInt(3)]
        val tail = (10000000 + random.nextInt(90000000)).toString()
        "$prefix$tail"
      }
      "BD" -> {
        val op = listOf("17", "18", "19", "16", "13")[random.nextInt(5)]
        val tail = (10000000 + random.nextInt(90000000)).toString()
        "0$op$tail"
      }
      "IN" -> "${6 + random.nextInt(4)}${100000000 + random.nextInt(900000000)}"
      "PK" -> "3${random.nextInt(5)}${10000000 + random.nextInt(90000000)}"
      "NP" -> "98${10000000 + random.nextInt(90000000)}"
      "GB" -> "7${100000000 + random.nextInt(900000000)}"
      else -> {
        val area = usAreaCodes[random.nextInt(usAreaCodes.size)]
        "$area${2 + random.nextInt(8)}${10 + random.nextInt(89)}${1000 + random.nextInt(9000)}"
      }
    }

    val nationalNoLeadingZero = if (effectiveCode == "BD" && national.startsWith("0")) {
      national.drop(1)
    } else {
      national
    }

    return GeneratedPhone(
      country = config,
      nationalNumber = national,
      fullE164 = "${config.dialCode}$nationalNoLeadingZero",
    )
  }

  /**
   * Step 3 Access Denied fallback: generate a realistic random Gmail address.
   */
  fun generateRandomGmail(): String {
    val first = firstNames[random.nextInt(firstNames.size)].lowercase()
    val last = lastNames[random.nextInt(lastNames.size)].lowercase()
    val num = 100 + random.nextInt(8999)
    val suffix = listOf("", ".", "_")[random.nextInt(3)]
    return "$first$suffix$last$num@gmail.com"
  }

  fun generateFullName(): String {
    val first = firstNames[random.nextInt(firstNames.size)]
    val last = lastNames[random.nextInt(lastNames.size)]
    return "$first $last"
  }

  fun generateUsername(fullName: String): String {
    val clean = fullName.lowercase().replace(Regex("[^a-z]"), "")
    val num = 100 + random.nextInt(9000)
    return "${clean}_$num"
  }

  fun generateDob(): DobValue {
    val year = 1996 + random.nextInt(9) // 1996..2004
    val month = 1 + random.nextInt(12)
    val day = 1 + random.nextInt(28)
    return DobValue(month = month, day = day, year = year)
  }
}
