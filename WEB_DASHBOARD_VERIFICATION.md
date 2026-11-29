# VitalGuard AI — Web Dashboard Verification Report

---

## 1. Stack & Build Verification

- **Location:** `C:/Users/ratho/Downloads/vitalguard-ai/web`
- **Technologies:** React 18, TypeScript 5, Vite, Tailwind CSS, Lucide Icons, Firebase JS SDK v10.12.
- **Build Output:** `web/dist/` (`index.html`, `index-*.js`, `index-*.css`).
- **Build Status:** SUCCESS (`npm run build` completed cleanly).

---

## 2. Workflows & Role Boundaries Verified

### Nurse Workspace
- **Patient Registration:** Register patient with Code, Name, Age, Ward, and Attending Doctor (`PatientModal.tsx`).
- **Doctor Assignment:** Link patient to attending physician.
- **Bedside Vitals Capture:** Record 6 vitals and trigger instant ML prediction (`RecordVitalsModal.tsx`).

### Doctor Workspace
- **High-Risk Filter:** Filter patient roster by `HIGH RISK` or `MODERATE RISK`.
- **Explainable AI Breakdown:** Inspect SHAP feature contributions and abnormal signal flags.
- **Alert Triage:** Acknowledge new alerts and resolve alerts with mandatory clinical notes (`AlertTriageModal.tsx`).
