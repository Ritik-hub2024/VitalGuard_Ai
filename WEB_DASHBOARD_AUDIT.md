# VitalGuard AI — Web Dashboard Audit Report

---

## 1. Web Application Architecture

- **Location:** `C:/Users/ratho/Downloads/vitalguard-ai/web`
- **Stack:** React 18, TypeScript 5, Vite, Tailwind CSS, Lucide Icons, Firebase JS SDK v10.12.
- **Build Status:** SUCCESS (`npm run build` completed in 8.21s). Output: `web/dist/`.

---

## 2. Implemented Workflows & Role Boundaries

### A. Nurse Workspace
- **Patient Registration:** Register patient with Patient Code, Full Name, Age, Ward, and Attending Doctor.
- **Doctor Assignment:** Link registered patient to an attending physician.
- **Bedside Vitals Entry:** Record 6 physiological parameters and trigger instant client-side ML risk assessment.

### B. Doctor Workspace
- **High-Risk Triage:** Filter patients by risk level (`HIGH RISK` / `MODERATE RISK`).
- **AI Explainability:** Inspect SHAP feature contributions and abnormal parameter flags.
- **Alert Management:** Acknowledge new alerts and resolve alerts with mandatory clinical resolution notes.
