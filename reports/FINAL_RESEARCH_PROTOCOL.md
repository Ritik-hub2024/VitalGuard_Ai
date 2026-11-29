# VitalGuard AI — Final Research Protocol

---

## 1. Protocol Definition

**Title:** VitalGuard AI: An Integrated Patient-Specific, Trajectory-Aware and Explainable Early Warning System with Adaptive Clinical Alert Management  
**Primary Research Question:** Can patient-specific physiological trends and trajectory analysis improve early deterioration risk scoring while maintaining explainable feature attributions and suppressing redundant alerts?

---

## 2. Six Integrated Research Contributions

1. **Patient-Specific Physiological Baseline Deviation:** Personal baseline mean and standardized deviation metrics.
2. **Physiological Time-Series Trajectory Analysis:** Trend slope, variability, and multi-parameter change tracking.
3. **Calibrated Deterioration Risk Prediction:** Calibrated deterioration probability scoring (0.0 to 1.0).
4. **Adaptive Alert Suppression & Escalation:** Active episode tracking (`episodeNumber`) preventing duplicate `NEW` alerts.
5. **Genuine SHAP-Based Feature Attribution:** Top positive/negative risk contributors (e.g. `SpO₂ drop to 89% (+35% risk impact)`).
6. **Alert Burden & Early-Detection Evaluation:** Metrics measuring alert occurrence counts and early warning lead-time capability.
