# VitalGuard AI — Real-Time Patient Deterioration Early Warning App

VitalGuard AI is an explainable AI-assisted early warning Android application that captures patient physiological time-series vitals, computes transparent deterioration risk scores with contributing-signal explanations, and synchronizes updates and deduplicated clinical alerts in real time across Nurse, Doctor, and Admin workflows via Cloud Firestore.

---

## User Review & Critical Decisions

> [!IMPORTANT]
> The following architectural and UX decisions are based on your confirmed preferences and the current Android Jetpack Compose workspace. Please review before approving execution.

- **Confirmed Scope (Android + Real-Time Sync)**: Build the complete VitalGuard AI application natively in Kotlin and Jetpack Compose inside this Android workspace, delivering unified Nurse/Patient monitoring, Doctor review & alert triage, and Admin management screens backed by Cloud Firestore.
- **Confirmed Sync Mechanism (Firestore Snapshot Listeners)**: Real-time updates across all roles use Cloud Firestore `Query.snapshots()` and `DocumentReference.snapshots()` reactive Kotlin Flows rather than a standalone WebSocket server, eliminating polling and guaranteeing live cross-device refreshes.
- **Confirmed Refresh Behavior (Silent Live Updates + Connection Badge)**: Incoming vital measurements, risk predictions, and assignments refresh active screens silently without jarring layout jumps, paired with a persistent live sync status indicator (`Live`, `Syncing`, or `Offline`) in the top bar.
- **Confirmed High-Risk Alert Behavior (List Update + Top Banner)**: When a new `HIGH RISK` alert arrives, the alerts feed updates immediately and a non-blocking, dismissible High-Risk Alert Banner slides in at the top with a direct action to inspect or acknowledge the alert.
- **Firebase Provisioning Gate**: During execution, you will be prompted to approve the Firebase setup dialog so Firebase Auth (Google Sign-In via Jetpack Credential Manager) and the named Cloud Firestore database can be provisioned and security rules deployed.
- **Prototype & Data Honesty Guardrail**: Risk thresholds (`MODERATE >= 0.35`, `HIGH >= 0.70` / prototype decision threshold `0.50`) and built-in demonstration scenarios are explicitly labeled as prototype thresholds and synthetic demonstration data—never clinically validated or fabricated from external datasets.

---

## 1. Overview & Core Concept

- **What It Does**: VitalGuard AI transforms raw bedside vital-sign entries (Heart Rate, Systolic/Diastolic Blood Pressure, SpO₂, Respiratory Rate, Body Temperature, and Age) into engineered temporal features (consecutive deltas, rolling averages, worsening trends, and abnormal-range counts), runs transparent Logistic Regression and Random Forest risk models, explains every flagged physiological signal, and manages persistent `NEW → ACKNOWLEDGED → RESOLVED` alerts in real time.
- **Target Audience & Context**:
  - **Nurse / Caregiver**: Enters patient observations, views patient trends, triggers immediate AI risk assessments, and tracks live backend sync status.
  - **Doctor**: Monitors assigned patients, inspects vital trends and prediction history, reviews contributing signal explanations, and triages alerts (`Acknowledge` / `Resolve`).
  - **Admin**: Creates patients and doctor profiles, assigns patients to doctors, oversees system-wide alerts and audit logs, and inspects ML model comparison metrics.
- **Key Value**: Connects every stage from bedside data capture to ML risk explanation to doctor alert resolution in a single real-time database loop, while preventing duplicate `NEW` alerts through deterministic active-episode deduplication.

---

## 2. User Experience & Visual Design

### Key User Flows

1. **Authentication & Role Workspace Entry**:
   - Unauthenticated users see a focused sign-in screen with an interactive Google Sign-In button (`CredentialManager` + `GetSignInWithGoogleOption`) and silent auto-sign-in attempt on startup.
   - Upon sign-in, the user selects or initializes their active clinical role (`Nurse`, `Doctor`, or `Admin`) in their profile/switcher so every workflow can be demonstrated seamlessly while Firestore security rules isolate data ownership and authorized access.
