# Hardware Tester — Project Rules

## Stack & Architecture
- Android app in Kotlin with ViewModels, StateFlow, Hilt, and Coroutines.
- Inject `AppDispatchers` into ViewModels and tests; never hardcode `Dispatchers.IO` inside `withContext(...)`.

## Commands
- Unit tests: `./gradlew testDebugUnitTest`
- Clean run (avoid stale cache): `./gradlew testDebugUnitTest --rerun-tasks`
- Single test class: `./gradlew testDebugUnitTest --tests "com.manegow.hardwaretester.SensorsViewModelTest" --rerun-tasks`

## State & Test Invariants
- Preserve `committedPassedSensors` and `lastKnownReadings` across selective resets unless that specific sensor is reset or marked `FAILED`.
- Isolate repositories per test and measure incremental deltas for `resetCalls` instead of assuming zero prior calls.
- Prefer root-cause fixes and minimal diffs over broad rewrites.

## Guardrails
- Do not edit generated build artifacts or test reports.
- Flag concurrency, lifecycle, or hardware edge cases before modifying code.
