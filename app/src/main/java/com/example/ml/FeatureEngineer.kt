package com.example.ml

import com.example.model.VitalObservation
import kotlin.math.max

data class EngineeredFeatures(
  val heartRate: Double,
  val systolicBp: Double,
  val diastolicBp: Double,
  val spo2: Double,
  val respiratoryRate: Double,
  val temperatureC: Double,
  val age: Double,
  val pulsePressure: Double,
  val shockIndex: Double,
  val deltaHeartRate: Double,
  val deltaSpo2: Double,
  val deltaRespiratoryRate: Double,
  val deltaSystolicBp: Double,
  val deltaTemperatureC: Double,
  val rollingAvgHr3: Double,
  val rollingAvgSpo2_3: Double,
  val rollingAvgRr3: Double,
  val abnormalCount: Int,
  val worseningTrendCount: Int,
  val hasSufficientHistory: Boolean,
  val trendDescriptions: List<String>
) {
  fun toOrderedVector(): DoubleArray = doubleArrayOf(
    heartRate,
    systolicBp,
    diastolicBp,
    spo2,
    respiratoryRate,
    temperatureC,
    age,
    pulsePressure,
    shockIndex,
    deltaHeartRate,
    deltaSpo2,
    deltaRespiratoryRate,
    deltaSystolicBp,
    deltaTemperatureC,
    rollingAvgHr3,
    rollingAvgSpo2_3,
    rollingAvgRr3,
    abnormalCount.toDouble(),
    worseningTrendCount.toDouble()
  )

  fun toSummaryString(): String {
    val historyNote = if (hasSufficientHistory) "Time-series deltas active" else "Baseline snapshot (no prior history)"
    val trendNote = if (trendDescriptions.isEmpty()) "No acute worsening deltas" else trendDescriptions.joinToString("; ")
    return "$historyNote • Shock Index: ${String.format("%.2f", shockIndex)} • $trendNote"
  }

  companion object {
    val FEATURE_NAMES = listOf(
      "heart_rate",
      "systolic_bp",
      "diastolic_bp",
      "spo2",
      "respiratory_rate",
      "temperature_c",
      "age",
      "pulse_pressure",
      "shock_index",
      "delta_hr",
      "delta_spo2",
      "delta_rr",
      "delta_sbp",
      "delta_temp",
      "rolling_hr_3",
      "rolling_spo2_3",
      "rolling_rr_3",
      "abnormal_count",
      "worsening_trend_count"
    )
  }
}

object FeatureEngineer {

  /**
   * Computes time-ordered features using ONLY observations recorded at or before the current reading.
   * Never uses future observations. Handles insufficient history safely.
   */
  fun extract(
    current: ValidatedVitals,
    chronologicalPriorHistory: List<VitalObservation>
  ): EngineeredFeatures {
    val prior = chronologicalPriorHistory.lastOrNull()
    val window = (chronologicalPriorHistory.takeLast(2).map {
      ValidatedVitals(
        heartRate = it.heartRate,
        systolicBp = it.systolicBp,
        diastolicBp = it.diastolicBp,
        spo2 = it.spo2,
        respiratoryRate = it.respiratoryRate,
        temperatureC = it.temperatureC,
        patientAge = it.patientAge
      )
    } + current)

    val deltaHr = if (prior != null) current.heartRate - prior.heartRate else 0.0
    val deltaSpo2 = if (prior != null) current.spo2 - prior.spo2 else 0.0
    val deltaRr = if (prior != null) current.respiratoryRate - prior.respiratoryRate else 0.0
    val deltaSbp = if (prior != null) current.systolicBp - prior.systolicBp else 0.0
    val deltaTemp = if (prior != null) current.temperatureC - prior.temperatureC else 0.0

    val rollingHr = window.map { it.heartRate }.average()
    val rollingSpo2 = window.map { it.spo2 }.average()
    val rollingRr = window.map { it.respiratoryRate }.average()

    val pulsePressure = current.systolicBp - current.diastolicBp
    val shockIndex = current.heartRate / max(1.0, current.systolicBp)
    val abnormalCount = VitalPreprocessor.evaluateAbnormalSignals(current).size

    val trends = mutableListOf<String>()
    if (prior != null) {
      if (deltaHr >= 10.0) trends += "Increasing heart rate (+${deltaHr.toInt()} BPM)"
      if (deltaSpo2 <= -2.0) trends += "Decreasing SpO₂ (${String.format("%.1f", deltaSpo2)}%)"
      if (deltaRr >= 3.0) trends += "Increasing respiratory rate (+${deltaRr.toInt()} /min)"
      if (deltaTemp >= 0.5) trends += "Rising body temperature (+${String.format("%.1f", deltaTemp)} °C)"
      if (deltaSbp <= -10.0) trends += "Falling systolic BP (${deltaSbp.toInt()} mmHg)"
    }

    return EngineeredFeatures(
      heartRate = current.heartRate,
      systolicBp = current.systolicBp,
      diastolicBp = current.diastolicBp,
      spo2 = current.spo2,
      respiratoryRate = current.respiratoryRate,
      temperatureC = current.temperatureC,
      age = current.patientAge.toDouble(),
      pulsePressure = pulsePressure,
      shockIndex = shockIndex,
      deltaHeartRate = deltaHr,
      deltaSpo2 = deltaSpo2,
      deltaRespiratoryRate = deltaRr,
      deltaSystolicBp = deltaSbp,
      deltaTemperatureC = deltaTemp,
      rollingAvgHr3 = rollingHr,
      rollingAvgSpo2_3 = rollingSpo2,
      rollingAvgRr3 = rollingRr,
      abnormalCount = abnormalCount,
      worseningTrendCount = trends.size,
      hasSufficientHistory = prior != null,
      trendDescriptions = trends
    )
  }
}
