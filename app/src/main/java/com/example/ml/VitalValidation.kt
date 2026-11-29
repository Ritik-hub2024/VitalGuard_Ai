package com.example.ml

data class RawVitalInput(
  val heartRate: String,
  val systolicBp: String,
  val diastolicBp: String,
  val spo2: String,
  val respiratoryRate: String,
  val temperatureC: String,
  val age: String
)

data class ValidatedVitals(
  val heartRate: Double,
  val systolicBp: Double,
  val diastolicBp: Double,
  val spo2: Double,
  val respiratoryRate: Double,
  val temperatureC: Double,
  val patientAge: Int
)

sealed interface ValidationResult {
  data class Valid(val vitals: ValidatedVitals) : ValidationResult
  data class Invalid(val fieldErrors: Map<String, String>, val summary: String) : ValidationResult
}

object VitalPreprocessor {
  const val HR_MIN = 20.0
  const val HR_MAX = 250.0
  const val SBP_MIN = 40.0
  const val SBP_MAX = 280.0
  const val DBP_MIN = 20.0
  const val DBP_MAX = 180.0
  const val SPO2_MIN = 40.0
  const val SPO2_MAX = 100.0
  const val RR_MIN = 4.0
  const val RR_MAX = 70.0
  const val TEMP_MIN = 30.0
  const val TEMP_MAX = 43.0
  const val AGE_MIN = 0
  const val AGE_MAX = 120

  fun validateAndPreprocess(input: RawVitalInput): ValidationResult {
    val errors = mutableMapOf<String, String>()

    fun parseDoubleField(key: String, raw: String, min: Double, max: Double, unit: String): Double? {
      val trimmed = raw.trim()
      if (trimmed.isEmpty()) {
        errors[key] = "Required"
        return null
      }
      val parsed = trimmed.toDoubleOrNull()
      if (parsed == null || !parsed.isFinite()) {
        errors[key] = "Enter a valid number"
        return null
      }
      if (parsed < min || parsed > max) {
        errors[key] = "Must be $min–$max $unit"
        return null
      }
      return parsed
    }

    val hr = parseDoubleField("heartRate", input.heartRate, HR_MIN, HR_MAX, "BPM")
    val sbp = parseDoubleField("systolicBp", input.systolicBp, SBP_MIN, SBP_MAX, "mmHg")
    val dbp = parseDoubleField("diastolicBp", input.diastolicBp, DBP_MIN, DBP_MAX, "mmHg")
    val spo2 = parseDoubleField("spo2", input.spo2, SPO2_MIN, SPO2_MAX, "%")
    val rr = parseDoubleField("respiratoryRate", input.respiratoryRate, RR_MIN, RR_MAX, "breaths/min")
    val temp = parseDoubleField("temperatureC", input.temperatureC, TEMP_MIN, TEMP_MAX, "°C")

    val ageTrimmed = input.age.trim()
    val age = when {
      ageTrimmed.isEmpty() -> {
        errors["age"] = "Required"
        null
      }
      ageTrimmed.toIntOrNull() == null -> {
        errors["age"] = "Enter whole years"
        null
      }
      ageTrimmed.toInt() !in AGE_MIN..AGE_MAX -> {
        errors["age"] = "Must be $AGE_MIN–$AGE_MAX yrs"
        null
      }
      else -> ageTrimmed.toInt()
    }

    if (sbp != null && dbp != null && dbp >= sbp) {
      errors["diastolicBp"] = "Diastolic must be lower than systolic ($sbp)"
    }

    if (errors.isNotEmpty()) {
      return ValidationResult.Invalid(
        fieldErrors = errors,
        summary = "Please fix ${errors.size} physiological validation error(s)."
      )
    }

    return ValidationResult.Valid(
      ValidatedVitals(
        heartRate = hr!!,
        systolicBp = sbp!!,
        diastolicBp = dbp!!,
        spo2 = spo2!!,
        respiratoryRate = rr!!,
        temperatureC = temp!!,
        patientAge = age!!
      )
    )
  }

