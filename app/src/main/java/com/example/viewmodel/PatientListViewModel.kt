package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SyncedSnapshot
import com.example.data.repository.VitalRepository
import com.example.model.AlertStatus
import com.example.model.ClinicalAlert
import com.example.model.HistoricalTrendRange
import com.example.model.Patient
import com.example.model.PatientVitalTrendSummary
import com.example.model.PredictionRecord
import com.example.model.RiskCategory
import com.example.model.SyncStatus
import com.example.model.VitalObservation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PatientListUiState(
  val isLoading: Boolean = true,
  val isLoadingSelectedVitals: Boolean = false,
  val syncStatus: SyncStatus = SyncStatus.SYNCING,
  val vitalsSyncStatus: SyncStatus = SyncStatus.SYNCING,
  val searchQuery: String = "",
  val riskFilter: String = "ALL",
  val patients: List<Patient> = emptyList(),
  val filteredPatients: List<Patient> = emptyList(),
  val activeAlerts: List<ClinicalAlert> = emptyList(),
  val selectedPatientId: String? = null,
  val selectedPatient: Patient? = null,
  val selectedRange: HistoricalTrendRange = HistoricalTrendRange.ALL_TIME,
  val selectedPatientVitals: List<VitalObservation> = emptyList(),
  val totalPatientVitalsCount: Int = 0,
  val selectedPatientPredictions: List<PredictionRecord> = emptyList(),
  val trendSummary: PatientVitalTrendSummary = PatientVitalTrendSummary(),
  val errorMessage: String? = null
)

/**
 * ViewModel responsible for streaming the real-time patient roster from Firestore
 * and loading live, patient-scoped physiological observations and predictions when a
 * patient is selected.
 */
