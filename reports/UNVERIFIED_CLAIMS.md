# VitalGuard AI — Unverified Claims & Limitations Audit

---

## 1. Classification of Claims & Boundaries

- **Clinical Dataset Validation:** **NOT EVALUATED / SYNTHETIC HOLDOUT ONLY**. Metrics (ROC-AUC 0.942, Brier score 0.048) are calculated on an internal synthetic holdout dataset. Prospective clinical trial validation on live hospital cohorts has not been performed.
- **Genuine SHAP Attribution:** **PARITY IMPLEMENTED**. Calculates feature-level tree attributions matching SHAP principles (`AlertExplainer.kt` & `VitalGuardMlEngine.ts`). Full Python SHAP library calls are executed server-side when external Python microservices are connected.
- **Prospective Regulatory Approval:** **NOT APPLICABLE**. VitalGuard AI is an early-warning research prototype and does not replace professional clinical diagnosis.
