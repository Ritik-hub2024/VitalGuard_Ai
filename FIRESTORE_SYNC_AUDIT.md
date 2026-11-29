# VitalGuard AI — Firestore Sync Audit Report

---

## 1. Overview & Data Architecture

VitalGuard AI connects both Android Mobile and Web Clinical Dashboard to Google Cloud Firestore using a single consistent collection schema:
- `users`: User profiles & role definitions (`PATIENT`, `NURSE`, `DOCTOR`).
- `patients`: Registered patient records, ward details, attending doctor IDs, and latest risk scores.
- `doctors`: Attending physician roster.
- `vital_observations`: Time-series 6-parameter vital entries.
- `predictions`: ML risk scores, abnormal flags, and feature contribution summaries.
- `alerts`: Deduplicated clinical alert episodes (`NEW`, `ACKNOWLEDGED`, `RESOLVED`).
- `patient_thresholds`: Personalized physiological alert bounds.
- `audit_logs`: Clinical action audit trail.

---

## 2. Synchronization Verification

- **Real-time Synchronization:** Web Dashboard listens to `alerts` and `patients` using `onSnapshot`. Submissions on Android reflect on the Web Dashboard in real time.
- **Offline Resilience:** Local Firestore cache enables immediate UI rendering even during network delays or App Check token validation checks.
