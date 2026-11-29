# VitalGuard AI — Security Audit Report

---

## 1. Cloud Firestore Security Rules (`firestore.rules`)

- **Role Validation:** Enforces strict 3-role schema (`workspaceRole in ['PATIENT', 'NURSE', 'DOCTOR']`). Zero Admin permissions exist.
- **Authorization Boundaries:** Access requires `request.auth.uid in resource.data.authorizedUids` or `ownerId == request.auth.uid`.
- **Physiological Bounds:** Rules reject invalid clinical inputs (`diastolicBp < systolicBp`, `spo2 >= 40 && spo2 <= 100`).
- **Terminal State Locking:** Once an alert status reaches `RESOLVED`, it cannot be modified or reverted.
