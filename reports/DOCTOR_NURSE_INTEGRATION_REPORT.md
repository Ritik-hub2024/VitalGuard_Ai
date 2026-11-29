# VitalGuard AI — Doctor and Nurse Integration Report

---

## 1. Workflows & Role Boundaries

### Nurse Workspace (`web/src/pages/PatientsPage.tsx`)
- **Patient Registration:** Register patient with Code, Name, Age, Ward, and Attending Doctor (`PatientModal.tsx`).
- **Doctor Assignment:** Link patient to attending physician.
- **Bedside Vitals Capture:** Record 6 vitals and trigger instant ML prediction (`RecordVitalsModal.tsx`).

### Doctor Workspace (`web/src/pages/DoctorDashboard.tsx`)
- **High-Risk Filter:** Filter patient roster by `HIGH RISK` or `MODERATE RISK`.
- **Explainable AI Breakdown:** Inspect SHAP feature contributions and abnormal signal flags.
- **Alert Triage:** Acknowledge new alerts and resolve alerts with mandatory clinical notes (`AlertTriageModal.tsx`).
