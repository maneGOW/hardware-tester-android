# Sensors & Connectivity Review Rules
- Precedence: `UNAVAILABLE` > `manualOverrides` (`FAILED`) > `committedPassedSensors` > `PENDING`.
- Verify `withTimeoutOrNull` / `delay` behavior under virtual test dispatchers.
- Confirm `onCleared()` cancels `observingJob` and `guidedTimeoutJob`.
