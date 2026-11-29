# VitalGuard AI — Firebase Integration Report

---

## 1. Cloud Firestore Architecture

- **Project ID:** `gen-lang-client-0099947007`
- **Collections:** `/users`, `/patients`, `/doctors`, `/vitals`, `/predictions`, `/alerts`, `/patient_thresholds`, `/audit_logs`.
- **Real-Time Sync:** Web Dashboard uses `onSnapshot` listeners to receive live updates from Android vitals entries.