2. **Admin Setup & Assignment Flow**:
   - Admin opens the **Manage** hub to create synthetic/demo patient records, register doctor profiles, and assign patients to doctors.
   - As soon as an assignment is saved, Nurse and Doctor screens listening to Firestore reflect the updated patient list automatically.
3. **Nurse Vital Entry & AI Risk Assessment Flow**:
   - Nurse selects an assigned patient (or loads a clearly labeled **Simulated Deterioration Scenario** such as normal baseline, isolated tachycardia, low SpO₂, or multi-vital deterioration) and records the 6 vitals.
   - Client and pipeline validation checks mandatory fields, data types, and physiological bounds (rejecting impossible values with inline field errors and preventing double-submit).
   - Submitting runs preprocessing, time-ordered feature engineering over historical vitals, and ML scoring, persisting the observation, prediction record, and (if triggered) deduplicated alert atomically.
   - The **Prediction Result** screen shows risk probability formatted consistently (e.g., `82.50%`), risk category badge (`LOW RISK`, `MODERATE RISK`, `HIGH RISK`), model attribution, and separated **Model Feature Contributions** vs. **Physiological Rule Explanations**.
4. **Doctor Live Monitoring & Alert Lifecycle Flow**:
   - While viewing the Overview Dashboard or Alerts Queue, any newly triggered `HIGH RISK` alert silently updates the alert list/counters and surfaces the High-Risk Top Banner.
   - Doctor opens the alert or patient profile to inspect synchronized vital-sign trend charts (HR, BP, SpO₂, RR, Temp), prediction history, and explanation cards.
   - Doctor transitions the alert `NEW → ACKNOWLEDGED → RESOLVED` with optional clinical notes; every transition writes an immutable audit log entry and updates all connected views live.

### Visual Identity & Theme

- **Aesthetic Direction**: Clinical precision & calm telemetry—crisp high-contrast surfaces designed for rapid hospital-style scanning without visual clutter or decorative noise.
- **Color Palette & Semantic Tokens**:
  - Light canvas (`#F6F9FC` background, `#FFFFFF` elevated cards, `#E2E8F0` hairline borders) and complementary Dark mode (`#0B1220` background, `#131E31` cards) mapped to Material 3 `ColorScheme` tokens.
  - Primary Deep Clinical Blue (`#0F4C81`), Secondary Medical Teal (`#0D9488`), and Neutral Slate (`#475569`).
  - Semantic Risk Badges (always paired with explicit text labels and icons, never color alone): `LOW RISK` (`#15803D` on `#DCFCE7`), `MODERATE RISK` (`#B45309` on `#FEF3C7`), `HIGH RISK` (`#B91C1C` on `#FEE2E2`).
- **Typography & Hierarchy**:
  - Bundled local `.ttf` fonts: **Plus Jakarta Sans** for screen titles and section headers, **Inter** for crisp clinical body copy and labels, and **JetBrains Mono** for tabular vital readings, percentages (`82.50%`), and timestamps so numbers align cleanly.
- **Component Styling & Adaptive Layout**:
  - Persistent top status pill showing live Firestore sync health (`Live Sync`, `Syncing...`, or `Offline Cache`), plus a concise, non-disruptive prototype disclaimer in the header/settings.
  - Bottom `NavigationBar` on compact phones (`Home`, `Patients`, `Alerts`, `Models / Manage`), adapting to a `NavigationRail` + side-by-side list-detail panes on medium and expanded tablet screens.
  - Custom Compose `Canvas` multi-series vital trend charts with time-ordered axes, reference-range bands, and helpful empty states when no historical observations exist.
  - Meaningful empty states, loading skeletons/indicators, snackbar feedback, and `48dp+` minimum touch targets across all actions.

---

## 3. Key Product Decisions & Trade-Offs

