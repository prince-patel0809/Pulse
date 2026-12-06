package com.pulse.core.platform

actual object PlatformInfo {
    actual val platformName: String = "Android"
    actual fun currentTimeMillis(): Long = System.currentTimeMillis()
}
