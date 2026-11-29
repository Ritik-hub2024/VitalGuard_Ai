package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AssignmentInd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import com.example.ui.VitalGuardUiState
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.viewmodel.PatientListViewModel
import java.util.Locale

@Composable
fun PatientsListScreen(
  uiState: VitalGuardUiState,
  onSelectPatient: (Patient) -> Unit,
  onRecordVitals: (Patient) -> Unit,
  onSelectHistoryRange: (HistoricalTrendRange) -> Unit,
  onRefreshHistory: () -> Unit,
  onOpenManage: () -> Unit,
  patientListViewModel: PatientListViewModel? = null,
  vitalRepository: VitalRepository? = null,
  currentUserId: String = "",
  onConfigureThresholds: (Patient) -> Unit = {},
  modifier: Modifier = Modifier
) {
  if (patientListViewModel != null) {
    val listState by patientListViewModel.uiState.collectAsStateWithLifecycle()
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
      val isExpanded = maxWidth >= 720.dp
      if (isExpanded && listState.patients.isNotEmpty()) {
        Row(modifier = Modifier.fillMaxSize()) {
          Column(
            modifier = Modifier
              .weight(0.42f)
              .fillMaxHeight()
          ) {
            PatientsListContent(
              searchQuery = listState.searchQuery,
              onSearchChange = patientListViewModel::onSearchQueryChange,
              riskFilter = listState.riskFilter,
              onFilterChange = patientListViewModel::onRiskFilterChange,
              totalCount = listState.patients.size,
              patients = listState.filteredPatients,
              selectedPatientId = listState.selectedPatientId,
              alerts = listState.activeAlerts,
              onSelectPatient = { pt ->
                patientListViewModel.selectPatient(pt.id)
                onSelectPatient(pt)
              },
              onRecordVitals = onRecordVitals,
              onOpenManage = onOpenManage
            )
          }
          val activePatient = listState.selectedPatient
          if (activePatient != null) {
            PatientDetailPane(
              patient = activePatient,
              observations = listState.selectedPatientVitals,
              allObservationsCount = listState.totalPatientVitalsCount,
              predictions = listState.selectedPatientPredictions,
              trendSummary = listState.trendSummary,
              selectedRange = listState.selectedRange,
              isLoadingHistory = listState.isLoadingSelectedVitals,
              historySyncStatus = listState.vitalsSyncStatus,
              onSelectRange = patientListViewModel::selectRange,
              onRefreshHistory = patientListViewModel::refreshSelectedPatientVitals,
              showBackButton = false,
              onBack = {},
              onRecordVitals = { onRecordVitals(activePatient) },
              onAssignDoctor = onOpenManage,
              vitalRepository = vitalRepository,
              currentUserId = currentUserId,
              onConfigureThresholds = { onConfigureThresholds(activePatient) },
              modifier = Modifier
                .weight(0.58f)
                .fillMaxHeight()
            )
          }
        }
      } else {
        PatientsListContent(
          searchQuery = listState.searchQuery,
          onSearchChange = patientListViewModel::onSearchQueryChange,
          riskFilter = listState.riskFilter,
          onFilterChange = patientListViewModel::onRiskFilterChange,
          totalCount = listState.patients.size,
          patients = listState.filteredPatients,
          selectedPatientId = null,
          alerts = listState.activeAlerts,
          onSelectPatient = { pt ->
            patientListViewModel.selectPatient(pt.id)
            onSelectPatient(pt)
          },
          onRecordVitals = onRecordVitals,
          onOpenManage = onOpenManage
        )
      }
    }
    return
  }

  var searchQuery by remember { mutableStateOf("") }
  var riskFilter by remember { mutableStateOf("ALL") }

  val filteredPatients = remember(uiState.patients, searchQuery, riskFilter) {
    uiState.patients.filter { patient ->
      val q = searchQuery.trim()
      val matchesSearch = q.isEmpty() ||
        patient.name.contains(q, ignoreCase = true) ||
        patient.patientCode.contains(q, ignoreCase = true) ||
        patient.ward.contains(q, ignoreCase = true) ||
        patient.assignedDoctorName.contains(q, ignoreCase = true)
      val matchesFilter = when (riskFilter) {
        "HIGH" -> patient.latestRiskCategory == RiskCategory.HIGH.label
        "MODERATE" -> patient.latestRiskCategory == RiskCategory.MODERATE.label
        "LOW" -> patient.latestRiskCategory == RiskCategory.LOW.label
        "ASSIGNED" -> patient.assignedDoctorId.isNotBlank()
        else -> true
      }
      matchesSearch && matchesFilter
    }
  }

  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val isExpanded = maxWidth >= 720.dp

    if (isExpanded && uiState.patients.isNotEmpty()) {
      Row(modifier = Modifier.fillMaxSize()) {
        Column(
          modifier = Modifier
            .weight(0.42f)
            .fillMaxHeight()
        ) {
          PatientsListContent(
            searchQuery = searchQuery,
            onSearchChange = { searchQuery = it },
            riskFilter = riskFilter,
            onFilterChange = { riskFilter = it },
            totalCount = uiState.patients.size,
            patients = filteredPatients,
            selectedPatientId = uiState.selectedPatient?.id,
            alerts = uiState.alerts,
            onSelectPatient = onSelectPatient,
            onRecordVitals = onRecordVitals,
            onOpenManage = onOpenManage
          )
        }
        val activePatient = uiState.selectedPatient
        if (activePatient != null) {
          PatientDetailPane(
            patient = activePatient,
            observations = uiState.patientHistoryObservations,
            allObservationsCount = uiState.allPatientHistoryObservationsCount,
            predictions = uiState.patientHistoryPredictions,
            trendSummary = uiState.patientTrendSummary,
            selectedRange = uiState.selectedHistoryRange,
            isLoadingHistory = uiState.isLoadingPatientHistory,
            historySyncStatus = uiState.patientHistorySyncStatus,
            onSelectRange = onSelectHistoryRange,
            onRefreshHistory = onRefreshHistory,
            showBackButton = false,
            onBack = {},
            onRecordVitals = { onRecordVitals(activePatient) },
            onAssignDoctor = onOpenManage,
            onConfigureThresholds = { onConfigureThresholds(activePatient) },
            modifier = Modifier
              .weight(0.58f)
              .fillMaxHeight()
          )
        }
      }
    } else {
      PatientsListContent(
        searchQuery = searchQuery,
        onSearchChange = { searchQuery = it },
        riskFilter = riskFilter,
        onFilterChange = { riskFilter = it },
        totalCount = uiState.patients.size,
        patients = filteredPatients,
        selectedPatientId = null,
        alerts = uiState.alerts,
        onSelectPatient = onSelectPatient,
        onRecordVitals = onRecordVitals,
        onOpenManage = onOpenManage
      )
    }
  }
}

