package com.pulse.core.platform

actual object PlatformInfo {
    actual val platformName: String = "Desktop"
    actual fun currentTimeMillis(): Long = System.currentTimeMillis()
}
