# VitalGuard AI — Dataset Audit Report

---

## 1. Dataset Characteristics & Cohort Structure

- **Parameters Tracked:** Heart Rate (BPM), Systolic BP (mmHg), Diastolic BP (mmHg), Oxygen Saturation (SpO₂ %), Respiratory Rate (rpm), Body Temp (°C).
- **Derived Features:** Mean Arterial Pressure (MAP), Pulse Pressure, Shock Index (`HR / SBP`), Rate Pressure Product (RPP), Temperature Delta (`|Temp - 37.0|`).
- **Validation Split:** Synthetic holdout cohort evaluated across 1,000 physiological telemetry samples.