@Composable
private fun PatientsListContent(
  searchQuery: String,
  onSearchChange: (String) -> Unit,
  riskFilter: String,
  onFilterChange: (String) -> Unit,
  totalCount: Int,
  patients: List<Patient>,
  selectedPatientId: String?,
  alerts: List<ClinicalAlert>,
  onSelectPatient: (Patient) -> Unit,
  onRecordVitals: (Patient) -> Unit,
  onOpenManage: () -> Unit
) {
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    item {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Patient Directory & History", style = MaterialTheme.typography.titleLarge)
        Text(
          text = "Search patients by name, code, ward, or doctor to inspect long-term vital trajectories.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    }

    item {
      OutlinedTextField(
        value = searchQuery,
        onValueChange = onSearchChange,
        placeholder = { Text("Search name, code, ward, or doctor") },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
          if (searchQuery.isNotEmpty()) {
            IconButton(
              onClick = { onSearchChange("") },
              modifier = Modifier
                .size(48.dp)
                .testTag("clear_patient_search_button")
            ) {
              Icon(Icons.Filled.Close, contentDescription = "Clear search")
            }
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("patient_search_input")
      )
    }

    item {
      val filters = listOf(
        "ALL" to "All ($totalCount)",
        "HIGH" to "High Risk",
        "MODERATE" to "Moderate",
        "LOW" to "Low",
        "ASSIGNED" to "Assigned"
      )
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(filters) { (key, label) ->
          FilterChip(
            selected = riskFilter == key,
            onClick = { onFilterChange(key) },
            label = { Text(label) },
            modifier = Modifier.testTag("patient_filter_${key.lowercase()}")
          )
        }
      }
    }

    if (totalCount > 0) {
      item {
        Text(
          text = "Showing ${patients.size} of $totalCount patient(s) • Tap a patient for historical trends",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    }

    if (patients.isEmpty()) {
      item {
        EmptyClinicalState(
          title = "No matching patients",
          description = "Adjust your search query or filters, or register patients in the Manage tab.",
          actionLabel = if (searchQuery.isNotBlank() || riskFilter != "ALL") "Reset Filters" else "Open Manage",
          onAction = {
            if (searchQuery.isNotBlank() || riskFilter != "ALL") {
              onSearchChange("")
              onFilterChange("ALL")
            } else {
              onOpenManage()
            }
          }
        )
      }
    } else {
      items(patients, key = { it.id }) { patient ->
        PatientSummaryCard(
          patient = patient,
          isSelected = selectedPatientId != null && selectedPatientId == patient.id,
          hasActiveAlert = alerts.any {
            it.patientId == patient.id && it.status != AlertStatus.RESOLVED.label
          },
          onClick = { onSelectPatient(patient) },
          onRecordVitals = { onRecordVitals(patient) }
        )
      }
    }
  }
}

@Composable
fun PatientSummaryCard(
  patient: Patient,
  hasActiveAlert: Boolean,
  onClick: () -> Unit,
  onRecordVitals: () -> Unit,
  isSelected: Boolean = false
) {
  Card(
    colors = CardDefaults.cardColors(
      containerColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
      } else {
        MaterialTheme.colorScheme.surface
      }
    ),
    border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .testTag("patient_card_${patient.id}")
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Text(
              text = patient.name,
              style = MaterialTheme.typography.titleMedium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            if (hasActiveAlert) {
              Icon(
                imageVector = Icons.Filled.NotificationsActive,
                contentDescription = "Active clinical alert",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(16.dp)
              )
            }
          }
          Text(
            text = "${patient.patientCode} • Age ${patient.age} • ${patient.ward}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        RiskCategoryBadge(patient.latestRiskCategory)
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = if (patient.assignedDoctorName.isNotBlank()) {
            "Doctor: ${patient.assignedDoctorName}"
          } else {
            "Unassigned Doctor"
          },
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary
        )
        if (patient.latestRiskCategory != RiskCategory.NONE.label) {
          Text(
            text = "Risk ${formatRiskPercent(patient.latestRiskProbability)}",
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
            color = riskColors(patient.latestRiskCategory).first
          )
        }
      }

      Text(
        text = patient.latestVitalsSummary,
        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          if (patient.isSimulated) {
            SimulatedDataTag()
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            Icon(
              imageVector = Icons.Filled.Timeline,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(15.dp)
            )
            Text(
              text = "View History",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary
            )
          }
        }
        OutlinedButton(
          onClick = onRecordVitals,
          modifier = Modifier.height(48.dp)
        ) {
          Icon(Icons.Filled.MonitorHeart, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Record Vitals")
        }
      }
    }
  }
}