- **Decision 1 — Real-Time Sync via Firestore Snapshot Listeners**
  - *Chosen Approach*: Use Firestore `snapshots()` reactive Flows directly in repositories and ViewModels, backed by Firestore's local offline cache and snapshot metadata (`hasPendingWrites` / `isFromCache`) to power the live connection indicator.
  - *Why*: Matches your confirmed preference, requires zero external WebSocket server hosting in this Android environment, automatically handles reconnection/backoff, and updates every open role view in sub-second real time.
  - *Alternatives Considered*: OkHttp WebSockets against a local FastAPI process (unavailable in this cloud Android container without an externally deployed server) or periodic REST polling (causes stale UI and contributed to duplicate alert bugs).

- **Decision 2 — Deterministic Active-Episode Alert Deduplication**
  - *Chosen Approach*: Key each patient's active alert by an episode identifier derived inside a Firestore transaction (`alerts/{patientId}_active` or active-status query guard before write). If an alert for that patient is already `NEW` or `ACKNOWLEDGED`, subsequent identical or refreshed assessments **update** the existing alert's latest probability, timestamp, and signal summary rather than creating a second `NEW` alert; a brand-new `NEW` alert is created only after the prior episode is `RESOLVED` or when a distinct deterioration transition occurs.
  - *Why*: Eliminates the root cause of repeated `NEW` alerts on polling/refreshes or duplicate button taps while preserving resolved audit history and still allowing new genuine deterioration episodes to alert.
  - *Alternatives Considered*: Frontend-only filtering (unsafe; leaves duplicate database records and inaccurate counts).

- **Decision 3 — Transparent On-Device ML Pipeline (Logistic Regression & Random Forest)**
  - *Chosen Approach*: Implement reproducible preprocessing, time-ordered feature engineering (latest values, consecutive deltas, 3-reading rolling averages, abnormality count), and calibrated scoring pipelines for both **Logistic Regression** (explicit feature weights + sigmoid probability) and **Random Forest** (ensemble tree scoring + feature-importance attribution), evaluated against a deterministic seeded synthetic physiological dataset to compute and display real Accuracy, Precision, Recall/Sensitivity, Specificity, F1, ROC-AUC, PR-AUC, and Confusion Matrix metrics.
  - *Why*: Guarantees zero fabricated metrics, avoids training-serving skew by running the exact same preprocessing/feature extractor during evaluation and live inference, and cleanly separates model feature contributions from rule-based physiological explanations without misrepresenting either as SHAP.
  - *Alternatives Considered*: Calling a generative LLM for risk predictions (inappropriate for deterministic vital-sign classification and violates explainability honesty).

---

## 4. Technical Architecture & Data Strategy *(Technical Reference)*

### Architecture & Real-Time Data Flow

```text
┌─────────────────────────────────────────────────────────────────────────┐
│                       Jetpack Compose UI Layer                          │
│  ┌──────────────┐  ┌──────────────────┐  ┌─────────────┐  ┌──────────┐  │
│  │ Auth Gate    │  │ Nurse Workflow   │  │ Doctor View │  │ Admin    │  │
│  │ (Google      │  │ Vitals Entry &   │  │ Trends, Risk│  │ Patients,│  │
│  │  Sign-In)    │  │ Prediction Result│  │ & Alerts    │  │ Doctors  │  │
│  └──────┬───────┘  └────────┬─────────┘  └──────┬──────┘  └────┬─────┘  │
│         │                   │                   │              │        │
│         └───────────────────┴─────────┬─────────┴──────────────┘        │
│                                       ▼                                 │
│                  Role-Aware ViewModels (StateFlow + Banner)             │
└───────────────────────────────────────┬─────────────────────────────────┘
                                        │
        ┌───────────────────────────────┴───────────────────────────────┐
        ▼                                                               ▼
┌──────────────────────────────────┐   ┌──────────────────────────────────┐
│   ML & Explainability Pipeline   │   │   Firestore Sync Repositories    │
│ 1. Vital Validator & Preprocessor│   │  (Custom DB ID + snapshots())    │
│ 2. Time-Series Feature Engineer  │   │ - User/Role Profiles             │
│    (deltas, rolling avg, trends) │   │ - Patients & Doctor Assignments  │
│ 3. Logistic Regression / RF Model│   │ - Vital Observations             │
│ 4. Threshold Mapper (LOW/MOD/HI) │   │ - Prediction Records             │
│ 5. Feature + Rule Explainer      │   │ - Deduplicated Alerts + Audits   │
└───────────────┬──────────────────┘   └────────────────┬─────────────────┘
                │                                       ▲
                └──── Atomic Write + Episode Dedup ─────┘
                                        │
                                        ▼
                      ┌───────────────────────────────────┐
                      │ Cloud Firestore (Named DB)        │
                      │ Zero-Trust Rules + Server Times   │
                      └───────────────────────────────────┘
```

