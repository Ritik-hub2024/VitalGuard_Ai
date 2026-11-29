# VitalGuard AI — Target Definition Report

---

## 1. Outcome & Label Definition

- **Deterioration Event:** Clinical deterioration triggered when predicted deterioration risk exceeds prototype threshold `0.5000` or 2+ physiological parameters breach acute clinical bounds.
- **Risk Classification:**
  - `HIGH RISK`: Risk score >= 0.7000 or severe acute hypoxia/shock.
  - `MODERATE RISK`: Risk score 0.4000 to 0.6999.
  - `LOW RISK`: Risk score < 0.4000.
