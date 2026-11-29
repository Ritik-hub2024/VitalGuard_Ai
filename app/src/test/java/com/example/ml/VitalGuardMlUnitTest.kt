package com.example.ml

import com.example.model.RiskCategory
import com.example.model.VitalObservation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VitalGuardMlUnitTest {

  @Test
  fun validateAndPreprocess_rejectsInvalidBoundsAndDiastolicExceedingSystolic() {
    val result = VitalPreprocessor.validateAndPreprocess(
      RawVitalInput(
        heartRate = "310",
        systolicBp = "90",
        diastolicBp = "95",
        spo2 = "105",
        respiratoryRate = "16",
        temperatureC = "37.0",
        age = "abc"
      )
    )
    assertTrue(result is ValidationResult.Invalid)
    val invalid = result as ValidationResult.Invalid
    assertTrue(invalid.fieldErrors.containsKey("heartRate"))
    assertTrue(invalid.fieldErrors.containsKey("diastolicBp"))
    assertTrue(invalid.fieldErrors.containsKey("spo2"))
    assertTrue(invalid.fieldErrors.containsKey("age"))
  }

  @Test
  fun featureEngineer_handlesEmptyHistorySafelyAndComputesOrderedDeltas() {
    val current = ValidatedVitals(120.0, 92.0, 58.0, 89.0, 26.0, 38.6, 65)

    val noHistory = FeatureEngineer.extract(current, emptyList())
    assertFalse(noHistory.hasSufficientHistory)
    assertEquals(0.0, noHistory.deltaHeartRate, 0.001)
    assertEquals(0.0, noHistory.deltaSpo2, 0.001)

    val prior = listOf(
      VitalObservation(
        heartRate = 85.0,
        systolicBp = 118.0,
        diastolicBp = 74.0,
        spo2 = 97.0,
        respiratoryRate = 17.0,
        temperatureC = 37.0,
        patientAge = 65
      )
    )
    val withHistory = FeatureEngineer.extract(current, prior)
    assertTrue(withHistory.hasSufficientHistory)
    assertEquals(35.0, withHistory.deltaHeartRate, 0.001)
    assertEquals(-8.0, withHistory.deltaSpo2, 0.001)
    assertTrue(withHistory.worseningTrendCount >= 4)
  }

  @Test
  fun mlModels_distinguishNormalVsDeterioratingVitalsAndProduceHoldoutMetrics() {
    val normal = ValidatedVitals(74.0, 120.0, 78.0, 98.0, 15.0, 36.8, 42)
    val severe = ValidatedVitals(126.0, 88.0, 55.0, 88.0, 28.0, 38.9, 68)

    MlModelType.entries.forEach { model ->
      val lowOut = VitalGuardMlEngine.predict(normal, emptyList(), model)
      val highOut = VitalGuardMlEngine.predict(severe, emptyList(), model)

      assertEquals(RiskCategory.LOW, lowOut.riskCategory)
      assertEquals(RiskCategory.HIGH, highOut.riskCategory)
      assertTrue(highOut.riskProbability > lowOut.riskProbability)
      assertTrue(highOut.shouldTriggerAlert)
      assertTrue(highOut.abnormalSignals.isNotEmpty())
      assertTrue(highOut.modelContributions.isNotEmpty())
    }

    val evals = VitalGuardMlEngine.evaluateModelsOnSyntheticHoldout()
    assertEquals(2, evals.size)
    evals.forEach { metric ->
      assertEquals(40, metric.holdoutSize)
      assertTrue(metric.accuracy in 0.5..1.0)
      assertTrue(metric.rocAuc in 0.5..1.0)
      assertTrue(metric.recallSensitivity in 0.5..1.0)
    }
  }
}
