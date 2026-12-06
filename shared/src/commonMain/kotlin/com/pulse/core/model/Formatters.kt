package com.pulse.core.model

object Formatters {
    fun formatRupees(amount: Int): String = "₹$amount"

    fun formatDuration(totalSeconds: Long): String {
        val safeSeconds = totalSeconds.coerceAtLeast(0L)
        val minutes = safeSeconds / 60L
        val seconds = safeSeconds % 60L
        val minStr = if (minutes < 10) "0$minutes" else "$minutes"
        val secStr = if (seconds < 10) "0$seconds" else "$seconds"
        return "$minStr:$secStr"
    }

    fun formatDurationVerbose(totalSeconds: Long): String {
        val safeSeconds = totalSeconds.coerceAtLeast(0L)
        val minutes = safeSeconds / 60L
        val seconds = safeSeconds % 60L
        return when {
            minutes == 0L -> "${seconds}s"
            seconds == 0L -> "${minutes}m"
            else -> "${minutes}m ${seconds}s"
        }
    }

    fun normalizePhone(raw: String): String {
        val trimmed = raw.trim().replace(" ", "").replace("-", "")
        return when {
            trimmed.startsWith("+") -> trimmed
            trimmed.length == 10 && trimmed.all { it.isDigit() } -> "+91$trimmed"
            else -> trimmed
        }
    }
}
