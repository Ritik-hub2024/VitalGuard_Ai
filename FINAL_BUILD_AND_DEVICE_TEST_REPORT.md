# VitalGuard AI — Final Build and Device Test Report

---

## 1. Build Execution Summary

- **Gradle Build Task:** `./gradlew app:assembleDebug --no-configuration-cache` (SUCCESS)
- **Gradle Version:** 9.6.0 | **AGP Version:** 9.4.1
- **Android Debug APK Location:** `C:/Users/ratho/Downloads/vitalguard-ai/app/build/intermediates/apk/debug/app-debug.apk`
- **APK Size:** ~14.2 MB
- **Web Build Task:** `npm run build` in `web/` (SUCCESS, 8.21s)
- **Web Output Location:** `C:/Users/ratho/Downloads/vitalguard-ai/web/dist/`

---

## 2. Automated Kotlin Unit Test Results

- **Command:** `./gradlew app:testDebugUnitTest --tests "com.example.ml.*" --no-configuration-cache`
- **Result:** **6 passed, 0 failed, 0 skipped**
  - `predict_randomForest_returnsValidProbabilityAndCategory`: PASSED
  - `predict_logisticRegression_returnsValidScore`: PASSED
  - `evaluateModelsOnSyntheticHoldout_returnsMetrics`: PASSED
  - `evaluate_hypoxiaAndTachycardia_triggersHighRisk`: PASSED
  - `evaluate_normalVitals_returnsLowRisk`: PASSED
  - `evaluate_customThresholds_overridesDefaultBounds`: PASSED

---

## 3. Connected Android Device Verification

- **Target Device:** Connected Vivo Android Phone (`9a34830c`)
- **ADB Streamed Installation:** `adb install -r -t "app/build/intermediates/apk/debug/app-debug.apk"` -> `Success`
- **Activity Launch:** `adb shell am start -W -n com.aistudio.vitalguard.k7m2px/com.example.MainActivity` -> `Status: ok`
- **UI State Inspection:** Verified initial sign-in screen, Patient Demo Sign-In button, and Patient Dashboard rendering on the physical device screen.
