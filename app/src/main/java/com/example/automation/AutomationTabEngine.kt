package com.example.automation

import com.example.core.crypto.TotpGenerator
import com.example.core.fingerprint.DeviceFingerprint
import com.example.core.fingerprint.FingerprintGenerator
import com.example.core.identity.DobValue
import com.example.core.identity.PhoneAndIdentityGenerator
import com.example.core.network.TempMailClient
import com.example.core.webview.DomAutomationScripts
import com.example.core.webview.TabWebViewController
import com.example.data.vault.VaultAccountEntity
import com.example.data.vault.VaultRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import kotlin.coroutines.coroutineContext

data class ScreenSignals(
  val url: String = "",
  val accessDenied: Boolean = false,
  val hasCaptcha: Boolean = false,
  val hasPhotoUpload: Boolean = false,
  val onWaitlist: Boolean = false,
  val onOtpScreen: Boolean = false,
  val hasEditNumberOrEmail: Boolean = false,
  val twoFaSuccess: Boolean = false,
  val needsRelogin: Boolean = false,
)

class AutomationTabEngine(
  val tabKey: String,
  private val webController: TabWebViewController,
  private val tempMailClient: TempMailClient,
  private val vaultRepository: VaultRepository,
  private val onStepChanged: (AutomationStep) -> Unit,
  private val onFingerprintChanged: (DeviceFingerprint) -> Unit,
  private val onLog: (String) -> Unit,
  private val onCycleCompleted: () -> Unit,
  private val onRunningChanged: (Boolean) -> Unit,
  private val onCaptchaAlert: (Boolean) -> Unit,
) {
  private var job: Job? = null

  private var cycleTempEmail: String = ""
  private var cycleTempMailToken: String = ""
  private var cycleFallbackGmail: String = ""
  private var cycleUsedGmailFallback: Boolean = false
  private var cyclePassword: String = ""
  private var cycleFullName: String = ""
  private var cycleUsername: String = ""
  private var cycleDob: DobValue = PhoneAndIdentityGenerator.generateDob()
  private var cycle2faPhone: String = ""
  private var cycle2faCountryCode: String = "CA"
  private var cycleTotpSecret: String = ""
  private var cyclePreMuseMailIds: Set<String> = emptySet()

  fun isRunning(): Boolean = job?.isActive == true

  fun start(scope: CoroutineScope, password: String, countryCode: String) {
    if (isRunning()) return
    cyclePassword = password
    cycle2faCountryCode = countryCode

    job = scope.launch {
      onRunningChanged(true)
      onLog("[$tabKey] Engine started | Country: $countryCode | MAC: ${webController.fingerprint.macAddress}")

      try {
        while (isActive) {
          resetCycleState()
          try {
            runSingleAccountCycle()
          } catch (e: CancellationException) {
            throw e
          } catch (e: Exception) {
            val msg = e.message ?: "Unknown automation error"
            onLog("[$tabKey] Cycle interrupted: $msg")
            if (msg.contains("ACCESS_DENIED", ignoreCase = true)) {
              rotateDeviceAndMac("Access Denied recovery")
            } else {
              onLog("[$tabKey] Clearing tab session and restarting in 3s...")
              val fresh = FingerprintGenerator.generateForTab(
                tabKey = tabKey,
                avoidModel = webController.fingerprint.deviceModel,
                avoidMac = webController.fingerprint.macAddress,
                rotationCount = webController.fingerprint.rotationCount + 1,
              )
              webController.wipeSession(fresh)
              onFingerprintChanged(fresh)
              delay(3000)
            }
          }
        }
      } finally {
        onCaptchaAlert(false)
        onStepChanged(AutomationStep.IDLE)
        onRunningChanged(false)
        onLog("[$tabKey] Engine stopped.")
      }
    }
  }

  fun stop() {
    job?.cancel()
    job = null
  }

  private fun resetCycleState() {
    cycleTempEmail = ""
    cycleTempMailToken = ""
    cycleFallbackGmail = ""
    cycleUsedGmailFallback = false
    cycleFullName = PhoneAndIdentityGenerator.generateFullName()
    cycleUsername = PhoneAndIdentityGenerator.generateUsername(cycleFullName)
    cycleDob = PhoneAndIdentityGenerator.generateDob()
    cycle2faPhone = ""
    cycleTotpSecret = ""
    cyclePreMuseMailIds = emptySet()
    onCaptchaAlert(false)
  }

  private suspend fun rotateDeviceAndMac(reason: String) {
    val current = webController.fingerprint
    val nextFp = FingerprintGenerator.generateForTab(
      tabKey = tabKey,
      avoidModel = current.deviceModel,
      avoidMac = current.macAddress,
      rotationCount = current.rotationCount + 1,
    )
    onLog(
      "[$tabKey] $reason -> Rotating Fingerprint #${nextFp.rotationCount}: " +
        "${nextFp.deviceBrand} ${nextFp.deviceModel} | MAC ${nextFp.macAddress}"
    )
    webController.wipeSession(nextFp)
    onFingerprintChanged(nextFp)
    delay(800)
  }

  private suspend fun runSingleAccountCycle() {
    webController.autoSupplyVerificationPhoto = true

    // STEP 1 & 3: Open Meta AI with fresh device fingerprint + MAC; handle Access Denied rotation
    var metaReached = false
    for (attempt in 1..3) {
      coroutineContext.ensureActive()
      setStep(AutomationStep.OPEN_META)
      onLog("[$tabKey] Opening https://www.meta.ai/ (Profile: ${webController.fingerprint.deviceModel}, MAC: ${webController.fingerprint.macAddress})")
      webController.loadUrlAndWait("https://www.meta.ai/", 1600)

      val signals = inspectSignals()
      if (signals.accessDenied) {
        rotateDeviceAndMac("Access Denied on meta.ai (attempt $attempt/3)")
        continue
      }

      // STEP 3: Click Login
      setStep(AutomationStep.CLICK_LOGIN)
      val loginClicked = clickTargetsWithWait(
        listOf("a[href*=\"auth.meta.com\"]", "Log in", "Login", "Sign in", "a[href*=\"login\"]"),
        timeoutMs = 12_000,
      )
      if (!loginClicked) {
        if (inspectSignals().accessDenied) {
          rotateDeviceAndMac("Access Denied after meta.ai load")
          continue
        }
      }
      delay(1400)

      // Check Access Denied again
      if (inspectSignals().accessDenied) {
        rotateDeviceAndMac("Access Denied on auth screen")
        continue
      }

      // Click Use mobile number or email address
      setStep(AutomationStep.CLICK_MOBILE_OPTION)
      clickTargetsWithWait(
        listOf(
          "Use mobile number or email address",
          "Use mobile number or email",
          "Continue with mobile number or email",
          "Continue with email",
          "Use email address",
        ),
        timeoutMs = 10_000,
      )
      delay(1000)

      if (inspectSignals().accessDenied) {
        rotateDeviceAndMac("Access Denied before phone/email form")
        continue
      }

      metaReached = true
      break
    }

    if (!metaReached) {
      throw IllegalStateException("ACCESS_DENIED: Meta AI blocked after fingerprint rotations")
    }

    // STEP 3: Try random CA / US / JP phone number first; if Access Denied -> retry with random Gmail
    setStep(AutomationStep.FILL_LOGIN_PHONE_OR_GMAIL)
    val initialPhone = PhoneAndIdentityGenerator.generateLoginPriorityPhone(cycle2faCountryCode)
    onLog("[$tabKey] Entering ${initialPhone.country.code} phone: ${initialPhone.fullE164}")
    fillPhoneOrEmailField(initialPhone.fullE164)
    clickContinueOrNext()
    delay(1800)

    val postPhoneSignals = inspectSignals()
    val stillOnContactInput = waitForAnyElement(EMAIL_OR_PHONE_SELECTORS, 1500) != null &&
      waitForAnyElement(DOB_OR_PASSWORD_SELECTORS, 500) == null

    if (postPhoneSignals.accessDenied || stillOnContactInput) {
      if (postPhoneSignals.accessDenied) {
        onLog("[$tabKey] Access Denied on ${initialPhone.country.code} number! Rotating MAC/Fingerprint & retrying with random Gmail...")
        rotateDeviceAndMac("Access Denied on initial phone")
        webController.loadUrlAndWait("https://www.meta.ai/", 1400)
        clickTargetsWithWait(listOf("a[href*=\"auth.meta.com\"]", "Log in", "Login", "Sign in"), 10_000)
        delay(1200)
        clickTargetsWithWait(
          listOf("Use mobile number or email address", "Use mobile number or email", "Continue with email"),
          8_000,
        )
        delay(900)
      } else {
        onLog("[$tabKey] Phone rejected or stayed on form; switching to random Gmail fallback...")
      }

      cycleFallbackGmail = PhoneAndIdentityGenerator.generateRandomGmail()
      cycleUsedGmailFallback = true
      onLog("[$tabKey] Trying random Gmail: $cycleFallbackGmail")
      fillPhoneOrEmailField(cycleFallbackGmail)
      clickContinueOrNext()
      delay(1600)

      if (inspectSignals().accessDenied) {
        throw IllegalStateException("ACCESS_DENIED on Gmail fallback")
      }
    }

    // STEP 3: Fill DOB, Password, Name, Username
    setStep(AutomationStep.FILL_DOB_NAME_USERNAME)
    fillDobPasswordNameUsernameFlow()

    // STEP 4: When Meta asks for OTP -> click "Edit number or email" -> put TempMail -> Continue
    // When Meta asks for OTP again -> switch immediately to Muse AI (do NOT return to Meta AI!)
    setStep(AutomationStep.META_OTP_EDIT_TEMPMAIL)
    waitForAnyElement(
      listOf(
        "Enter confirmation code",
        "Enter your code",
        "Check your email",
        "Edit number or email",
        "Edit",
        "input[autocomplete=\"one-time-code\"]",
      ),
      timeoutMs = 15_000,
    )

    val inbox = tempMailClient.generateRandomEmail()
    cycleTempEmail = inbox.email
    cycleTempMailToken = inbox.token
    onLog("[$tabKey] Meta asked for OTP. Generated TempMail: $cycleTempEmail")

    val clickedEdit = clickTargetsWithWait(
      listOf(
        "Edit number or email",
        "Edit phone number or email",
        "Edit email",
        "Edit",
        "Change",
        "Use a different email",
      ),
      timeoutMs = 8_000,
    )
    if (clickedEdit) {
      delay(1000)
      fillPhoneOrEmailField(cycleTempEmail)
      clickContinueOrNext()
      onLog("[$tabKey] Updated Meta contact to TempMail & clicked Continue.")
      delay(1500)
    }

    // Wait for second OTP prompt (or transition) then switch directly to Muse AI
    waitForAnyElement(
      listOf(
        "Enter confirmation code",
        "Enter your code",
        "Check your email",
        "input[autocomplete=\"one-time-code\"]",
      ),
      timeoutMs = 12_000,
    )

    // STEP 4: Switch to Muse AI (never go back to Meta AI after Muse confirm)
    setStep(AutomationStep.OPEN_MUSE)
    cyclePreMuseMailIds = tempMailClient.getInboxMailIds(cycleTempEmail, cycleTempMailToken).toSet()
    onLog("[$tabKey] Switching to https://muse.ai/#weblink with TempMail: $cycleTempEmail")
    webController.loadUrlAndWait("https://muse.ai/#weblink", 1800)

    setStep(AutomationStep.FILL_MUSE_EMAIL)
    val gatewayClicked = clickTargetsWithWait(
      listOf("Use mobile number or email address", "Continue with email", "Log in", "Sign in", "Get started"),
      timeoutMs = 3_500,
    )
    if (gatewayClicked) delay(1000)

    fillPhoneOrEmailField(cycleTempEmail)
    clickContinueOrNext()
    delay(1600)

    // Poll TempMail for Muse OTP & Confirm
    setStep(AutomationStep.FILL_MUSE_OTP)
    onLog("[$tabKey] Polling TempMail Plus for Muse OTP ($cycleTempEmail)...")
    val museOtp = tempMailClient.waitForCode(
      email = cycleTempEmail,
      token = cycleTempMailToken,
      timeoutMs = 120_000L,
      excludeIds = cyclePreMuseMailIds,
      shouldAbort = { !isRunning() },
      onStatus = { status -> onLog("[$tabKey] $status") },
    ) ?: throw IllegalStateException("Muse OTP timeout for $cycleTempEmail")

    onLog("[$tabKey] Entering Muse OTP: $museOtp")
    evaluateOk(DomAutomationScripts.buildFillOtpScript(museOtp))
    delay(600)
    clickTargetsWithWait(listOf("Confirm", "Verify", "Continue", "Next", "button[type=\"submit\"]"), 5_000)
    onLog("[$tabKey] Confirmed on Muse AI (staying off Meta AI).")
    delay(1800)

    // STEP 5: Human Verification -> Confirm -> Captcha Wait -> Auto Upload Photo -> Confirm -> Join Waitlist
    setStep(AutomationStep.HUMAN_VERIFICATION)
    handleHumanVerificationAndPhotoUpload()

    // 1. Join Waitlist detection
    setStep(AutomationStep.WAITLIST_CHECK)
    val waitlistHit = waitForAnyElement(
      listOf(
        "Join Waitlist",
        "Join waitlist",
        "Join the waitlist",
        "Join the waiting list",
        "You're on the waiting list",
        "isn't available in your country",
      ),
      timeoutMs = 20_000,
    )
    if (waitlistHit != null) {
      onLog("[$tabKey] Waitlist detected: $waitlistHit")
      if (waitlistHit.contains("Join", ignoreCase = true)) {
        clickTargetsWithWait(listOf("Join Waitlist", "Join waitlist", "Join the waitlist", "Join the waiting list"), 3_000)
        delay(1000)
      }
    } else {
      onLog("[$tabKey] Waitlist text not explicit; proceeding to Accounts Center 2FA...")
    }

    // 2. 2FA setup (SMS or WhatsApp)
    setStep(AutomationStep.OPEN_2FA_URL)
    webController.loadUrlAndWait("https://accountscenter.meta.com/password_and_security/two_factor", 1800)

    setStep(AutomationStep.CLICK_GET_STARTED)
    clickTargetsWithWait(
      listOf("Get started", "Get Started", "Set up two-factor authentication", "div[role=\"button\"]"),
      timeoutMs = 12_000,
    )
    delay(1000)
    // In case profile selector appeared first, click Get Started once more if present
    clickTargetsWithWait(listOf("Get started", "Get Started", "Continue"), timeoutMs = 2_500)
    delay(900)

    setStep(AutomationStep.CLICK_SMS_WHATSAPP)
    clickTargetsWithWait(
      listOf("Text message (SMS) or WhatsApp", "SMS or WhatsApp", "Text message (SMS)", "SMS"),
      timeoutMs = 12_000,
    )
    delay(600)
    clickTargetsWithWait(listOf("Continue", "Next", "button[type=\"submit\"]"), timeoutMs = 5_000)
    delay(1200)

    setStep(AutomationStep.FILL_PHONE_2FA)
    val twoFaGenerated = PhoneAndIdentityGenerator.generatePhoneForCountry(
      if (cycle2faCountryCode == "ALL") "CA" else cycle2faCountryCode
    )
    cycle2faPhone = twoFaGenerated.fullE164
    onLog("[$tabKey] Filling 2FA phone (${twoFaGenerated.country.code}): $cycle2faPhone")
    fillPhoneField(cycle2faPhone)

    setStep(AutomationStep.CLICK_NEXT_2FA)
    clickTargetsWithWait(listOf("Next", "Continue", "button[type=\"submit\"]"), timeoutMs = 8_000)
    delay(1500)

    setStep(AutomationStep.CLICK_CONTINUE_2FA)
    clickTargetsWithWait(listOf("Continue", "Next", "Done"), timeoutMs = 3_500)
    delay(1000)

    // 3. Contact Points - Add same mobile number
    setStep(AutomationStep.OPEN_CONTACT_POINTS)
    webController.loadUrlAndWait("https://accountscenter.meta.com/youraccount/contact_points/", 1800)

    setStep(AutomationStep.CLICK_ADD_CONTACT)
    clickTargetsWithWait(
      listOf("Add new contact", "Add Contact", "Add a new contact", "Add contact"),
      timeoutMs = 12_000,
    )
    delay(900)

    setStep(AutomationStep.CLICK_ADD_MOBILE)
    clickTargetsWithWait(
      listOf("Add mobile number", "Add a mobile number", "Mobile number", "Mobile Number"),
      timeoutMs = 10_000,
    )
    delay(1000)

    setStep(AutomationStep.FILL_PHONE_CONTACT)
    onLog("[$tabKey] Re-entering 2FA phone in Contact Points: $cycle2faPhone")
    fillPhoneField(cycle2faPhone)

    setStep(AutomationStep.SAVE_CONTACT)
    clickTargetsWithWait(listOf("Next", "Save", "Continue", "button[type=\"submit\"]"), timeoutMs = 8_000)
    delay(2000)

    // 4. 2FA Authenticator App setup
    setStep(AutomationStep.OPEN_2FA_AUTH_APP)
    webController.loadUrlAndWait("https://accountscenter.meta.com/password_and_security/two_factor", 1800)
    clickTargetsWithWait(listOf("Get started", "Add method", "Two-factor authentication"), timeoutMs = 3_000)
    delay(800)

    setStep(AutomationStep.CLICK_AUTHENTICATION_APP)
    clickTargetsWithWait(
      listOf("Authentication app", "Authentication App", "Authenticator app"),
      timeoutMs = 12_000,
    )
    delay(600)
    clickTargetsWithWait(listOf("Continue", "Next"), timeoutMs = 4_000)
    delay(1400)

    setStep(AutomationStep.COPY_2FA_CODE)
    clickTargetsWithWait(listOf("Copy key", "Can't scan", "Enter code manually"), timeoutMs = 2_500)
    delay(500)
    val rawSecret = evaluateRaw(DomAutomationScripts.buildExtract2faSecretScript())
      ?.trim('"')
      .orEmpty()
    cycleTotpSecret = TotpGenerator.extractSecretFromText(rawSecret)
    onLog("[$tabKey] Extracted 2FA secret: ${cycleTotpSecret.ifBlank { "(not shown yet)" }}")

    setStep(AutomationStep.CLICK_ENTER_CODE)
    clickTargetsWithWait(listOf("Enter code", "Setup", "Next", "Continue"), timeoutMs = 6_000)
    delay(1200)

    setStep(AutomationStep.FILL_DUMMY_DEVICE_NAME)
    val deviceNamePrompt = waitForAnyElement(
      listOf("Connect device", "Device name", "input[placeholder*=\"device\" i]", "input[aria-label*=\"device\" i]"),
      timeoutMs = 3_000,
    )
    if (deviceNamePrompt != null) {
      evaluateOk(
        DomAutomationScripts.buildFillInputScript(
          listOf("input[placeholder*=\"device\" i]", "input[aria-label*=\"device\" i]", "input[type=\"text\"]"),
          "MyPhone",
        )
      )
      onLog("[$tabKey] Entered device name: MyPhone")
      delay(400)
    }

    setStep(AutomationStep.CLICK_GET_CODE)
    clickTargetsWithWait(listOf("Get your code", "Next", "Continue"), timeoutMs = 3_500)
    delay(900)

    if (cycleTotpSecret.isBlank()) {
      val lateRaw = evaluateRaw(DomAutomationScripts.buildExtract2faSecretScript())?.trim('"').orEmpty()
      cycleTotpSecret = TotpGenerator.extractSecretFromText(lateRaw)
    }

    setStep(AutomationStep.FILL_AUTH_APP_OTP)
    val totp = if (cycleTotpSecret.isNotBlank()) {
      TotpGenerator.generateTotp(cycleTotpSecret)?.code.orEmpty()
    } else {
      ""
    }
    if (totp.isNotBlank()) {
      onLog("[$tabKey] Generated Authenticator 6-digit OTP: $totp")
      evaluateOk(DomAutomationScripts.buildFillOtpScript(totp))
      delay(600)
    } else {
      onLog("[$tabKey] Waiting briefly for manual or auto Authenticator OTP...")
      delay(3000)
    }

    setStep(AutomationStep.CLICK_NEXT_AUTH)
    clickTargetsWithWait(listOf("Next", "Continue", "Confirm", "button[type=\"submit\"]"), timeoutMs = 6_000)
    delay(1600)

    setStep(AutomationStep.CLICK_DONE_2FA)
    waitForAnyElement(
      listOf("Your two-factor authentication has been set up", "Done", "Nice"),
      timeoutMs = 10_000,
    )
    clickTargetsWithWait(listOf("Done", "Nice", "Finish", "Close"), timeoutMs = 6_000)
    delay(1200)

    // 5. Contact Info -> Delete Email -> Relogin if needed -> Save Vault -> Clear & Next
    setStep(AutomationStep.OPEN_CONTACT_POINTS_DELETE)
    webController.loadUrlAndWait("https://accountscenter.meta.com/youraccount/contact_points/", 1800)

    setStep(AutomationStep.CLICK_EMAIL_CONTACT)
    val emailTarget = cycleTempEmail.ifBlank { cycleFallbackGmail }
    if (emailTarget.isNotBlank()) {
      clickTargetsWithWait(listOf(emailTarget, "@mailto.plus", "@fex", "@gmail.com"), timeoutMs = 8_000)
      delay(1000)

      setStep(AutomationStep.CLICK_DELETE_EMAIL_OPTION)
      clickTargetsWithWait(
        listOf("Delete email", "Delete Email", "Remove email", "Delete", "Remove"),
        timeoutMs = 8_000,
      )
      delay(900)

      setStep(AutomationStep.CONFIRM_DELETE_EMAIL)
      clickTargetsWithWait(listOf("Delete", "Confirm", "Remove", "Continue"), timeoutMs = 8_000)
      delay(1600)
    }

    setStep(AutomationStep.RELOGIN_AFTER_DELETE)
    val postDeleteSignals = inspectSignals()
    if (postDeleteSignals.needsRelogin) {
      onLog("[$tabKey] Re-login prompt detected after email removal; authenticating...")
      evaluateOk(
        DomAutomationScripts.buildFillInputScript(
          listOf("input[type=\"password\"]", "input[name*=\"pass\" i]"),
          cyclePassword,
        )
      )
      delay(400)
      clickTargetsWithWait(listOf("Log in", "Continue", "Submit", "button[type=\"submit\"]"), 6_000)
      delay(2000)
    }

    setStep(AutomationStep.SAVE_CREDENTIALS)
    val cookiesSnapshot = webController.collectCookiesSnapshot()
    val account = VaultAccountEntity(
      tabKey = tabKey,
      email = cycleTempEmail.ifBlank { cycleFallbackGmail },
      password = cyclePassword,
      username = cycleUsername,
      fullName = cycleFullName,
      dob = cycleDob.formatted(),
      phone = cycle2faPhone,
      countryCode = cycle2faCountryCode,
      totpSecret = cycleTotpSecret,
      cookies = cookiesSnapshot,
      deviceModel = "${webController.fingerprint.deviceBrand} ${webController.fingerprint.deviceModel}",
      macAddress = webController.fingerprint.macAddress,
      status = "2FA + Waitlist Done",
    )
    vaultRepository.saveAccount(account)
    onLog("[$tabKey] Saved to Vault: ${account.email} | Phone: ${account.phone} | TOTP: ${account.totpSecret.ifBlank { "SMS" }}")
    onCycleCompleted()

    setStep(AutomationStep.CLEAR_AND_NEXT)
    val nextFp = FingerprintGenerator.generateForTab(
      tabKey = tabKey,
      avoidModel = webController.fingerprint.deviceModel,
      avoidMac = webController.fingerprint.macAddress,
      rotationCount = webController.fingerprint.rotationCount + 1,
    )
    webController.wipeSession(nextFp)
    onFingerprintChanged(nextFp)
    onLog("[$tabKey] Tab cleared & rotated to fresh device (${nextFp.deviceModel}, MAC ${nextFp.macAddress}). Ready for next account!")
    delay(3500)
  }

  private suspend fun fillDobPasswordNameUsernameFlow() {
    waitForAnyElement(DOB_OR_PASSWORD_SELECTORS, timeoutMs = 12_000)

    // DOB selection
    evaluateOk(DomAutomationScripts.buildSelectDobScript(cycleDob.year, cycleDob.month, cycleDob.day))
    delay(400)

    // Password input
    evaluateOk(
      DomAutomationScripts.buildFillInputScript(
        listOf(
          "input[type=\"password\"]",
          "input[name*=\"pass\" i]",
          "input[autocomplete=\"new-password\"]",
        ),
        cyclePassword,
      )
    )
    delay(500)
    clickContinueOrNext()
    delay(1600)

    // Follow-up password screen if split
    val splitPass = waitForAnyElement(listOf("input[type=\"password\"]"), 1200)
    if (splitPass != null) {
      evaluateOk(DomAutomationScripts.buildFillInputScript(listOf("input[type=\"password\"]"), cyclePassword))
      delay(400)
      clickContinueOrNext()
      delay(1500)
    }

    // Name & Username screen
    val detailsReady = waitForAnyElement(
      listOf(
        "Edit your Meta AI details",
        "input[aria-label*=\"Name\" i]",
        "input[placeholder*=\"Name\" i]",
        "input[name*=\"username\" i]",
      ),
      timeoutMs = 10_000,
    )
    if (detailsReady != null) {
      evaluateOk(
        DomAutomationScripts.buildFillInputScript(
          listOf("input[aria-label*=\"Name\" i]", "input[placeholder*=\"Name\" i]", "input[autocomplete=\"name\"]"),
          cycleFullName,
        )
      )
      evaluateOk(
        DomAutomationScripts.buildFillInputScript(
          listOf("input[name*=\"username\" i]", "input[aria-label*=\"Username\" i]", "input[placeholder*=\"Username\" i]"),
          cycleUsername,
        )
      )
      delay(500)
      clickTargetsWithWait(listOf("Confirm", "Continue", "Next", "Create account", "button[type=\"submit\"]"), 8_000)
      delay(1600)
    }
  }

  private suspend fun handleHumanVerificationAndPhotoUpload() {
    val deadline = System.currentTimeMillis() + 180_000L
    var clickedInitialConfirm = false
    var captchaNotified = false
    var photoUploaded = false

    while (System.currentTimeMillis() < deadline) {
      coroutineContext.ensureActive()
      val signals = inspectSignals()

      if (signals.onWaitlist && !signals.hasCaptcha && !signals.hasPhotoUpload) {
        onCaptchaAlert(false)
        return
      }

      if (signals.hasPhotoUpload && !photoUploaded) {
        onCaptchaAlert(false)
        onLog("[$tabKey] Photo upload prompt detected! Triggering auto-upload of verification photo...")
        val clickedUpload = clickTargetsWithWait(
          listOf(
            "input[type=\"file\"]",
            "Upload photo",
            "Upload a photo",
            "Choose photo",
            "Select photo",
            "Add photo",
          ),
          timeoutMs = 4_000,
        )
        if (clickedUpload) {
          photoUploaded = true
          delay(1500)
          clickTargetsWithWait(listOf("Confirm", "Submit", "Continue", "Next", "Done"), timeoutMs = 6_000)
          onLog("[$tabKey] Submitted verification photo & clicked Confirm.")
          delay(2500)
          continue
        }
      }

      if (signals.hasCaptcha) {
        if (!clickedInitialConfirm) {
          val confirmed = clickTargetsWithWait(listOf("Confirm", "Verify", "Continue", "Start"), timeoutMs = 2_500)
          if (confirmed) {
            clickedInitialConfirm = true
            onLog("[$tabKey] Human Verification detected -> clicked Confirm, waiting for Captcha solve...")
          }
        }
        if (!captchaNotified) {
          captchaNotified = true
          onCaptchaAlert(true)
          onLog("[$tabKey] Waiting for Captcha solve (Extension or Manual Zoom)...")
        }
      } else if (captchaNotified && !signals.hasPhotoUpload) {
        onCaptchaAlert(false)
        return
      }

      delay(1200)
    }
  }

  private suspend fun fillPhoneOrEmailField(value: String) {
    evaluateOk(DomAutomationScripts.buildFillInputScript(EMAIL_OR_PHONE_SELECTORS, value))
  }

  private suspend fun fillPhoneField(value: String) {
    evaluateOk(DomAutomationScripts.buildFillInputScript(PHONE_ONLY_SELECTORS, value))
  }

  private suspend fun clickContinueOrNext() {
    clickTargetsWithWait(listOf("Continue", "Next", "Submit", "button[type=\"submit\"]"), 8_000)
  }

  private suspend fun waitForAnyElement(targets: List<String>, timeoutMs: Long): String? {
    val deadline = System.currentTimeMillis() + timeoutMs
    while (System.currentTimeMillis() < deadline) {
      coroutineContext.ensureActive()
      val raw = evaluateRaw(DomAutomationScripts.buildFindElementScript(targets))
      if (!raw.isNullOrBlank() && raw != "null") {
        return raw.trim('"')
      }
      delay(280)
    }
    return null
  }

  private suspend fun clickTargetsWithWait(targets: List<String>, timeoutMs: Long): Boolean {
    val deadline = System.currentTimeMillis() + timeoutMs
    while (System.currentTimeMillis() < deadline) {
      coroutineContext.ensureActive()
      val raw = evaluateRaw(DomAutomationScripts.buildClickElementScript(targets))
      val json = parseJson(raw)
      if (json?.optBoolean("ok", false) == true) {
        return true
      }
      delay(300)
    }
    return false
  }

  private suspend fun inspectSignals(): ScreenSignals {
    val raw = evaluateRaw(DomAutomationScripts.buildDetectScreenSignalsScript())
    val json = parseJson(raw) ?: return ScreenSignals()
    return ScreenSignals(
      url = json.optString("url", ""),
      accessDenied = json.optBoolean("accessDenied", false),
      hasCaptcha = json.optBoolean("hasCaptcha", false),
      hasPhotoUpload = json.optBoolean("hasPhotoUpload", false),
      onWaitlist = json.optBoolean("onWaitlist", false),
      onOtpScreen = json.optBoolean("onOtpScreen", false),
      hasEditNumberOrEmail = json.optBoolean("hasEditNumberOrEmail", false),
      twoFaSuccess = json.optBoolean("twoFaSuccess", false),
      needsRelogin = json.optBoolean("needsRelogin", false),
    )
  }

  private suspend fun evaluateRaw(script: String): String? = webController.evaluateJs(script)

  private suspend fun evaluateOk(script: String): Boolean {
    val raw = webController.evaluateJs(script)
    return parseJson(raw)?.optBoolean("ok", false) == true
  }

  private fun parseJson(rawEvalResult: String?): JSONObject? {
    if (rawEvalResult.isNullOrBlank() || rawEvalResult == "null") return null
    val unwrapped = if (rawEvalResult.startsWith("\"") && rawEvalResult.endsWith("\"")) {
      runCatching { JSONObject("{\"v\":$rawEvalResult}").getString("v") }.getOrDefault(rawEvalResult)
    } else {
      rawEvalResult
    }
    return runCatching { JSONObject(unwrapped) }.getOrNull()
  }

  private fun setStep(step: AutomationStep) {
    onStepChanged(step)
  }

  companion object {
    private val EMAIL_OR_PHONE_SELECTORS = listOf(
      "input[aria-label*=\"mobile number or email\" i]",
      "input[placeholder*=\"mobile number or email\" i]",
      "input[type=\"email\"]",
      "input[type=\"tel\"]",
      "input[name=\"email\"]",
      "input[aria-label*=\"email\" i]",
      "input[aria-label*=\"phone\" i]",
      "input[type=\"text\"]",
    )

    private val PHONE_ONLY_SELECTORS = listOf(
      "input[type=\"tel\"]",
      "input[name*=\"phone\" i]",
      "input[name*=\"mobile\" i]",
      "input[autocomplete=\"tel\"]",
      "input[placeholder*=\"phone\" i]",
      "input[placeholder*=\"mobile\" i]",
      "input[aria-label*=\"phone\" i]",
      "input[aria-label*=\"mobile\" i]",
      "input[inputmode=\"tel\"]",
      "input[type=\"text\"]",
    )

    private val DOB_OR_PASSWORD_SELECTORS = listOf(
      "Get started on Meta AI",
      "What's your birthday?",
      "select[aria-label*=\"Year\" i]",
      "input[type=\"password\"]",
    )
  }
}
