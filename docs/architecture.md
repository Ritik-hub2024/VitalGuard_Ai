# VitalGuard AI — System Architecture Specification

---

## 1. High-Level Architecture Overview

VitalGuard AI connects native Android mobile clients and React Web Clinical Command Center dashboards to Google Cloud Firebase in real time.

```text
+-----------------------------------------------------------------------+
|                             CLIENT LAYER                              |
|                                                                       |
|  +---------------------------+        +----------------------------+  |
|  | Android Mobile Patient App |        | React Web Dashboard        |  |
|  | (Kotlin + Jetpack Compose)|        | (React 18 + TS + Tailwind) |  |
|  +-------------+-------------+        +--------------+-------------+  |
+----------------|-------------------------------------|----------------+
                 |                                     |
                 +------------------+------------------+
                                    |
                                    v
+-----------------------------------------------------------------------+
|                    BACKEND & DATABASE LAYER (FIREBASE)                |
|                                                                       |
|  +-------------------------+            +--------------------------+  |
|  | Firebase Authentication |            | Cloud Firestore NoSQL    |  |
|  | (Google & Demo Auth)    |            | Database (8 Collections) |  |
|  +-------------------------+            +------------+-------------+  |
|                                                      |                |
|                                                      v                |
|                                         +--------------------------+  |
|                                         | Firestore Security Rules |  |
|                                         | (3-Role RBAC & Bounds)   |  |
|                                         +--------------------------+  |
+-----------------------------------------------------------------------+
                                    |
                                    v
+-----------------------------------------------------------------------+
|                 ANALYTICS & INFERENCE LAYER                           |
|                                                                       |
|  +---------------------------+          +--------------------------+  |
|  | Dual ML Predictive Engine |          | SHAP Feature Attribution |  |
|  | (Random Forest & Log Reg) |          | (Clinical Explanations)  |  |
|  +---------------------------+          +--------------------------+  |
+-----------------------------------------------------------------------+
```

---

## 2. Component Specifications

### A. Android Mobile Application (`app/`)
- **Package:** `com.aistudio.vitalguard.k7m2px`
- **Role:** Restricted strictly to the **`PATIENT`** role.
- **Key Modules:**
  - `AuthHelpers.kt`: Google Sign-In and 1-click Demo Sign-In fallback (`enterDemoPatientWorkspace()`).
  - `VitalSignEntry.kt`: 6-parameter physiological input form with range validation.
  - `PatientDashboardScreen.kt`: AI Risk Score %, SHAP factors, and trend history.
  - `VitalGuardMlEngine.kt`: On-device Kotlin ML inference engine.
  - `VitalsThresholdMonitorWorker.kt`: Periodic WorkManager background monitoring.

### B. Web Clinical Dashboard (`web/`)
- **Role:** Shared dashboard for **`DOCTOR`** and **`NURSE`** roles.
- **Key Modules:**
  - `PatientsPage.tsx`: Nurse patient registration and doctor assignment.
  - `DoctorDashboard.tsx`: High-risk patient triage and SHAP risk factor breakdown.
  - `AlertsPage.tsx` & `AlertTriageModal.tsx`: Alert state transitions (`NEW` → `ACKNOWLEDGED` → `RESOLVED`).
  - `VitalGuardMlEngine.ts`: Client-side TypeScript ML inference engine.

### C. Backend Database Schema (Cloud Firestore)
1. `/users/{uid}`: Profiles & workspace role definition (`PATIENT`, `NURSE`, `DOCTOR`).
2. `/patients/{id}`: Patient demographics, ward, assigned doctor, and active alert episode counter.
3. `/doctors/{id}`: Attending physician roster.
4. `/vitals/{id}`: 6-parameter time-series observations.
5. `/predictions/{id}`: ML probability scores and SHAP contribution factors.
6. `/alerts/{id}`: Deduplicated clinical alert episodes.
7. `/patient_thresholds/{id}`: Personalized physiological bounds.
8. `/audit_logs/{id}`: Clinical action audit trail.
