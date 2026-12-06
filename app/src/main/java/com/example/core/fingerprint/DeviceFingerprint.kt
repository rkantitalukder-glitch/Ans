package com.example.core.fingerprint

data class DeviceFingerprint(
  val tabKey: String,
  val deviceBrand: String,
  val deviceModel: String,
  val androidVersion: String,
  val chromeMajorVersion: Int,
  val chromeFullVersion: String,
  val userAgent: String,
  val macAddress: String,
  val screenWidth: Int,
  val screenHeight: Int,
  val pixelRatio: Float,
  val hardwareConcurrency: Int,
  val deviceMemoryGb: Int,
  val webglVendor: String,
  val webglRenderer: String,
  val canvasNoiseSeed: Double,
  val locale: String = "en-US",
  val timezone: String = "America/New_York",
  val rotationCount: Int = 0,
)