  fun validateVitalSignEntry(
    heartRate: String,
    bloodPressure: String,
    spo2: String,
    respiratoryRate: String,
    temperatureC: String,
    defaultAge: Int = 45
  ): ValidationResult {
    val errors = mutableMapOf<String, String>()

    fun parseDouble(key: String, raw: String, min: Double, max: Double, unit: String): Double? {
      val trimmed = raw.trim()
      if (trimmed.isEmpty()) {
        errors[key] = "Required"
        return null
      }
      val parsed = trimmed.toDoubleOrNull()
      if (parsed == null || !parsed.isFinite()) {
        errors[key] = "Enter a valid number"
        return null
      }
      if (parsed < min || parsed > max) {
        errors[key] = "Must be $min–$max $unit"
        return null
      }
      return parsed
    }

    val hr = parseDouble("heartRate", heartRate, HR_MIN, HR_MAX, "BPM")
    val spo2Val = parseDouble("spo2", spo2, SPO2_MIN, SPO2_MAX, "%")
    val rr = parseDouble("respiratoryRate", respiratoryRate, RR_MIN, RR_MAX, "/min")
    val temp = parseDouble("temperatureC", temperatureC, TEMP_MIN, TEMP_MAX, "°C")

    val bpTrimmed = bloodPressure.trim()
    var sbp: Double? = null
    var dbp: Double? = null
    if (bpTrimmed.isEmpty()) {
      errors["bloodPressure"] = "Required (e.g. 120/80)"
    } else {
      val parts = bpTrimmed.split("/")
      if (parts.size != 2) {
        errors["bloodPressure"] = "Use Systolic/Diastolic format (e.g. 120/80)"
      } else {
        val sysParsed = parts[0].trim().toDoubleOrNull()
        val diaParsed = parts[1].trim().toDoubleOrNull()
        when {
          sysParsed == null || diaParsed == null || !sysParsed.isFinite() || !diaParsed.isFinite() -> {
            errors["bloodPressure"] = "Enter numeric BP values (e.g. 120/80)"
          }
          sysParsed < SBP_MIN || sysParsed > SBP_MAX -> {
            errors["bloodPressure"] = "Systolic must be $SBP_MIN–$SBP_MAX mmHg"
          }
          diaParsed < DBP_MIN || diaParsed > DBP_MAX -> {
            errors["bloodPressure"] = "Diastolic must be $DBP_MIN–$DBP_MAX mmHg"
          }
          diaParsed >= sysParsed -> {
            errors["bloodPressure"] = "Diastolic must be lower than systolic"
          }
          else -> {
            sbp = sysParsed
            dbp = diaParsed
          }
        }
      }
    }

    if (errors.isNotEmpty()) {
      return ValidationResult.Invalid(
        fieldErrors = errors,
        summary = "Please correct ${errors.size} vital-sign input error(s)."
      )
    }

    return ValidationResult.Valid(
      ValidatedVitals(
        heartRate = hr!!,
        systolicBp = sbp!!,
        diastolicBp = dbp!!,
        spo2 = spo2Val!!,
        respiratoryRate = rr!!,
        temperatureC = temp!!,
        patientAge = defaultAge.coerceIn(AGE_MIN, AGE_MAX)
      )
    )
  }

  /**
   * Detects duplicate consecutive vital submissions to prevent accidental double-entry.
   */
  fun isNearDuplicateOfPrevious(
    candidate: ValidatedVitals,
    previous: ValidatedVitals?
  ): Boolean {
    if (previous == null) return false
    return kotlin.math.abs(candidate.heartRate - previous.heartRate) < 0.01 &&
      kotlin.math.abs(candidate.systolicBp - previous.systolicBp) < 0.01 &&
      kotlin.math.abs(candidate.diastolicBp - previous.diastolicBp) < 0.01 &&
      kotlin.math.abs(candidate.spo2 - previous.spo2) < 0.01 &&
      kotlin.math.abs(candidate.respiratoryRate - previous.respiratoryRate) < 0.01 &&
      kotlin.math.abs(candidate.temperatureC - previous.temperatureC) < 0.01
  }

  fun evaluateAbnormalSignals(vitals: ValidatedVitals): List<String> =
    evaluateAbnormalSignals(vitals, com.example.model.PatientThreshold())

  fun evaluateAbnormalSignals(
    vitals: ValidatedVitals,
    thresholds: com.example.model.PatientThreshold
  ): List<String> {
    return VitalThresholdEvaluator.evaluate(vitals, thresholds.copy(alertsEnabled = true))
      .breaches
      .map { it.description }
  }
}
