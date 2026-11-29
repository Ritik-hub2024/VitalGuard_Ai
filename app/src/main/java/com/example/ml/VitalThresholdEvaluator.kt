package com.example.ml

import com.example.model.PatientThreshold
import com.example.model.VitalObservation
import com.example.model.VitalRecord
import java.util.Locale

enum class BreachSeverity {
  NORMAL,
  WARNING,
  CRITICAL
}

data class ThresholdBreach(
  val parameterName: String,
  val measuredDisplay: String,
  val limitDisplay: String,
  val description: String,
  val isCritical: Boolean
)

data class ThresholdEvaluationResult(
  val patientId: String,
  val alertsEnabled: Boolean,
  val breaches: List<ThresholdBreach>,
  val severity: BreachSeverity,
  val summaryText: String,
  val fingerprint: String
) {
  val hasBreach: Boolean get() = alertsEnabled && breaches.isNotEmpty()
}

/**
 * Evaluates physiological vital readings against a patient's personalized
 * [PatientThreshold] configuration (falling back to standard adult bounds).
 */
object VitalThresholdEvaluator {

  fun evaluate(
    observation: VitalObservation,
    threshold: PatientThreshold = PatientThreshold(patientId = observation.patientId)
  ): ThresholdEvaluationResult = evaluateRaw(
    patientId = observation.patientId,
    heartRate = observation.heartRate,
    systolicBp = observation.systolicBp,
    diastolicBp = observation.diastolicBp,
    spo2 = observation.spo2,
    respiratoryRate = observation.respiratoryRate,
    temperatureC = observation.temperatureC,
    threshold = threshold,
    readingId = observation.id
  )

  fun evaluate(
    record: VitalRecord,
    threshold: PatientThreshold = PatientThreshold(patientId = record.patientId)
  ): ThresholdEvaluationResult = evaluateRaw(
    patientId = record.patientId,
    heartRate = record.heartRate,
    systolicBp = record.systolicBp,
    diastolicBp = record.diastolicBp,
    spo2 = record.spo2,
    respiratoryRate = record.respiratoryRate,
    temperatureC = record.temperatureC,
    threshold = threshold,
    readingId = record.id
  )

  fun evaluate(
    vitals: ValidatedVitals,
    threshold: PatientThreshold = PatientThreshold()
  ): ThresholdEvaluationResult = evaluateRaw(
    patientId = threshold.patientId,
    heartRate = vitals.heartRate,
    systolicBp = vitals.systolicBp,
    diastolicBp = vitals.diastolicBp,
    spo2 = vitals.spo2,
    respiratoryRate = vitals.respiratoryRate,
    temperatureC = vitals.temperatureC,
    threshold = threshold,
    readingId = ""
  )

