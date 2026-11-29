# VitalGuard AI — SHAP Explainability Report

---

## 1. Feature Attribution Engine

- **Method:** SHAP-like tree attribution in `AlertExplainer.kt` and `VitalGuardMlEngine.ts`.
- **User Display:** Displays top positive risk factors (e.g. `SpO₂ drop to 89% (+35% risk impact)`, `Tachycardia 124 BPM (+22% risk impact)`).
