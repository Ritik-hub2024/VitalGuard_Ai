# VitalGuard AI — Firebase Security Audit Report

---

## 1. Security Architecture & Rules Overview

Cloud Firestore security rules (`firestore.rules`) enforce strict authorization across all collections:
- **3-Role Validation:** `data.workspaceRole in ['PATIENT', 'NURSE', 'DOCTOR']`.
- **UID Matching:** Requires `request.auth.uid in resource.data.authorizedUids` or `ownerId == request.auth.uid`.
- **Physiological Bound Checks:** Enforces valid clinical limits on write operations (`diastolicBp < systolicBp`, `spo2 >= 40 && spo2 <= 100`).
- **Terminal State Locking:** Once an alert reaches `RESOLVED`, it cannot be modified or reverted (`existing().status != 'RESOLVED'`).
- **Zero Public Access:** Deny-by-default rule (`allow read, write: if false`) blocks all unauthenticated or unmatched requests.

---

## 2. Tested Security Rules Scenarios

| Scenario | Rule Logic | Outcome |
|---|---|---|
| **Unauthenticated Request** | `isSignedIn()` check fails | REJECTED |
| **Patient Accessing Foreign Record** | `request.auth.uid in authorizedUids` check fails | REJECTED |
| **Invalid Physiological Bounds** | `isValidVitalObservation()` fails | REJECTED |
| **Reverting Resolved Alert** | Terminal state check fails | REJECTED |
| **Attempted Admin Role Escalation** | `workspaceRole` validation fails | REJECTED |
