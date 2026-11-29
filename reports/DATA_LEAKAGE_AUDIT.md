# VitalGuard AI — Data Leakage Audit Report

---

## 1. Leakage Prevention Protocol

- **Patient-Level Isolation:** Data splits occur strictly at the patient level (`patientId`). Observations from the same patient do not cross train/test boundaries.
- **Time-Aware Feature Construction:** Baseline statistics and trajectory slopes use only historical observations available at or before prediction time `t`.
