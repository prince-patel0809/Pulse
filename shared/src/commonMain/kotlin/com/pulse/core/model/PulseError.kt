package com.pulse.core.model

sealed class PulseError(val message: String) {
    data class Validation(val reason: String) : PulseError(reason)
    data class Unauthorized(val reason: String = "Session expired. Please sign in again.") : PulseError(reason)
    data class InvalidOtp(val reason: String = "Invalid or expired OTP code.") : PulseError(reason)
    data class InsufficientBalance(
        val currentBalance: Int,
        val requiredAmount: Int = 1
    ) : PulseError("Insufficient balance (₹$currentBalance). Top up at least ₹$requiredAmount to start a call.")
    data class CallConflict(val reason: String = "A call is already active.") : PulseError(reason)
    data class NotFound(val reason: String) : PulseError(reason)
    data class Network(val reason: String = "Unable to reach Pulse server.") : PulseError(reason)
}

sealed interface AppResult<out T> {
    data class Success<T>(val data: T) : AppResult<T>
    data class Failure(val error: PulseError) : AppResult<Nothing>
}

inline fun <T, R> AppResult<T>.map(transform: (T) -> R): AppResult<R> = when (this) {
    is AppResult.Success -> AppResult.Success(transform(data))
    is AppResult.Failure -> this
}

inline fun <T> AppResult<T>.onSuccess(action: (T) -> Unit): AppResult<T> {
    if (this is AppResult.Success) action(data)
    return this
}

inline fun <T> AppResult<T>.onFailure(action: (PulseError) -> Unit): AppResult<T> {
    if (this is AppResult.Failure) action(error)
    return this
}
