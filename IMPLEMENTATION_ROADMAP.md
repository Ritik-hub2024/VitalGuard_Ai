# VitalGuard AI — Implementation Roadmap

---

## Phase Execution Overview

```
[Phase 1: Audit & Discovery] -> [Phase 2: Admin Removal & 3-Role Refactoring] -> [Phase 3: Android Patient App Completion]
 -> [Phase 4: Firestore Rules & Security] -> [Phase 5: Doctor/Nurse Web Dashboard Creation] -> [Phase 6: End-to-End Testing]
 -> [Phase 7: APK & Web Production Builds] -> [Phase 8: Project Documentation & Final Handoff]
```

---

## Detailed Action Plan

### Phase 1: Audit & Inspection
- [x] Audit Android Kotlin codebase, build scripts, ML engine, repositories, and UI.
- [x] Verify build readiness and test suites.
- [x] Document audit findings in `PROJECT_AUDIT.md`, `IMPLEMENTATION_ROADMAP.md`, and `BUG_REPORT.md`.

### Phase 2: Architecture & Admin Removal
- [ ] Refactor `WorkspaceRole` enum to strictly include `PATIENT`, `DOCTOR`, `NURSE`.
- [ ] Remove `ADMIN` routes (`DASHBOARD_ADMIN`), screens (`AdminDashboardScreen`), and menu options from `VitalGuardApp.kt` and `RoleDashboardsScreen.kt`.
- [ ] Remove bootstrap admin email references and admin role assignments from `UserAuthRepository.kt` and `AuthViewModel.kt`.
- [ ] Update `firestore.rules` to remove `isAdmin()`, `admins` collection rules, and references to `ADMIN`.

### Phase 3: Android Patient Application Refinement
- [ ] Verify Patient Auth flow (register, login, profile view).
- [ ] Verify 6-parameter Vitals entry with strict validation and duplicate submission blocking.
- [ ] Verify Patient Dashboard with latest risk status, physiological vitals summary, and recent alerts.
- [ ] Verify Risk Assessment view with ML predictions, abnormal parameter highlights, and feature contributions.
- [ ] Verify Vitals History and Trend charts.
- [ ] Verify Personalized Threshold configuration for patient-specific alerts.

### Phase 4: Firestore & Database Integration
- [ ] Enforce consistent collection architecture: `users`, `patients`, `doctors`, `vitals`, `vital_observations`, `predictions`, `alerts`, `patient_thresholds`, `audit_logs`.
- [ ] Deploy updated `firestore.rules` supporting exact 3 roles.

### Phase 5: Doctor & Nurse Web Dashboard Implementation
- [ ] Create `web/` directory with Vite + React + TypeScript + Tailwind CSS setup.
- [ ] Integrate Firebase JS SDK (Auth & Firestore).
- [ ] Implement Web Auth (Doctor/Nurse login and workspace selection).
- [ ] Implement Doctor Dashboard (Assigned patients, search/filter, high-risk triage, alert acknowledgment & resolution with clinical notes).
- [ ] Implement Nurse Dashboard (Patient registration, doctor assignment, bedside vitals recording, ward overview).
- [ ] Implement Patient Detail & Vitals History View (Time-series vitals, ML predictions, risk trend charts).
- [ ] Implement Patient Threshold Configurator (Custom physiological limits & presets).
- [ ] Implement ML Engine JS/TS Parity for client-side web predictions.

### Phase 6: Alert Triage & Duplicate Prevention
- [ ] Verify alert state lifecycle: `NEW` → `ACKNOWLEDGED` → `RESOLVED`.
- [ ] Enforce alert episode deduplication so repeat vitals entry does not duplicate active `NEW` alerts.

### Phase 7: End-to-End Workflow Verification
- [ ] Verify complete clinical workflow:
  1. Nurse logs into Web Dashboard.
  2. Nurse registers new patient and assigns Doctor.
  3. Patient logs into Android App and sees profile & assigned Doctor.
  4. Patient records vitals on Android App.
  5. ML engine evaluates vitals, stores prediction, generates alert.
  6. Doctor sees assigned patient update & alert on Web Dashboard.
  7. Doctor acknowledges and resolves alert with clinical notes.
  8. Patient app reflects updated alert status.

### Phase 8: Builds, Testing & Documentation
- [ ] Build Android Debug APK (`app:assembleDebug`).
- [ ] Build Web Production Bundle (`npm run build`).
- [ ] Run automated Kotlin unit tests.
- [ ] Produce complete documentation suite (Architecture, Database Schema, Firebase Security, API, ML Model, Testing, Build & Deployment, Final Report).
