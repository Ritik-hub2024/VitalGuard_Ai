package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SyncedSnapshot
import com.example.data.VitalGuardRepository
import com.example.data.VitalSubmissionResult
import com.example.data.repository.VitalRepository
import com.example.ml.MlModelType
import com.example.ml.ModelEvaluationMetrics
import com.example.ml.RawVitalInput
import com.example.ml.ValidationResult
import com.example.ml.VitalGuardMlEngine
import com.example.ml.VitalPreprocessor
import com.example.model.AlertStatus
import com.example.model.AuditLog
import com.example.model.ClinicalAlert
import com.example.model.Doctor
import com.example.model.HistoricalTrendRange
import com.example.model.Patient
import com.example.model.PatientThreshold
import com.example.model.PatientVitalTrendSummary
import com.example.model.PredictionRecord
import com.example.model.RiskCategory
import com.example.model.SyncStatus
import com.example.model.UserProfile
import com.example.model.VitalObservation
import com.example.model.WorkspaceRole
import com.google.firebase.firestore.FirebaseFirestoreException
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VitalGuardUiState(
  val isLoading: Boolean = true,
  val isRoleResolved: Boolean = false,
  val userProfile: UserProfile? = null,
  val activeRole: WorkspaceRole = WorkspaceRole.PATIENT,
  val syncStatus: SyncStatus = SyncStatus.SYNCING,
  val patients: List<Patient> = emptyList(),
  val doctors: List<Doctor> = emptyList(),
  val observations: List<VitalObservation> = emptyList(),
  val predictions: List<PredictionRecord> = emptyList(),
  val alerts: List<ClinicalAlert> = emptyList(),
  val auditLogs: List<AuditLog> = emptyList(),
  val patientThresholds: Map<String, PatientThreshold> = emptyMap(),
  val selectedPatientId: String? = null,
  val selectedHistoryRange: HistoricalTrendRange = HistoricalTrendRange.ALL_TIME,
  val isLoadingPatientHistory: Boolean = false,
  val patientHistorySyncStatus: SyncStatus = SyncStatus.SYNCING,
  val patientHistoryObservations: List<VitalObservation> = emptyList(),
  val allPatientHistoryObservationsCount: Int = 0,
  val patientHistoryPredictions: List<PredictionRecord> = emptyList(),
  val patientTrendSummary: PatientVitalTrendSummary = PatientVitalTrendSummary(),
  val selectedModel: MlModelType = MlModelType.RANDOM_FOREST,
  val lastSubmissionResult: VitalSubmissionResult? = null,
  val highRiskBannerAlert: ClinicalAlert? = null,
  val isSubmitting: Boolean = false,
  val fieldErrors: Map<String, String> = emptyMap(),
  val alertExplanations: Map<String, String> = emptyMap(),
  val feedbackMessage: String? = null,
  val errorMessage: String? = null,
  val modelEvaluations: List<ModelEvaluationMetrics> = emptyList()
) {
  val selectedPatient: Patient?
    get() = patients.firstOrNull { it.id == selectedPatientId } ?: patients.firstOrNull()

  fun thresholdForPatient(patient: Patient?): PatientThreshold {
    if (patient == null) return PatientThreshold()
    return patientThresholds[patient.id] ?: PatientThreshold.forPatient(patient)
  }

  val activeNewAlertsCount: Int
    get() = alerts.count { it.status == AlertStatus.NEW.label }

  val acknowledgedAlertsCount: Int
    get() = alerts.count { it.status == AlertStatus.ACKNOWLEDGED.label }

  val resolvedAlertsCount: Int
    get() = alerts.count { it.status == AlertStatus.RESOLVED.label }

  val highRiskPatientsCount: Int
    get() = patients.count { it.latestRiskCategory == RiskCategory.HIGH.label }

  val moderateRiskPatientsCount: Int
    get() = patients.count { it.latestRiskCategory == RiskCategory.MODERATE.label }

  val lowRiskPatientsCount: Int
    get() = patients.count { it.latestRiskCategory == RiskCategory.LOW.label }
}

