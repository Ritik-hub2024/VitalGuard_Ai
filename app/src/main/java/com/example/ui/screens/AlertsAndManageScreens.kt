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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.background.BackgroundMonitorScheduler
import com.example.background.MonitorStatusStore
import com.example.data.preferences.ThemeMode
import com.example.ml.ModelEvaluationMetrics
import com.example.model.AlertStatus
import com.example.model.ClinicalAlert
import com.example.model.Doctor
import com.example.model.Patient
import com.example.model.WorkspaceRole
import com.example.ui.VitalGuardUiState
import com.example.ui.theme.JetBrainsMonoFamily
import java.util.Locale

@Composable
fun AlertsScreen(
  uiState: VitalGuardUiState,
  onAcknowledge: (ClinicalAlert) -> Unit,
  onResolve: (ClinicalAlert, String) -> Unit,
  onInspectPatient: (String) -> Unit,
  onExplainWithAi: (ClinicalAlert) -> Unit,
  onOpenThresholds: () -> Unit = {},
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val monitorStatus by MonitorStatusStore.observe(context).collectAsStateWithLifecycle()
  var statusFilter by remember { mutableStateOf("ACTIVE") }
  var resolvingAlert by remember { mutableStateOf<ClinicalAlert?>(null) }
  var resolutionNote by remember { mutableStateOf("") }

  val filteredAlerts = remember(uiState.alerts, statusFilter) {
    when (statusFilter) {
      "ACTIVE" -> uiState.alerts.filter { it.status != AlertStatus.RESOLVED.label }
      "NEW" -> uiState.alerts.filter { it.status == AlertStatus.NEW.label }
      "ACKNOWLEDGED" -> uiState.alerts.filter { it.status == AlertStatus.ACKNOWLEDGED.label }
      "RESOLVED" -> uiState.alerts.filter { it.status == AlertStatus.RESOLVED.label }
      else -> uiState.alerts
    }
  }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    item {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Clinical Alerts & Triage", style = MaterialTheme.typography.headlineMedium)
        Text(
          text = "Deduplicated episode alerts: repeated updates increment occurrence count without spawning duplicate NEW alerts.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    }

    item {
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
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Text("Background Threshold Worker", style = MaterialTheme.typography.titleSmall)
            }
            Text(
              text = "${uiState.patientThresholds.size} custom",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary
            )
          }
          Text(
            text = monitorStatus.lastSummary,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
              onClick = { BackgroundMonitorScheduler.triggerImmediateCheck(context, forceNotify = true) },
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("alerts_scan_now_button")
            ) {
              Text("Scan Now")
            }
            Button(
              onClick = onOpenThresholds,
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("alerts_configure_thresholds_button")
            ) {
              Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Thresholds")
            }
          }
        }
      }
    }

    item {
      val filters = listOf(
        "ACTIVE" to "Active (${uiState.activeNewAlertsCount + uiState.acknowledgedAlertsCount})",
        "NEW" to "NEW (${uiState.activeNewAlertsCount})",
        "ACKNOWLEDGED" to "Ack (${uiState.acknowledgedAlertsCount})",
        "RESOLVED" to "Resolved (${uiState.resolvedAlertsCount})",
        "ALL" to "All (${uiState.alerts.size})"
      )
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(filters) { (key, label) ->
          FilterChip(
            selected = statusFilter == key,
            onClick = { statusFilter = key },
            label = { Text(label) }
          )
        }
      }
    }

    if (filteredAlerts.isEmpty()) {
      item {
        EmptyClinicalState(
          title = "No Alerts in This View",
          description = "Alerts appear here automatically when a patient's ML risk probability meets or exceeds the 0.50 prototype threshold."
        )
      }
    } else {
      items(filteredAlerts, key = { it.id }) { alert ->
        AlertCard(
          alert = alert,
          isSubmitting = uiState.isSubmitting,
          aiExplanation = uiState.alertExplanations[alert.id],
          onAcknowledge = { onAcknowledge(alert) },
          onResolveClick = {
            resolvingAlert = alert
            resolutionNote = ""
          },
          onInspectPatient = { onInspectPatient(alert.patientId) },
          onExplainWithAi = { onExplainWithAi(alert) }
        )
      }
    }
  }

  if (resolvingAlert != null) {
    val target = resolvingAlert!!
    AlertDialog(
      onDismissRequest = { resolvingAlert = null },
      title = { Text("Resolve Alert • ${target.patientName}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "Resolving marks Episode #${target.episodeNumber} as immutable history. Any future deterioration will open a new episode.",
            style = MaterialTheme.typography.bodyMedium
          )
          OutlinedTextField(
            value = resolutionNote,
            onValueChange = { resolutionNote = it },
            label = { Text("Resolution Note") },
            placeholder = { Text("e.g., Oxygen therapy started; vitals stabilized") },
            modifier = Modifier
              .fillMaxWidth()
              .testTag("resolve_note_input")
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onResolve(target, resolutionNote)
            resolvingAlert = null
          },
          modifier = Modifier.testTag("confirm_resolve_button")
        ) {
          Text("Resolve Alert")
        }
      },
      dismissButton = {
        TextButton(onClick = { resolvingAlert = null }) {
          Text("Cancel")
        }
      }
    )
  }
}

