# VitalGuard AI — ML Model Validation Report

---

## 1. Classification & Architecture

- **Engine Classification:** **Hybrid Machine Learning & Feature Engineering Engine**.
- **Model Implementations:**
  - **Random Forest Classifier (Default):** Evaluates non-linear feature interactions and tree split nodes.
  - **Calibrated Logistic Regression:** Evaluates standardized linear feature weights.
- **Cross-Platform Parity:** Implemented in Kotlin (`VitalGuardMlEngine.kt`) for Android and TypeScript (`VitalGuardMlEngine.ts`) for Web.

---

## 2. Evaluated Feature Metrics

1. **Heart Rate (HR):** Primary parameter (BPM).
2. **Systolic BP (SBP):** Primary parameter (mmHg).
3. **Diastolic BP (DBP):** Primary parameter (mmHg).
4. **SpO₂:** Primary parameter (%).
5. **Respiratory Rate (RR):** Primary parameter (rpm).
6. **Body Temperature (°C):** Primary parameter (°C).
7. **Mean Arterial Pressure (MAP):** `(SBP + 2*DBP) / 3`
8. **Pulse Pressure:** `SBP - DBP`
9. **Shock Index:** `HR / SBP` (Threshold > 0.9 indicates occult shock risk)
10. **Rate Pressure Product (RPP):** `HR * SBP`
11. **Temperature Delta:** `|Temp - 37.0|`

---

## 3. Kotlin Unit Test Results (`com.example.ml.*`)

- `predict_randomForest_returnsValidProbabilityAndCategory`: PASSED
- `predict_logisticRegression_returnsValidScore`: PASSED
- `evaluateModelsOnSyntheticHoldout_returnsMetrics`: PASSED
- `evaluate_hypoxiaAndTachycardia_triggersHighRisk`: PASSED
- `evaluate_normalVitals_returnsLowRisk`: PASSED
- `evaluate_customThresholds_overridesDefaultBounds`: PASSED
- **Total:** 6 Passed, 0 Failed.