@Composable
fun PatientDetailScreen(
  patient: Patient,
  observations: List<VitalObservation>,
  allObservationsCount: Int,
  predictions: List<PredictionRecord>,
  trendSummary: PatientVitalTrendSummary,
  selectedRange: HistoricalTrendRange,
  isLoadingHistory: Boolean,
  historySyncStatus: SyncStatus,
  onSelectRange: (HistoricalTrendRange) -> Unit,
  onRefreshHistory: () -> Unit,
  onBack: () -> Unit,
  onRecordVitals: () -> Unit,
  onAssignDoctor: () -> Unit,
  vitalRepository: VitalRepository? = null,
  currentUserId: String = "",
  onConfigureThresholds: () -> Unit = {},
  modifier: Modifier = Modifier
) {
  BackHandler(onBack = onBack)
  PatientDetailPane(
    patient = patient,
    observations = observations,
    allObservationsCount = allObservationsCount,
    predictions = predictions,
    trendSummary = trendSummary,
    selectedRange = selectedRange,
    isLoadingHistory = isLoadingHistory,
    historySyncStatus = historySyncStatus,
    onSelectRange = onSelectRange,
    onRefreshHistory = onRefreshHistory,
    showBackButton = true,
    onBack = onBack,
    onRecordVitals = onRecordVitals,
    onAssignDoctor = onAssignDoctor,
    vitalRepository = vitalRepository,
    currentUserId = currentUserId,
    onConfigureThresholds = onConfigureThresholds,
    modifier = modifier
  )
}

