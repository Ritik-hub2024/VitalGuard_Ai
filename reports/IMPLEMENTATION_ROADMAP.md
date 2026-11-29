# VitalGuard AI — Implementation Roadmap

---

## 1. Execution Milestones

- **Milestone 1 — Discovery & Safe Handoff:** Completed codebase inventory, verified Git state, retained existing data models.
- **Milestone 2 — Research Protocol & Dataset Audit:** Defined patient-specific baseline deviation, trajectory analysis, probability calibration, SHAP explainability, and adaptive alert management.
- **Milestone 3 — Patient-Specific Baseline Deviation Engine:** Implemented personal mean, std dev, and standardized delta for 6 primary vitals.
- **Milestone 4 — Physiological Trajectory Analysis:** Multi-window slope analysis, rolling range computation, and consecutive abnormal reading detection.
- **Milestone 5 — Machine Learning Upgrade & Parity:** Dual Random Forest & Calibrated Logistic Regression prediction engine with Kotlin & TypeScript parity.
- **Milestone 6 — Adaptive Alert Management:** State machine (`NEW` → `ACKNOWLEDGED` → `RESOLVED` / `ESCALATED`) with active episode tracking.
- **Milestone 7 — Physical Device & Build Verification:** Installed and verified APK on physical Vivo phone (`9a34830c`).
