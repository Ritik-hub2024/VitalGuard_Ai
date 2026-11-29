package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AssignmentInd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AlertStatus
import com.example.model.ClinicalAlert
import com.example.model.Patient
import com.example.ui.VitalGuardUiState
import com.example.ui.theme.JetBrainsMonoFamily
import java.util.Locale

@Composable
fun NurseDashboardScreen(
  uiState: VitalGuardUiState,
  onOpenPatient: (Patient) -> Unit,
  onRecordVitals: (Patient?) -> Unit,
  onOpenAlerts: () -> Unit,
  onOpenManage: () -> Unit,
  onSeedDemo: () -> Unit,
  onOpenThresholds: () -> Unit = {},
  modifier: Modifier = Modifier
) {
  val priorityPatients = uiState.patients.sortedByDescending { it.latestRiskProbability }.take(6)
  val recentObs = uiState.observations.takeLast(4).reversed()

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .testTag("nurse_dashboard"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    item {
      RoleHeaderSection(
        roleBadge = "NURSE WORKSPACE • BEDSIDE VITALS",
        title = "Nurse Telemetry Dashboard",
        subtitle = "Capture 6-parameter bedside vitals, monitor shift ward risk, and push live ML assessments to physicians."
      )
    }

    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        RoleKpiCard("Patients", uiState.patients.size.toString(), "${uiState.highRiskPatientsCount} high risk", Modifier.weight(1f))
        RoleKpiCard("Observations", uiState.observations.size.toString(), "Time-ordered", Modifier.weight(1f))
        RoleKpiCard("New Alerts", uiState.activeNewAlertsCount.toString(), "${uiState.acknowledgedAlertsCount} ack", Modifier.weight(1f))
      }
    }

    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
          onClick = { onRecordVitals(uiState.selectedPatient) },
          enabled = uiState.patients.isNotEmpty(),
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag("home_record_vitals_button"),
          shape = RoundedCornerShape(12.dp)
        ) {
          Icon(Icons.Filled.MonitorHeart, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.size(6.dp))
          Text("Record Vitals")
        }
        OutlinedButton(
          onClick = onOpenAlerts,
          modifier = Modifier
            .weight(1f)
            .height(48.dp),
          shape = RoundedCornerShape(12.dp)
        ) {
          Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.size(6.dp))
          Text("Alerts (${uiState.activeNewAlertsCount})")
        }
      }
    }

    item {
      OutlinedButton(
        onClick = onOpenThresholds,
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .testTag("nurse_open_thresholds_button"),
        shape = RoundedCornerShape(12.dp)
      ) {
        Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.size(6.dp))
        Text("Personalized Alert Thresholds (${uiState.patientThresholds.size} custom)")
      }
    }

    if (uiState.patients.isEmpty()) {
      item {
        EmptyWorkspaceDemoCard(
          isSubmitting = uiState.isSubmitting,
          onSeedDemo = onSeedDemo,
          onOpenManage = onOpenManage
        )
      }
    }

    if (priorityPatients.isNotEmpty()) {
      item {
        Text("Shift Patient Queue (${uiState.patients.size})", style = MaterialTheme.typography.titleMedium)
      }
      items(priorityPatients, key = { it.id }) { patient ->
        PatientSummaryCard(
          patient = patient,
          hasActiveAlert = uiState.alerts.any {
            it.patientId == patient.id && it.status != AlertStatus.RESOLVED.label
          },
          onClick = { onOpenPatient(patient) },
          onRecordVitals = { onRecordVitals(patient) }
        )
      }
    }

    if (recentObs.isNotEmpty()) {
      item {
        Text("Recent Vital Captures", style = MaterialTheme.typography.titleMedium)
      }
      items(recentObs, key = { it.id }) { obs ->
        val ptName = uiState.patients.firstOrNull { it.id == obs.patientId }?.name ?: "Patient"
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text(ptName, style = MaterialTheme.typography.labelLarge)
              Text(
                formatTimestamp(obs.createdAt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Text(
              text = String.format(
                Locale.US,
                "HR %d • BP %d/%d • SpO₂ %.1f%% • RR %d • %.1f°C",
                obs.heartRate.toInt(),
                obs.systolicBp.toInt(),
                obs.diastolicBp.toInt(),
                obs.spo2,
                obs.respiratoryRate.toInt(),
                obs.temperatureC
              ),
              style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily)
            )
          }
        }
      }
    }

    item { ClinicalDisclaimerFooter() }
  }
}

