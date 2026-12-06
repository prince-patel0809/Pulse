package com.pulse.core.platform

expect object PlatformInfo {
    val platformName: String
    fun currentTimeMillis(): Long
}
