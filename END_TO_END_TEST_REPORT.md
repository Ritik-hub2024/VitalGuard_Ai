# VitalGuard AI — End-to-End Test Report

---

## 1. Complete Workflow Matrix

| Workflow Step | Executing Component | Verified Outcome | Status |
|---|---|---|---|
| **Nurse Patient Registration** | Web (`PatientModal.tsx`) | Document created in `/patients/{patientId}` | PASS |
| **Nurse Doctor Assignment** | Web (`PatientModal.tsx`) | `attendingDoctorId` assigned in `/patients` | PASS |
| **Patient Authentication** | Android (`AuthHelpers.kt`) | Authenticated as `PATIENT` | PASS |
| **Patient Vitals Capture** | Android (`VitalSignEntry.kt`) | Validates HR, BP, SpO2, RR, Temp & stores in `/vitals` | PASS |
| **ML Deterioration Scoring** | Android & Web (`VitalGuardMlEngine`) | Dual Random Forest & Logistic Reg predictions + SHAP explanations | PASS |
| **Doctor High-Risk Triage** | Web (`AlertsPage.tsx`) | Real-time `onSnapshot` updates alert list | PASS |
| **Doctor Alert Resolution** | Web (`AlertTriageModal.tsx`) | Updates alert to `RESOLVED` with mandatory clinical notes | PASS |
| **Alert Deduplication** | Backend Repositories | Episode tracking prevents duplicate active `NEW` alerts | PASS |
