package com.example.core.fingerprint

import java.security.SecureRandom

object FingerprintGenerator {
  private val random = SecureRandom()

  private data class MobileProfileTemplate(
    val brand: String,
    val model: String,
    val androidVersion: String,
    val width: Int,
    val height: Int,
    val dpr: Float,
    val cores: Int,
    val ramGb: Int,
    val gpuVendor: String,
    val gpuRenderer: String,
    val ouiPrefix: String,
  )

  private val profiles = listOf(
    MobileProfileTemplate(
      brand = "Samsung",
      model = "SM-S928B",
      androidVersion = "14",
      width = 412,
      height = 915,
      dpr = 3.0f,
      cores = 8,
      ramGb = 12,
      gpuVendor = "Qualcomm",
      gpuRenderer = "Adreno (TM) 750",
      ouiPrefix = "D8:5B:2A",
    ),
    MobileProfileTemplate(
      brand = "Samsung",
      model = "SM-A556E",
      androidVersion = "14",
      width = 412,
      height = 915,
      dpr = 2.625f,
      cores = 8,
      ramGb = 8,
      gpuVendor = "ARM",
      gpuRenderer = "Mali-G68 MP5",
      ouiPrefix = "A4:70:D6",
    ),
    MobileProfileTemplate(
      brand = "Google",
      model = "Pixel 9 Pro",
      androidVersion = "15",
      width = 412,
      height = 915,
      dpr = 3.0f,
      cores = 8,
      ramGb = 16,
      gpuVendor = "ARM",
      gpuRenderer = "Mali-G715 Immortalis MC7",
      ouiPrefix = "3C:28:6D",
    ),
    MobileProfileTemplate(
      brand = "Google",
      model = "Pixel 8",
      androidVersion = "14",
      width = 412,
      height = 915,
      dpr = 2.625f,
      cores = 8,
      ramGb = 8,
      gpuVendor = "ARM",
      gpuRenderer = "Mali-G715",
      ouiPrefix = "54:60:09",
    ),
    MobileProfileTemplate(
      brand = "OnePlus",
      model = "CPH2581",
      androidVersion = "14",
      width = 412,
      height = 919,
      dpr = 3.0f,
      cores = 8,
      ramGb = 12,
      gpuVendor = "Qualcomm",
      gpuRenderer = "Adreno (TM) 750",
      ouiPrefix = "AC:C1:EE",
    ),
    MobileProfileTemplate(
      brand = "Xiaomi",
      model = "23116PN5BC",
      androidVersion = "14",
      width = 393,
      height = 873,
      dpr = 3.0f,
      cores = 8,
      ramGb = 12,
      gpuVendor = "Qualcomm",
      gpuRenderer = "Adreno (TM) 750",
      ouiPrefix = "78:02:F8",
    ),
    MobileProfileTemplate(
      brand = "Motorola",
      model = "XT2403-2",
      androidVersion = "14",
      width = 412,
      height = 915,
      dpr = 2.625f,
      cores = 8,
      ramGb = 8,
      gpuVendor = "Qualcomm",
      gpuRenderer = "Adreno (TM) 732",
      ouiPrefix = "F4:F5:24",
    ),
    MobileProfileTemplate(
      brand = "Nothing",
      model = "A065",
      androidVersion = "14",
      width = 412,
      height = 915,
      dpr = 2.625f,
      cores = 8,
      ramGb = 12,
      gpuVendor = "Qualcomm",
      gpuRenderer = "Adreno (TM) 730",
      ouiPrefix = "2C:BE:EB",
    ),
  )

  private val chromeBuilds = listOf(
    129 to "129.0.6668.100",
    130 to "130.0.6723.107",
    131 to "131.0.6778.135",
    132 to "132.0.6834.163",
    133 to "133.0.6943.89",
  )

  private val timezones = listOf(
    "America/New_York",
    "America/Chicago",
    "America/Toronto",
    "America/Los_Angeles",
    "Asia/Tokyo",
  )

  fun generateMacAddress(ouiPrefix: String? = null): String {
    val prefixParts = ouiPrefix?.split(":")?.takeIf { it.size == 3 }
    val bytes = ByteArray(6)
    random.nextBytes(bytes)
    if (prefixParts != null) {
      bytes[0] = prefixParts[0].toInt(16).toByte()
      bytes[1] = prefixParts[1].toInt(16).toByte()
      bytes[2] = prefixParts[2].toInt(16).toByte()
    } else {
      // Unicast locally-administered MAC bitmask
      bytes[0] = ((bytes[0].toInt() and 0xFE) or 0x02).toByte()
    }
    return bytes.joinToString(":") { "%02X".format(it) }
  }

  fun generateForTab(
    tabKey: String,
    avoidModel: String? = null,
    avoidMac: String? = null,
    rotationCount: Int = 0,
  ): DeviceFingerprint {
    val candidates = profiles.filter { it.model != avoidModel }.ifEmpty { profiles }
    val tpl = candidates[random.nextInt(candidates.size)]
    val (major, full) = chromeBuilds[random.nextInt(chromeBuilds.size)]

    var mac = generateMacAddress(tpl.ouiPrefix)
    var guard = 0
    while (mac == avoidMac && guard < 5) {
      mac = generateMacAddress(tpl.ouiPrefix)
      guard++
    }

    val tz = timezones[random.nextInt(timezones.size)]
    val ua =
      "Mozilla/5.0 (Linux; Android ${tpl.androidVersion}; ${tpl.model}) " +
        "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$full Mobile Safari/537.36"

    return DeviceFingerprint(
      tabKey = tabKey,
      deviceBrand = tpl.brand,
      deviceModel = tpl.model,
      androidVersion = tpl.androidVersion,
      chromeMajorVersion = major,
      chromeFullVersion = full,
      userAgent = ua,
      macAddress = mac,
      screenWidth = tpl.width,
      screenHeight = tpl.height,
      pixelRatio = tpl.dpr,
      hardwareConcurrency = tpl.cores,
      deviceMemoryGb = tpl.ramGb,
      webglVendor = tpl.gpuVendor,
      webglRenderer = tpl.gpuRenderer,
      canvasNoiseSeed = (random.nextDouble() * 0.0004) + 0.0001,
      locale = "en-US",
      timezone = tz,
      rotationCount = rotationCount,
    )
  }