@Composable
private fun AlertCard(
  alert: ClinicalAlert,
  isSubmitting: Boolean,
  aiExplanation: String?,
  onAcknowledge: () -> Unit,
  onResolveClick: () -> Unit,
  onInspectPatient: () -> Unit,
  onExplainWithAi: () -> Unit
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("alert_card_${alert.id}")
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
        Column(modifier = Modifier.weight(1f)) {
          Text(alert.patientName, style = MaterialTheme.typography.titleMedium)
          Text(
            text = "Episode #${alert.episodeNumber} • ${if (alert.assignedDoctorName.isNotBlank()) alert.assignedDoctorName else "Unassigned"}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        AlertStatusBadge(alert.status)
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        RiskCategoryBadge(alert.riskCategory)
        Text(
          text = formatRiskPercent(alert.riskProbability),
          style = MaterialTheme.typography.titleMedium.copy(
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold
          ),
          color = riskColors(alert.riskCategory).first
        )
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(8.dp)
        ) {
          Text(
            text = "${alert.occurrenceCount}× trigger(s)",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
          )
        }
      }

      Text(
        text = "Prototype threshold: ${String.format(Locale.US, "%.4f", alert.prototypeThreshold)} • Abnormal flags: ${alert.abnormalFlags}",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )

      if (alert.contributingSignals.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
          alert.contributingSignals.take(4).forEach { signal ->
            Text("• $signal", style = MaterialTheme.typography.bodyMedium)
          }
        }
      }

      if (aiExplanation != null) {
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Icon(Icons.Filled.Science, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
              Text("Gemini Clinical Explanation", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
            Text(aiExplanation, style = MaterialTheme.typography.bodyMedium)
          }
        }
      }

      if (alert.acknowledgedBy.isNotBlank()) {
        Text(
          text = "Acknowledged by: ${alert.acknowledgedBy}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary
        )
      }
      if (alert.resolutionNote.isNotBlank()) {
        Text(
          text = "Resolution: ${alert.resolutionNote}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.secondary
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        if (alert.status == AlertStatus.NEW.label) {
          Button(
            onClick = onAcknowledge,
            enabled = !isSubmitting,
            modifier = Modifier
              .weight(1f)
              .height(44.dp)
              .testTag("ack_alert_button_${alert.id}")
          ) {
            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Acknowledge")
          }
        }
        if (alert.status != AlertStatus.RESOLVED.label) {
          OutlinedButton(
            onClick = onResolveClick,
            enabled = !isSubmitting,
            modifier = Modifier
              .weight(1f)
              .height(44.dp)
              .testTag("resolve_alert_button_${alert.id}")
          ) {
            Icon(Icons.Filled.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Resolve")
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        OutlinedButton(
          onClick = onExplainWithAi,
          modifier = Modifier
            .weight(1f)
            .height(40.dp)
        ) {
          Icon(Icons.Filled.Science, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("AI Explain")
        }
        OutlinedButton(
          onClick = onInspectPatient,
          modifier = Modifier
            .weight(1f)
            .height(40.dp)
        ) {
          Text("Patient")
        }
      }
    }
  }
}

@Composable
fun ManageAndModelsScreen(
  uiState: VitalGuardUiState,
  themeMode: ThemeMode,
  isDarkTheme: Boolean,
  onToggleTheme: () -> Unit,
  onSelectThemeMode: (ThemeMode) -> Unit,
  onCreateDoctor: (String, String, String, () -> Unit) -> Unit,
  onCreatePatient: (String, String, String, String, Doctor?, () -> Unit) -> Unit,
  onAssignDoctor: (Patient, Doctor) -> Unit,
  onSeedDemo: () -> Unit,
  onSwitchRole: (WorkspaceRole) -> Unit,
  onSignOut: () -> Unit,
  onOpenThresholds: () -> Unit = {},
  modifier: Modifier = Modifier
) {
  var activeTab by remember { mutableStateOf("ROSTER") }
  var showCreateDoctorDialog by remember { mutableStateOf(false) }
  var showCreatePatientDialog by remember { mutableStateOf(false) }
  var assigningPatient by remember { mutableStateOf<Patient?>(null) }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    item {
      Text("Management, Models & System", style = MaterialTheme.typography.headlineMedium)
    }

    item {
      OutlinedButton(
        onClick = onOpenThresholds,
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .testTag("manage_open_thresholds_button"),
        shape = RoundedCornerShape(12.dp)
      ) {
        Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text("Personalized Patient Thresholds (${uiState.patientThresholds.size} custom)")
      }
    }

    item {
      val tabs = listOf(
        "ROSTER" to "Patients & Doctors",
        "MODELS" to "ML Evaluation",
        "AUDIT" to "Audit History (${uiState.auditLogs.size})",
        "PROFILE" to "Account & Role"
      )
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(tabs) { (key, label) ->
          FilterChip(
            selected = activeTab == key,
            onClick = { activeTab = key },
            label = { Text(label) }
          )
        }
      }
    }

    when (activeTab) {
      "ROSTER" -> {
        item {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
              onClick = { showCreatePatientDialog = true },
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("add_patient_button")
            ) {
              Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("New Patient")
            }
            OutlinedButton(
              onClick = { showCreateDoctorDialog = true },
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("add_doctor_button")
            ) {
              Icon(Icons.Filled.MedicalServices, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("New Doctor")
            }
          }
        }

        item {
          OutlinedButton(
            onClick = onSeedDemo,
            enabled = !uiState.isSubmitting,
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
          ) {
            Icon(Icons.Filled.Science, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Seed Synthetic Demo Patients & Doctors")
          }
        }

        item {
          Text("Registered Doctors (${uiState.doctors.size})", style = MaterialTheme.typography.titleMedium)
        }

        if (uiState.doctors.isEmpty()) {
          item {
            EmptyClinicalState(
              title = "No Doctors Registered",
              description = "Add a doctor profile to enable patient-doctor assignment."
            )
          }
        } else {
          items(uiState.doctors, key = { it.id }) { doc ->
            val assignedCount = uiState.patients.count { it.assignedDoctorId == doc.id }
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(doc.name, style = MaterialTheme.typography.titleMedium)
                  Text(
                    text = "${doc.doctorCode} • ${doc.specialty}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
                Text(
                  text = "$assignedCount patient(s)",
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.primary
                )
              }
            }
          }
        }

        item {
          Text("Patient-Doctor Assignments (${uiState.patients.size})", style = MaterialTheme.typography.titleMedium)
        }

        items(uiState.patients, key = { it.id }) { patient ->
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("${patient.patientCode} • ${patient.name}", style = MaterialTheme.typography.titleMedium)
                Text(
                  text = if (patient.assignedDoctorName.isNotBlank()) {
                    "Assigned to ${patient.assignedDoctorName}"
                  } else {
                    "Unassigned"
                  },
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
              OutlinedButton(
                onClick = { assigningPatient = patient },
                enabled = uiState.doctors.isNotEmpty(),
                modifier = Modifier.height(42.dp)
              ) {
                Text("Assign")
              }
            }
          }
        }
      }

      "MODELS" -> {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text("Measured Holdout Model Comparison", style = MaterialTheme.typography.titleMedium)
              Text(
                text = "Evaluated dynamically on a fixed-seed (seed=42) 120-patient synthetic trajectory dataset using a 40-patient independent holdout split (prototype threshold = 0.5000). Not clinical validation data.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }

        items(uiState.modelEvaluations, key = { it.modelName }) { metric ->
          ModelEvaluationCard(metric)
        }
      }

      "AUDIT" -> {
        if (uiState.auditLogs.isEmpty()) {
          item {
            EmptyClinicalState(
              title = "No Audit Entries Yet",
              description = "Patient creation, doctor assignments, vital assessments, and alert transitions appear here."
            )
          }
        } else {
          items(uiState.auditLogs, key = { it.id }) { log ->
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  Text(
                    text = "${log.action} (${log.actorRole})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                  )
                  Text(
                    text = formatTimestamp(log.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
                Text(log.summary, style = MaterialTheme.typography.bodyMedium)
                Text(
                  text = "Actor: ${log.actorName}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
          }
        }
      }

      "PROFILE" -> {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                  modifier = Modifier.weight(1f)
                ) {
                  Icon(
                    imageVector = if (isDarkTheme) Icons.Filled.DarkMode else Icons.Filled.LightMode,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                  )
                  Column {
                    Text("Clinical Display Mode", style = MaterialTheme.typography.titleMedium)
                    Text(
                      text = if (isDarkTheme) {
                        "Dark mode active to reduce glare during night shifts."
                      } else {
                        "Light mode active for bright ward environments."
                      },
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                  }
                }
                Switch(
                  checked = isDarkTheme,
                  onCheckedChange = { onToggleTheme() },
                  modifier = Modifier.testTag("profile_dark_mode_switch")
                )
              }

              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                  FilterChip(
                    selected = themeMode == mode,
                    onClick = { onSelectThemeMode(mode) },
                    label = { Text(mode.displayTitle) },
                    modifier = Modifier.testTag("theme_mode_chip_${mode.key}")
                  )
                }
              }
            }
          }
        }

        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Text("Authenticated Clinician", style = MaterialTheme.typography.titleMedium)
              Text(
                text = uiState.userProfile?.displayName ?: "Signed-In Clinician",
                style = MaterialTheme.typography.titleLarge
              )
              if (!uiState.userProfile?.email.isNullOrBlank()) {
                Text(
                  text = uiState.userProfile!!.email,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
              Text("Active Workflow Mode", style = MaterialTheme.typography.labelLarge)
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WorkspaceRole.entries.forEach { role ->
                  FilterChip(
                    selected = uiState.activeRole == role,
                    onClick = { onSwitchRole(role) },
                    label = { Text(role.label) }
                  )
                }
              }
              OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(48.dp)
                  .testTag("sign_out_button")
              ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sign Out")
              }
            }
          }
        }
      }
    }
  }

  if (showCreateDoctorDialog) {
    var name by remember { mutableStateOf("") }
    var specialty by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("DOC-${(100..999).random()}") }
    AlertDialog(
      onDismissRequest = { showCreateDoctorDialog = false },
      title = { Text("Register Doctor") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Doctor Name") }, singleLine = true)
          OutlinedTextField(value = specialty, onValueChange = { specialty = it }, label = { Text("Specialty / Unit") }, singleLine = true)
          OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Doctor Code") }, singleLine = true)
        }
      },
      confirmButton = {
        Button(onClick = { onCreateDoctor(name, specialty, code) { showCreateDoctorDialog = false } }) {
          Text("Create")
        }
      },
      dismissButton = {
        TextButton(onClick = { showCreateDoctorDialog = false }) { Text("Cancel") }
      }
    )
  }

  if (showCreatePatientDialog) {
    var name by remember { mutableStateOf("") }
    var age by remember { mutableStateOf("") }
    var ward by remember { mutableStateOf("ICU-Bay 02") }
    var code by remember { mutableStateOf("PT-${(100..999).random()}") }
    var selectedDoc by remember { mutableStateOf(uiState.doctors.firstOrNull()) }

    AlertDialog(
      onDismissRequest = { showCreatePatientDialog = false },
      title = { Text("Create Patient Record") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Patient Name") }, singleLine = true)
          OutlinedTextField(value = age, onValueChange = { age = it }, label = { Text("Age (years)") }, singleLine = true)
          OutlinedTextField(value = ward, onValueChange = { ward = it }, label = { Text("Ward / Bed") }, singleLine = true)
          OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Patient Code") }, singleLine = true)
          if (uiState.doctors.isNotEmpty()) {
            Text("Assign Doctor", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(uiState.doctors, key = { it.id }) { doc ->
                FilterChip(
                  selected = selectedDoc?.id == doc.id,
                  onClick = { selectedDoc = doc },
                  label = { Text(doc.name) }
                )
              }
            }
          }
        }
      },
      confirmButton = {
        Button(onClick = {
          onCreatePatient(name, age, ward, code, selectedDoc) { showCreatePatientDialog = false }
        }) {
          Text("Create")
        }
      },
      dismissButton = {
        TextButton(onClick = { showCreatePatientDialog = false }) { Text("Cancel") }
      }
    )
  }

  if (assigningPatient != null) {
    val targetPatient = assigningPatient!!
    AlertDialog(
      onDismissRequest = { assigningPatient = null },
      title = { Text("Assign Doctor to ${targetPatient.name}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          uiState.doctors.forEach { doc ->
            OutlinedButton(
              onClick = {
                onAssignDoctor(targetPatient, doc)
                assigningPatient = null
              },
              modifier = Modifier.fillMaxWidth()
            ) {
              Text("${doc.name} (${doc.specialty})")
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { assigningPatient = null }) { Text("Close") }
      }
    )
  }
}

