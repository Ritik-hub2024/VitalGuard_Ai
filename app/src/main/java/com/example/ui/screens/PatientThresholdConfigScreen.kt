package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.background.BackgroundMonitorScheduler
import com.example.background.MonitorStatusStore
import com.example.background.VitalNotificationHelper
import com.example.ml.BreachSeverity
import com.example.ml.VitalThresholdEvaluator
import com.example.model.Patient
import com.example.model.PatientThreshold
import com.example.model.ThresholdPreset
import com.example.model.WorkspaceRole
import com.example.ui.VitalGuardUiState
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.RiskHighBg
import com.example.ui.theme.RiskHighBgDark
import com.example.ui.theme.RiskHighFg
import com.example.ui.theme.RiskHighFgDark
import com.example.ui.theme.RiskLowBg
import com.example.ui.theme.RiskLowBgDark
import com.example.ui.theme.RiskLowFg
import com.example.ui.theme.RiskLowFgDark
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PatientThresholdConfigScreen(
  uiState: VitalGuardUiState,
  onSelectPatient: (String) -> Unit,
  onSaveThreshold: (Patient, PatientThreshold) -> Unit,
  onResetThreshold: (Patient) -> Unit,
  onRunMonitorCheck: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier
) {
  BackHandler(onBack = onBack)

  val context = LocalContext.current
  val isDark = LocalIsDarkTheme.current
  val monitorStatus by MonitorStatusStore.observe(context).collectAsStateWithLifecycle()
  var hasNotificationPermission by remember {
    mutableStateOf(VitalNotificationHelper.hasNotificationPermission(context))
  }
  val permissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) { granted ->
    hasNotificationPermission = granted || VitalNotificationHelper.hasNotificationPermission(context)
    if (hasNotificationPermission) {
      BackgroundMonitorScheduler.schedulePeriodicMonitoring(context)
    }
  }

  val activePatient = uiState.selectedPatient
  val isClinician = uiState.activeRole != WorkspaceRole.PATIENT
  val storedThreshold = activePatient?.let { uiState.patientThresholds[it.id] }
  val activeThreshold = uiState.thresholdForPatient(activePatient)

  var minHrText by remember(activePatient?.id, activeThreshold) {
    mutableStateOf(activeThreshold.minHeartRate.toInt().toString())
  }
  var maxHrText by remember(activePatient?.id, activeThreshold) {
    mutableStateOf(activeThreshold.maxHeartRate.toInt().toString())
  }
  var minSbpText by remember(activePatient?.id, activeThreshold) {
    mutableStateOf(activeThreshold.minSystolicBp.toInt().toString())
  }
  var maxSbpText by remember(activePatient?.id, activeThreshold) {
    mutableStateOf(activeThreshold.maxSystolicBp.toInt().toString())
  }
  var minDbpText by remember(activePatient?.id, activeThreshold) {
    mutableStateOf(activeThreshold.minDiastolicBp.toInt().toString())
  }
  var maxDbpText by remember(activePatient?.id, activeThreshold) {
    mutableStateOf(activeThreshold.maxDiastolicBp.toInt().toString())
  }
  var minSpo2Text by remember(activePatient?.id, activeThreshold) {
    mutableStateOf(activeThreshold.minSpo2.toInt().toString())
  }
  var minRrText by remember(activePatient?.id, activeThreshold) {
    mutableStateOf(activeThreshold.minRespiratoryRate.toInt().toString())
  }
  var maxRrText by remember(activePatient?.id, activeThreshold) {
    mutableStateOf(activeThreshold.maxRespiratoryRate.toInt().toString())
  }
  var minTempText by remember(activePatient?.id, activeThreshold) {
    mutableStateOf(String.format(Locale.US, "%.1f", activeThreshold.minTemperatureC))
  }
  var maxTempText by remember(activePatient?.id, activeThreshold) {
    mutableStateOf(String.format(Locale.US, "%.1f", activeThreshold.maxTemperatureC))
  }
  var alertsEnabled by remember(activePatient?.id, activeThreshold) {
    mutableStateOf(activeThreshold.alertsEnabled)
  }
  var formError by remember(activePatient?.id) { mutableStateOf<String?>(null) }

  LaunchedEffect(activePatient?.id) {
    formError = null
  }

  fun applyDraftPreset(preset: ThresholdPreset) {
    val patient = activePatient ?: return
    val p = PatientThreshold.forPatient(patient, preset)
    minHrText = p.minHeartRate.toInt().toString()
    maxHrText = p.maxHeartRate.toInt().toString()
    minSbpText = p.minSystolicBp.toInt().toString()
    maxSbpText = p.maxSystolicBp.toInt().toString()
    minDbpText = p.minDiastolicBp.toInt().toString()
    maxDbpText = p.maxDiastolicBp.toInt().toString()
    minSpo2Text = p.minSpo2.toInt().toString()
    minRrText = p.minRespiratoryRate.toInt().toString()
    maxRrText = p.maxRespiratoryRate.toInt().toString()
    minTempText = String.format(Locale.US, "%.1f", p.minTemperatureC)
    maxTempText = String.format(Locale.US, "%.1f", p.maxTemperatureC)
    alertsEnabled = true
    formError = null
  }

  fun buildDraftOrError(): Pair<PatientThreshold?, String?> {
    val patient = activePatient ?: return null to "Select a patient first."
    val minHr = minHrText.trim().toDoubleOrNull()
    val maxHr = maxHrText.trim().toDoubleOrNull()
    val minSbp = minSbpText.trim().toDoubleOrNull()
    val maxSbp = maxSbpText.trim().toDoubleOrNull()
    val minDbp = minDbpText.trim().toDoubleOrNull()
    val maxDbp = maxDbpText.trim().toDoubleOrNull()
    val minSpo2 = minSpo2Text.trim().toDoubleOrNull()
    val minRr = minRrText.trim().toDoubleOrNull()
    val maxRr = maxRrText.trim().toDoubleOrNull()
    val minTemp = minTempText.trim().toDoubleOrNull()
    val maxTemp = maxTempText.trim().toDoubleOrNull()

    if (listOf(minHr, maxHr, minSbp, maxSbp, minDbp, maxDbp, minSpo2, minRr, maxRr, minTemp, maxTemp).any { it == null || !it.isFinite() }) {
      return null to "All physiological threshold fields must contain valid numbers."
    }

    val candidate = PatientThreshold(
      id = patient.id,
      ownerId = activeThreshold.ownerId,
      authorizedUids = activeThreshold.authorizedUids,
      patientId = patient.id,
      patientName = patient.name,
      minHeartRate = minHr!!,
      maxHeartRate = maxHr!!,
      minSystolicBp = minSbp!!,
      maxSystolicBp = maxSbp!!,
      minDiastolicBp = minDbp!!,
      maxDiastolicBp = maxDbp!!,
      minSpo2 = minSpo2!!,
      minRespiratoryRate = minRr!!,
      maxRespiratoryRate = maxRr!!,
      minTemperatureC = minTemp!!,
      maxTemperatureC = maxTemp!!,
      alertsEnabled = alertsEnabled,
      updatedByName = activeThreshold.updatedByName
    )
    val boundsErr = candidate.validateBounds()
    return if (boundsErr != null) {
      null to boundsErr
    } else {
      candidate to null
    }
  }

  val latestPatientObs = remember(activePatient?.id, uiState.observations) {
    activePatient?.let { pt ->
      uiState.observations
        .filter { it.patientId == pt.id }
        .maxByOrNull { it.createdAt?.seconds ?: 0L }
    }
  }

  val (liveDraft, liveDraftErr) = buildDraftOrError()
  val liveEvaluation = remember(latestPatientObs, liveDraft) {
    if (latestPatientObs != null && liveDraft != null) {
      VitalThresholdEvaluator.evaluate(latestPatientObs, liveDraft)
    } else {
      null
    }
  }

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .testTag("patient_threshold_config_screen"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        IconButton(
          onClick = onBack,
          modifier = Modifier
            .size(48.dp)
            .testTag("threshold_back_button")
        ) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Personalized Thresholds",
            style = MaterialTheme.typography.titleLarge
          )
          Text(
            text = "Per-patient physiological limits monitored in the background via WorkManager",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }
    }

    // Background Monitor & Local Notification Card
    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("background_monitor_card")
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
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.weight(1f)
            ) {
              Icon(
                imageVector = if (hasNotificationPermission) {
                  Icons.Filled.NotificationsActive
                } else {
                  Icons.Filled.NotificationsOff
                },
                contentDescription = null,
                tint = if (hasNotificationPermission) {
                  MaterialTheme.colorScheme.primary
                } else {
                  MaterialTheme.colorScheme.error
                }
              )
              Column {
                Text("Background Vitals Monitor", style = MaterialTheme.typography.titleMedium)
                Text(
                  text = if (monitorStatus.lastRunEpochMs > 0L) {
                    val fmt = SimpleDateFormat("MMM d, HH:mm:ss", Locale.getDefault())
                    "Last scan: ${fmt.format(Date(monitorStatus.lastRunEpochMs))}"
                  } else {
                    "Periodic 15-min background check active"
                  },
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
            Surface(
              color = if (hasNotificationPermission) {
                if (isDark) RiskLowBgDark else RiskLowBg
              } else {
                if (isDark) RiskHighBgDark else RiskHighBg
              },
              shape = RoundedCornerShape(999.dp)
            ) {
              Text(
                text = if (hasNotificationPermission) "Push Ready" else "Permission Needed",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (hasNotificationPermission) {
                  if (isDark) RiskLowFgDark else RiskLowFg
                } else {
                  if (isDark) RiskHighFgDark else RiskHighFg
                },
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
              )
            }
          }

          Text(
            text = monitorStatus.lastSummary,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
              Button(
                onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("enable_notifications_button")
              ) {
                Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Enable Alerts")
              }
            }
            OutlinedButton(
              onClick = {
                BackgroundMonitorScheduler.triggerImmediateCheck(context, forceNotify = true)
                onRunMonitorCheck()
              },
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("run_background_check_button")
            ) {
              Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Scan Vitals Now")
            }
          }
        }
      }
    }

    if (!isClinician) {
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = "Clinician Authorization Required for Edits",
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onErrorContainer
            )
            Text(
              text = "You are viewing as a Patient. Doctors and Nurses can adjust personalized threshold bounds.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onErrorContainer
            )
          }
        }
      }
    }

    if (uiState.patients.isEmpty()) {
      item {
        EmptyClinicalState(
          title = "No Patients Available",
          description = "Create a patient or load synthetic demo data to configure individualized vital thresholds."
        )
      }
    } else {
      // Patient selector
      item {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Select Patient", style = MaterialTheme.typography.titleMedium)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(uiState.patients, key = { it.id }) { patient ->
              val hasCustom = uiState.patientThresholds.containsKey(patient.id)
              FilterChip(
                selected = patient.id == activePatient?.id,
                onClick = { onSelectPatient(patient.id) },
                label = {
                  Text(
                    text = if (hasCustom) "${patient.name} • Custom" else patient.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                },
                modifier = Modifier.testTag("threshold_patient_chip_${patient.id}")
              )
            }
          }
        }
      }

      if (activePatient != null) {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(activePatient.name, style = MaterialTheme.typography.titleMedium)
                  Text(
                    text = "${activePatient.patientCode} • Age ${activePatient.age} • ${activePatient.ward}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
                Surface(
                  color = if (storedThreshold != null) {
                    MaterialTheme.colorScheme.primaryContainer
                  } else {
                    MaterialTheme.colorScheme.surfaceVariant
                  },
                  shape = RoundedCornerShape(8.dp)
                ) {
                  Text(
                    text = if (storedThreshold != null) "Personalized" else "Default Adult",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (storedThreshold != null) {
                      MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                      MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                  )
                }
              }
              Text(
                text = "Latest: ${activePatient.latestVitalsSummary}",
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
              if (storedThreshold != null && storedThreshold.updatedByName.isNotBlank()) {
                Text(
                  text = "Last updated by ${storedThreshold.updatedByName} • ${formatTimestamp(storedThreshold.updatedAt)}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
          }
        }

        // Clinical Presets + Alerts Enabled toggle
        item {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Clinical Presets", style = MaterialTheme.typography.titleMedium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(ThresholdPreset.entries) { preset ->
                FilterChip(
                  selected = false,
                  enabled = isClinician,
                  onClick = { applyDraftPreset(preset) },
                  label = { Text(preset.label) },
                  modifier = Modifier.testTag("preset_chip_${preset.name.lowercase()}")
                )
              }
            }
          }
        }

        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text("Background Threshold Alerts", style = MaterialTheme.typography.titleMedium)
                Text(
                  text = "Trigger local push notifications & clinical escalation when readings fall out of range",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
              Switch(
                checked = alertsEnabled,
                enabled = isClinician,
                onCheckedChange = { alertsEnabled = it },
                modifier = Modifier.testTag("thresholds_enabled_switch")
              )
            }
          }
        }

        // Physiological parameter cards
        item {
          ThresholdRangePairCard(
            title = "Heart Rate (BPM)",
            referenceHint = "Allowed min 20–150 • max 50–250 BPM",
            minLabel = "Min HR",
            maxLabel = "Max HR",
            minValue = minHrText,
            maxValue = maxHrText,
            onMinChange = { minHrText = it; formError = null },
            onMaxChange = { maxHrText = it; formError = null },
            enabled = isClinician,
            minTag = "threshold_min_hr",
            maxTag = "threshold_max_hr"
          )
        }

        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text("Oxygen Saturation Floor (SpO₂ %)", style = MaterialTheme.typography.titleMedium)
              Text(
                text = "Triggers alert whenever SpO₂ drops below floor (50–99%). Standard ≥ 94%, COPD ≥ 88%.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
              OutlinedTextField(
                value = minSpo2Text,
                onValueChange = { minSpo2Text = it; formError = null },
                label = { Text("Min SpO₂ Floor (%)") },
                enabled = isClinician,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("threshold_min_spo2")
              )
            }
          }
        }

        item {
          ThresholdRangePairCard(
            title = "Systolic Blood Pressure (mmHg)",
            referenceHint = "Allowed min 40–180 • max 80–280 mmHg",
            minLabel = "Min SBP",
            maxLabel = "Max SBP",
            minValue = minSbpText,
            maxValue = maxSbpText,
            onMinChange = { minSbpText = it; formError = null },
            onMaxChange = { maxSbpText = it; formError = null },
            enabled = isClinician,
            minTag = "threshold_min_sbp",
            maxTag = "threshold_max_sbp"
          )
        }

        item {
          ThresholdRangePairCard(
            title = "Diastolic Blood Pressure (mmHg)",
            referenceHint = "Allowed min 20–120 • max 40–180 mmHg",
            minLabel = "Min DBP",
            maxLabel = "Max DBP",
            minValue = minDbpText,
            maxValue = maxDbpText,
            onMinChange = { minDbpText = it; formError = null },
            onMaxChange = { maxDbpText = it; formError = null },
            enabled = isClinician,
            minTag = "threshold_min_dbp",
            maxTag = "threshold_max_dbp"
          )
        }

        item {
          ThresholdRangePairCard(
            title = "Respiratory Rate (breaths/min)",
            referenceHint = "Allowed min 4–30 • max 10–70 /min",
            minLabel = "Min RR",
            maxLabel = "Max RR",
            minValue = minRrText,
            maxValue = maxRrText,
            onMinChange = { minRrText = it; formError = null },
            onMaxChange = { maxRrText = it; formError = null },
            enabled = isClinician,
            minTag = "threshold_min_rr",
            maxTag = "threshold_max_rr"
          )
        }

        item {
          ThresholdRangePairCard(
            title = "Body Temperature (°C)",
            referenceHint = "Allowed min 30.0–38.0 • max 36.0–43.0 °C",
            minLabel = "Min Temp (°C)",
            maxLabel = "Max Temp (°C)",
            minValue = minTempText,
            maxValue = maxTempText,
            onMinChange = { minTempText = it; formError = null },
            onMaxChange = { maxTempText = it; formError = null },
            enabled = isClinician,
            minTag = "threshold_min_temp",
            maxTag = "threshold_max_temp"
          )
        }

        // Live preview against patient's latest recorded observation
        if (liveEvaluation != null) {
          item {
            val isBreach = liveEvaluation.hasBreach
            Card(
              colors = CardDefaults.cardColors(
                containerColor = if (isBreach) {
                  if (isDark) RiskHighBgDark else RiskHighBg
                } else {
                  if (isDark) RiskLowBgDark else RiskLowBg
                }
              ),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("threshold_live_preview_card")
            ) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  Icon(
                    imageVector = if (isBreach) Icons.Filled.Warning else Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = if (isBreach) {
                      if (isDark) RiskHighFgDark else RiskHighFg
                    } else {
                      if (isDark) RiskLowFgDark else RiskLowFg
                    }
                  )
                  Text(
                    text = when {
                      !liveEvaluation.alertsEnabled -> "Alerts Paused for Patient"
                      liveEvaluation.severity == BreachSeverity.CRITICAL -> "Latest Reading Critically Breaches Draft Limits"
                      isBreach -> "Latest Reading Breaches Draft Limits"
                      else -> "Latest Reading Within Draft Limits"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isBreach) {
                      if (isDark) RiskHighFgDark else RiskHighFg
                    } else {
                      if (isDark) RiskLowFgDark else RiskLowFg
                    }
                  )
                }
                Text(
                  text = liveEvaluation.summaryText,
                  style = MaterialTheme.typography.bodyMedium,
                  color = if (isBreach) {
                    if (isDark) RiskHighFgDark else RiskHighFg
                  } else {
                    if (isDark) RiskLowFgDark else RiskLowFg
                  }
                )
              }
            }
          }
        }

        val activeError = formError ?: liveDraftErr
        if (activeError != null) {
          item {
            Text(
              text = activeError,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.error,
              modifier = Modifier.testTag("threshold_validation_error")
            )
          }
        }

        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Button(
              onClick = {
                val (draft, err) = buildDraftOrError()
                if (draft != null) {
                  formError = null
                  onSaveThreshold(activePatient, draft)
                } else {
                  formError = err
                }
              },
              enabled = isClinician && !uiState.isSubmitting && liveDraftErr == null,
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("save_thresholds_button"),
              shape = RoundedCornerShape(12.dp)
            ) {
              Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Save Thresholds")
            }

            OutlinedButton(
              onClick = {
                formError = null
                onResetThreshold(activePatient)
              },
              enabled = isClinician && !uiState.isSubmitting,
              modifier = Modifier
                .weight(0.8f)
                .height(48.dp)
                .testTag("reset_thresholds_button"),
              shape = RoundedCornerShape(12.dp)
            ) {
              Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Defaults")
            }
          }
        }
      }
    }

    item { ClinicalDisclaimerFooter() }
  }
}

@Composable
private fun ThresholdRangePairCard(
  title: String,
  referenceHint: String,
  minLabel: String,
  maxLabel: String,
  minValue: String,
  maxValue: String,
  onMinChange: (String) -> Unit,
  onMaxChange: (String) -> Unit,
  enabled: Boolean,
  minTag: String,
  maxTag: String
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(14.dp),
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(title, style = MaterialTheme.typography.titleMedium)
      Text(
        text = referenceHint,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        OutlinedTextField(
          value = minValue,
          onValueChange = onMinChange,
          label = { Text(minLabel) },
          enabled = enabled,
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .weight(1f)
            .testTag(minTag)
        )
        OutlinedTextField(
          value = maxValue,
          onValueChange = onMaxChange,
          label = { Text(maxLabel) },
          enabled = enabled,
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .weight(1f)
            .testTag(maxTag)
        )
      }
    }
  }
}
