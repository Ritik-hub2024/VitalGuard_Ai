# VitalGuard AI — API & Interface Documentation

---

## 1. Overview

VitalGuard AI uses Cloud Firestore real-time snapshot listeners and repository interfaces (`UserAuthRepository`, `PatientRepository`, `VitalSignsRepository`, `AlertRepository`, `ThresholdRepository`) to communicate between Android, Web, and Firebase backend services.

---

## 2. Core Repository APIs (Kotlin & TypeScript Parity)

### A. Patient Management
```kotlin
suspend fun createPatient(
  name: String,
  age: Int,
  ward: String,
  patientCode: String,
  assignedDoctor: Doctor?,
  actorName: String,
  actorRole: WorkspaceRole
): String
```
- **Description:** Registers a new patient in `patients` collection with initial risk probability (0.05 / LOW RISK).

```kotlin
suspend fun assignPatientToDoctor(
  patient: Patient,
  doctor: Doctor,
  actorName: String,
  actorRole: WorkspaceRole
)
```
- **Description:** Updates `assignedDoctorId` and `assignedDoctorName` fields and appends doctor's UID to `authorizedUids`.

---

### B. Vitals Recording & Prediction Workflow
```kotlin
suspend fun recordVitalsAndPredict(
  patient: Patient,
  vitals: ValidatedVitals,
  priorHistory: List<VitalObservation>,
  modelType: MlModelType,
  actorName: String,
  actorRole: WorkspaceRole
): VitalSubmissionResult
```
- **Description:** Saves observation to `vital_observations`, evaluates ML risk score, creates `predictions` record, updates patient risk status, and creates or updates active alert episode in `alerts`.

---

### C. Alert Triage Lifecycle
```kotlin
suspend fun acknowledgeAlert(
  alert: ClinicalAlert,
  actorName: String,
  actorRole: WorkspaceRole
)
```
- **Description:** Transitions alert status from `NEW` to `ACKNOWLEDGED`.

```kotlin
suspend fun resolveAlert(
  alert: ClinicalAlert,
  actorName: String,
  actorRole: WorkspaceRole,
  resolutionNote: String
)
```
- **Description:** Transitions alert status to `RESOLVED`, logs clinical notes, and clears `activeAlertId` from patient record.
