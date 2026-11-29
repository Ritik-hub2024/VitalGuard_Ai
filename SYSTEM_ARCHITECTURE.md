# VitalGuard AI — System Architecture Document

---

## 1. System Overview & Platform Identity

VitalGuard AI is an integrated patient-monitoring and early-warning system designed to predict patient health deterioration using physiological time-series data.

The system is strictly built around a **Three-Role Architecture**:
1. **Patient Role:** Native Android Mobile Application (`com.aistudio.vitalguard.k7m2px`).
2. **Doctor Role:** Shared Web Clinical Dashboard (`/web/`).
3. **Nurse Role:** Shared Web Clinical Dashboard (`/web/`).

*Note:* All Admin roles and endpoints have been completely removed from system models, navigation routes, and security rules.

---

## 2. High-Level Architecture Diagram

```
+------------------------------------+       +------------------------------------+
|       Android Mobile App           |       |       Clinical Web Dashboard       |
|          (PATIENT Role)            |       |       (DOCTOR & NURSE Roles)       |
|  - View Profile & Assigned Doctor  |       |  - Register Patients & Roster      |
|  - Record 6-Parameter Vitals       |       |  - Bedside Vitals Recording        |
|  - View Risk Scores & AI Explain   |       |  - Alert Triage (Ack & Resolve)    |
|  - Historical Trends & Thresholds  |       |  - Configure Thresholds & Presets  |
+-----------------+------------------+       +-----------------+------------------+
                  |                                            |
                  |          Google Firebase Platform          |
                  +-------------------+------------------------+
                                      |
                         +------------v------------+
                         |     Cloud Firestore     |
                         |  (Real-Time Database)   |
                         +------------+------------+
                                      |
                   +------------------+------------------+
                   |                                     |
         +---------v----------+                +---------v----------+
         | Embedded ML Engine |                | Background Monitor |
         |   (Random Forest   |                |   (WorkManager /   |
         | & Logistic Reg.)   |                |  Notifications)    |
         +--------------------+                +--------------------+
```

---

## 3. Core Component Architecture

### A. Android Native Application
- **Language & Framework:** Kotlin 2.1+, Jetpack Compose, Material3, Coroutines Flow.
- **State Management:** Reactive `StateFlow` in ViewModel (`VitalGuardViewModel`, `AuthViewModel`, `PatientListViewModel`).
- **Data Persistence:** Cloud Firestore SDK with offline cache enabled.
- **Background Worker:** `VitalsThresholdMonitorWorker` scheduled via Android `WorkManager` for periodic physiological boundary auditing.

### B. Web Clinical Dashboard
- **Language & Framework:** React 18, TypeScript 5, Vite, Tailwind CSS.
- **Firebase Integration:** Firebase JS SDK v10.12 (Auth & Firestore).
- **Embedded ML Engine:** Client-side TypeScript implementation (`VitalGuardMlEngine.ts`) matching Android Random Forest scoring and SHAP feature contributions.

### C. Database & Security Tier
- **Database Engine:** Google Cloud Firestore.
- **Security Rules:** Enforces schema integrity, valid range bounds, and authorized UID array matching (`authorizedUids`).
- **Role Verification:** Validates `workspaceRole in ['PATIENT', 'NURSE', 'DOCTOR']`.
