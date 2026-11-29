# VitalGuard AI — Firebase Synchronization Report

---

## 1. Firebase Live Database Verification

- **Firebase Project ID:** `gen-lang-client-0099947007`
- **Storage Bucket:** `gen-lang-client-0099947007.firebasestorage.app`
- **Firestore Schema Collections:** `/users`, `/patients`, `/doctors`, `/vitals`, `/predictions`, `/alerts`, `/patient_thresholds`, `/audit_logs`.
- **Real-Time Sync:** Web Dashboard uses `onSnapshot` listeners to receive real-time updates when patients submit vitals from the Android application.
- **Offline Resilience:** Local Firestore cache provides immediate UI rendering even during network latency or token attestation checks.