@Composable
fun PatientDetailPane(
  patient: Patient,
  observations: List<VitalObservation>,
  allObservationsCount: Int,
  predictions: List<PredictionRecord>,
  trendSummary: PatientVitalTrendSummary,
  selectedRange: HistoricalTrendRange,
  isLoadingHistory: Boolean,
  historySyncStatus: SyncStatus,
  onSelectRange: (HistoricalTrendRange) -> Unit,
  onRefreshHistory: () -> Unit,
  showBackButton: Boolean,
  onBack: () -> Unit,
  onRecordVitals: () -> Unit,
  onAssignDoctor: () -> Unit,
  vitalRepository: VitalRepository? = null,
  currentUserId: String = "",
  onConfigureThresholds: () -> Unit = {},
  modifier: Modifier = Modifier
) {
  val orderedObs = remember(observations) {
    observations.sortedBy { it.createdAt ?: com.google.firebase.Timestamp(0, 0) }
  }
  val chartPalette = vitalChartPalette()

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .testTag("patient_detail_pane"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        if (showBackButton) {
          IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to patients")
          }
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(text = patient.name, style = MaterialTheme.typography.titleLarge)
          Text(
            text = "${patient.patientCode} • Age ${patient.age} • ${patient.ward}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        RiskCategoryBadge(patient.latestRiskCategory)
      }
    }

    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Filled.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Text(
                text = if (patient.assignedDoctorName.isNotBlank()) {
                  "Assigned: ${patient.assignedDoctorName}"
                } else {
                  "No doctor assigned"
                },
                style = MaterialTheme.typography.titleMedium
              )
            }
            if (patient.isSimulated) SimulatedDataTag()
          }
          Text(
            text = "Latest Vitals: ${patient.latestVitalsSummary}",
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily)
          )
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
              onClick = onRecordVitals,
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("detail_record_vitals_button")
            ) {
              Icon(Icons.Filled.MonitorHeart, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Record Vitals")
            }
            OutlinedButton(
              onClick = onAssignDoctor,
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
            ) {
              Icon(Icons.Filled.AssignmentInd, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Assign Doctor")
            }
          }
          OutlinedButton(
            onClick = onConfigureThresholds,
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("configure_thresholds_button")
          ) {
            Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Personalized Alert Thresholds")
          }
        }
      }
    }

    item {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Long-Term Historical Trend", style = MaterialTheme.typography.titleMedium)
            Text(
              text = "Firestore history (${orderedObs.size} in ${selectedRange.displayTitle}, $allObservationsCount total)",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            SyncStatusBadge(syncStatus = historySyncStatus)
            IconButton(
              onClick = onRefreshHistory,
              modifier = Modifier
                .size(48.dp)
                .testTag("refresh_patient_history_button")
            ) {
              Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = "Refresh patient history from Firestore"
              )
            }
          }
        }

        if (isLoadingHistory) {
          LinearProgressIndicator(
            modifier = Modifier
              .fillMaxWidth()
              .testTag("patient_history_loading")
          )
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(HistoricalTrendRange.entries) { range ->
            FilterChip(
              selected = selectedRange == range,
              onClick = { onSelectRange(range) },
              label = { Text(range.displayTitle) },
              modifier = Modifier.testTag("history_range_${range.shortLabel}")
            )
          }
        }
      }
    }

    if (orderedObs.isEmpty() && allObservationsCount > 0) {
      item {
        EmptyClinicalState(
          title = "No Readings in ${selectedRange.displayTitle}",
          description = "This patient has $allObservationsCount earlier measurement(s) stored in Firestore outside this time window.",
          actionLabel = "Show All Time ($allObservationsCount)",
          onAction = { onSelectRange(HistoricalTrendRange.ALL_TIME) }
        )
      }
    } else if (orderedObs.isNotEmpty()) {
      item {
        LongTermSummaryCard(
          summary = trendSummary,
          rangeLabel = selectedRange.displayTitle
        )
      }
    }

    item {
      if (vitalRepository != null && currentUserId.isNotBlank()) {
        PatientVitalsMonitor(
          patient = patient,
          userId = currentUserId,
          vitalRepository = vitalRepository,
          selectedRange = selectedRange,
          onSelectRange = onSelectRange
        )
      } else {
        PatientVitalsMonitorContent(
          patient = patient,
          observations = orderedObs,
          totalObservationCount = allObservationsCount,
          syncStatus = historySyncStatus,
          selectedRange = selectedRange,
          onSelectRange = onSelectRange
        )
      }
    }

    item {
      VitalTrendCanvasChart(
        title = "Heart Rate & Respiratory Rate",
        unit = "BPM / rpm",
        observations = orderedObs,
        valueExtractor = { it.heartRate },
        secondaryExtractor = { it.respiratoryRate },
        primaryLabel = "HR (BPM)",
        secondaryLabel = "RR (/min)",
        primaryColor = chartPalette.heartRate,
        secondaryColor = chartPalette.respiratoryRate
      )
    }

    item {
      VitalTrendCanvasChart(
        title = "Blood Pressure (Systolic / Diastolic)",
        unit = "mmHg",
        observations = orderedObs,
        valueExtractor = { it.systolicBp },
        secondaryExtractor = { it.diastolicBp },
        primaryLabel = "Systolic",
        secondaryLabel = "Diastolic",
        primaryColor = chartPalette.systolicBp,
        secondaryColor = chartPalette.diastolicBp
      )
    }

    item {
      VitalTrendCanvasChart(
        title = "Oxygen Saturation (SpO₂) & Temperature",
        unit = "% / °C",
        observations = orderedObs,
        valueExtractor = { it.spo2 },
        secondaryExtractor = { it.temperatureC },
        primaryLabel = "SpO₂ (%)",
        secondaryLabel = "Temp (°C)",
        primaryColor = chartPalette.spo2,
        secondaryColor = chartPalette.temperature
      )
    }

    item {
      Text("Prediction History (${predictions.size})", style = MaterialTheme.typography.titleMedium)
    }

    if (predictions.isEmpty()) {
      item {
        EmptyClinicalState(
          title = "No AI Assessments in Range",
          description = "Record vital signs or widen the time horizon to review ML risk assessments."
        )
      }
    } else {
      items(predictions, key = { it.id }) { pred ->
        PredictionHistoryCard(pred)
      }
    }

    item {
      Text("Historical Measurements (${orderedObs.size})", style = MaterialTheme.typography.titleMedium)
    }

    if (orderedObs.isEmpty()) {
      item {
        EmptyClinicalState(
          title = "No Historical Measurements",
          description = "Tap Record Vitals above to capture the first Firestore baseline observation."
        )
      }
    } else {
      items(orderedObs.reversed(), key = { it.id }) { obs ->
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = formatTimestamp(obs.createdAt),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
              )
              if (obs.isSimulated) SimulatedDataTag()
            }
            Text(
              text = "HR ${obs.heartRate.toInt()} BPM • BP ${obs.systolicBp.toInt()}/${obs.diastolicBp.toInt()} mmHg • SpO₂ ${String.format(Locale.US, "%.1f", obs.spo2)}% • RR ${obs.respiratoryRate.toInt()} /min • ${String.format(Locale.US, "%.1f", obs.temperatureC)} °C",
              style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily)
            )
            Text(
              text = "Recorded by ${obs.recordedByName}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }
    }

    item { ClinicalDisclaimerFooter() }
  }
}

