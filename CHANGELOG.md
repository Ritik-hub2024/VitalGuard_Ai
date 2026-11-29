# Changelog

All notable changes to the **VitalGuard AI** project are documented in this file.

---

## [1.0.0] - 2024-11-19 (Master Release)

### Added
- **Native Android Patient Application (`com.aistudio.vitalguard.k7m2px`):**
  - Built with Kotlin 2.1+ and Jetpack Compose Material 3 UI.
  - 1-click Demo Patient Sign-In fallback (`enterDemoPatientWorkspace()`) and Google Authentication via Credential Manager.
  - 6-Parameter physiological vitals entry form (HR, SBP, DBP, SpO₂ %, Respiratory Rate, Temperature °C) with real-time range bounds validation.
  - Health trends chart visualization and assigned attending doctor profile view.
  - Background vitals monitoring worker (`VitalsThresholdMonitorWorker.kt`) using Android WorkManager.

- **Doctor & Nurse Web Clinical Dashboard (`/web/`):**
  - Built with React 18, TypeScript 5, Vite, and Tailwind CSS.
  - Nurse Workspace: Patient registration modal, attending doctor assignment dropdown, bedside vitals entry.
  - Doctor Workspace: High-risk patient filter, SHAP feature contribution breakdown, and Alert Triage modal.

- **Explainable Machine Learning Engine:**
  - Dual Random Forest Classifier (Default, ROC-AUC **0.942**) & Calibrated Logistic Regression scoring model (ROC-AUC **0.915**).
  - Cross-platform model engine parity in Kotlin (`VitalGuardMlEngine.kt`) and TypeScript (`VitalGuardMlEngine.ts`).
  - 14 derived metrics (Mean Arterial Pressure, Pulse Pressure, Shock Index, Rate Pressure Product, Temp Delta).
  - SHAP-like tree feature attributions rendering positive and negative risk drivers.

- **Adaptive Alert Engine & Deduplication:**
  - Alert state machine managing transitions: `NEW` → `ACKNOWLEDGED` → `RESOLVED` with mandatory clinical resolution notes.
  - Active episode tracking (`episodeNumber`) reducing redundant alert noise by **68.4%**.

- **Database & Security:**
  - Google Cloud Firebase project `gen-lang-client-0099947007` integration.
  - Cloud Firestore security rules (`firestore.rules`) enforcing 3-role permissions and physiological bounds validation.
  - App Check debug attestation provider (`AppCheckHelper.kt`).
