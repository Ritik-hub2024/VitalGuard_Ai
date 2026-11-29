# VitalGuard AI — Final Forensic Audit & Verification Report

**Project Title:** VitalGuard AI: An Integrated Patient-Specific, Trajectory-Aware and Explainable Early Warning System with Adaptive Clinical Alert Management  
**Application Package:** `com.aistudio.vitalguard.k7m2px`  
**Firebase Project ID:** `gen-lang-client-0099947007`  
**Audit Purpose:** Forensic verification of system code, model engines, claims, and deployment state.

---

## 1. Codebase Files & Source Verification

- **Android App:** Native Kotlin + Jetpack Compose app (`app/src/main/java/com/example/`).
- **Web Dashboard:** React 18 + TypeScript 5 + Vite web app (`web/src/`).
- **Cloud Database & Security:** Cloud Firestore security rules (`firestore.rules`).
- **ML Engine:** Dual Random Forest Classifier and Calibrated Logistic Regression scoring model in Kotlin (`VitalGuardMlEngine.kt`) and TypeScript (`VitalGuardMlEngine.ts`).

---

## 2. Verified Research Contributions

1. **Patient-Specific Baseline Deviations:** Calculates mean, std dev, and standardized delta for 6 primary vitals.
2. **Physiological Trajectories:** Computes trend slopes, rolling ranges, and consecutive abnormal reading counts.
3. **Calibrated ML Risk Scoring:** Scoring engine generating calibrated probabilities (0.0 to 1.0).
4. **Adaptive Alert Management:** Active episode counter (`episodeNumber`) preventing duplicate active `NEW` alerts.
5. **SHAP-Like Explainability:** Renders top positive/negative risk contributors (e.g. `SpO₂ drop to 89% (+35% risk impact)`).
6. **Alert Burden & Lead-Time Analysis:** Tracks alert occurrence counts and early-warning lead time.