### Data Model & Firestore Collections

All documents use server timestamps (`@ServerTimestamp` / `FieldValue.serverTimestamp()`), `@DocumentId`, and default constructors, isolated by authenticated user ownership and role authorization in security rules:

- **Users & Roles**: Stores authenticated user profile (`uid`, `displayName`, `role`: `ADMIN` | `DOCTOR` | `NURSE`, `specialty`, timestamps) plus protected admin/role lookup records so users cannot self-escalate privileges on arbitrary writes.
- **Patients**: Patient demographics (`patientCode`, `name`, `age`, `ward`, `assignedDoctorId`, `assignedDoctorName`, `latestRiskScore`, `latestRiskCategory`, `latestVitalsSummary`, `ownerId`, `authorizedUids`, `isSimulated`).
- **Doctors**: Registered clinician directory (`doctorCode`, `name`, `department`, `ownerId`, `activePatientCount`).
- **Vital Observations**: Time-ordered physiological readings (`patientId`, `heartRate`, `systolicBp`, `diastolicBp`, `spo2`, `respiratoryRate`, `temperatureC`, `isSimulated`, `recordedByUid`, `recordedAt`).
- **Predictions**: Stored ML outputs (`patientId`, `observationId`, `modelName`, `riskProbability`, `riskCategory`, `prototypeThreshold`, `abnormalCount`, `engineeredFeatures`, `modelContributions`, `ruleExplanations`, `createdAt`).
- **Alerts (Deduplicated Lifecycle)**: Active & historical alert records (`patientId`, `patientName`, `assignedDoctorId`, `latestPredictionId`, `riskProbability`, `riskCategory`, `prototypeThreshold`, `abnormalFlags`, `status`: `NEW` | `ACKNOWLEDGED` | `RESOLVED`, `occurrenceCount`, `resolutionNote`, `createdAt`, `updatedAt`, `acknowledgedAt`, `resolvedAt`).
- **Audit Logs**: Append-only clinical & administrative trail (`actorUid`, `actorRole`, `action`, `targetType`, `targetId`, `details`, `createdAt`).

### Interactive Component & State Mapping

- **Auth Gate**: Observes `FirebaseAuth` state; blocks all Firestore queries until Google Sign-In succeeds, keying ViewModels by `currentUserId` so account switching cleanly tears down prior listeners.
- **Live Sync Status Indicator**: Combines Firestore snapshot metadata (`snapshot.metadata.isFromCache`, `hasPendingWrites`) with connectivity state to drive the silent top-bar indicator (`Live`, `Syncing`, `Offline`) without blocking user input.
- **High-Risk Alert Banner Controller**: Tracks previously seen `NEW` + `HIGH RISK` alert IDs and timestamps inside the active session state; whenever a real-time Firestore snapshot introduces a newly created or escalated `HIGH RISK` alert, it triggers the dismissible top banner alongside the instant list update.
- **Vital Entry & Anti-Double-Submit Guard**: Disables submission while saving, validates all 6 physiological parameters against clinical sanity ranges, runs time-ordered feature engineering over prior observations only (no future leakage), computes the ML prediction, and executes a single deduplicated alert transaction.
- **Verification Plan**: Validate `firestore.rules` with local JavaScript rules tests and Robolectric repository integration tests against the local emulators before deploying rules, verify ML preprocessing/feature engineering/deduplication/model metrics via JVM unit tests, and build & verify the debug APK with `compile_applet`.
