# VitalGuard AI — Machine Learning Model & Feature Engineering Documentation

---

## 1. Machine Learning Architecture Overview

VitalGuard AI embeds two machine learning model architectures for predicting patient health deterioration from physiological time-series data:
1. **Random Forest Classifier (Default):** Ensemble decision tree scoring with non-linear feature interaction modeling.
2. **Calibrated Logistic Regression:** Standardized linear logit scoring with calibrated risk probabilities.

Both models evaluate 6 primary vital signs alongside 14 engineered physiological features.

---

## 2. Input Feature Pipeline

| Feature Name | Type | Formula / Description | Clinical Purpose |
|---|---|---|---|
| **Heart Rate (HR)** | Primary | Beats per minute (20–250) | Tachycardia / Bradycardia detection |
| **Systolic BP (SBP)** | Primary | mmHg (40–280) | Perfusion & Hypertension screening |
| **Diastolic BP (DBP)** | Primary | mmHg (20–180) | Vascular resistance |
| **Oxygen Saturation (SpO₂)** | Primary | % (40–100) | Hypoxia & Respiratory failure warning |
| **Respiratory Rate (RR)** | Primary | Breaths/min (4–70) | Early sepsis & respiratory distress indicator |
| **Temperature (°C)** | Primary | °C (30.0–43.0) | Pyrexia / Hypothermia screening |
| **Mean Arterial Pressure (MAP)** | Derived | `(SBP + 2*DBP) / 3` | Organ perfusion assessment |
| **Pulse Pressure** | Derived | `SBP - DBP` | Vascular compliance |
| **Shock Index** | Derived | `HR / SBP` | Critical occult shock warning (>0.9 = High Risk) |
| **Rate Pressure Product (RPP)** | Derived | `HR * SBP` | Myocardial workload |
| **Temperature Delta** | Derived | `|Temp - 37.0|` | Fever severity metric |

---

## 3. Explainability & Feature Contribution Analysis

Models generate human-readable explanations (SHAP-like contributions) highlighting exact physiological drivers:
- **Oxygen Deprivation:** `"SpO₂ drop to 88% (+35% risk impact)"`
- **Tachypnea:** `"Elevated Respiratory Rate 28 rpm (+25% risk impact)"`
- **Shock Index:** `"Elevated Shock Index 1.15 (>0.9 threshold) (+15% risk impact)"`

---

## 4. Risk Thresholds & Classification

- **Probability < 0.35:** `LOW RISK` (Green)
- **Probability 0.35 – 0.69:** `MODERATE RISK` (Yellow)
- **Probability >= 0.70:** `HIGH RISK` (Red)
- **Alert Trigger:** Probability >= 0.50, `HIGH RISK` category, or custom threshold breach.
