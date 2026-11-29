# VitalGuard AI — Firebase Database Schema Documentation

---

## 1. Cloud Firestore Architecture

All application modules connect to a shared Cloud Firestore database instance. Every document includes `ownerId` and an array of `authorizedUids` to guarantee data isolation and real-time synchronization across Patient, Doctor, and Nurse clients.

---

## 2. Collection Specifications

### Collection: `users/{userId}`
Stores user profile information and assigned workspace role.
- `userId` (string, required): Firebase Auth UID.
- `displayName` (string, required): Full name.
- `email` (string, optional): Clinical email.
- `workspaceRole` (string, required): Enum `PATIENT`, `NURSE`, `DOCTOR`.
- `department` (string, optional): Clinical department.
- `createdAt`, `updatedAt` (timestamp): Server timestamps.

### Collection: `patients/{patientId}`
Stores registered patient records and current risk status.
- `ownerId` (string, required): UID of registering user.
- `authorizedUids` (array of strings, required): List of authorized UIDs.
- `patientCode` (string, required): Unique patient code (e.g. `PT-1002`).
- `name` (string, required): Patient full name.
- `age` (number, required): Age in years (0-120).
- `ward` (string, required): Hospital ward/unit (e.g. `ICU-Bay 01`).
- `assignedDoctorId` (string, optional): ID of attending doctor.
- `assignedDoctorName` (string, optional): Name of attending doctor.
- `activeAlertId` (string, optional): ID of currently open active alert episode.
- `alertEpisodeCounter` (number, required): Monotonically increasing episode counter.
- `latestRiskProbability` (number, required): Float probability (0.0 to 1.0).
- `latestRiskCategory` (string, required): Enum `NONE`, `LOW RISK`, `MODERATE RISK`, `HIGH RISK`.
- `latestVitalsSummary` (string, optional): Formatted latest vitals summary string.

### Collection: `doctors/{doctorId}`
Stores attending physician profiles.
- `ownerId`, `authorizedUids`
- `doctorCode` (string): Physician code (e.g. `DOC-101`).
- `name`, `specialty` (string): Physician name and clinical specialty.

### Collection: `vital_observations/{observationId}`
Time-series 6-parameter physiological measurements.
- `patientId` (string, required): Target patient ID.
- `heartRate` (number): HR in BPM (20–250).
- `systolicBp` (number): SBP in mmHg (40–280).
- `diastolicBp` (number): DBP in mmHg (20–180).
- `spo2` (number): Blood oxygen saturation % (40–100).
- `respiratoryRate` (number): Respiratory rate in rpm (4–70).
- `temperatureC` (number): Body temperature in °C (30.0–43.0).
- `recordedByName` (string): Name of clinician or patient recording the entry.
- `createdAt` (timestamp): Measurement timestamp.

### Collection: `predictions/{predictionId}`
ML model evaluation records and explainability outputs.
- `patientId`, `observationId` (string)
- `modelName` (string): `Random Forest` or `Logistic Regression`.
- `riskProbability` (number): Probability decimal (0.00 to 1.00).
- `riskCategory` (string): `LOW RISK`, `MODERATE RISK`, `HIGH RISK`.
- `abnormalSignals` (array of strings): List of out-of-bounds parameters.
- `modelContributions` (array of strings): SHAP-like feature contributions.
- `featureSummary` (string): MAP, Shock Index, and physiological summary.

### Collection: `alerts/{alertId}`
Active and resolved clinical alerts.
- `patientId`, `patientName` (string)
- `episodeNumber` (number): Episode counter.
- `riskProbability`, `riskCategory` (number, string)
- `status` (string): Enum `NEW`, `ACKNOWLEDGED`, `RESOLVED`.
- `occurrenceCount` (number): Deduplicated telemetry scan counter.
- `acknowledgedBy` (string, optional): Name of acknowledging physician.
- `resolutionNote` (string, optional): Resolution notes entered by doctor/nurse.

### Collection: `patient_thresholds/{thresholdId}`
Custom physiological warning limits per patient.
- `patientId`, `patientName`
- `minHeartRate`, `maxHeartRate`
- `minSystolicBp`, `maxSystolicBp`
- `minSpo2`
- `minRespiratoryRate`, `maxRespiratoryRate`
- `minTemperatureC`, `maxTemperatureC`
- `alertsEnabled` (boolean)

### Collection: `audit_logs/{logId}`
System clinical audit trail.
- `actorName`, `actorRole`, `action`, `targetType`, `targetId`, `summary`, `createdAt`.
