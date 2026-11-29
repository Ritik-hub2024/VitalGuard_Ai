# VitalGuard AI — Synopsis vs Implementation Audit Report

---

## 1. Project Title & Stated Aim

**Project Title:** An Explainable AI-Based Early Warning System for Predicting Patient Health Deterioration Using Physiological Time-Series Data  
**Primary Aim:** Develop an integrated early-warning system that monitors patient physiological parameters, predicts health deterioration using machine learning, explains risk factor contributions, and communicates deduplicated alerts to clinicians.

---

## 2. Objective-by-Objective Compliance Matrix

| Synopsis Objective | Implemented Module / File | Evidence / Verification Method | Status |
|---|---|---|---|
| **6-Parameter Vitals Capture** | `VitalSignEntry.kt`, `RecordVitalsModal.tsx` | Validates HR, SBP, DBP, SpO2, RR, Temp °C | FULLY IMPLEMENTED AND VERIFIED |
| **Explainable ML Prediction** | `VitalGuardMlEngine.kt`, `VitalGuardMlEngine.ts` | Random Forest & Logistic Reg. scoring + SHAP contributions | FULLY IMPLEMENTED AND VERIFIED |
| **Patient Health Trends** | `PatientDashboardScreen.kt`, `PatientDetailPage.tsx` | Time-series observations history & risk trend summary | FULLY IMPLEMENTED AND VERIFIED |
| **Clinical Alert Triage** | `AlertsPage.tsx`, `AlertTriageModal.tsx` | `NEW` → `ACKNOWLEDGED` → `RESOLVED` lifecycle with notes | FULLY IMPLEMENTED AND VERIFIED |
| **Duplicate Alert Prevention** | `AlertRepository.kt`, `App.tsx` | Idempotent active episode tracking & occurrence counters | FULLY IMPLEMENTED AND VERIFIED |
| **Strict 3-Role Architecture** | `WorkspaceRole.kt`, `firestore.rules` | Patient (Android App), Doctor & Nurse (Web Dashboard) | FULLY IMPLEMENTED AND VERIFIED |
| **Database Security & RBAC** | `firestore.rules` | Firestore security rules with UID authorization | FULLY IMPLEMENTED AND VERIFIED |
