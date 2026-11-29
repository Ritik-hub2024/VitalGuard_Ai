# VitalGuard AI — Background Monitoring Report

---

## 1. Android WorkManager Architecture

- **Scheduler:** `BackgroundMonitorScheduler.kt` schedules periodic background monitoring work using Android WorkManager API.
- **Worker Task:** `VitalsThresholdMonitorWorker.kt` periodically audits patient telemetry, checks threshold breaches, and queues background deterioration notifications.
- **Battery & Execution Policy:** Uses `ExistingPeriodicWorkPolicy.KEEP` and network constraints to respect Android battery and background execution limits.
