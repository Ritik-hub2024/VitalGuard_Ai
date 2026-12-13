# VitalGuard AI

VitalGuard AI is an academic prototype for exploring how a change in six vital signs becomes an alert that a care team can review. A Kotlin Android app records readings, a React dashboard displays the alert history, and Firebase synchronizes the two.

**My contribution** — I led a five-person team and worked on the system architecture, risk scoring, and integration of the mobile and web workflows.

[Scoring and evaluation](#9-machine-learning-models--evaluation) · [Local setup](#12-installation-and-developer-setup-guide) · [Demo walkthrough](#16-demo-walkthrough) · [Android tests](app/src/test/java/com/example/ml/VitalGuardMlUnitTest.kt)

> [!IMPORTANT]
> The project uses synthetic data for evaluation and has no clinical validation. Use fictional records in a dedicated test project. The prototype is for research and demonstration only.

## 1. Project overview

A single reading tells only part of the story. The Android app compares a new observation with earlier readings, shows which signals influenced the score, and records the result. The dashboard groups alerts by patient so staff can follow an episode from first warning to resolution.

## 2. Problem statement

When several readings change together, a reviewer needs to know what changed and whether someone has already responded. The prototype brings the trend, the reasons for an alert, and its current status into one workflow.

## 3. Project objectives

- Validate six inputs and keep a history for each simulated patient.
- Compare two scoring methods on the same synthetic holdout.
- Show the signals that contributed to a score.
- Track an alert through acknowledgement and resolution, limiting duplicate notifications for an ongoing episode.

## 4. Key features

- **Patient app** — Kotlin and Jetpack Compose screens for sign-in, vital sign entry, and trend history.
- **Nurse dashboard** — Registration, doctor assignment, and bedside entry through the [vitals form](web/src/components/RecordVitalsModal.tsx).
- **Doctor dashboard** — A [patient roster](web/src/pages/DoctorDashboard.tsx) and [alert review panel](web/src/components/AlertTriageModal.tsx) with resolution notes.
- **Background monitoring** — An Android [WorkManager task](app/src/main/java/com/example/background/VitalsThresholdMonitorWorker.kt) checks for threshold breaches.

## 5. System architecture

```mermaid
flowchart TD
    Android["Patient app"] --> Kotlin["Kotlin risk engine"]
    Dashboard["Nurse and doctor dashboard"] --> Web["TypeScript scoring rules"]
    Android --> Auth["Firebase Authentication"]
    Dashboard --> Auth
    Kotlin --> Store["Cloud Firestore"]
    Web --> Store
    Store -->|Patient history| Android
    Store -->|Roster and alert updates| Dashboard
```

The clients share a data store and use different scoring implementations. See [the scoring comparison](#9-machine-learning-models--evaluation) before comparing results across platforms.

## 6. User roles and permissions matrix

The table describes the intended user experience. See the [Firestore rules](firestore.rules) for database permissions.

| Capability / Workflow | Patient (Android App) | Nurse (Web Dashboard) | Doctor (Web Dashboard) |
|---|:---:|:---:|:---:|
| **Platform** | Mobile (Android Only) | Web (`/web/`) | Web (`/web/`) |
| **View Personal Health Records** | ✅ (Own Only) | ✅ (Assigned Ward) | ✅ (Assigned Patients) |
| **Record Physiological Vitals** | ✅ | ✅ (Bedside Vitals) | ❌ |
| **View score and contributing signals** | ✅ | ✅ | ✅ |
| **Register New Patient Records** | ❌ | ✅ | ❌ |
| **Assign Attending Doctor** | ❌ | ✅ | ❌ |
| **Acknowledge Clinical Alerts** | ❌ | ✅ | ✅ |
| **Resolve Alerts with Notes** | ❌ | ❌ | ✅ |

## 7. Complete application workflow

1. A nurse registers a fictional patient and assigns a doctor.
2. The patient signs in on Android, or a nurse opens the bedside form on the web.
3. The client validates the reading, computes a score, and writes the observation to Firestore.
4. The prototype checks its alert threshold and any enabled custom limits. The alert workflow creates or updates an episode.
5. A doctor reviews the contributing signals, acknowledges the alert, and records a resolution note. The episode progresses from `NEW` to `ACKNOWLEDGED` to `RESOLVED`.

## 8. Vital signs monitored

| Input | Unit |
| --- | --- |
| Heart rate | Beats per minute |
| Systolic blood pressure | mmHg |
| Diastolic blood pressure | mmHg |
| Oxygen saturation | % |
| Respiratory rate | Breaths per minute |
| Body temperature | °C |

The forms can collect both blood pressure values in a single field. The scoring code receives them separately.

## 9. Machine learning models & evaluation

### Android

[FeatureEngineer.kt](app/src/main/java/com/example/ml/FeatureEngineer.kt) combines the current readings with age, derived values, changes from earlier observations, and rolling averages. The [Kotlin engine](app/src/main/java/com/example/ml/VitalGuardMlEngine.kt) implements two scoring paths.

| Path | Computation | Explanation |
| --- | --- | --- |
| Random Forest | Combines votes from eight decision trees encoded in Kotlin | Lists active signals with feature importance weights |
| Logistic Regression | Applies fixed weights to standardized features | Ranks individual feature contributions |

These explanations are specific to each scoring method. The code does not compute SHAP values.

### Web

The [TypeScript engine](web/src/ml/VitalGuardMlEngine.ts) adds contributions from threshold rules to a base score. Its model name is a display label. Changing that label alone leaves the calculation unchanged. Android and web scores can differ for the same input.

### What the evaluation measures

The Kotlin function `evaluateModelsOnSyntheticHoldout()` generates 120 synthetic cases using seed 42 and scores the last 40, comprising 20 cases per class. The [unit test](app/src/test/java/com/example/ml/VitalGuardMlUnitTest.kt) checks the holdout size, the ordering of two example scores, alert behavior, and ranges for accuracy, ROC-AUC, and recall. It does not establish a specific performance figure for real patients.

Earlier project notes reported ROC-AUC values of 0.942 and 0.915, recall of 92.4%, specificity of 89.1%, a Brier score of 0.048, and a 68.4% reduction in duplicate alerts. Treat these as historical figures pending reproduction. With 20 positives and 20 negatives, recall and specificity in a single current run change in five-percentage-point steps. Duplicate alert reduction requires a separate workflow evaluation.

## 10. Technology stack

| Domain | Technology / Library | Version | Purpose |
|---|---|---|---|
| **Android Language** | Kotlin | 2.1+ | Primary mobile programming language |
| **Android UI** | Jetpack Compose / Material 3 | 2024.09+ | Declarative mobile UI components |
| **Android Async** | Coroutines & StateFlow | 1.8+ | Asynchronous reactive state management |
| **Android Background** | WorkManager | 2.9+ | Periodic background telemetry monitoring |
| **Web Frontend** | React / TypeScript | 18.3 / 5.5 | Web dashboard framework |
| **Web Build Tool** | Vite | 5.4 | Fast web bundler and dev server |
| **Web Styling** | Tailwind CSS | 3.4 | Utility-first dashboard design system |
| **Database** | Google Cloud Firestore | v10.12+ | Real-time NoSQL database |
| **Authentication** | Firebase Auth / Credential Manager | v10.12+ | Role-protected authentication |
| **Scoring** | Kotlin and TypeScript | Project code | Android model comparison and web scoring rules |

## 11. Project directory structure

| Location | Purpose |
| --- | --- |
| [Android application](app/src/main/java/com/example) | UI, data repositories, scoring, and background work |
| [Android ML tests](app/src/test/java/com/example/ml) | Input checks, feature engineering, alerts, and synthetic evaluation |
| [Web application](web/src) | React pages, components, Firebase client, and scoring |
| [Firestore rules](firestore.rules) | Database access rules |
| [Reports](reports) | Earlier implementation notes and test reports |

## 12. Installation and developer setup guide

Clone the project once. Each subsection starts at the repository root. Configure a separate Firebase project as described in [section 14](#14-firebase-configuration-guide) before signing in or writing any records.

```sh
git clone https://github.com/Ritik-hub2024/VitalGuard_Ai.git
cd VitalGuard_Ai
```

### Web dashboard

Use Node.js 22 and npm. The dashboard has its own [package manifest](web/package.json).

```sh
cd web
npm install --legacy-peer-deps
npm run dev -- --host 127.0.0.1
```

Open [the dashboard](http://127.0.0.1:3000/) or the URL printed by Vite. Run `npm run build` from the same directory to type-check and build the dashboard.

### Android app

Open the repository root in Android Studio. Use a compatible JDK and install the SDK requested by [app/build.gradle.kts](app/build.gradle.kts), which specifies API 36, minor level 1.

The repository includes [Gradle wrapper settings](gradle/wrapper/gradle-wrapper.properties) but lacks the launcher scripts and wrapper JAR. Use the Gradle tasks in Android Studio with a configured local Gradle distribution, or run the following with Gradle 9.6.0 on your PATH.

```sh
gradle :app:testDebugUnitTest --tests "com.example.ml.*"
gradle :app:assembleDebug
```

## 13. Install the Android prototype

Select a test device or emulator in Android Studio and run the app module. Alternatively, after a successful debug build, use Android SDK Platform Tools from the repository root.

```sh
adb devices
adb install -r -t app/build/outputs/apk/debug/app-debug.apk
```

## 14. Firebase configuration guide

1. Create a dedicated test project in the [Firebase console](https://console.firebase.google.com/).
2. Register an Android app with application ID `com.aistudio.vitalguard.k7m2px`. Use its configuration in your local `app/google-services.json`.
3. Register a web app in the same project and configure [web/src/firebase.ts](web/src/firebase.ts) locally.
4. Set up the required sign-in providers, such as Google and Anonymous, and create a Firestore database. Review the [access rules](firestore.rules) before applying them to the test project.
5. If App Check is enforced, register the debug environment with your test project. Keep debug tokens private and keep personal configuration changes out of commits.

## 15. Testing and verification

| Check | Where to look |
| --- | --- |
| Input validation and model behavior | [ML tests](app/src/test/java/com/example/ml/VitalGuardMlUnitTest.kt) |
| Threshold behavior | [Threshold tests](app/src/test/java/com/example/ml/VitalThresholdEvaluatorTest.kt) |
| Web build | `npm run build` from `web/` |
| Android build | `gradle :app:assembleDebug` with the local setup above |
| Previous manual checks | [Device verification](ANDROID_DEVICE_VERIFICATION_REPORT.md) and [web dashboard verification](WEB_DASHBOARD_VERIFICATION.md) |

## 16. Demo walkthrough

1. Create a test record in the [nurse dashboard](web/src/pages/NurseDashboard.tsx) and assign a test doctor.
2. Review the two synthetic examples in the [model tests](app/src/test/java/com/example/ml/VitalGuardMlUnitTest.kt). Enter the examples in sequence on the same client.
3. Compare the score, contributing signals, and history after each reading.
4. Open [Alerts](web/src/pages/AlertsPage.tsx), review the episode, add a resolution note, and refresh the page to check that the state persists.

## 17. Limitations and future scope

The next engineering checks are to compare both clients on identical fixtures, save the evaluation outputs alongside the code revision, and measure duplicate alerts separately from classification performance. Wearable input and background push notifications remain areas for future work.

## 18. Disclaimer

This is an academic research prototype. It has no medical device certification and must not be used for diagnosis, treatment, or decisions about patient care.

## 19. Contributors

Five team members split the project across the following roles.

- **Member 1 (Team Lead & Android Mobile Lead)** — System Architecture, Jetpack Compose Mobile App & Authentication.
- **Member 2 (Machine Learning Lead)** — Dual ML Predictive Engine & Feature Engineering.
- **Member 3 (Explainable AI Lead)** — Feature Attribution & Interpretability.
- **Member 4 (Cloud Backend & Database Lead)** — Google Cloud Firebase, Firestore Schema & Security Rules.
- **Member 5 (Web Dashboard & Workflow Lead)** — React 18 Web Dashboard & Alert Deduplication Engine.

## 20. License and repository information

See the [license file](LICENSE) for the repository's license text. The intended application is academic research and demonstration.

[GitHub repository](https://github.com/Ritik-hub2024/VitalGuard_Ai)
