# VitalGuard AI — Firebase Security & Privacy Documentation

---

## 1. Security Overview

VitalGuard AI enforces strict role-based access control and field validation at the database level using Cloud Firestore Security Rules (`firestore.rules`).

Security mechanisms implemented:
1. **Deny-by-Default Net:** Unmatched document paths are denied (`allow read, write: if false`).
2. **Authorized Member Checks:** Data reads and updates require `request.auth.uid in resource.data.authorizedUids` or `ownerId == request.auth.uid`.
3. **Role Validation:** Enforces strict 3-role enumeration (`workspaceRole in ['PATIENT', 'NURSE', 'DOCTOR']`).
4. **Physiological Bound Checking:** Enforces valid clinical bounds on write operations (e.g. `diastolicBp < systolicBp`, `spo2 >= 40 && spo2 <= 100`).
5. **Terminal State Locking:** Once an alert state reaches `RESOLVED`, it becomes an immutable audit document (`existing().status != 'RESOLVED'`).

---

## 2. Tested Security Scenarios

| Scenario | Rule Logic | Verified Result |
|---|---|---|
| **Unauthenticated Request** | `isSignedIn()` fails | ACCESS DENIED |
| **Patient Reading Foreign Data** | `request.auth.uid in authorizedUids` fails | ACCESS DENIED |
| **Invalid Vitals Bounds (DBP > SBP)** | `isValidVitalObservation()` validation fails | WRITE REJECTED |
| **Alert Reversion (`ACKNOWLEDGED` → `NEW`)** | State regression guard fails | UPDATE REJECTED |
| **Attempted Admin Role Escalation** | `workspaceRole` restricted to 3 roles | UPDATE REJECTED |
