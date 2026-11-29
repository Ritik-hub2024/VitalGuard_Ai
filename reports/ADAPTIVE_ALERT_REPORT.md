# VitalGuard AI — Adaptive Alert Engine Report

---

## 1. Alert State Machine & Deduplication

- **States:** `NEW` → `ACKNOWLEDGED` → `RESOLVED` / `ESCALATED`.
- **Deduplication:** Active episode tracking (`episodeNumber`, `activeAlertId`) in `AlertRepository.kt` updates occurrence counts without spawning duplicate `NEW` alerts.