@Composable
fun DoctorDashboardScreen(
  uiState: VitalGuardUiState,
  onOpenPatient: (Patient) -> Unit,
  onAcknowledgeAlert: (ClinicalAlert) -> Unit,
  onOpenAlerts: () -> Unit,
  onOpenManage: () -> Unit,
  onSeedDemo: () -> Unit,
  onOpenThresholds: () -> Unit = {},
  modifier: Modifier = Modifier
) {
  val activeAlerts = uiState.alerts.filter { it.status != AlertStatus.RESOLVED.label }
  val latestPrediction = uiState.predictions.firstOrNull()
  val highWatchPatients = uiState.patients.sortedByDescending { it.latestRiskProbability }.take(5)

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .testTag("doctor_dashboard"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    item {
      RoleHeaderSection(
        roleBadge = "DOCTOR WORKSPACE • CLINICAL TRIAGE",
        title = "Doctor Early-Warning Dashboard",
        subtitle = "Review active deterioration episodes, inspect explainable ML drivers, and acknowledge or resolve alerts."
      )
    }

    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        RoleKpiCard("New Alerts", uiState.activeNewAlertsCount.toString(), "${uiState.acknowledgedAlertsCount} ack", Modifier.weight(1f))
        RoleKpiCard("High Risk", uiState.highRiskPatientsCount.toString(), "${uiState.moderateRiskPatientsCount} moderate", Modifier.weight(1f))
        RoleKpiCard("Resolved", uiState.resolvedAlertsCount.toString(), "${uiState.predictions.size} runs", Modifier.weight(1f))
      }
    }

    item {
      OutlinedButton(
        onClick = onOpenThresholds,
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .testTag("doctor_open_thresholds_button"),
        shape = RoundedCornerShape(12.dp)
      ) {
        Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.size(6.dp))
        Text("Configure Patient Threshold Limits (${uiState.patientThresholds.size} custom)")
      }
    }

    if (uiState.patients.isEmpty()) {
      item {
        EmptyWorkspaceDemoCard(
          isSubmitting = uiState.isSubmitting,
          onSeedDemo = onSeedDemo,
          onOpenManage = onOpenManage
        )
      }
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text("Active Triage Alerts (${activeAlerts.size})", style = MaterialTheme.typography.titleMedium)
        OutlinedButton(onClick = onOpenAlerts, modifier = Modifier.height(40.dp)) {
          Text("Full Triage")
        }
      }
    }

    if (activeAlerts.isEmpty()) {
      item {
        EmptyClinicalState(
          title = "No Active Deterioration Alerts",
          description = "Patients are currently below the 0.50 prototype threshold or all episodes have been resolved."
        )
      }
    } else {
      items(activeAlerts.take(4), key = { it.id }) { alert ->
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(alert.patientName, style = MaterialTheme.typography.titleMedium)
                Text(
                  text = "Ep #${alert.episodeNumber} • ${alert.occurrenceCount}× trigger(s)",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
              RiskCategoryBadge(alert.riskCategory)
            }
            Text(
              text = "Risk ${formatRiskPercent(alert.riskProbability)} • ${alert.contributingSignals.firstOrNull().orEmpty()}",
              style = MaterialTheme.typography.bodyMedium
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              if (alert.status == AlertStatus.NEW.label) {
                Button(
                  onClick = { onAcknowledgeAlert(alert) },
                  enabled = !uiState.isSubmitting,
                  modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                ) {
                  Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.size(4.dp))
                  Text("Acknowledge")
                }
              }
              OutlinedButton(
                onClick = {
                  uiState.patients.firstOrNull { it.id == alert.patientId }?.let(onOpenPatient) ?: onOpenAlerts()
                },
                modifier = Modifier
                  .weight(1f)
                  .height(42.dp)
              ) {
                Text("Inspect Case")
              }
            }
          }
        }
      }
    }

    if (latestPrediction != null) {
      val latestPatient = uiState.patients.firstOrNull { it.id == latestPrediction.patientId }
      item {
        LatestPredictionSummaryCard(
          patientName = latestPatient?.name ?: "Patient",
          modelName = latestPrediction.modelName,
          createdAt = latestPrediction.createdAt,
          riskCategory = latestPrediction.riskCategory,
          riskProbability = latestPrediction.riskProbability,
          signals = latestPrediction.modelContributions.ifEmpty { latestPrediction.abnormalSignals }
        )
      }
    }

    if (highWatchPatients.isNotEmpty()) {
      item {
        Text("Physician Caseload (${uiState.patients.size})", style = MaterialTheme.typography.titleMedium)
      }
      items(highWatchPatients, key = { it.id }) { pt ->
        PatientSummaryCard(
          patient = pt,
          hasActiveAlert = uiState.alerts.any { it.patientId == pt.id && it.status != AlertStatus.RESOLVED.label },
          onClick = { onOpenPatient(pt) },
          onRecordVitals = { onOpenPatient(pt) }
        )
      }
    }

    item { ClinicalDisclaimerFooter() }
  }
}



