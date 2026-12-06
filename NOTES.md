# Pulse — Architecture & Design Notes

## Key Design Decisions

1. **Multiplatform Frontend Architecture (`:shared` + `:app`)**:
   - All UI (Jetpack Compose / Compose Multiplatform), ViewModels, UseCases, Repositories, Design System, and API contracts live in `:shared/src/commonMain` with zero `android.*` imports.
   - `:app` is a thin Android entry point (`MainActivity`) compatible with AGP 9's `com.android.kotlin.multiplatform.library` plugin, while `desktopMain` and `iosMain` entry points (`Main.kt`, `MainViewController.kt`) are wired for multiplatform execution.

2. **Server-Authoritative Billing & Wallet Truth**:
   - The client never computes call charges locally. `InCallViewModel` displays `remainingBalanceRupees` and `totalBilledRupees` directly from `SimulatedPulseServer` responses.
   - **Billing Policy (Debit First Minute on Connect)**: On `POST /calls`, started minute 1 is debited immediately (`₹1`), giving the caller `[0s, 60s)` of talk time. Each subsequent started minute `(elapsedSeconds / 60) + 1` is debited idempotently during `POST /calls/:id/heartbeat` (every ~15s) or settled on `POST /calls/:id/end`.
   - A 61-second call enters minute 2 and bills `₹2`. Two heartbeats within the same started minute bill only `₹1`.
   - When a new minute starts and wallet balance is `₹0`, the server auto-ends the call cleanly (`ZERO_BALANCE`) with no extra debit.

3. **Double-Tap Safety**:
   - Protected across 3 layers: UI button debounce (`PulsePrimaryButton`), synchronous single-flight guard (`HomeViewModel.startingListenerId`), and server-side `Mutex` active-call conflict rejection (`PulseError.CallConflict`).

## One Issue Caught & Fixed During Build

- **Compose Multiplatform vs. Installed Android SDK Alignment**: Initial dependency setup with `composeMultiplatform = "1.13.0"` pulled AndroidX Compose `1.13.0` AARs requiring `compileSdk = 37.1`, whereas the local SDK only has `android-37.0` (`compileSdk = 37`). Aligning the version catalog (`composeMultiplatform = "1.10.0"`, `composeMaterial3 = "1.9.0"`) and adopting AGP 9's `kotlin { android { ... } }` DSL resolved AAR metadata checks cleanly across Android and Desktop targets.
