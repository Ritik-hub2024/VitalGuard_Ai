package com.example.ml

import com.example.model.Patient
import com.example.model.PatientThreshold
import com.example.model.ThresholdPreset
import com.example.model.VitalObservation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VitalThresholdEvaluatorTest {

  @Test
  fun validateBounds_rejectsInvertedOrOutOfRangeLimits() {
    val valid = PatientThreshold(patientId = "pt_1", patientName = "Test Patient")
    assertNull(valid.validateBounds())

    val invertedHr = valid.copy(minHeartRate = 130.0, maxHeartRate = 110.0)
    assertNotNull(invertedHr.validateBounds())

    val invalidSpo2 = valid.copy(minSpo2 = 45.0)
    assertNotNull(invalidSpo2.validateBounds())

    val invertedTemp = valid.copy(minTemperatureC = 37.8, maxTemperatureC = 36.8)
    assertNotNull(invertedTemp.validateBounds())
  }

  @Test
  fun evaluate_honorsPersonalizedCopdVsCardiacPresets() {
    val obs = VitalObservation(
      id = "obs_copd_1",
      patientId = "pt_copd",
      heartRate = 98.0,
      systolicBp = 122.0,
      diastolicBp = 76.0,
      spo2 = 90.0,
      respiratoryRate = 23.0,
      temperatureC = 37.0,
      patientAge = 71
    )
    val patient = Patient(id = "pt_copd", name = "COPD Patient", age = 71, ward = "Pulm-2")

    // Standard Adult flags both SpO2 (90 < 94) and RR (23 > 22)
    val standardResult = VitalThresholdEvaluator.evaluate(
      obs,
      PatientThreshold.forPatient(patient, ThresholdPreset.STANDARD_ADULT)
    )
    assertTrue(standardResult.hasBreach)
    assertEquals(2, standardResult.breaches.size)
    assertEquals(BreachSeverity.CRITICAL, standardResult.severity)

    // COPD preset (SpO2 floor 88%, RR <= 26, HR <= 110) considers same reading normal
    val copdResult = VitalThresholdEvaluator.evaluate(
      obs,
      PatientThreshold.forPatient(patient, ThresholdPreset.COPD_HYPERCAPNIC)
    )
    assertFalse(copdResult.hasBreach)
    assertEquals(BreachSeverity.NORMAL, copdResult.severity)
  }

  @Test
  fun evaluate_suppressesBreachesWhenAlertsPaused() {
    val obs = VitalObservation(
      id = "obs_paused",
      patientId = "pt_p",
      heartRate = 140.0,
      systolicBp = 82.0,
      diastolicBp = 52.0,
      spo2 = 86.0,
      respiratoryRate = 30.0,
      temperatureC = 39.2,
      patientAge = 64
    )
    val paused = PatientThreshold(patientId = "pt_p", alertsEnabled = false)
    val result = VitalThresholdEvaluator.evaluate(obs, paused)
    assertFalse(result.alertsEnabled)
    assertFalse(result.hasBreach)
    assertTrue(result.breaches.isEmpty())
  }
}
