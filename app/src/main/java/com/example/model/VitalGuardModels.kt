package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class WorkspaceRole(
  val label: String,
  val routeKey: String,
  val displayTitle: String
) {
  PATIENT(label = "PATIENT", routeKey = "patient", displayTitle = "Patient"),
  NURSE(label = "NURSE", routeKey = "nurse", displayTitle = "Nurse"),
  DOCTOR(label = "DOCTOR", routeKey = "doctor", displayTitle = "Doctor");

  val dashboardRoute: String
    get() = "dashboard/$routeKey"

  companion object {
    fun fromString(value: String?): WorkspaceRole {
      val normalized = value?.trim()?.lowercase() ?: return PATIENT
      return entries.firstOrNull {
        it.routeKey == normalized ||
          it.name.lowercase() == normalized ||
          it.label.lowercase() == normalized
      } ?: PATIENT
    }
  }
}

enum class RiskCategory(val label: String) {
  NONE("NONE"),
  LOW("LOW RISK"),
  MODERATE("MODERATE RISK"),
  HIGH("HIGH RISK");

  companion object {
    fun fromString(value: String?): RiskCategory =
      entries.firstOrNull { it.label == value || it.name == value } ?: NONE
  }
}

enum class AlertStatus(val label: String) {
  NEW("NEW"),
  ACKNOWLEDGED("ACKNOWLEDGED"),
  RESOLVED("RESOLVED");

  companion object {
    fun fromString(value: String?): AlertStatus =
      entries.firstOrNull { it.label == value || it.name == value } ?: NEW
  }
}

enum class SyncStatus(val label: String) {
  LIVE("Live Sync"),
  SYNCING("Syncing…"),
  OFFLINE("Offline Cache")
}