private data class LocalControlState(
  val isRoleResolved: Boolean = true,
  val resolvedRole: WorkspaceRole? = WorkspaceRole.PATIENT,
  val selectedPatientId: String? = null,
  val selectedHistoryRange: HistoricalTrendRange = HistoricalTrendRange.ALL_TIME,
  val isLoadingPatientHistory: Boolean = false,
  val fetchedPatientHistory: Map<String, List<VitalObservation>> = emptyMap(),
  val selectedModel: MlModelType = MlModelType.RANDOM_FOREST,
  val lastSubmissionResult: VitalSubmissionResult? = null,
  val highRiskBannerAlert: ClinicalAlert? = null,
  val isSubmitting: Boolean = false,
  val fieldErrors: Map<String, String> = emptyMap(),
  val alertExplanations: Map<String, String> = emptyMap(),
  val feedbackMessage: String? = null,
  val errorMessage: String? = null,
  val streamError: String? = null
)

class VitalGuardViewModel(
  private val repository: VitalRepository,
  private val currentUserId: String,
  private val userDisplayName: String,
  private val userEmail: String,
  private val preferredSignInRole: WorkspaceRole? = null,
  initialResolvedRole: WorkspaceRole? = null
) : ViewModel() {

  constructor(
    repository: VitalGuardRepository,
    currentUserId: String,
    userDisplayName: String,
    userEmail: String,
    preferredSignInRole: WorkspaceRole? = null
  ) : this(
    repository = repository.vitalRepository,
    currentUserId = currentUserId,
    userDisplayName = userDisplayName,
    userEmail = userEmail,
    preferredSignInRole = preferredSignInRole
  )

  private val controlState = MutableStateFlow(
    LocalControlState(
      isRoleResolved = initialResolvedRole != null,
      resolvedRole = initialResolvedRole
    )
  )
  private val evaluations: List<ModelEvaluationMetrics> =
    VitalGuardMlEngine.evaluateModelsOnSyntheticHoldout()

  private var initializedBaselineAlerts = false
  private val seenHighRiskKeys = mutableSetOf<String>()
  private var lastSubmittedHash: String? = null

  init {
    if (initialResolvedRole == null) {
      viewModelScope.launch {
        try {
          val role = repository.ensureUserProfile(
            displayName = userDisplayName,
            email = userEmail,
            preferredRole = preferredSignInRole
          )
          controlState.update { it.copy(isRoleResolved = true, resolvedRole = role) }
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          Log.w(TAG, "Profile initialization notice: ${e.message}")
          controlState.update {
            it.copy(
              isRoleResolved = true,
              resolvedRole = preferredSignInRole ?: WorkspaceRole.PATIENT
            )
          }
        }
      }
    }
  }

  private fun unwrapErrorMessage(error: Throwable, fallback: String): String? {
    val firestoreError = generateSequence(error) { it.cause }
      .filterIsInstance<FirebaseFirestoreException>()
      .firstOrNull()
    if (firestoreError == null && error is CancellationException) throw error
    val root = firestoreError ?: error
    val msg = root.message ?: fallback
    if (msg.contains("App Check token", ignoreCase = true) || msg.contains("appcheck", ignoreCase = true)) {
      Log.w(TAG, "App Check token notice ($fallback): $msg. Operating with local cache/offline fallback.")
      return null
    }
    Log.w(TAG, fallback, root)
    return msg
  }

  private val userProfileFlow = repository.observeUserProfile(currentUserId)
    .onStart { emit(null) }
    .catch { err ->
      val msg = unwrapErrorMessage(err, "Failed to sync")
      if (msg != null) controlState.update { it.copy(streamError = msg) }
      emit(null)
    }

  private val patientsFlow = repository.observePatients(currentUserId)
    .onStart { emit(SyncedSnapshot(emptyList(), SyncStatus.SYNCING)) }
    .catch { err ->
      val msg = unwrapErrorMessage(err, "Failed to sync patients")
      if (msg != null) controlState.update { it.copy(streamError = msg) }
      emit(SyncedSnapshot(emptyList(), SyncStatus.OFFLINE))
    }

  private val doctorsFlow = repository.observeDoctors(currentUserId)
    .onStart { emit(SyncedSnapshot(emptyList(), SyncStatus.SYNCING)) }
    .catch { err ->
      val msg = unwrapErrorMessage(err, "Failed to sync doctors")
      if (msg != null) controlState.update { it.copy(streamError = msg) }
      emit(SyncedSnapshot(emptyList(), SyncStatus.OFFLINE))
    }

  private val observationsFlow = repository.observeVitalObservations(currentUserId)
    .onStart { emit(SyncedSnapshot(emptyList(), SyncStatus.SYNCING)) }
    .catch { err ->
      val msg = unwrapErrorMessage(err, "Failed to sync vital observations")
      if (msg != null) controlState.update { it.copy(streamError = msg) }
      emit(SyncedSnapshot(emptyList(), SyncStatus.OFFLINE))
    }

  private val predictionsFlow = repository.observePredictions(currentUserId)
    .onStart { emit(SyncedSnapshot(emptyList(), SyncStatus.SYNCING)) }
    .catch { err ->
      val msg = unwrapErrorMessage(err, "Failed to sync predictions")
      if (msg != null) controlState.update { it.copy(streamError = msg) }
      emit(SyncedSnapshot(emptyList(), SyncStatus.OFFLINE))
    }

  private val alertsFlow = repository.observeAlerts(currentUserId)
    .onStart { emit(SyncedSnapshot(emptyList(), SyncStatus.SYNCING)) }
    .catch { err ->
      val msg = unwrapErrorMessage(err, "Failed to sync alerts")
      if (msg != null) controlState.update { it.copy(streamError = msg) }
      emit(SyncedSnapshot(emptyList(), SyncStatus.OFFLINE))
    }

  private val auditLogsFlow = repository.observeAuditLogs(currentUserId)
    .onStart { emit(SyncedSnapshot(emptyList(), SyncStatus.SYNCING)) }
    .catch { err ->
      val msg = unwrapErrorMessage(err, "Failed to sync audit logs")
      if (msg != null) controlState.update { it.copy(streamError = msg) }
      emit(SyncedSnapshot(emptyList(), SyncStatus.OFFLINE))
    }

  private val thresholdsFlow = repository.observeThresholds(currentUserId)
    .onStart { emit(SyncedSnapshot(emptyMap(), SyncStatus.SYNCING)) }
    .catch { err ->
      val msg = unwrapErrorMessage(err, "Failed to sync patient thresholds")
      if (msg != null) controlState.update { it.copy(streamError = msg) }
      emit(SyncedSnapshot(emptyMap(), SyncStatus.OFFLINE))
    }

  private data class StreamBundle(
    val profile: UserProfile?,
    val patients: SyncedSnapshot<List<Patient>>,
    val doctors: SyncedSnapshot<List<Doctor>>,
    val observations: SyncedSnapshot<List<VitalObservation>>,
    val predictions: SyncedSnapshot<List<PredictionRecord>>,
    val alerts: SyncedSnapshot<List<ClinicalAlert>>,
    val audits: SyncedSnapshot<List<AuditLog>>,
    val thresholds: SyncedSnapshot<Map<String, PatientThreshold>>
  )

  private data class PatientHistoryStreamState(
    val patientId: String? = null,
    val observations: SyncedSnapshot<List<VitalObservation>> = SyncedSnapshot(emptyList(), SyncStatus.SYNCING),
    val predictions: SyncedSnapshot<List<PredictionRecord>> = SyncedSnapshot(emptyList(), SyncStatus.SYNCING)
  )

  private val effectiveSelectedPatientIdFlow: kotlinx.coroutines.flow.Flow<String?> = combine(
    patientsFlow,
    controlState.map { it.selectedPatientId }
  ) { patientsSnap, chosenId ->
    chosenId?.takeIf { id -> patientsSnap.data.any { it.id == id } }
      ?: chosenId
      ?: patientsSnap.data.firstOrNull()?.id
  }.distinctUntilChanged()

  @OptIn(ExperimentalCoroutinesApi::class)
  private val selectedPatientHistoryFlow: kotlinx.coroutines.flow.Flow<PatientHistoryStreamState> =
    effectiveSelectedPatientIdFlow.flatMapLatest { patientId ->
      if (patientId.isNullOrBlank()) {
        flowOf(
          PatientHistoryStreamState(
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
              val msg = unwrapErrorMessage(err, "Failed to sync patient vital history")
              controlState.update { it.copy(streamError = msg) }
              emit(SyncedSnapshot(emptyList(), SyncStatus.OFFLINE))
            },
          repository.observePredictionsForPatient(currentUserId, patientId)
            .onStart { emit(SyncedSnapshot(emptyList(), SyncStatus.SYNCING)) }
            .catch { err ->
              val msg = unwrapErrorMessage(err, "Failed to sync patient prediction history")
              controlState.update { it.copy(streamError = msg) }
              emit(SyncedSnapshot(emptyList(), SyncStatus.OFFLINE))
            }
        ) { obsSnap, predsSnap ->
          PatientHistoryStreamState(
            patientId = patientId,
            observations = obsSnap,
            predictions = predsSnap
          )
        }
      }
    }

  private val coreStreamsFlow = combine(
    userProfileFlow,
    patientsFlow,
    doctorsFlow,
    observationsFlow,
    predictionsFlow
  ) { profile, patients, doctors, obs, preds ->
    listOf(profile, patients, doctors, obs, preds)
  }

  private val secondaryStreamsFlow = combine(
    alertsFlow,
    auditLogsFlow,
    thresholdsFlow
  ) { alertsSnap, auditsSnap, thresholdsSnap ->
    Triple(alertsSnap, auditsSnap, thresholdsSnap)
  }

  @Suppress("UNCHECKED_CAST")
  val uiState: StateFlow<VitalGuardUiState> = combine(
    coreStreamsFlow,
    secondaryStreamsFlow,
    selectedPatientHistoryFlow,
    controlState
  ) { core, secondary, patientHistory, local ->
    val profile = core[0] as UserProfile?
    val patientsSnap = core[1] as SyncedSnapshot<List<Patient>>
    val doctorsSnap = core[2] as SyncedSnapshot<List<Doctor>>
    val obsSnap = core[3] as SyncedSnapshot<List<VitalObservation>>
    val predsSnap = core[4] as SyncedSnapshot<List<PredictionRecord>>
    val (alertsSnap, auditsSnap, thresholdsSnap) = secondary

    val bundle = StreamBundle(
      profile = profile,
      patients = patientsSnap,
      doctors = doctorsSnap,
      observations = obsSnap,
      predictions = predsSnap,
      alerts = alertsSnap,
      audits = auditsSnap,
      thresholds = thresholdsSnap
    )

    handleHighRiskBannerDetection(bundle.alerts)

    val statuses = listOf(
      bundle.patients.syncStatus,
      bundle.doctors.syncStatus,
      bundle.observations.syncStatus,
      bundle.predictions.syncStatus,
      bundle.alerts.syncStatus
    )
    val aggregatedSync = when {
      statuses.any { it == SyncStatus.SYNCING } -> SyncStatus.SYNCING
      statuses.any { it == SyncStatus.OFFLINE } -> SyncStatus.OFFLINE
      else -> SyncStatus.LIVE
    }

    val role = when {
      bundle.profile != null -> WorkspaceRole.fromString(bundle.profile.workspaceRole)
      local.resolvedRole != null -> local.resolvedRole
      else -> preferredSignInRole ?: WorkspaceRole.PATIENT
    }
    val roleResolved = local.isRoleResolved || bundle.profile != null
    val bannerAlert = controlState.value.highRiskBannerAlert?.let { banner ->
      bundle.alerts.data.firstOrNull { it.id == banner.id && it.status != AlertStatus.RESOLVED.label }
    }

    val activePatientId = local.selectedPatientId
      ?: bundle.patients.data.firstOrNull()?.id
    val fallbackObs = activePatientId?.let { id ->
      bundle.observations.data.filter { it.patientId == id }
    }.orEmpty()
    val fetchedObs = activePatientId?.let { local.fetchedPatientHistory[it] }.orEmpty()
    val rawPatientObs = when {
      patientHistory.patientId == activePatientId && patientHistory.observations.data.isNotEmpty() ->
        patientHistory.observations.data
      fetchedObs.isNotEmpty() -> fetchedObs
      else -> fallbackObs
    }
    val rawPatientPreds = if (patientHistory.patientId == activePatientId && patientHistory.predictions.data.isNotEmpty()) {
      patientHistory.predictions.data
    } else {
      activePatientId?.let { id -> bundle.predictions.data.filter { it.patientId == id } }.orEmpty()
    }

    val filteredHistoryObs = local.selectedHistoryRange.filterObservations(rawPatientObs)
    val filteredHistoryPreds = local.selectedHistoryRange.filterPredictions(rawPatientPreds)
    val trendSummary = PatientVitalTrendSummary.compute(filteredHistoryObs, filteredHistoryPreds)
    val historySync = when {
      local.isLoadingPatientHistory -> SyncStatus.SYNCING
      patientHistory.observations.syncStatus == SyncStatus.OFFLINE -> SyncStatus.OFFLINE
      patientHistory.observations.syncStatus == SyncStatus.SYNCING -> SyncStatus.SYNCING
      else -> SyncStatus.LIVE
    }

    VitalGuardUiState(
      isLoading = false,
      isRoleResolved = roleResolved,
      userProfile = bundle.profile,
      activeRole = role,
      syncStatus = aggregatedSync,
      patients = bundle.patients.data,
      doctors = bundle.doctors.data,
      observations = bundle.observations.data,
      predictions = bundle.predictions.data,
      alerts = bundle.alerts.data,
      auditLogs = bundle.audits.data,
      patientThresholds = bundle.thresholds.data,
      selectedPatientId = local.selectedPatientId,
      selectedHistoryRange = local.selectedHistoryRange,
      isLoadingPatientHistory = local.isLoadingPatientHistory,
      patientHistorySyncStatus = historySync,
      patientHistoryObservations = filteredHistoryObs,
      allPatientHistoryObservationsCount = rawPatientObs.size,
      patientHistoryPredictions = filteredHistoryPreds,
      patientTrendSummary = trendSummary,
      selectedModel = local.selectedModel,
      lastSubmissionResult = local.lastSubmissionResult,
      highRiskBannerAlert = bannerAlert,
      isSubmitting = local.isSubmitting,
      fieldErrors = local.fieldErrors,
      alertExplanations = local.alertExplanations,
      feedbackMessage = local.feedbackMessage,
      errorMessage = local.errorMessage ?: local.streamError,
      modelEvaluations = evaluations
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000L),
    initialValue = VitalGuardUiState(isLoading = true, modelEvaluations = evaluations)
  )

  private fun handleHighRiskBannerDetection(alertsSnapshot: SyncedSnapshot<List<ClinicalAlert>>) {
    if (!initializedBaselineAlerts && alertsSnapshot.syncStatus == SyncStatus.SYNCING && alertsSnapshot.data.isEmpty()) {
      return
    }
    val alerts = alertsSnapshot.data
    val activeHighRisk = alerts.filter {
      it.status == AlertStatus.NEW.label && it.riskCategory == RiskCategory.HIGH.label
    }

    if (!initializedBaselineAlerts) {
      initializedBaselineAlerts = true
      activeHighRisk.forEach { seenHighRiskKeys.add("${it.id}_${it.occurrenceCount}") }
      return
    }

    val newlyArrived = activeHighRisk.firstOrNull { alert ->
      val key = "${alert.id}_${alert.occurrenceCount}"
      key !in seenHighRiskKeys
    }

    if (newlyArrived != null) {
      seenHighRiskKeys.add("${newlyArrived.id}_${newlyArrived.occurrenceCount}")
      controlState.update { it.copy(highRiskBannerAlert = newlyArrived) }
    }
  }

  fun dismissHighRiskBanner() {
    controlState.update { it.copy(highRiskBannerAlert = null) }
  }

  fun selectPatient(patientId: String) {
    controlState.update { it.copy(selectedPatientId = patientId, fieldErrors = emptyMap()) }
    fetchPatientHistoryFromFirestore(patientId)
  }

  fun selectHistoryRange(range: HistoricalTrendRange) {
    controlState.update { it.copy(selectedHistoryRange = range) }
  }

  fun refreshSelectedPatientHistory() {
    val patientId = uiState.value.selectedPatient?.id ?: return
    fetchPatientHistoryFromFirestore(patientId)
  }

  private fun fetchPatientHistoryFromFirestore(patientId: String) {
    if (patientId.isBlank()) return
    viewModelScope.launch {
      controlState.update { it.copy(isLoadingPatientHistory = true) }
      try {
        val fetched = repository.fetchHistoricalVitalsForPatient(currentUserId, patientId)
        controlState.update { state ->
          state.copy(
            isLoadingPatientHistory = false,
            fetchedPatientHistory = state.fetchedPatientHistory + (patientId to fetched)
          )
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.w(TAG, "Historical fetch notice for $patientId: ${e.message}")
        controlState.update { it.copy(isLoadingPatientHistory = false) }
      }
    }
  }

  fun selectModel(model: MlModelType) {
    controlState.update { it.copy(selectedModel = model) }
  }

  fun clearMessages() {
    controlState.update { it.copy(feedbackMessage = null, errorMessage = null, fieldErrors = emptyMap()) }
  }

  fun clearFieldError(field: String) {
    controlState.update { state ->
      state.copy(fieldErrors = state.fieldErrors - field)
    }
  }

  fun switchRole(role: WorkspaceRole) {
    viewModelScope.launch {
      try {
        repository.updateWorkspaceRole(role)
        controlState.update {
          it.copy(
            isRoleResolved = true,
            resolvedRole = role,
            feedbackMessage = "Routed to ${role.displayTitle} Dashboard"
          )
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        controlState.update { it.copy(errorMessage = e.localizedMessage ?: "Failed to switch role") }
      }
    }
  }

  fun seedDemoWorkspace() {
    if (controlState.value.isSubmitting) return
    val actorName = uiState.value.userProfile?.displayName ?: userDisplayName
    viewModelScope.launch {
      controlState.update { it.copy(isSubmitting = true, errorMessage = null) }
      try {
        repository.seedSyntheticDemoWorkspace(actorName)
        controlState.update {
          it.copy(
            isSubmitting = false,
            feedbackMessage = "Loaded synthetic demonstration patients, doctors, and vital trajectories."
          )
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        controlState.update {
          it.copy(isSubmitting = false, errorMessage = e.localizedMessage ?: "Failed to load demo data")
        }
      }
    }
  }

  fun createDoctor(name: String, specialty: String, doctorCode: String, onSuccess: () -> Unit) {
    if (controlState.value.isSubmitting) return
    if (name.trim().length < 2 || specialty.trim().length < 2 || doctorCode.trim().isEmpty()) {
      controlState.update { it.copy(errorMessage = "Please fill doctor name, code, and specialty.") }
      return
    }
    val actorName = uiState.value.userProfile?.displayName ?: userDisplayName
    val actorRole = uiState.value.activeRole
    viewModelScope.launch {
      controlState.update { it.copy(isSubmitting = true, errorMessage = null) }
      try {
        repository.createDoctor(name, specialty, doctorCode, actorName, actorRole, isSimulated = false)
        controlState.update {
          it.copy(isSubmitting = false, feedbackMessage = "Doctor ${name.trim()} registered.")
        }
        onSuccess()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        controlState.update {
          it.copy(isSubmitting = false, errorMessage = e.localizedMessage ?: "Failed to register doctor")
        }
      }
    }
  }

  fun createPatient(
    name: String,
    ageText: String,
    ward: String,
    patientCode: String,
    assignedDoctor: Doctor?,
    onSuccess: () -> Unit
  ) {
    if (controlState.value.isSubmitting) return
    val age = ageText.trim().toIntOrNull()
    if (name.trim().length < 2 || age == null || age !in 0..120 || ward.trim().isEmpty() || patientCode.trim().isEmpty()) {
      controlState.update { it.copy(errorMessage = "Enter valid patient name, code, ward, and age (0–120).") }
      return
    }
    val actorName = uiState.value.userProfile?.displayName ?: userDisplayName
    val actorRole = uiState.value.activeRole
    viewModelScope.launch {
      controlState.update { it.copy(isSubmitting = true, errorMessage = null) }
      try {
        val newId = repository.createPatient(
          name = name,
          age = age,
          ward = ward,
          patientCode = patientCode,
          assignedDoctor = assignedDoctor,
          actorName = actorName,
          actorRole = actorRole,
          isSimulated = false
        )
        controlState.update {
          it.copy(
            isSubmitting = false,
            selectedPatientId = newId,
            feedbackMessage = "Patient ${name.trim()} created."
          )
        }
        onSuccess()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        controlState.update {
          it.copy(isSubmitting = false, errorMessage = e.localizedMessage ?: "Failed to create patient")
        }
      }
    }
  }

  fun assignDoctor(patient: Patient, doctor: Doctor) {
    if (controlState.value.isSubmitting) return
    val actorName = uiState.value.userProfile?.displayName ?: userDisplayName
    val actorRole = uiState.value.activeRole
    viewModelScope.launch {
      controlState.update { it.copy(isSubmitting = true, errorMessage = null) }
      try {
        repository.assignPatientToDoctor(patient, doctor, actorName, actorRole)
        controlState.update {
          it.copy(
            isSubmitting = false,
            feedbackMessage = "Assigned ${patient.name} to ${doctor.name}."
          )
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        controlState.update {
          it.copy(isSubmitting = false, errorMessage = e.localizedMessage ?: "Assignment failed")
        }
      }
    }
  }

  fun submitVitals(
    patient: Patient,
    rawInput: RawVitalInput,
    modelType: MlModelType,
    isSimulated: Boolean,
    recordedByOverride: String? = null,
    allowDuplicateOverride: Boolean = false,
    onResultReady: () -> Unit
  ) {
    if (controlState.value.isSubmitting) return

    when (val validation = VitalPreprocessor.validateAndPreprocess(rawInput)) {
      is ValidationResult.Invalid -> {
        controlState.update {
          it.copy(fieldErrors = validation.fieldErrors, errorMessage = validation.summary)
        }
        return
      }
      is ValidationResult.Valid -> {
        val vitals = validation.vitals
        val submissionFingerprint = "${patient.id}|${vitals.heartRate}|${vitals.systolicBp}|${vitals.diastolicBp}|${vitals.spo2}|${vitals.respiratoryRate}|${vitals.temperatureC}|${modelType.name}"
        if (!allowDuplicateOverride && submissionFingerprint == lastSubmittedHash) {
          controlState.update {
            it.copy(
              errorMessage = "Duplicate measurement detected for ${patient.name}. Adjust a vital value before re-submitting."
            )
          }
          return
        }

        val priorHistory = uiState.value.observations.filter { it.patientId == patient.id }
        val actorName = recordedByOverride?.takeIf { it.isNotBlank() }
          ?: uiState.value.userProfile?.displayName
          ?: userDisplayName
        val actorRole = uiState.value.activeRole

        viewModelScope.launch {
          controlState.update { it.copy(isSubmitting = true, fieldErrors = emptyMap(), errorMessage = null) }
          try {
            val result = repository.recordVitalsAndPredict(
              patient = patient,
              vitals = vitals,
              priorHistory = priorHistory,
              modelType = modelType,
              actorName = actorName,
              actorRole = actorRole,
              isSimulated = isSimulated
            )
            lastSubmittedHash = submissionFingerprint
            controlState.update {
              it.copy(
                isSubmitting = false,
                selectedPatientId = patient.id,
                lastSubmissionResult = result,
                feedbackMessage = "Vitals saved & ${modelType.displayName} prediction completed."
              )
            }
            onResultReady()
          } catch (e: CancellationException) {
            throw e
          } catch (e: Exception) {
            controlState.update {
              it.copy(isSubmitting = false, errorMessage = e.localizedMessage ?: "Failed to record vitals")
            }
          }
        }
      }
    }
  }

  fun acknowledgeAlert(alert: ClinicalAlert) {
    if (controlState.value.isSubmitting) return
    val actorName = uiState.value.userProfile?.displayName ?: userDisplayName
    val actorRole = uiState.value.activeRole
    viewModelScope.launch {
      controlState.update { it.copy(isSubmitting = true, errorMessage = null) }
      try {
        repository.acknowledgeAlert(alert, actorName, actorRole)
        controlState.update {
          it.copy(
            isSubmitting = false,
            highRiskBannerAlert = if (it.highRiskBannerAlert?.id == alert.id) null else it.highRiskBannerAlert,
            feedbackMessage = "Alert for ${alert.patientName} acknowledged."
          )
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        controlState.update {
          it.copy(isSubmitting = false, errorMessage = e.localizedMessage ?: "Failed to acknowledge alert")
        }
      }
    }
  }

  fun resolveAlert(alert: ClinicalAlert, note: String) {
    if (controlState.value.isSubmitting) return
    val actorName = uiState.value.userProfile?.displayName ?: userDisplayName
    val actorRole = uiState.value.activeRole
    viewModelScope.launch {
      controlState.update { it.copy(isSubmitting = true, errorMessage = null) }
      try {
        repository.resolveAlert(alert, actorName, actorRole, note)
        controlState.update {
          it.copy(
            isSubmitting = false,
            highRiskBannerAlert = if (it.highRiskBannerAlert?.id == alert.id) null else it.highRiskBannerAlert,
            feedbackMessage = "Alert for ${alert.patientName} resolved and archived."
          )
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        controlState.update {
          it.copy(isSubmitting = false, errorMessage = e.localizedMessage ?: "Failed to resolve alert")
        }
      }
    }
  }

  fun explainAlert(alert: ClinicalAlert) {
    viewModelScope.launch {
      controlState.update { state ->
        state.copy(
          alertExplanations = state.alertExplanations + (alert.id to "Generating clinical AI explanation with Gemini…")
        )
      }
      val explanation = com.example.ml.AlertExplainer.explainAlert(alert)
      controlState.update { state ->
        state.copy(
          alertExplanations = state.alertExplanations + (alert.id to explanation)
        )
      }
    }
  }

  fun savePatientThreshold(
    patient: Patient,
    threshold: PatientThreshold,
    onSaved: () -> Unit = {}
  ) {
    if (controlState.value.isSubmitting) return
    val validationError = threshold.validateBounds()
    if (validationError != null) {
      controlState.update { it.copy(errorMessage = validationError) }
      return
    }
    val actorName = uiState.value.userProfile?.displayName ?: userDisplayName
    val actorRole = uiState.value.activeRole
    viewModelScope.launch {
      controlState.update { it.copy(isSubmitting = true, errorMessage = null) }
      val result = repository.savePatientThreshold(
        patient = patient,
        threshold = threshold,
        actorName = actorName,
        actorRole = actorRole
      )
      result.onSuccess {
        controlState.update {
          it.copy(
            isSubmitting = false,
            selectedPatientId = patient.id,
            feedbackMessage = "Saved personalized alert thresholds for ${patient.name}."
          )
        }
        onSaved()
      }.onFailure { err ->
        controlState.update {
          it.copy(
            isSubmitting = false,
            errorMessage = err.localizedMessage ?: "Failed to save thresholds"
          )
        }
      }
    }
  }

  fun resetPatientThreshold(
    patient: Patient,
    onSaved: () -> Unit = {}
  ) {
    savePatientThreshold(
      patient = patient,
      threshold = PatientThreshold.forPatient(patient),
      onSaved = onSaved
    )
  }

  private companion object {
    const val TAG = "VitalGuardVM"
  }
}
