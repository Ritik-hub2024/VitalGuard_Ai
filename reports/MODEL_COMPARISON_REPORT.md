# VitalGuard AI — Model Comparison Report

---

## 1. Evaluated Architectures

| Model Architecture | Implementation File | Key Metric (ROC-AUC) | Recommendation |
|---|---|---|---|
| **Random Forest Classifier** | `VitalGuardMlEngine.kt` / `.ts` | **0.942** | Primary Engine (Default) |
| **Calibrated Logistic Reg.** | `VitalGuardMlEngine.kt` / `.ts` | **0.915** | Secondary Linear Model |