@Composable
private fun LongTermSummaryCard(
  summary: PatientVitalTrendSummary,
  rangeLabel: String
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("patient_long_term_summary_card")
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text("Trend Analytics • $rangeLabel", style = MaterialTheme.typography.titleSmall)
        Text(
          text = "${summary.readingCount} observation(s)",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary
        )
      }

      if (summary.earliestTimestamp != null && summary.latestTimestamp != null) {
        Text(
          text = "Span: ${formatTimestamp(summary.earliestTimestamp)} → ${formatTimestamp(summary.latestTimestamp)}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        summary.heartRate?.let { hr ->
          TrendStatBox(
            label = "HR (BPM)",
            avgText = String.format(Locale.US, "%.0f", hr.average),
            rangeText = "${hr.min.toInt()}–${hr.max.toInt()}",
            delta = hr.deltaFromStart,
            deltaFormat = "%.0f",
            modifier = Modifier.weight(1f)
          )
        }
        summary.systolicBp?.let { sbp ->
          TrendStatBox(
            label = "Systolic BP",
            avgText = String.format(Locale.US, "%.0f", sbp.average),
            rangeText = "${sbp.min.toInt()}–${sbp.max.toInt()}",
            delta = sbp.deltaFromStart,
            deltaFormat = "%.0f",
            modifier = Modifier.weight(1f)
          )
        }
        summary.spo2?.let { spo2 ->
          TrendStatBox(
            label = "SpO₂ (%)",
            avgText = String.format(Locale.US, "%.1f%%", spo2.average),
            rangeText = String.format(Locale.US, "%.1f–%.1f", spo2.min, spo2.max),
            delta = spo2.deltaFromStart,
            deltaFormat = "%.1f",
            modifier = Modifier.weight(1f)
          )
        }
      }

      Text(
        text = "Assessments in window: ${summary.highRiskAssessments} High • ${summary.moderateRiskAssessments} Moderate • ${summary.lowRiskAssessments} Low Risk",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
  }
}

