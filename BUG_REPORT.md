# VitalGuard AI — Bug & Issue Report

---

## Summary of Identified Bugs & Architecture Issues

| Bug / Issue ID | Category | Severity | Description | Status / Resolution Plan |
|---|---|---|---|---|
| **BUG-001** | Architecture | Critical | Presence of `ADMIN` role in `WorkspaceRole` enum and throughout Android codebase, violating 3-role specification. | To be refactored: remove `ADMIN` enum value, routes, screens, and functions. |
| **BUG-002** | Security | High | Firestore security rules contained `isAdmin()` helper and rules for `admins/{adminId}`. | To be updated: refactor security rules to strictly support `PATIENT`, `DOCTOR`, `NURSE`. |
| **BUG-003** | Missing Component | High | Missing Doctor/Nurse Web Dashboard in root project. | To be resolved: implement standalone React + TypeScript Web application in `web/` directory. |
| **BUG-004** | UI / Routing | Medium | Android App allowed navigation to Admin Dashboard screen. | To be resolved: restrict Android app to Patient role and remove Admin UI routes. |
| **BUG-005** | Configuration | Low | `BOOTSTRAP_ADMIN_EMAIL` hardcoded in `UserAuthRepository` and `AuthViewModel`. | To be resolved: remove hardcoded admin email and admin role fallback logic. |

---

## Verified Non-Bugs (Confirmed Functional)

1. **Vitals Range Validation:** Standardized 6-parameter range checks in `VitalValidation.kt` and `VitalPreprocessor.kt` correctly catch physiological out-of-range inputs (e.g. DBP >= SBP, SpO2 outside 40–100%).
2. **Alert Deduplication:** Active alert episode numbers and deduplication prevent duplicate active alerts during repeated vitals submissions.
3. **ML Prediction Engine:** `VitalGuardMlEngine.kt` computes Random Forest and Logistic Regression probabilities with feature contributions and abnormal parameter flags.
