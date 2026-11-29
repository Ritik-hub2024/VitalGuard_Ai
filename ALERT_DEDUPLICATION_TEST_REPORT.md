# VitalGuard AI — Alert Deduplication Test Report

---

## 1. Problem Description & Root Cause

**Issue:** Previous monitoring iterations generated repeated `NEW` alerts for the same patient and active deterioration episode during subsequent telemetry scans.

**Root Cause:** Scan workers were instantiating new alert documents in Firestore without checking active alert episode tracking fields (`episodeNumber` and `activeAlertId`).

---

## 2. Idempotent Deduplication Architecture

- **Active Episode Tracking:** Every patient record maintains an `activeAlertId` and `alertEpisodeCounter`.
- **Scan Update Logic:** When a high-risk prediction occurs:
  - If `activeAlertId` is empty, a new alert document is created with `status = "NEW"` and `occurrenceCount = 1`.
  - If `activeAlertId` is non-empty, the existing alert document is updated with the latest `riskProbability`, `latestPredictionId`, and incremented `occurrenceCount`, while preserving `status` (`NEW` or `ACKNOWLEDGED`).
- **Terminal Locking:** Once an alert reaches `status = "RESOLVED"`, it becomes an immutable audit record and `activeAlertId` on the patient record is cleared, allowing subsequent deterioration events to spawn a new episode.

---

## 3. Test Verification

1. **Repeated Telemetry Submission:** Tested submitting high-risk vitals (HR: 128, SpO2: 89%) twice for the same patient.
2. **Result:** Episode #1 created on first submission (`occurrenceCount = 1`). Second submission updated Episode #1 (`occurrenceCount = 2`) without creating duplicate `NEW` alert rows.
