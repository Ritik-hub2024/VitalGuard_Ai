# VitalGuard AI — Patient Workflow Test Report

---

## 1. Authentication & Navigation Workflow

- **Google Sign-In:** Integrated in `AuthHelpers.kt` using Google Credential Manager.
- **Demo Patient Sign-In:** 1-click fallback in `AuthHelpers.kt` executing `Firebase.auth.signInAnonymously()`, initializing user profile in Firestore as `WorkspaceRole.PATIENT`, and navigating directly to `DASHBOARD_PATIENT`.
- **Session Restoration:** Verified `attemptAutoSignIn` in `AuthHelpers.kt` restores session automatically upon app launch when `currentUser != null`.

---

## 2. 6-Parameter Vitals Entry Verification

| Physiological Parameter | Valid Clinical Range | Input Validation Rule | Status |
|---|---|---|---|
| **Heart Rate (HR)** | 20–250 BPM | Rejects <20 or >250 BPM | VERIFIED |
| **Systolic BP (SBP)** | 40–280 mmHg | Rejects <40 or >280 mmHg | VERIFIED |
| **Diastolic BP (DBP)** | 20–180 mmHg | Rejects <20 or >180 mmHg & DBP >= SBP | VERIFIED |
| **Oxygen Saturation (SpO₂)** | 40–100 % | Rejects <40% or >100% | VERIFIED |
| **Respiratory Rate (RR)** | 4–70 rpm | Rejects <4 or >70 rpm | VERIFIED |
| **Body Temp (°C)** | 30.0–43.0 °C | Rejects <30°C or >43°C | VERIFIED |

---

## 3. UI Rendering & Feedback

- **Risk Score Display:** Renders exact risk probability percentage (e.g. `88%`), risk category badge (`HIGH RISK` / `MODERATE RISK` / `LOW RISK`), and SHAP feature contribution list.
- **Trend History:** Renders time-ordered 6-parameter observations and prediction summary.