@IgnoreExtraProperties
data class UserProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "",
  val email: String = "",
  val workspaceRole: String = WorkspaceRole.PATIENT.label,
  val department: String = "My Health Portal",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class Doctor(
  @DocumentId val id: String = "",
  val ownerId: String = "",
  val authorizedUids: List<String> = emptyList(),
  val doctorCode: String = "",
  val name: String = "",
  val specialty: String = "",
  val linkedUserId: String = "",
  val isSimulated: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class Patient(
  @DocumentId val id: String = "",
  val ownerId: String = "",
  val authorizedUids: List<String> = emptyList(),
  val patientCode: String = "",
  val name: String = "",
  val age: Int = 0,
  val ward: String = "",
  val assignedDoctorId: String = "",
  val assignedDoctorName: String = "",
  val activeAlertId: String = "",
  val alertEpisodeCounter: Int = 0,
  val latestRiskProbability: Double = 0.0,
  val latestRiskCategory: String = RiskCategory.NONE.label,
  val latestVitalsSummary: String = "No observations recorded",
  val isSimulated: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class VitalObservation(
  @DocumentId val id: String = "",
  val ownerId: String = "",
  val authorizedUids: List<String> = emptyList(),
  val patientId: String = "",
  val heartRate: Double = 0.0,
  val systolicBp: Double = 0.0,
  val diastolicBp: Double = 0.0,
  val spo2: Double = 0.0,
  val respiratoryRate: Double = 0.0,
  val temperatureC: Double = 0.0,
  val patientAge: Int = 0,
  val recordedByName: String = "",
  val isSimulated: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null
)

@IgnoreExtraProperties
data class PredictionRecord(
  @DocumentId val id: String = "",
  val ownerId: String = "",
  val authorizedUids: List<String> = emptyList(),
  val patientId: String = "",
  val observationId: String = "",
  val modelName: String = "Random Forest",
  val riskProbability: Double = 0.0,
  val riskCategory: String = RiskCategory.LOW.label,
  val prototypeThreshold: Double = 0.50,
  val abnormalCount: Int = 0,
  val abnormalSignals: List<String> = emptyList(),
  val modelContributions: List<String> = emptyList(),
  val featureSummary: String = "",
  val predictionStatus: String = "COMPLETED",
  val isSimulated: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null
)

@IgnoreExtraProperties
data class ClinicalAlert(
  @DocumentId val id: String = "",
  val ownerId: String = "",
  val authorizedUids: List<String> = emptyList(),
  val patientId: String = "",
  val patientName: String = "",
  val assignedDoctorId: String = "",
  val assignedDoctorName: String = "",
  val latestPredictionId: String = "",
  val episodeNumber: Int = 1,
  val riskProbability: Double = 0.0,
  val riskCategory: String = RiskCategory.HIGH.label,
  val prototypeThreshold: Double = 0.50,
  val abnormalFlags: Int = 0,
  val contributingSignals: List<String> = emptyList(),
  val status: String = AlertStatus.NEW.label,
  val occurrenceCount: Int = 1,
  val acknowledgedBy: String = "",
  val resolutionNote: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class AuditLog(
  @DocumentId val id: String = "",
  val ownerId: String = "",
  val authorizedUids: List<String> = emptyList(),
  val actorName: String = "",
  val actorRole: String = WorkspaceRole.PATIENT.label,
  val action: String = "",
  val targetType: String = "",
  val targetId: String = "",
  val summary: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null
)

enum class VitalStatusIndicator(val label: String, val displayTitle: String) {
  NORMAL("NORMAL", "Normal • Stable"),
  WATCH("WATCH", "Moderate Watch"),
  CRITICAL("CRITICAL", "Critical • High Risk");

  companion object {
    fun fromString(value: String?): VitalStatusIndicator =
      entries.firstOrNull { it.label == value || it.name == value } ?: NORMAL

    fun fromRiskCategory(category: RiskCategory): VitalStatusIndicator = when (category) {
      RiskCategory.HIGH -> CRITICAL
      RiskCategory.MODERATE -> WATCH
      RiskCategory.LOW, RiskCategory.NONE -> NORMAL
    }
  }
}

@IgnoreExtraProperties
data class VitalRecord(
  @DocumentId val id: String = "",
  val userId: String = "",
  val authorizedUids: List<String> = emptyList(),
  val patientId: String = "",
  val patientName: String = "",
  val heartRate: Double = 0.0,
  val systolicBp: Double = 0.0,
  val diastolicBp: Double = 0.0,
  val bloodPressure: String = "",
  val spo2: Double = 0.0,
  val respiratoryRate: Double = 0.0,
  val temperatureC: Double = 0.0,
  val riskProbability: Double = 0.0,
  val riskCategory: String = RiskCategory.LOW.label,
  val statusIndicator: String = VitalStatusIndicator.NORMAL.label,
  val abnormalSignals: List<String> = emptyList(),
  val recordedByName: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null
)

enum class HistoricalTrendRange(
  val shortLabel: String,
  val displayTitle: String,
  val daysWindow: Long?
) {
  LAST_24H("24H", "Last 24h", 1L),
  LAST_7D("7D", "7 Days", 7L),
  LAST_30D("30D", "30 Days", 30L),
  LAST_90D("90D", "90 Days", 90L),
  ALL_TIME("ALL", "All Time", null);

  fun filterObservations(
    observations: List<VitalObservation>,
    nowEpochMs: Long = System.currentTimeMillis()
  ): List<VitalObservation> {
    val sorted = observations.sortedBy { it.createdAt?.toDate()?.time ?: 0L }
    val windowDays = daysWindow ?: return sorted
    val cutoffMs = nowEpochMs - windowDays * 24L * 60L * 60L * 1000L
    return sorted.filter { obs ->
      val obsTime = obs.createdAt?.toDate()?.time ?: nowEpochMs
      obsTime >= cutoffMs
    }
  }

  fun filterPredictions(
    predictions: List<PredictionRecord>,
    nowEpochMs: Long = System.currentTimeMillis()
  ): List<PredictionRecord> {
    val sorted = predictions.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
    val windowDays = daysWindow ?: return sorted
    val cutoffMs = nowEpochMs - windowDays * 24L * 60L * 60L * 1000L
    return sorted.filter { pred ->
      val predTime = pred.createdAt?.toDate()?.time ?: nowEpochMs
      predTime >= cutoffMs
    }
  }
}

data class MetricTrendStats(
  val min: Double,
  val max: Double,
  val average: Double,
  val latest: Double,
  val deltaFromStart: Double
)

data class PatientVitalTrendSummary(
  val readingCount: Int = 0,
  val earliestTimestamp: Timestamp? = null,
  val latestTimestamp: Timestamp? = null,
  val heartRate: MetricTrendStats? = null,
  val systolicBp: MetricTrendStats? = null,
  val diastolicBp: MetricTrendStats? = null,
  val spo2: MetricTrendStats? = null,
  val respiratoryRate: MetricTrendStats? = null,
  val temperatureC: MetricTrendStats? = null,
  val highRiskAssessments: Int = 0,
  val moderateRiskAssessments: Int = 0,
  val lowRiskAssessments: Int = 0
) {
  companion object {
    fun compute(
      observations: List<VitalObservation>,
      predictions: List<PredictionRecord>
    ): PatientVitalTrendSummary {
      if (observations.isEmpty()) {
        return PatientVitalTrendSummary(
          highRiskAssessments = predictions.count { it.riskCategory == RiskCategory.HIGH.label },
          moderateRiskAssessments = predictions.count { it.riskCategory == RiskCategory.MODERATE.label },
          lowRiskAssessments = predictions.count { it.riskCategory == RiskCategory.LOW.label }
        )
      }
      val ordered = observations.sortedBy { it.createdAt?.toDate()?.time ?: 0L }

      fun statsFor(extractor: (VitalObservation) -> Double): MetricTrendStats {
        val values = ordered.map(extractor)
        val first = values.first()
        val last = values.last()
        return MetricTrendStats(
          min = values.min(),
          max = values.max(),
          average = values.average(),
          latest = last,
          deltaFromStart = last - first
        )
      }

      return PatientVitalTrendSummary(
        readingCount = ordered.size,
        earliestTimestamp = ordered.first().createdAt,
        latestTimestamp = ordered.last().createdAt,
        heartRate = statsFor { it.heartRate },
        systolicBp = statsFor { it.systolicBp },
        diastolicBp = statsFor { it.diastolicBp },
        spo2 = statsFor { it.spo2 },
        respiratoryRate = statsFor { it.respiratoryRate },
        temperatureC = statsFor { it.temperatureC },
        highRiskAssessments = predictions.count { it.riskCategory == RiskCategory.HIGH.label },
        moderateRiskAssessments = predictions.count { it.riskCategory == RiskCategory.MODERATE.label },
        lowRiskAssessments = predictions.count { it.riskCategory == RiskCategory.LOW.label }
      )
    }
  }
}

enum class ThresholdPreset(val label: String, val description: String) {
  STANDARD_ADULT("Standard Adult", "Baseline adult telemetry limits (HR 50–100, SpO₂ ≥ 94%)"),
  COPD_HYPERCAPNIC("COPD / Hypercapnic", "Permissive oxygen floor (SpO₂ ≥ 88%, RR 10–26)"),
  CARDIAC_SEPSIS_WATCH("Cardiac / Sepsis Watch", "Tighter surveillance (HR 55–95, SpO₂ ≥ 95%, Temp ≤ 37.8°C)")
}

@Keep
@IgnoreExtraProperties
data class PatientThreshold(
  @DocumentId val id: String = "",
  val ownerId: String = "",
  val authorizedUids: List<String> = emptyList(),
  val patientId: String = "",
  val patientName: String = "",
  val minHeartRate: Double = DEFAULT_MIN_HEART_RATE,
  val maxHeartRate: Double = DEFAULT_MAX_HEART_RATE,
  val minSystolicBp: Double = DEFAULT_MIN_SYSTOLIC_BP,
  val maxSystolicBp: Double = DEFAULT_MAX_SYSTOLIC_BP,
  val minDiastolicBp: Double = DEFAULT_MIN_DIASTOLIC_BP,
  val maxDiastolicBp: Double = DEFAULT_MAX_DIASTOLIC_BP,
  val minSpo2: Double = DEFAULT_MIN_SPO2,
  val minRespiratoryRate: Double = DEFAULT_MIN_RESPIRATORY_RATE,
  val maxRespiratoryRate: Double = DEFAULT_MAX_RESPIRATORY_RATE,
  val minTemperatureC: Double = DEFAULT_MIN_TEMPERATURE_C,
  val maxTemperatureC: Double = DEFAULT_MAX_TEMPERATURE_C,
  val alertsEnabled: Boolean = true,
  val updatedByName: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
) {
  fun validateBounds(): String? {
    if (minHeartRate !in 20.0..150.0 || maxHeartRate !in 50.0..250.0 || minHeartRate >= maxHeartRate) {
      return "Heart rate limits must fall within 20–150 (min) and 50–250 (max) BPM with min < max."
    }
    if (minSystolicBp !in 40.0..180.0 || maxSystolicBp !in 80.0..280.0 || minSystolicBp >= maxSystolicBp) {
      return "Systolic BP limits must fall within 40–180 (min) and 80–280 (max) mmHg with min < max."
    }
    if (minDiastolicBp !in 20.0..120.0 || maxDiastolicBp !in 40.0..180.0 || minDiastolicBp >= maxDiastolicBp) {
      return "Diastolic BP limits must fall within 20–120 (min) and 40–180 (max) mmHg with min < max."
    }
    if (minSpo2 !in 50.0..99.0) {
      return "Minimum SpO₂ floor must be between 50% and 99%."
    }
    if (minRespiratoryRate !in 4.0..30.0 || maxRespiratoryRate !in 10.0..70.0 || minRespiratoryRate >= maxRespiratoryRate) {
      return "Respiratory rate limits must fall within 4–30 (min) and 10–70 (max) /min with min < max."
    }
    if (minTemperatureC !in 30.0..38.0 || maxTemperatureC !in 36.0..43.0 || minTemperatureC >= maxTemperatureC) {
      return "Temperature limits must fall within 30.0–38.0°C (min) and 36.0–43.0°C (max) with min < max."
    }
    return null
  }

  companion object {
    const val DEFAULT_MIN_HEART_RATE = 50.0
    const val DEFAULT_MAX_HEART_RATE = 100.0
    const val DEFAULT_MIN_SYSTOLIC_BP = 95.0
    const val DEFAULT_MAX_SYSTOLIC_BP = 160.0
    const val DEFAULT_MIN_DIASTOLIC_BP = 50.0
    const val DEFAULT_MAX_DIASTOLIC_BP = 100.0
    const val DEFAULT_MIN_SPO2 = 94.0
    const val DEFAULT_MIN_RESPIRATORY_RATE = 10.0
    const val DEFAULT_MAX_RESPIRATORY_RATE = 22.0
    const val DEFAULT_MIN_TEMPERATURE_C = 35.5
    const val DEFAULT_MAX_TEMPERATURE_C = 38.0

    fun forPatient(
      patient: Patient,
      preset: ThresholdPreset = ThresholdPreset.STANDARD_ADULT
    ): PatientThreshold = when (preset) {
      ThresholdPreset.STANDARD_ADULT -> PatientThreshold(
        id = patient.id,
        patientId = patient.id,
        patientName = patient.name
      )
      ThresholdPreset.COPD_HYPERCAPNIC -> PatientThreshold(
        id = patient.id,
        patientId = patient.id,
        patientName = patient.name,
        minHeartRate = 55.0,
        maxHeartRate = 110.0,
        minSystolicBp = 95.0,
        maxSystolicBp = 165.0,
        minDiastolicBp = 55.0,
        maxDiastolicBp = 100.0,
        minSpo2 = 88.0,
        minRespiratoryRate = 10.0,
        maxRespiratoryRate = 26.0,
        minTemperatureC = 35.5,
        maxTemperatureC = 38.0
      )
      ThresholdPreset.CARDIAC_SEPSIS_WATCH -> PatientThreshold(
        id = patient.id,
        patientId = patient.id,
        patientName = patient.name,
        minHeartRate = 55.0,
        maxHeartRate = 95.0,
        minSystolicBp = 100.0,
        maxSystolicBp = 150.0,
        minDiastolicBp = 55.0,
        maxDiastolicBp = 92.0,
        minSpo2 = 95.0,
        minRespiratoryRate = 11.0,
        maxRespiratoryRate = 20.0,
        minTemperatureC = 35.8,
        maxTemperatureC = 37.8
      )
    }
  }
}


