# Pulse (Kotlin + Compose Multiplatform)

Pulse is a paid audio-call client application built with **Kotlin** and **Jetpack Compose / Compose Multiplatform** following a company-level clean multiplatform architecture (`:shared` KMP module + `:app` Android entry point, with `desktopMain` and `iosMain` targets ready).

It is integrated with the live Pulse backend at **`https://pulse-backend-rsx4.onrender.com`** via Ktor Client + `kotlinx.serialization`, matching `Pulse-API-Documentation.pdf`.

## Project Structure

- `app/` — Thin Android application shell (`MainActivity` launching `PulseApp()`, with `INTERNET` permission)
- `shared/src/commonMain/kotlin/com/pulse/`
  - `app/` — Root `PulseApp`, manual DI `AppContainer`, type-safe `PulseRoute` navigation
  - `core/` — `PulseTheme` design system, reusable components, `PulseApi`, `RemotePulseApi`, Ktor `HttpClientFactory`, DTOs, `SimulatedPulseServer` (for offline unit tests), formatters, `expect` `PlatformInfo`
  - `domain/` — Pure Kotlin models, repository interfaces, and use cases
  - `data/` — DTO mappers and repository implementations
  - `feature/` — `auth` (Phone + OTP Login + live `/health` status), `home` (Wallet + Listeners + Top-Up sheet), `call` (In-Call + Summary), `history` (Call & Wallet ledger)
- `shared/src/androidMain/`, `desktopMain/`, `iosMain/` — Platform `actual` bindings (`OkHttp` / `Darwin` HTTP engines, clocks, entry points)
- `shared/src/commonTest/` — Unit tests for billing idempotency, zero-balance auto-end, double-tap protection, and `RemotePulseApi` schema/error parsing

## Integrated Backend Endpoints (`https://pulse-backend-rsx4.onrender.com`)

- `GET /health` — Live server & Neon PostgreSQL health check on the Login screen
- `POST /auth/otp/request` — E.164 phone OTP generation (displays `devCode` banner when returned)
- `POST /auth/otp/verify` — Verifies OTP, returns Bearer JWT + user + initial wallet balance
- `GET /wallet` — Fetches authoritative INR wallet balance
- `POST /wallet/topups` — Credits wallet atomically with `Idempotency-Key` header
- `GET /listeners` — Loads available listeners (e.g. seeded listener `"Asha"` at `₹1/min`)
- `POST /calls` — Starts audio call with `Idempotency-Key`, debits minute 1 (`₹1`)
- `POST /calls/:id/heartbeat` — Sent every `15s`; bills new started minutes & auto-ends on `INSUFFICIENT_BALANCE`
- `POST /calls/:id/end` — Ends call idempotently and settles final charges

## Build & Run Tests

```bash
# Build Android APK
./gradlew :app:assembleDebug

# Run multiplatform billing & Ktor API tests
./gradlew :shared:testAndroidHostTest :shared:desktopTest

# Compile Desktop target
./gradlew :shared:compileKotlinDesktop
```
