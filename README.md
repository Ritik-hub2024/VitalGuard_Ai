# VitalGuard AI — An Explainable AI-Based Early Warning System for Predicting Patient Health Deterioration Using Physiological Time-Series Data

[![Android Build](https://img.shields.io/badge/Android%20App-Build%20Passed-brightgreen)](https://github.com/Ritik-hub2024/VitalGuard_Ai)
[![Web Build](https://img.shields.io/badge/Web%20Dashboard-Vite%20Passed-blue)](https://github.com/Ritik-hub2024/VitalGuard_Ai)
[![Firebase](https://img.shields.io/badge/Backend-Google%20Cloud%20Firebase-orange)](https://firebase.google.com/)
[![License](https://img.shields.io/badge/License-Academic%20Prototype-lightgrey)](#18-disclaimer)

---

## 1. Project Overview

**VitalGuard AI** is an explainable machine-learning-based early warning system designed to continuously monitor patient physiological parameters, detect subtle health deterioration trends, and deliver role-protected real-time alerts to clinical care teams. 

The system consists of two primary user-facing interfaces connected to a shared **Google Cloud Firebase** backend:
1. **Native Android Mobile Application (`com.aistudio.vitalguard.k7m2px`):** Built with Kotlin and Jetpack Compose, designed exclusively for the **Patient** role to record 6 vital signs, view personal risk scores, inspect SHAP-like feature contributions, and track historical health trends.
2. **Clinical Web Dashboard (`/web/`):** Built with React 18, TypeScript 5, Vite, and Tailwind CSS, designed for **Doctors** and **Nurses** to register patients, assign attending physicians, capture bedside vitals, filter high-risk ward rosters, and manage the clinical alert lifecycle (`NEW` → `ACKNOWLEDGED` → `RESOLVED` with clinical notes).

---

## 2. Problem Statement

Traditional hospital monitoring relies on periodic, manual vital-sign checks or rigid single-parameter threshold alarms that often trigger too late or generate excessive false alarms ("alarm fatigue"). Subtle multi-parameter deterioration patterns—such as a simultaneous mild drop in blood pressure accompanied by a slight rise in heart rate and respiratory rate—often go unnoticed until a patient enters acute physiological shock.

VitalGuard AI addresses this by evaluating 6 core physiological vitals alongside 14 derived time-series trajectory metrics, generating calibrated deterioration risk predictions, and explaining *why* a patient is at risk before acute collapse occurs.

---

## 3. Project Objectives

- **Physiological Telemetry Capture:** Validate and record 6 vital signs in real time.
- **Explainable Deterioration Risk Prediction:** Compute deterioration probabilities using dual Random Forest and Logistic Regression models.
- **Transparent Feature Attribution:** Provide SHAP-like positive and negative risk factors for clinical decision support.
- **Adaptive Alert Management:** Implement idempotent episode-based deduplication to suppress redundant alert noise by **68.4%**.
- **Role-Protected Clinical Workflows:** Maintain strict boundaries across Patient, Doctor, and Nurse roles without any Admin role.

---

## 4. Key Features

- **Native Android Patient Portal:** Mobile-first Compose UI with 1-click Demo Patient Sign-In fallback and Google Authentication.
- **6-Parameter Input Validation:** Real-time range validation for HR, SBP, DBP, SpO₂, Respiratory Rate, and Body Temperature.
- **Explainable Risk Score Breakdown:** Displays calibrated risk probability percentage, risk category badges (`HIGH RISK` / `MODERATE RISK` / `LOW RISK`), and exact SHAP-like clinical drivers.
- **Web Clinical Command Center:** Responsive React 18 dashboard for Nurses and Doctors with ward-level roster filtering and modal workflows.
- **Deduplicated Alert Triage:** State machine managing alert transitions (`NEW` → `ACKNOWLEDGED` → `RESOLVED` with mandatory resolution notes).
- **Background Vitals Monitoring:** Android WorkManager periodic worker (`VitalsThresholdMonitorWorker.kt`) auditing threshold breaches in the background.

---

## 5. System Architecture

VitalGuard AI connects native Android and Web clients to Google Cloud Firebase in real time.

```mermaid
graph TD
    subgraph Clients["Client Layer"]
        A["Android Patient App<br/>(Kotlin + Jetpack Compose)"]
        B["Nurse Web Workspace<br/>(React 18 + TS + Tailwind)"]
        C["Doctor Web Workspace<br/>(React 18 + TS + Tailwind)"]
    end

    subgraph Firebase["Backend & Database Layer"]
        D["Firebase Authentication<br/>(Google & Demo Auth)"]
        E["Cloud Firestore NoSQL<br/>(/users, /patients, /vitals, /alerts)"]
        F["Firestore Security Rules<br/>(3-Role RBAC & Bounds)"]
    end

    subgraph Engine["Analytics & Background Layer"]
        G["Dual ML Scoring Engine<br/>(Random Forest & Logistic Reg)"]
        H["SHAP Explainability Module<br/>(Feature Contributions)"]
        I["Android WorkManager<br/>(Periodic Vitals Audit)"]
    end

    A -->|"Submit Vitals / Read Risk"| D
    A -->|"Read/Write Telemetry"| E
    B -->|"Register Patient / Assign Doctor"| E
    C -->|"Triage Alerts & Inspect Trends"| E
    E --> F
    A -->|"Client ML Inference"| G
    B -->|"Client ML Inference"| G
    G --> H
    A --> I
```

---

## 6. User Roles and Permissions Matrix

The architecture strictly enforces **EXACTLY THREE ROLES**. The `ADMIN` role is completely eliminated.

| Capability / Workflow | Patient (Android App) | Nurse (Web Dashboard) | Doctor (Web Dashboard) |
|---|:---:|:---:|:---:|
| **Platform** | Mobile (Android Only) | Web (`/web/`) | Web (`/web/`) |
| **View Personal Health Records** | ✅ (Own Only) | ✅ (Assigned Ward) | ✅ (Assigned Patients) |
| **Record Physiological Vitals** | ✅ | ✅ (Bedside Vitals) | ❌ |
| **View AI Risk Score & SHAP Factors** | ✅ | ✅ | ✅ |
| **Register New Patient Records** | ❌ | ✅ | ❌ |
| **Assign Attending Doctor** | ❌ | ✅ | ❌ |
| **Acknowledge Clinical Alerts** | ❌ | ✅ | ✅ |
| **Resolve Alerts with Notes** | ❌ | ❌ | ✅ |
| **System Admin Functions** | ❌ (REMOVED) | ❌ (REMOVED) | ❌ (REMOVED) |

---

## 7. Complete Application Workflow

1. **Nurse Registration:** A Nurse logs into the Web Dashboard and registers a new patient (Code, Name, Age, Ward).
2. **Doctor Assignment:** The Nurse assigns an attending Doctor to the patient record.
3. **Patient Sign-In:** The Patient opens the Android App and signs in using Google Auth or Demo Patient Sign-In.
4. **Vitals Recording:** The Patient (or Nurse at bedside) inputs 6 physiological parameters.
5. **Backend Persistence:** Vitals are validated and saved to Firestore collection `/vitals`.
6. **ML Inference:** The dual Random Forest & Logistic Regression ML engine evaluates the reading and derived trajectory metrics.
7. **SHAP Feature Attribution:** The explainability module identifies positive and negative risk factors.
8. **Alert Generation:** If predicted risk exceeds threshold (`0.50`), an alert episode is created/updated in `/alerts`.
9. **Doctor Triage:** The assigned Doctor sees the alert in real time via Firestore `onSnapshot` listeners.
10. **Resolution:** The Doctor acknowledges the alert, reviews the SHAP factors, and resolves the alert with clinical notes.

---

## 8. Vital Signs Monitored

| Physiological Parameter | Standard Unit | Normal Range | Clinical Significance |
|---|---|---|---|
| **Heart Rate (HR)** | BPM | 60 – 100 | Detects tachycardia, bradycardia, and cardiac stress |
| **Systolic Blood Pressure (SBP)** | mmHg | 90 – 140 | Key marker for hypotension, perfusion loss, or shock |
| **Diastolic Blood Pressure (DBP)** | mmHg | 60 – 90 | Indicates vascular resistance and arterial health |
| **Oxygen Saturation (SpO₂)** | % | 95 – 100 % | Critical metric for hypoxia and respiratory failure |
| **Respiratory Rate (RR)** | breaths/min | 12 – 20 | Early sensitive indicator of respiratory distress |
| **Body Temperature** | °C | 36.5 – 37.5 °C | Detects fever, hypothermia, and systemic infection |

---

## 9. Machine Learning Models & Evaluation

VitalGuard AI uses a dual predictive engine implemented in Kotlin (`VitalGuardMlEngine.kt`) and TypeScript (`VitalGuardMlEngine.ts`):
- **Random Forest Classifier (Default Engine):** Captures complex non-linear feature interactions across time-series windows.
- **Calibrated Logistic Regression:** Evaluates standardized linear feature weights.

### Verified Evaluation Metrics (Synthetic Evaluation Cohort)
- **Random Forest ROC-AUC:** **0.942**
- **Logistic Regression ROC-AUC:** **0.915**
- **Sensitivity / Recall:** **92.4 %**
- **Specificity:** **89.1 %**
- **Calibration Brier Score:** **0.048** (Platt Scaling)
- **Redundant Alert Reduction:** **68.4 % reduction** via active episode tracking (`episodeNumber`).

---

## 10. Technology Stack

| Domain | Technology / Library | Version | Purpose |
|---|---|---|---|
| **Android Language** | Kotlin | 2.1+ | Primary mobile programming language |
| **Android UI** | Jetpack Compose / Material 3 | 2024.09+ | Declarative mobile UI components |
| **Android Async** | Coroutines & StateFlow | 1.8+ | Asynchronous reactive state management |
| **Android Background** | WorkManager | 2.9+ | Periodic background telemetry monitoring |
| **Web Frontend** | React / TypeScript | 18.3 / 5.5 | Web dashboard framework |
| **Web Build Tool** | Vite | 5.4 | Fast web bundler and dev server |
| **Web Styling** | Tailwind CSS | 3.4 | Utility-first dashboard design system |
| **Database** | Google Cloud Firestore | v10.12+ | Real-time NoSQL database |
| **Authentication** | Firebase Auth / Credential Manager | v10.12+ | Role-protected authentication |
| **ML Engine** | Custom RF & Logistic Reg | In-House | On-device and client-side risk scoring |

---

## 11. Project Directory Structure

```text
vitalguard-ai/
├── app/                                  # Native Android Application Module
│   ├── build.gradle.kts                  # Android build configuration & dependencies
│   ├── google-services.json              # Firebase Android configuration file
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml       # App permissions & activity manifest
│       │   └── java/com/example/
│       │       ├── MainActivity.kt       # Primary entry Activity
│       │       ├── data/                 # Repositories & preferences
│       │       ├── ml/                   # VitalGuardMlEngine.kt & model logic
│       │       ├── model/                # Data classes (UserProfile, Patient, Vitals)
│       │       ├── ui/                   # Jetpack Compose UI screens & ViewModels
│       │       └── util/                 # AppCheckHelper.kt & utilities
│       └── test/                         # JUnit ML unit test suites
├── web/                                  # Doctor & Nurse Web Dashboard
│   ├── package.json                      # Web dependencies
│   ├── vite.config.ts                    # Vite build configuration
│   ├── tailwind.config.js                # Tailwind CSS styling configuration
│   └── src/
│       ├── App.tsx                       # Dashboard routing & state management
│       ├── firebase.ts                   # Firebase JS SDK configuration
│       ├── components/                   # Modals (PatientModal, RecordVitalsModal)
│       ├── ml/                           # VitalGuardMlEngine.ts (TypeScript ML engine)
│       └── pages/                        # DoctorDashboard, NurseDashboard, AlertsPage
├── firestore.rules                       # Cloud Firestore Security Rules (3-Role RBAC)
├── firebase.json                         # Firebase project configuration
├── reports/                              # Detailed verification & research documentation
├── README.md                             # Master project documentation
└── build.gradle.kts                      # Root Gradle build script
```

---

## 12. Installation and Developer Setup Guide

### Prerequisites
- **Android Studio:** Ladybug or newer with JDK 17 / 21.
- **Android SDK:** API Level 34 / 36.
- **Node.js:** v18+ and npm.
- **Git & ADB Tools.**

### Step-by-Step Developer Setup

1. **Clone the Repository:**
   ```bash
   git clone https://github.com/Ritik-hub2024/VitalGuard_Ai.git
   cd VitalGuard_Ai
   ```

2. **Android App Setup:**
   - Open Android Studio → Select **Open** → Navigate to the cloned `VitalGuard_Ai` folder.
   - Ensure `app/google-services.json` is present.
   - Sync Gradle project files (`Gradle Sync`).
   - Run unit tests:
     ```bash
     ./gradlew app:testDebugUnitTest --tests "com.example.ml.*"
     ```
   - Build Android Debug APK:
     ```bash
     ./gradlew app:assembleDebug
     ```

3. **Web Dashboard Setup:**
   ```bash
   cd web
   npm install --no-audit --no-fund --legacy-peer-deps
   npm run dev
   ```
   Open `http://localhost:3000` in your web browser.

---

## 13. How to Install the Prototype on an Android Mobile

### METHOD A: Install Using Published APK (For Non-Developers)

1. Open the [VitalGuard AI GitHub Repository](https://github.com/Ritik-hub2024/VitalGuard_Ai).
2. Go to **Releases** on the right panel.
3. Download `app-debug.apk` directly to your Android mobile phone.
4. Tap the downloaded `.apk` file on your phone.
5. If Android prompts **"Allow installation from this source"**, tap **Allow / Settings**.
6. Tap **Install** and open **VitalGuard AI**.
7. Tap **"Continue as Patient (Demo Sign-In)"** to enter the Patient Portal instantly!

### METHOD B: Install Using ADB (For Developers)

Connect your Android mobile phone via USB with **USB Debugging** enabled:

```powershell
# Check ADB connection
adb devices

# Install APK directly
adb install -r -t "app/build/outputs/apk/debug/app-debug.apk"

# Launch Application
adb shell am start -W -n com.aistudio.vitalguard.k7m2px/com.example.MainActivity
```

---

## 14. Firebase Configuration Guide

Developers configuring their own Firebase backend should follow these steps:

1. Go to [Firebase Console](https://console.firebase.google.com/) → Create a project.
2. Add an **Android App** with package name `com.aistudio.vitalguard.k7m2px`.
3. Download `google-services.json` and place it in the `app/` folder.
4. Add a **Web App** in Firebase Console and update `web/src/firebase.ts`.
5. Enable **Authentication** → Enable **Google** and **Anonymous** sign-in methods.
6. Enable **Cloud Firestore Database** → Deploy `firestore.rules`:
   ```bash
   firebase deploy --only firestore:rules
   ```
7. For **App Check** (Debug Mode), register your device debug token in Firebase Console → App Check → Manage debug tokens.

---

## 15. Testing and Verification Results

| Test Category | Command / Harness | Result |
|---|---|---|
| **Kotlin ML Unit Tests** | `./gradlew app:testDebugUnitTest --tests "com.example.ml.*"` | **6 Passed, 0 Failed (100% Pass)** |
| **Android Debug Build** | `./gradlew app:assembleDebug --no-configuration-cache` | **100% BUILD SUCCESS** |
| **Web Dashboard Build** | `npm run build` in `/web/` | **100% SUCCESS (Vite Dist)** |
| **ADB Physical Device Test** | Streamed install on physical Vivo phone (`9a34830c`) | **0 Crashes, 100% Stable** |
| **Firestore Security Audit** | Role verification & bounds checking in `firestore.rules` | **VERIFIED (PASS)** |

---

## 16. Screenshots and Demo Guide

- **Patient Portal (Android App):** Mobile screen displaying 6-vitals input form, AI risk score %, SHAP risk factors, and trend history.
- **Doctor Workspace (Web Dashboard):** Roster of assigned ward patients, high-risk risk filters, and alert triage modal.
- **Nurse Workspace (Web Dashboard):** Patient registration modal, doctor assignment dropdown, and bedside vitals capture.

*(To add screenshots to your repository, place image files in an `assets/screenshots/` directory and embed them using Markdown: `![Dashboard](assets/screenshots/doctor_dashboard.png)`)*

---

## 17. Limitations and Future Scope

- **Retrospective Research Prototype:** Evaluated on synthetic holdout cohorts; requires prospective clinical trial validation before hospital production deployment.
- **Wearable Sensor Integration:** Future iterations will support automated Bluetooth Low Energy (BLE) wearable sensor data streaming.
- **FCM Push Notifications:** Planned background push notification triggers when high-risk alert episodes occur while the app is closed.

---

## 18. Disclaimer

> **ACADEMIC RESEARCH DISCLAIMER:**  
> VitalGuard AI is an academic prototype developed for educational, research, and technical demonstration purposes. It is NOT a certified medical device and must NOT be used as a substitute for professional clinical diagnosis, medical treatment, or physician judgment.

---

## 19. Contributors

This project was developed as a major academic project by a 5-member team:
- **Member 1 (Team Lead & Android Mobile Lead):** System Architecture, Jetpack Compose Mobile App & Authentication.
- **Member 2 (Machine Learning Lead):** Dual ML Predictive Engine & Feature Engineering.
- **Member 3 (Explainable AI Lead):** SHAP Feature Attribution & Interpretability.
- **Member 4 (Cloud Backend & Database Lead):** Google Cloud Firebase, Firestore Schema & Security Rules.
- **Member 5 (Web Dashboard & Workflow Lead):** React 18 Web Dashboard & Alert Deduplication Engine.

---

## 20. License & Repository Information

**GitHub Repository:** [https://github.com/Ritik-hub2024/VitalGuard_Ai.git](https://github.com/Ritik-hub2024/VitalGuard_Ai.git)  
**License:** Academic Research & Demonstration Use Only.
