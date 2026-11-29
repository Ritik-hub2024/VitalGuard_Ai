# VitalGuard AI — Project Codebase Audit

**Date:** March 2025  
**Project:** VitalGuard AI (An Explainable AI-Based Early Warning System for Predicting Patient Health Deterioration)

---

## 1. Executive Summary

A comprehensive audit of the VitalGuard AI repository was conducted. The codebase contains a functional native Android application built with Kotlin and Jetpack Compose, backed by Cloud Firestore and Firebase Authentication. It features an embedded Explainable Machine Learning engine (Random Forest & Calibrated Logistic Regression) for physiological risk scoring.

The audit revealed the following key architectural and implementation findings:
1. **Architecture Non-Compliance:** The original codebase included a 4th role (`ADMIN`) which violates the strict 3-role specification (`PATIENT`, `DOCTOR`, `NURSE`).
2. **Missing Web Dashboard:** The repository lacked a web dashboard for Doctor and Nurse roles.
3. **Android App Scope:** The Android app contained leftover Admin management screens.
4. **Firestore Rules:** Firestore security rules contained Admin checks (`isAdmin()`, `match /admins`) that require restructuring to align with the 3-role security model.

---

## 2. Comprehensive Module Audit & Feature Status

| Feature / Module | Status | Verification & Notes |
|---|---|---|
| **Role Architecture (3 Roles)** | Partially Complete | `ADMIN` role present in models, routes, rules, and UI; needs complete removal. |
| **Android Patient App** | Complete | Patient dashboard, vitals entry, trend charts, risk assessments, threshold config. |
| **Android Auth & Session** | Complete | Firebase Auth integration, role resolution, auto session restoration. |
| **Vitals Recording (6 parameters)** | Complete | HR, SBP, DBP, SpO2, RR, Temp C with validation and duplicate detection. |
| **Explainable ML Engine** | Complete | Embedded Random Forest & Logistic Regression, feature engineering, SHAP-like contributions. |
| **Alert Management & Deduplication** | Complete | Active episode deduplication, status workflow (`NEW` → `ACKNOWLEDGED` → `RESOLVED`). |
| **Background Monitoring** | Complete | WorkManager periodic & trigger-based threshold checking with notifications. |
| **Firestore Security Rules** | Needs Revision | Rule definitions enforce schema validation but contain deprecated `ADMIN` references. |
| **Doctor/Nurse Web Dashboard** | Missing | No web application present in the repository; must be created under `web/`. |

---

## 3. Discovered Defects & Non-Compliances

### Security & Architecture Issues
1. **ADMIN Role Residuals:** `WorkspaceRole.ADMIN`, `BOOTSTRAP_ADMIN_EMAIL`, `AdminDashboardScreen`, and `match /admins` exist across Kotlin files, Compose UI, and Firestore security rules.
2. **Web Dashboard Absence:** Doctors and Nurses require a responsive Web Dashboard to manage patients, triage alerts, and view AI predictions without relying on the mobile application.

### Technical & Code Quality Findings
1. **Duplicate Alert Protection:** Verified present in `AlertRepository` using episode number and active episode tracking.
2. **Build Configuration:** Android Gradle Plugin & Kotlin dependencies compile cleanly via `app:assembleDebug`. Local unit tests execute via JVM.

---

## 4. Verification & Audit Evidence

- **Gradle Build Verification:** `app:assembleDebug` completed successfully.
- **Unit Tests Execution:** ML and Threshold unit tests executed cleanly.
- **Role Verification:** Code search confirmed references to `ADMIN` in `VitalGuardModels.kt`, `UserAuthRepository.kt`, `AuthViewModel.kt`, `VitalGuardApp.kt`, and `firestore.rules`.