  fun evaluateRaw(
    patientId: String,
    heartRate: Double,
    systolicBp: Double,
    diastolicBp: Double,
    spo2: Double,
    respiratoryRate: Double,
    temperatureC: Double,
    threshold: PatientThreshold,
    readingId: String = ""
  ): ThresholdEvaluationResult {
    if (!threshold.alertsEnabled) {
      return ThresholdEvaluationResult(
        patientId = patientId,
        alertsEnabled = false,
        breaches = emptyList(),
        severity = BreachSeverity.NORMAL,
        summaryText = "Background threshold notifications are paused for this patient.",
        fingerprint = ""
      )
    }

    val breaches = mutableListOf<ThresholdBreach>()

    if (heartRate < threshold.minHeartRate) {
      val delta = threshold.minHeartRate - heartRate
      breaches += ThresholdBreach(
        parameterName = "Heart Rate",
        measuredDisplay = "${heartRate.toInt()} BPM",
        limitDisplay = "≥ ${threshold.minHeartRate.toInt()} BPM",
        description = "Heart rate low (${heartRate.toInt()} BPM < min ${threshold.minHeartRate.toInt()} BPM)",
        isCritical = delta >= 12.0 || heartRate < 42.0
      )
    } else if (heartRate > threshold.maxHeartRate) {
      val delta = heartRate - threshold.maxHeartRate
      breaches += ThresholdBreach(
        parameterName = "Heart Rate",
        measuredDisplay = "${heartRate.toInt()} BPM",
        limitDisplay = "≤ ${threshold.maxHeartRate.toInt()} BPM",
        description = "Heart rate high (${heartRate.toInt()} BPM > max ${threshold.maxHeartRate.toInt()} BPM)",
        isCritical = delta >= 20.0 || heartRate >= 130.0
      )
    }

    if (spo2 < threshold.minSpo2) {
      val delta = threshold.minSpo2 - spo2
      breaches += ThresholdBreach(
        parameterName = "SpO₂",
        measuredDisplay = String.format(Locale.US, "%.1f%%", spo2),
        limitDisplay = String.format(Locale.US, "≥ %.0f%%", threshold.minSpo2),
        description = String.format(
          Locale.US,
          "SpO₂ low (%.1f%% < floor %.0f%%)",
          spo2,
          threshold.minSpo2
        ),
        isCritical = delta >= 3.0 || spo2 < 90.0
      )
    }

    if (systolicBp < threshold.minSystolicBp) {
      val delta = threshold.minSystolicBp - systolicBp
      breaches += ThresholdBreach(
        parameterName = "Systolic BP",
        measuredDisplay = "${systolicBp.toInt()} mmHg",
        limitDisplay = "≥ ${threshold.minSystolicBp.toInt()} mmHg",
        description = "Systolic BP low (${systolicBp.toInt()} mmHg < min ${threshold.minSystolicBp.toInt()} mmHg)",
        isCritical = delta >= 10.0 || systolicBp < 90.0
      )
    } else if (systolicBp > threshold.maxSystolicBp) {
      val delta = systolicBp - threshold.maxSystolicBp
      breaches += ThresholdBreach(
        parameterName = "Systolic BP",
        measuredDisplay = "${systolicBp.toInt()} mmHg",
        limitDisplay = "≤ ${threshold.maxSystolicBp.toInt()} mmHg",
        description = "Systolic BP high (${systolicBp.toInt()} mmHg > max ${threshold.maxSystolicBp.toInt()} mmHg)",
        isCritical = delta >= 20.0 || systolicBp >= 180.0
      )
    }

    if (diastolicBp < threshold.minDiastolicBp) {
      breaches += ThresholdBreach(
        parameterName = "Diastolic BP",
        measuredDisplay = "${diastolicBp.toInt()} mmHg",
        limitDisplay = "≥ ${threshold.minDiastolicBp.toInt()} mmHg",
        description = "Diastolic BP low (${diastolicBp.toInt()} mmHg < min ${threshold.minDiastolicBp.toInt()} mmHg)",
        isCritical = diastolicBp < 45.0
      )
    } else if (diastolicBp > threshold.maxDiastolicBp) {
      breaches += ThresholdBreach(
        parameterName = "Diastolic BP",
        measuredDisplay = "${diastolicBp.toInt()} mmHg",
        limitDisplay = "≤ ${threshold.maxDiastolicBp.toInt()} mmHg",
        description = "Diastolic BP high (${diastolicBp.toInt()} mmHg > max ${threshold.maxDiastolicBp.toInt()} mmHg)",
        isCritical = diastolicBp >= 115.0
      )
    }

    if (respiratoryRate < threshold.minRespiratoryRate) {
      breaches += ThresholdBreach(
        parameterName = "Respiratory Rate",
        measuredDisplay = "${respiratoryRate.toInt()} /min",
        limitDisplay = "≥ ${threshold.minRespiratoryRate.toInt()} /min",
        description = "Respiratory rate depressed (${respiratoryRate.toInt()} /min < min ${threshold.minRespiratoryRate.toInt()} /min)",
        isCritical = respiratoryRate <= 8.0
      )
    } else if (respiratoryRate > threshold.maxRespiratoryRate) {
      val delta = respiratoryRate - threshold.maxRespiratoryRate
      breaches += ThresholdBreach(
        parameterName = "Respiratory Rate",
        measuredDisplay = "${respiratoryRate.toInt()} /min",
        limitDisplay = "≤ ${threshold.maxRespiratoryRate.toInt()} /min",
        description = "Respiratory rate high (${respiratoryRate.toInt()} /min > max ${threshold.maxRespiratoryRate.toInt()} /min)",
        isCritical = delta >= 5.0 || respiratoryRate >= 28.0
      )
    }

    if (temperatureC < threshold.minTemperatureC) {
      breaches += ThresholdBreach(
        parameterName = "Temperature",
        measuredDisplay = String.format(Locale.US, "%.1f°C", temperatureC),
        limitDisplay = String.format(Locale.US, "≥ %.1f°C", threshold.minTemperatureC),
        description = String.format(
          Locale.US,
          "Temperature low (%.1f°C < min %.1f°C)",
          temperatureC,
          threshold.minTemperatureC
        ),
        isCritical = temperatureC < 35.0
      )
    } else if (temperatureC > threshold.maxTemperatureC) {
      breaches += ThresholdBreach(
        parameterName = "Temperature",
        measuredDisplay = String.format(Locale.US, "%.1f°C", temperatureC),
        limitDisplay = String.format(Locale.US, "≤ %.1f°C", threshold.maxTemperatureC),
        description = String.format(
          Locale.US,
          "Temperature elevated (%.1f°C > max %.1f°C)",
          temperatureC,
          threshold.maxTemperatureC
        ),
        isCritical = temperatureC >= 39.0
      )
    }

    val severity = when {
      breaches.isEmpty() -> BreachSeverity.NORMAL
      breaches.any { it.isCritical } || breaches.size >= 2 -> BreachSeverity.CRITICAL
      else -> BreachSeverity.WARNING
    }

    val summaryText = if (breaches.isEmpty()) {
      "All 6 vital parameters within personalized threshold range."
    } else {
      breaches.joinToString("; ") { "${it.parameterName}: ${it.measuredDisplay} (limit ${it.limitDisplay})" }
    }

    val keyParts = breaches.joinToString("|") { "${it.parameterName}:${it.measuredDisplay}" }
    val fingerprint = if (breaches.isEmpty()) {
      ""
    } else {
      "${patientId}_${readingId}_${threshold.minHeartRate}_${threshold.maxHeartRate}_${threshold.minSpo2}_$keyParts"
    }

    return ThresholdEvaluationResult(
      patientId = patientId,
      alertsEnabled = true,
      breaches = breaches,
      severity = severity,
      summaryText = summaryText,
      fingerprint = fingerprint
    )
  }
}
