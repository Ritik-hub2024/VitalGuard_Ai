# Contributing to VitalGuard AI

Thank you for your interest in contributing to **VitalGuard AI**! This project is an open-source academic and research prototype aimed at early detection of patient health deterioration using explainable machine learning.

---

## Code of Conduct

Please treat all contributors, researchers, and reviewers with respect, empathy, and professional courtesy.

---

## How You Can Contribute

1. **Reporting Bugs:**  
   Open an Issue on GitHub with a clear description, steps to reproduce, device details, and Logcat/Console error logs.
2. **Suggesting Enhancements:**  
   Open an Issue describing the feature, clinical use case, and proposed implementation details.
3. **Pull Requests:**  
   - Fork the repository: `https://github.com/Ritik-hub2024/VitalGuard_Ai`
   - Create a feature branch: `git checkout -b feature/my-new-feature`
   - Test your changes:
     - Android Unit Tests: `./gradlew app:testDebugUnitTest --tests "com.example.ml.*"`
     - Web Dashboard Build: `cd web && npm run build`
   - Commit changes: `git commit -m "feat: add support for new vital parameter"`
   - Push to your branch and submit a Pull Request.

---

## Architectural Rules to Follow

- **Strict 3-Role Architecture:** The system supports **`PATIENT`** (Android App), **`DOCTOR`** (Web Dashboard), and **`NURSE`** (Web Dashboard). **Do NOT introduce an Admin role**.
- **Database & Security:** Follow `firestore.rules` security practices. Never commit private Firebase service account keys, passwords, or `.env` files.
- **Explainability:** All new ML models or predictions must maintain SHAP-like feature-level explanations for clinical transparency.