@Composable
private fun ModelEvaluationCard(metric: ModelEvaluationMetrics) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(metric.modelName, style = MaterialTheme.typography.titleMedium)
        Text(
          text = "Holdout N=${metric.holdoutSize}/${metric.datasetSize}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        MetricCell("Accuracy", formatRiskPercent(metric.accuracy))
        MetricCell("Recall", formatRiskPercent(metric.recallSensitivity))
        MetricCell("Precision", formatRiskPercent(metric.precision))
        MetricCell("F1 Score", formatRiskPercent(metric.f1Score))
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        MetricCell("Specificity", formatRiskPercent(metric.specificity))
        MetricCell("ROC-AUC", String.format(Locale.US, "%.3f", metric.rocAuc))
        MetricCell("PR-AUC", String.format(Locale.US, "%.3f", metric.prAuc))
        MetricCell("FN / FP", "${metric.falseNegatives} / ${metric.falsePositives}")
      }
      Text(
        text = "Confusion Matrix: TP=${metric.truePositives}, FP=${metric.falsePositives}, TN=${metric.trueNegatives}, FN=${metric.falseNegatives}",
        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
  }
}

@Composable
private fun MetricCell(label: String, value: String) {
  Column {
    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(
      text = value,
      style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold)
    )
  }
}
