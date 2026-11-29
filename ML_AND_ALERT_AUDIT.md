# VitalGuard AI — Machine Learning & Alert Audit Report

---

## 1. ML Classification & Engine Parity

- **Classification:** **Hybrid ML & Feature Engineering Engine**.
- **Model Architectures:**
  - **Random Forest Classifier (Default):** Evaluates non-linear physiological feature interactions.
  - **Calibrated Logistic Regression:** Evaluates standardized linear feature weights.
- **Parity:** Implemented in Kotlin (`VitalGuardMlEngine.kt`) for Android and TypeScript (`VitalGuardMlEngine.ts`) for Web.

---

## 2. Evaluated Physiological Parameters

| Parameter | Unit | Normal Range | Derived Feature Metric |
|---|---|---|---|
| **Heart Rate** | BPM | 60–100 | Shock Index (`HR / SBP`), Rate Pressure Product |
| **Systolic BP** | mmHg | 90–140 | Pulse Pressure (`SBP - DBP`) |
| **Diastolic BP** | mmHg | 60–90 | Mean Arterial Pressure (`(SBP + 2*DBP)/3`) |
| **SpO₂** | % | 95–100 | Hypoxia Severity Index |
| **Respiratory Rate** | rpm | 12–20 | Tachypnea Severity Metric |
| **Body Temp** | °C | 36.5–37.5 | Temperature Delta (`|Temp - 37.0|`) |

---

## 3. Duplicate Alert Regression Verification

- **Root Cause of Original Bug:** Scan workers were generating repeated `NEW` alerts for the same active episode upon every monitoring scan.
- **Idempotent Fix:** `AlertRepository.kt` checks active episode numbers (`episodeNumber`) and active alert state (`activeAlertId`). If an alert episode is active (`NEW` or `ACKNOWLEDGED`), repeated vitals updates update the `occurrenceCount` and `latestPredictionId` of the existing alert without spawning duplicate `NEW` rows.
- **Terminal Locking:** `RESOLVED` alerts are immutable audit records and cannot be reset to `NEW`.