@Composable
private fun RoleHeaderSection(
  roleBadge: String,
  title: String,
  subtitle: String
) {
  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Surface(
      color = MaterialTheme.colorScheme.primaryContainer,
      shape = RoundedCornerShape(8.dp)
    ) {
      Text(
        text = roleBadge,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
      )
    }
    Text(text = title, style = MaterialTheme.typography.headlineMedium)
    Text(
      text = subtitle,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant
    )
  }
}

@Composable
private fun RoleKpiCard(
  label: String,
  value: String,
  subtitle: String,
  modifier: Modifier = Modifier
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(14.dp),
    modifier = modifier
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Text(
        text = value,
        style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFamily),
        color = MaterialTheme.colorScheme.primary
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
private fun EmptyWorkspaceDemoCard(
  isSubmitting: Boolean,
  onSeedDemo: () -> Unit,
  onOpenManage: () -> Unit
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Filled.Science, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
        Text("No Patients in Workspace Yet", style = MaterialTheme.typography.titleMedium)
      }
      Text(
        text = "Load deterministic synthetic demonstration patients, doctors, and vital trajectories or add patients in Manage.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
          onClick = onSeedDemo,
          enabled = !isSubmitting,
          modifier = Modifier
            .height(48.dp)
            .testTag("load_demo_workspace_button")
        ) {
          Text("Load Synthetic Demo")
        }
        OutlinedButton(onClick = onOpenManage, modifier = Modifier.height(48.dp)) {
          Icon(Icons.Filled.AddCircle, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.size(6.dp))
          Text("Add Patient")
        }
      }
    }
  }
}

@Composable
private fun LatestPredictionSummaryCard(
  patientName: String,
  modelName: String,
  createdAt: com.google.firebase.Timestamp?,
  riskCategory: String,
  riskProbability: Double,
  signals: List<String>
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text("Latest AI Assessment", style = MaterialTheme.typography.titleMedium)
        RiskCategoryBadge(riskCategory)
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(patientName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
          Text(
            "$modelName • ${formatTimestamp(createdAt)}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        Text(
          text = formatRiskPercent(riskProbability),
          style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
          color = riskColors(riskCategory).first
        )
      }
      if (signals.isNotEmpty()) {
        Text(
          text = signals.take(2).joinToString(" • "),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    }
  }
}