class PatientListViewModel(
  private val repository: VitalRepository,
  private val currentUserId: String
) : ViewModel() {

  private val searchQueryFlow = MutableStateFlow("")
  private val riskFilterFlow = MutableStateFlow("ALL")
  private val selectedPatientIdFlow = MutableStateFlow<String?>(null)
  private val selectedRangeFlow = MutableStateFlow(HistoricalTrendRange.ALL_TIME)
  private val isFetchingHistoryFlow = MutableStateFlow(false)
  private val fetchedObservationsCache = MutableStateFlow<Map<String, List<VitalObservation>>>(emptyMap())
  private val errorFlow = MutableStateFlow<String?>(null)

  private val patientsStream = repository.observePatients(currentUserId)
    .onStart { emit(SyncedSnapshot(emptyList(), SyncStatus.SYNCING)) }
    .catch { err ->
      if (err is CancellationException) throw err
      Log.w(TAG, "Failed to stream patients from Firestore: ${err.message}", err)
      errorFlow.value = err.localizedMessage ?: "Failed to load patients from Firestore."
      emit(SyncedSnapshot(emptyList(), SyncStatus.OFFLINE))
    }

  private val alertsStream = repository.observeAlerts(currentUserId)
    .onStart { emit(SyncedSnapshot(emptyList(), SyncStatus.SYNCING)) }
    .catch { err ->
      if (err is CancellationException) throw err
      Log.w(TAG, "Failed to stream alerts: ${err.message}")
      emit(SyncedSnapshot(emptyList(), SyncStatus.OFFLINE))
    }

  private val effectivePatientIdFlow = combine(
    patientsStream,
    selectedPatientIdFlow
  ) { patientsSnap, explicitId ->
    explicitId?.takeIf { id -> patientsSnap.data.any { it.id == id } }
      ?: explicitId
      ?: patientsSnap.data.firstOrNull()?.id
  }.distinctUntilChanged()

  private data class PatientVitalsBundle(
    val patientId: String? = null,
    val observations: SyncedSnapshot<List<VitalObservation>> = SyncedSnapshot(emptyList(), SyncStatus.SYNCING),
    val predictions: SyncedSnapshot<List<PredictionRecord>> = SyncedSnapshot(emptyList(), SyncStatus.SYNCING)
  )

  @OptIn(ExperimentalCoroutinesApi::class)
  private val selectedPatientVitalsStream = effectivePatientIdFlow.flatMapLatest { patientId ->
    if (patientId.isNullOrBlank()) {
      flowOf(
        PatientVitalsBundle(
          patientId = null,
          observations = SyncedSnapshot(emptyList(), SyncStatus.LIVE),
          predictions = SyncedSnapshot(emptyList(), SyncStatus.LIVE)
        )
      )
    } else {
      combine(
        repository.observeObservationsForPatient(currentUserId, patientId)
          .onStart { emit(SyncedSnapshot(emptyList(), SyncStatus.SYNCING)) }
          .catch { err ->
            if (err is CancellationException) throw err
            Log.w(TAG, "Failed to stream vitals for $patientId: ${err.message}")
            errorFlow.value = err.localizedMessage ?: "Failed to load patient vitals."
            emit(SyncedSnapshot(emptyList(), SyncStatus.OFFLINE))
          },
        repository.observePredictionsForPatient(currentUserId, patientId)
          .onStart { emit(SyncedSnapshot(emptyList(), SyncStatus.SYNCING)) }
          .catch { err ->
            if (err is CancellationException) throw err
            Log.w(TAG, "Failed to stream predictions for $patientId: ${err.message}")
            emit(SyncedSnapshot(emptyList(), SyncStatus.OFFLINE))
          }
      ) { obsSnap, predsSnap ->
        PatientVitalsBundle(
          patientId = patientId,
          observations = obsSnap,
          predictions = predsSnap
        )
      }
    }
  }

  private val listControlsFlow = combine(
    searchQueryFlow,
    riskFilterFlow,
    selectedPatientIdFlow,
    selectedRangeFlow,
    isFetchingHistoryFlow
  ) { query, filter, selectedId, range, isFetching ->
    ControlsSnapshot(query, filter, selectedId, range, isFetching)
  }

  private data class ControlsSnapshot(
    val query: String,
    val filter: String,
    val selectedId: String?,
    val range: HistoricalTrendRange,
    val isFetching: Boolean
  )

  @Suppress("UNCHECKED_CAST")
  val uiState: StateFlow<PatientListUiState> = combine(
    patientsStream,
    alertsStream,
    selectedPatientVitalsStream,
    listControlsFlow,
    fetchedObservationsCache,
    errorFlow
  ) { values ->
    val patientsSnap = values[0] as SyncedSnapshot<List<Patient>>
    val alertsSnap = values[1] as SyncedSnapshot<List<ClinicalAlert>>
    val vitalsBundle = values[2] as PatientVitalsBundle
    val controls = values[3] as ControlsSnapshot
    val fetchedCache = values[4] as Map<String, List<VitalObservation>>
    val errMsg = values[5] as String?

    val allPatients = patientsSnap.data
    val q = controls.query.trim()
    val filtered = allPatients.filter { patient ->
      val matchesSearch = q.isEmpty() ||
        patient.name.contains(q, ignoreCase = true) ||
        patient.patientCode.contains(q, ignoreCase = true) ||
        patient.ward.contains(q, ignoreCase = true) ||
        patient.assignedDoctorName.contains(q, ignoreCase = true)
      val matchesFilter = when (controls.filter) {
        "HIGH" -> patient.latestRiskCategory == RiskCategory.HIGH.label
        "MODERATE" -> patient.latestRiskCategory == RiskCategory.MODERATE.label
        "LOW" -> patient.latestRiskCategory == RiskCategory.LOW.label
        "ASSIGNED" -> patient.assignedDoctorId.isNotBlank()
        else -> true
      }
      matchesSearch && matchesFilter
    }

    val activePatient = allPatients.firstOrNull { it.id == controls.selectedId }
      ?: allPatients.firstOrNull()
    val activePatientId = activePatient?.id

    val rawObs = when {
      activePatientId == null -> emptyList()
      vitalsBundle.patientId == activePatientId && vitalsBundle.observations.data.isNotEmpty() ->
        vitalsBundle.observations.data
      else -> fetchedCache[activePatientId].orEmpty()
    }
    val rawPreds = if (activePatientId != null && vitalsBundle.patientId == activePatientId) {
      vitalsBundle.predictions.data
    } else {
      emptyList()
    }

    val filteredObs = controls.range.filterObservations(rawObs)
    val filteredPreds = controls.range.filterPredictions(rawPreds)
    val summary = PatientVitalTrendSummary.compute(filteredObs, filteredPreds)

    PatientListUiState(
      isLoading = patientsSnap.syncStatus == SyncStatus.SYNCING && allPatients.isEmpty(),
      isLoadingSelectedVitals = controls.isFetching ||
        (activePatientId != null && vitalsBundle.observations.syncStatus == SyncStatus.SYNCING && rawObs.isEmpty()),
      syncStatus = patientsSnap.syncStatus,
      vitalsSyncStatus = vitalsBundle.observations.syncStatus,
      searchQuery = controls.query,
      riskFilter = controls.filter,
      patients = allPatients,
      filteredPatients = filtered,
      activeAlerts = alertsSnap.data.filter { it.status != AlertStatus.RESOLVED.label },
      selectedPatientId = activePatientId,
      selectedPatient = activePatient,
      selectedRange = controls.range,
      selectedPatientVitals = filteredObs,
      totalPatientVitalsCount = rawObs.size,
      selectedPatientPredictions = filteredPreds,
      trendSummary = summary,
      errorMessage = errMsg
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000L),
    initialValue = PatientListUiState(isLoading = true)
  )

  fun onSearchQueryChange(query: String) {
    searchQueryFlow.value = query
  }

  fun onRiskFilterChange(filter: String) {
    riskFilterFlow.value = filter
  }

  fun selectPatient(patientId: String) {
    selectedPatientIdFlow.value = patientId
    errorFlow.value = null
    refreshPatientVitals(patientId)
  }

  fun selectRange(range: HistoricalTrendRange) {
    selectedRangeFlow.value = range
  }

  fun refreshSelectedPatientVitals() {
    val patientId = uiState.value.selectedPatientId ?: return
    refreshPatientVitals(patientId)
  }

  private fun refreshPatientVitals(patientId: String) {
    if (patientId.isBlank()) return
    viewModelScope.launch {
      isFetchingHistoryFlow.value = true
      try {
        val fetched = repository.fetchHistoricalVitalsForPatient(currentUserId, patientId)
        fetchedObservationsCache.update { it + (patientId to fetched) }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.w(TAG, "Patient vitals refresh error for $patientId: ${e.message}")
        errorFlow.value = e.localizedMessage ?: "Unable to fetch vitals for patient."
      } finally {
        isFetchingHistoryFlow.value = false
      }
    }
  }

  private companion object {
    const val TAG = "PatientListVM"
  }
}
