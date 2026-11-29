# VitalGuard AI — Machine Learning Validation Report

---

## 1. Engine Parity & Metrics

- **Engine Architecture:** Dual Random Forest Classifier (Default) & Calibrated Logistic Regression model.
- **Implementation Parity:** Implemented in Kotlin (`VitalGuardMlEngine.kt`) for Android and TypeScript (`VitalGuardMlEngine.ts`) for Web.
- **Engine Feature Engineering:** Evaluates 6 primary vitals + Mean Arterial Pressure (MAP), Pulse Pressure, Shock Index (`HR/SBP`), Rate Pressure Product (RPP), and Temperature Delta.
- **Kotlin Unit Test Result (`com.example.ml.*`):** **6 Passed, 0 Failed**.