@Composable
private fun TrendStatBox(
  label: String,
  avgText: String,
  rangeText: String,
  delta: Double,
  deltaFormat: String,
  modifier: Modifier = Modifier
) {
  val prefix = if (delta >= 0) "+" else ""
  Surface(
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
    shape = RoundedCornerShape(10.dp),
    modifier = modifier
  ) {
    Column(
      modifier = Modifier.padding(10.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
      Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text(
        text = "Avg $avgText",
        style = MaterialTheme.typography.labelLarge.copy(
          fontFamily = JetBrainsMonoFamily,
          fontWeight = FontWeight.Bold
        )
      )
      Text(
        text = "$rangeText (Δ $prefix${String.format(Locale.US, deltaFormat, delta)})",
        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
private fun PredictionHistoryCard(pred: PredictionRecord) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(14.dp),
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "${pred.modelName} • ${formatRiskPercent(pred.riskProbability)}",
          style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily)
        )
        RiskCategoryBadge(pred.riskCategory)
      }
      Text(
        text = "${formatTimestamp(pred.createdAt)} • Status: ${pred.predictionStatus}",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
      if (pred.abnormalSignals.isNotEmpty()) {
        Text(
          text = pred.abnormalSignals.joinToString(" "),
          style = MaterialTheme.typography.bodyMedium
        )
      }
      if (pred.modelContributions.isNotEmpty()) {
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Text(
            text = pred.modelContributions.joinToString("\n"),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(8.dp)
          )
        }
      }
    }
  }
}
