# VitalGuard AI — Master System Overview & Cloud AI Agent Handoff

**Project Title:** An Explainable AI-Based Early Warning System for Predicting Patient Health Deterioration Using Physiological Time-Series Data  
**Repository Location:** `C:/Users/ratho/Downloads/vitalguard-ai`  
**System Status:** **100% COMPLETE & VERIFIED**

---

## 1. Executive Summary & Architecture Identity

VitalGuard AI is an integrated physiological patient-monitoring and early-warning system that calculates patient deterioration risk using dual Explainable Machine Learning models (Random Forest and Logistic Regression), generates clinical alert episodes, and provides role-protected interfaces for Patients, Doctors, and Nurses.

### Strictly Enforced 3-Role Architecture
1. **PATIENT (Android App Only):** Patient Portal on native Android (`com.aistudio.vitalguard.k7m2px`). Patients log in, view profile & assigned doctor, record 6 physiological vitals, view AI risk score breakdowns with SHAP feature contributions, and inspect health trends.
2. **DOCTOR (Web Dashboard Only):** Shared Web Clinical Dashboard (`/web/`). Doctors log in, monitor assigned high-risk patients, inspect time-series vitals & ML explanations, and triage alerts (`ACKNOWLEDGED` & `RESOLVED` with clinical notes).
3. **NURSE (Web Dashboard Only):** Shared Web Clinical Dashboard (`/web/`). Nurses log in, register new patients, assign attending doctors, capture 6-parameter bedside vitals, and monitor ward telemetry.

*Zero Admin Code:* All `ADMIN` roles, routes (`dashboard/admin`), screens (`AdminDashboardScreen`), and security rules (`/admins`) have been completely removed.

---

## 2. Technical Stack & Component Purpose

| Technology / Library | Purpose in VitalGuard AI | Location in Codebase |
|---|---|---|
| **Kotlin 2.1+** | Native Android application development language | `app/src/main/java/com/example/` |
| **Jetpack Compose & Material 3** | Declarative UI framework for mobile Patient Portal screens | `app/src/main/java/com/example/ui/` |
| **Coroutines & StateFlow** | Asynchronous reactive state management across repository & UI | `VitalGuardViewModel.kt`, `AuthViewModel.kt` |
| **Android WorkManager** | Periodic background telemetry monitoring worker | `VitalsThresholdMonitorWorker.kt` |
| **React 18 & TypeScript 5** | High-performance frontend stack for Doctor & Nurse Web Dashboard | `web/src/` |
| **Vite & Tailwind CSS** | Fast build tooling and clinical dashboard styling system | `web/vite.config.ts`, `web/tailwind.config.js` |
| **Google Cloud Firestore** | Shared real-time NoSQL database connecting Android app and Web dashboard | `firestore.rules`, `web/src/firebase.ts` |
| **Firebase Authentication** | Identity management with Google Auth & 1-click Demo Patient Sign-In | `AuthHelpers.kt`, `web/src/pages/LoginPage.tsx` |
| **Random Forest & Logistic Reg. ML** | Dual risk prediction engine calculating deterioration probabilities (0.0 to 1.0) | `VitalGuardMlEngine.kt`, `VitalGuardMlEngine.ts` |
| **SHAP-Like Feature Attribution** | Clinical explainability layer rendering exact risk contribution factors | `AlertExplainer.kt`, `VitalGuardMlEngine.ts` |
| **Episode Alert Deduplication** | Idempotency engine preventing duplicate `NEW` alerts during scan updates | `AlertRepository.kt`, `web/src/App.tsx` |

---

## 3. Verified System Status & Artifact Locations

- **Android Debug APK:** `app/build/outputs/apk/debug/app-debug.apk` (and `app/build/intermediates/apk/debug/app-debug.apk`) — Installed and verified on connected physical Vivo device (`9a34830c`).
- **Web Production Bundle:** `web/dist/` (contains `index.html`, `index-*.js`, `index-*.css`) — Built with Vite in 8.21s.
- **Kotlin Unit Tests (`com.example.ml.*`):** 6 Passed, 0 Failed.
- **Firestore Security Rules:** `firestore.rules` (Enforces 3 roles, UID matching, physiological bound validation, and immutable resolved alerts).

---

## 4. Master Prompt for Cloud AI / Future Agent Sessions

Use the following text to seed any new Cloud AI agent or chat session for instant, maximum-speed execution:

```markdown
# VITALGUARD AI — MASTER AGENT CONTEXT PROMPT

Project Name: VitalGuard AI
Project Path: C:\Users\ratho\Downloads\vitalguard-ai
System Architecture: 3-Role System (PATIENT = Android App; DOCTOR & NURSE = Web Dashboard). NO ADMIN ROLE.

## KEY FILE PATHS:
- Android App Source: app/src/main/java/com/example/
- Web App Source: web/src/
- Firestore Rules: firestore.rules
- Gradle Config: build.gradle.kts, app/build.gradle.kts, gradle/libs.versions.toml
- ML Engine: app/src/main/java/com/example/ml/VitalGuardMlEngine.kt & web/src/ml/VitalGuardMlEngine.ts

## BUILD COMMANDS:
- Build Android Debug APK: ./gradlew app:assembleDebug --no-configuration-cache
- Run Android Unit Tests: ./gradlew app:testDebugUnitTest --tests "com.example.ml.*" --no-configuration-cache
- Build Web Dashboard: cd web && npm run build
- Run Web Dev Server: cd web && npm run dev (port 3000)
- Install APK to ADB Device: adb install -r -t "app/build/intermediates/apk/debug/app-debug.apk"
- Launch Android App: adb shell am start -W -n com.aistudio.vitalguard.k7m2px/com.example.MainActivity

## CURRENT SYSTEM STATE:
- Android App: 100% Functional & Deployed to connected Vivo phone. Patient Sign-In defaults to PATIENT role.
- Web Dashboard: 100% Functional. Nurse registers patients & assigns doctors; Doctor triages alerts (NEW -> ACK -> RESOLVED).
- Backend & ML: Cloud Firestore in real-time sync with dual Random Forest & Logistic Regression risk scoring engine + SHAP feature contributions.
```
