# VitalGuard AI — Alert Regression Report

---

## 1. Episode Deduplication Logic

- Active episode tracking (`episodeNumber` and `activeAlertId`) in `AlertRepository.kt` and `App.tsx` ensures that repeated telemetry submissions within an active episode update occurrence counts and prediction IDs without spawning duplicate active `NEW` alert rows.
- Terminal locking ensures `RESOLVED` alerts remain immutable audit records.
