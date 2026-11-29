package com.example.ui

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.base.FirestoreEmulatorTestBase
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.ThemePreferencesRepository
import com.example.data.repository.VitalRepository
import com.example.ml.MlModelType
import com.example.ml.ValidatedVitals
import com.example.model.HistoricalTrendRange
import com.example.model.PatientVitalTrendSummary
import com.example.model.PredictionRecord
import com.example.model.RiskCategory
import com.example.model.VitalObservation
import com.example.model.WorkspaceRole
import com.google.firebase.Timestamp
import java.io.File
import java.util.Date
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ThemePreferencesAndPatientTrendTest : FirestoreEmulatorTestBase() {

  @get:Rule
  val tempFolder = TemporaryFolder()

  @Test
  fun themePreferencesRepository_persistsModesAndTogglesCleanly(): Unit = runBlocking {
    val file = File(tempFolder.root, "test_theme.preferences_pb")
    val dataStore = PreferenceDataStoreFactory.create(produceFile = { file })
    val repo = ThemePreferencesRepository(dataStore)

    assertEquals(ThemeMode.SYSTEM, repo.themeMode.first())
    assertFalse(ThemeMode.SYSTEM.resolveDarkTheme(isSystemInDarkTheme = false))
    assertTrue(ThemeMode.SYSTEM.resolveDarkTheme(isSystemInDarkTheme = true))

    val toggledToDark = repo.toggleLightDark(currentlyDark = false)
    assertEquals(ThemeMode.DARK, toggledToDark)
    assertEquals(ThemeMode.DARK, repo.themeMode.first())
    assertTrue(ThemeMode.DARK.resolveDarkTheme(isSystemInDarkTheme = false))

    val toggledToLight = repo.toggleLightDark(currentlyDark = true)
    assertEquals(ThemeMode.LIGHT, toggledToLight)
    assertEquals(ThemeMode.LIGHT, repo.themeMode.first())
    assertFalse(ThemeMode.LIGHT.resolveDarkTheme(isSystemInDarkTheme = true))

    repo.setThemeMode(ThemeMode.SYSTEM)
    assertEquals(ThemeMode.SYSTEM, repo.themeMode.first())
  }

  @Test
  fun historicalTrendRange_filtersWindowsAndComputesSummaryStats() {
    val nowMs = 1_750_000_000_000L
    val dayMs = 24L * 60L * 60L * 1000L

    fun obsAtDaysAgo(id: String, daysAgo: Long, hr: Double, sbp: Double, spo2: Double) =
      VitalObservation(
        id = id,
        patientId = "pt_1",
        heartRate = hr,
        systolicBp = sbp,
        diastolicBp = 72.0,
        spo2 = spo2,
        respiratoryRate = 18.0,
        temperatureC = 37.0,
        createdAt = Timestamp(Date(nowMs - daysAgo * dayMs))
      )

    val observations = listOf(
      obsAtDaysAgo("o45", 45, hr = 72.0, sbp = 120.0, spo2 = 98.0),
      obsAtDaysAgo("o15", 15, hr = 84.0, sbp = 114.0, spo2 = 96.0),
      obsAtDaysAgo("o3", 3, hr = 96.0, sbp = 104.0, spo2 = 93.0),
      obsAtDaysAgo("o0", 0, hr = 110.0, sbp = 96.0, spo2 = 91.0)
    )

    val preds = listOf(
      PredictionRecord(id = "p1", patientId = "pt_1", riskCategory = RiskCategory.LOW.label, createdAt = Timestamp(Date(nowMs - 15 * dayMs))),
      PredictionRecord(id = "p2", patientId = "pt_1", riskCategory = RiskCategory.HIGH.label, createdAt = Timestamp(Date(nowMs)))
    )

    assertEquals(1, HistoricalTrendRange.LAST_24H.filterObservations(observations, nowMs).size)
    assertEquals(2, HistoricalTrendRange.LAST_7D.filterObservations(observations, nowMs).size)
    assertEquals(3, HistoricalTrendRange.LAST_30D.filterObservations(observations, nowMs).size)
    assertEquals(4, HistoricalTrendRange.ALL_TIME.filterObservations(observations, nowMs).size)

    val allFiltered = HistoricalTrendRange.ALL_TIME.filterObservations(observations, nowMs)
    val summary = PatientVitalTrendSummary.compute(allFiltered, preds)
    assertEquals(4, summary.readingCount)
    assertNotNull(summary.heartRate)
    assertEquals(72.0, summary.heartRate!!.min, 0.01)
    assertEquals(110.0, summary.heartRate!!.max, 0.01)
    assertEquals(38.0, summary.heartRate!!.deltaFromStart, 0.01)
    assertEquals(-7.0, summary.spo2!!.deltaFromStart, 0.01)
    assertEquals(1, summary.highRiskAssessments)
    assertEquals(1, summary.lowRiskAssessments)
  }

  @Test
  fun patientSelection_fetchesPatientScopedHistoricalVitalsFromFirestore(): Unit = runBlocking {
    val email = "trend_hist_${UUID.randomUUID().toString().take(6)}@test.com"
    val uid = signInTestUser(email)
    val repo = VitalRepository(firestore, auth)

    repo.ensureUserProfile("Dr. Trend", email, WorkspaceRole.DOCTOR)

    val ptAId = withTimeout(TIMEOUT_MS) {
      repo.createPatient("Aarav Mehta", 64, "ICU-1", "PT-A01", null, "Dr. Trend", WorkspaceRole.DOCTOR)
    }
    val ptBId = withTimeout(TIMEOUT_MS) {
      repo.createPatient("Priya Nair", 52, "Ward-2", "PT-B02", null, "Dr. Trend", WorkspaceRole.DOCTOR)
    }

    val patients = withTimeout(FLOW_TIMEOUT_MS) {
      repo.observePatients(uid).first { snap ->
        snap.data.any { it.id == ptAId } && snap.data.any { it.id == ptBId }
      }.data
    }
    val ptA = patients.first { it.id == ptAId }
    val ptB = patients.first { it.id == ptBId }

    withTimeout(TIMEOUT_MS) {
      repo.recordVitalsAndPredict(
        patient = ptA,
        vitals = ValidatedVitals(82.0, 120.0, 78.0, 97.0, 16.0, 36.8, 64),
        priorHistory = emptyList(),
        modelType = MlModelType.RANDOM_FOREST,
        actorName = "Dr. Trend",
        actorRole = WorkspaceRole.DOCTOR,
        isSimulated = false
      )
      repo.recordVitalsAndPredict(
        patient = ptA,
        vitals = ValidatedVitals(112.0, 102.0, 66.0, 91.0, 24.0, 38.2, 64),
        priorHistory = emptyList(),
        modelType = MlModelType.RANDOM_FOREST,
        actorName = "Dr. Trend",
        actorRole = WorkspaceRole.DOCTOR,
        isSimulated = false
      )
      repo.recordVitalsAndPredict(
        patient = ptB,
        vitals = ValidatedVitals(74.0, 118.0, 74.0, 98.0, 15.0, 36.7, 52),
        priorHistory = emptyList(),
        modelType = MlModelType.LOGISTIC_REGRESSION,
        actorName = "Dr. Trend",
        actorRole = WorkspaceRole.DOCTOR,
        isSimulated = false
      )
    }

    val ptAFetched = withTimeout(TIMEOUT_MS) {
      repo.fetchHistoricalVitalsForPatient(uid, ptAId)
    }
    assertEquals(2, ptAFetched.size)
    assertTrue(ptAFetched.all { it.patientId == ptAId })

    val ptBFetched = withTimeout(TIMEOUT_MS) {
      repo.fetchHistoricalVitalsForPatient(uid, ptBId)
    }
    assertEquals(1, ptBFetched.size)
    assertEquals(ptBId, ptBFetched.first().patientId)

    val viewModel = VitalGuardViewModel(
      repository = repo,
      currentUserId = uid,
      userDisplayName = "Dr. Trend",
      userEmail = email,
      initialResolvedRole = WorkspaceRole.DOCTOR
    )
    val collector = launch(Dispatchers.Default) { viewModel.uiState.collect {} }
    try {
      viewModel.selectPatient(ptAId)
      val deadline = System.currentTimeMillis() + 8000L
      while (
        (viewModel.uiState.value.selectedPatient?.id != ptAId ||
          viewModel.uiState.value.patientHistoryObservations.size < 2) &&
        System.currentTimeMillis() < deadline
      ) {
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        delay(50L)
      }
      val state = viewModel.uiState.value
      assertEquals(ptAId, state.selectedPatient?.id)
      assertEquals(2, state.patientHistoryObservations.size)
      assertEquals(2, state.patientTrendSummary.readingCount)
      assertTrue(state.patientHistoryObservations.all { it.patientId == ptAId })
    } finally {
      collector.cancel()
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    }

    val listVm = com.example.viewmodel.PatientListViewModel(
      repository = repo,
      currentUserId = uid
    )
    val listCollector = launch(Dispatchers.Default) { listVm.uiState.collect {} }
    try {
      val listDeadline = System.currentTimeMillis() + 8000L
      while (
        listVm.uiState.value.patients.size < 2 &&
        System.currentTimeMillis() < listDeadline
      ) {
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        delay(50L)
      }
      assertEquals(2, listVm.uiState.value.patients.size)

      listVm.onSearchQueryChange("Priya")
      delay(80L)
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      assertEquals(1, listVm.uiState.value.filteredPatients.size)
      assertEquals(ptBId, listVm.uiState.value.filteredPatients.first().id)

      listVm.onSearchQueryChange("")
      listVm.selectPatient(ptBId)
      val ptBDeadline = System.currentTimeMillis() + 8000L
      while (
        (listVm.uiState.value.selectedPatientId != ptBId ||
          listVm.uiState.value.selectedPatientVitals.isEmpty()) &&
        System.currentTimeMillis() < ptBDeadline
      ) {
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        delay(50L)
      }
      assertEquals(ptBId, listVm.uiState.value.selectedPatientId)
      assertEquals(1, listVm.uiState.value.selectedPatientVitals.size)
      assertEquals(ptBId, listVm.uiState.value.selectedPatientVitals.first().patientId)
    } finally {
      listCollector.cancel()
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    }
  }

  private companion object {
    const val TIMEOUT_MS = 6000L
    const val FLOW_TIMEOUT_MS = 4000L
  }
}