  fun buildStealthInjectionScript(fp: DeviceFingerprint): String {
    val escapedUa = fp.userAgent.replace("\\", "\\\\").replace("'", "\\'")
    val escapedModel = fp.deviceModel.replace("'", "\\'")
    val escapedBrand = fp.deviceBrand.replace("'", "\\'")
    val escapedVendor = fp.webglVendor.replace("'", "\\'")
    val escapedRenderer = fp.webglRenderer.replace("'", "\\'")
    val escapedMac = fp.macAddress.replace("'", "\\'")
    return """
      (function() {
        try {
          if (window.__autoTaskStealthApplied === '$escapedMac') return;
          window.__autoTaskStealthApplied = '$escapedMac';

          const defineGetter = (obj, prop, val) => {
            try {
              Object.defineProperty(obj, prop, {
                get: () => val,
                configurable: true
              });
            } catch (e) {}
          };

          defineGetter(Navigator.prototype, 'webdriver', false);
          defineGetter(Navigator.prototype, 'userAgent', '$escapedUa');
          defineGetter(Navigator.prototype, 'platform', 'Linux armv8l');
          defineGetter(Navigator.prototype, 'hardwareConcurrency', ${fp.hardwareConcurrency});
          defineGetter(Navigator.prototype, 'deviceMemory', ${fp.deviceMemoryGb});
          defineGetter(Navigator.prototype, 'language', '${fp.locale}');
          defineGetter(Navigator.prototype, 'languages', ['${fp.locale}', 'en']);
          defineGetter(Navigator.prototype, 'maxTouchPoints', 5);

          try {
            const uaData = {
              brands: [
                { brand: 'Chromium', version: '${fp.chromeMajorVersion}' },
                { brand: 'Google Chrome', version: '${fp.chromeMajorVersion}' },
                { brand: 'Not-A.Brand', version: '99' }
              ],
              mobile: true,
              platform: 'Android',
              getHighEntropyValues: async () => ({
                architecture: 'arm',
                bitness: '64',
                brands: [
                  { brand: 'Chromium', version: '${fp.chromeMajorVersion}' },
                  { brand: 'Google Chrome', version: '${fp.chromeMajorVersion}' }
                ],
                fullVersionList: [
                  { brand: 'Chromium', version: '${fp.chromeFullVersion}' },
                  { brand: 'Google Chrome', version: '${fp.chromeFullVersion}' }
                ],
                mobile: true,
                model: '$escapedModel',
                platform: 'Android',
                platformVersion: '${fp.androidVersion}.0.0',
                uaFullVersion: '${fp.chromeFullVersion}'
              }),
              toJSON: function() { return { brands: this.brands, mobile: true, platform: 'Android' }; }
            };
            defineGetter(Navigator.prototype, 'userAgentData', uaData);
          } catch (e) {}

          try {
            defineGetter(window, 'devicePixelRatio', ${fp.pixelRatio});
            defineGetter(Screen.prototype, 'width', ${fp.screenWidth});
            defineGetter(Screen.prototype, 'height', ${fp.screenHeight});
            defineGetter(Screen.prototype, 'availWidth', ${fp.screenWidth});
            defineGetter(Screen.prototype, 'availHeight', ${fp.screenHeight});
          } catch (e) {}

          try {
            const origGetParam = WebGLRenderingContext.prototype.getParameter;
            WebGLRenderingContext.prototype.getParameter = function(param) {
              if (param === 37445) return '$escapedVendor';
              if (param === 37446) return '$escapedRenderer';
              return origGetParam.apply(this, arguments);
            };
            if (typeof WebGL2RenderingContext !== 'undefined') {
              const origGetParam2 = WebGL2RenderingContext.prototype.getParameter;
              WebGL2RenderingContext.prototype.getParameter = function(param) {
                if (param === 37445) return '$escapedVendor';
                if (param === 37446) return '$escapedRenderer';
                return origGetParam2.apply(this, arguments);
              };
            }
          } catch (e) {}

          try {
            const seed = ${fp.canvasNoiseSeed};
            const origToDataURL = HTMLCanvasElement.prototype.toDataURL;
            HTMLCanvasElement.prototype.toDataURL = function() {
              try {
                const ctx = this.getContext('2d');
                if (ctx && this.width > 0 && this.height > 0) {
                  ctx.fillStyle = 'rgba(1,1,1,' + seed + ')';
                  ctx.fillRect(0, 0, 1, 1);
                }
              } catch (e) {}
              return origToDataURL.apply(this, arguments);
            };
          } catch (e) {}

          window.__autoTaskDeviceInfo = {
            tab: '${fp.tabKey}',
            brand: '$escapedBrand',
            model: '$escapedModel',
            mac: '$escapedMac',
            ua: '$escapedUa'
          };
        } catch (err) {}
      })();
    """.trimIndent()
  }
}
