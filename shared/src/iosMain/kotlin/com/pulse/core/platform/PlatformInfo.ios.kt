package com.pulse.core.platform

import platform.Foundation.NSDate
import platform.Foundation.timeIntervalSince1970

actual object PlatformInfo {
    actual val platformName: String = "iOS"
    actual fun currentTimeMillis(): Long = (NSDate().timeIntervalSince1970 * 1000.0).toLong()
}
