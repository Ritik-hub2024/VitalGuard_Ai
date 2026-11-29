package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.VitalSubmissionResult
import com.example.data.repository.VitalRepository
import com.example.ml.MlModelType
import com.example.ml.RawVitalInput
import com.example.model.Patient
import com.example.model.WorkspaceRole
import com.example.ui.VitalGuardUiState
import com.example.ui.theme.JetBrainsMonoFamily

private data class SimulatedVitalPreset(
  val label: String,
  val hr: String,
  val sbp: String,
  val dbp: String,
  val spo2: String,
  val rr: String,
  val temp: String
)

private val PRESETS = listOf(
  SimulatedVitalPreset("Normal", "76", "120", "78", "98", "15", "36.8"),
  SimulatedVitalPreset("Tachycardia", "118", "108", "68", "95", "20", "37.4"),
  SimulatedVitalPreset("Low SpO₂", "106", "104", "66", "89", "25", "37.6"),
  SimulatedVitalPreset("Multi-Vital Deterioration", "128", "88", "56", "88", "28", "38.8")
)

@Composable
fun VitalEntryScreen(
  uiState: VitalGuardUiState,
  vitalRepository: VitalRepository,
  onSelectPatient: (String) -> Unit,
  onSelectModel: (MlModelType) -> Unit,
  onClearFieldError: (String) -> Unit,
  onSubmit: (Patient, RawVitalInput, MlModelType, Boolean, String) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier
) {
  BackHandler(onBack = onBack)

  val selectedPatient = uiState.selectedPatient
  var usePersonalVitalsEntry by remember(uiState.activeRole, uiState.patients.isEmpty()) {
    mutableStateOf(uiState.activeRole == WorkspaceRole.PATIENT || uiState.patients.isEmpty())
  }
  var heartRate by remember(selectedPatient?.id) { mutableStateOf("") }
  var systolicBp by remember(selectedPatient?.id) { mutableStateOf("") }
  var diastolicBp by remember(selectedPatient?.id) { mutableStateOf("") }
  var spo2 by remember(selectedPatient?.id) { mutableStateOf("") }
  var respiratoryRate by remember(selectedPatient?.id) { mutableStateOf("") }
  var temperatureC by remember(selectedPatient?.id) { mutableStateOf("") }
  var ageText by remember(selectedPatient?.id) { mutableStateOf(selectedPatient?.age?.toString() ?: "") }
  var isSimulated by remember { mutableStateOf(false) }
  var isPatientSelfEntry by remember(uiState.activeRole) {
    mutableStateOf(uiState.activeRole == WorkspaceRole.PATIENT)
  }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    item {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Column {
          Text("Record Vital Signs & AI Risk", style = MaterialTheme.typography.titleLarge)
          Text(
            text = "Validates physiological ranges, writes to Firestore, and runs ML risk scoring.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }
    }

    item {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
          selected = usePersonalVitalsEntry,
          onClick = { usePersonalVitalsEntry = true },
          label = { Text("Quick Entry ('vitals')") },
          modifier = Modifier.testTag("mode_quick_vitals_entry")
        )
        if (uiState.patients.isNotEmpty()) {
          FilterChip(
            selected = !usePersonalVitalsEntry,
            onClick = { usePersonalVitalsEntry = false },
            label = { Text("Ward Assessment") },
            modifier = Modifier.testTag("mode_ward_assessment")
          )
        }
      }
    }

    if (usePersonalVitalsEntry) {
      if (uiState.patients.isNotEmpty()) {
        item {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(uiState.patients, key = { it.id }) { pt ->
              FilterChip(
                selected = pt.id == selectedPatient?.id,
                onClick = { onSelectPatient(pt.id) },
                label = { Text("${pt.patientCode}: ${pt.name}") }
              )
            }
          }
        }
      }

      item {
        VitalSignEntry(
          vitalRepository = vitalRepository,
          linkedPatient = selectedPatient,
          recordedByName = uiState.userProfile?.displayName ?: "",
          actorRole = uiState.activeRole,
          modelType = uiState.selectedModel
        )
      }
      return@LazyColumn
    }

    if (uiState.patients.isEmpty()) {
      item {
        EmptyClinicalState(
          title = "No Patient Selected",
          description = "Create a patient or load synthetic demo patients first before recording ward vitals."
        )
      }
      return@LazyColumn
    }

    item {
      Text("1. Select Patient", style = MaterialTheme.typography.titleMedium)
      Spacer(modifier = Modifier.height(6.dp))
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(uiState.patients, key = { it.id }) { pt ->
          FilterChip(
            selected = pt.id == selectedPatient?.id,
            onClick = { onSelectPatient(pt.id) },
            label = { Text("${pt.patientCode}: ${pt.name}") }
          )
        }
      }
    }

    item {
      Text("2. Entry Mode & ML Model", style = MaterialTheme.typography.titleMedium)
      Spacer(modifier = Modifier.height(6.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
          selected = isPatientSelfEntry,
          onClick = { isPatientSelfEntry = true },
          label = { Text("Patient (Self)") }
        )
        FilterChip(
          selected = !isPatientSelfEntry,
          onClick = { isPatientSelfEntry = false },
          label = { Text("Nurse-Assisted") }
        )
      }
      Spacer(modifier = Modifier.height(8.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MlModelType.entries.forEach { model ->
          FilterChip(
            selected = uiState.selectedModel == model,
            onClick = { onSelectModel(model) },
            label = { Text(model.displayName) }
          )
        }
      }
    }

    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Icon(Icons.Filled.Science, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
            Text("Demonstration Presets (Simulated Data)", style = MaterialTheme.typography.labelLarge)
          }
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(PRESETS) { preset ->
              OutlinedButton(
                onClick = {
                  heartRate = preset.hr
                  systolicBp = preset.sbp
                  diastolicBp = preset.dbp
                  spo2 = preset.spo2
                  respiratoryRate = preset.rr
                  temperatureC = preset.temp
                  isSimulated = true
                  listOf("heartRate", "systolicBp", "diastolicBp", "spo2", "respiratoryRate", "temperatureC", "age")
                    .forEach(onClearFieldError)
                },
                modifier = Modifier.height(40.dp)
              ) {
                Text(preset.label)
              }
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "Mark observation as Simulated Data",
              style = MaterialTheme.typography.bodyMedium
            )
            Switch(
              checked = isSimulated,
              onCheckedChange = { isSimulated = it }
            )
          }
        }
      }
    }

    item {
      Text("3. Physiological Measurements", style = MaterialTheme.typography.titleMedium)
    }

    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        VitalNumberField(
          label = "Heart Rate (BPM)",
          value = heartRate,
          onValueChange = { heartRate = it; onClearFieldError("heartRate") },
          error = uiState.fieldErrors["heartRate"],
          placeholder = "60–100",
          testTag = "input_heart_rate",
          modifier = Modifier.weight(1f)
        )
        VitalNumberField(
          label = "SpO₂ (%)",
          value = spo2,
          onValueChange = { spo2 = it; onClearFieldError("spo2") },
          error = uiState.fieldErrors["spo2"],
          placeholder = "95–100",
          testTag = "input_spo2",
          modifier = Modifier.weight(1f)
        )
      }
    }

    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        VitalNumberField(
          label = "Systolic BP (mmHg)",
          value = systolicBp,
          onValueChange = { systolicBp = it; onClearFieldError("systolicBp") },
          error = uiState.fieldErrors["systolicBp"],
          placeholder = "95–140",
          testTag = "input_systolic_bp",
          modifier = Modifier.weight(1f)
        )
        VitalNumberField(
          label = "Diastolic BP (mmHg)",
          value = diastolicBp,
          onValueChange = { diastolicBp = it; onClearFieldError("diastolicBp") },
          error = uiState.fieldErrors["diastolicBp"],
          placeholder = "60–90",
          testTag = "input_diastolic_bp",
          modifier = Modifier.weight(1f)
        )
      }
    }

    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        VitalNumberField(
          label = "Respiratory Rate (/min)",
          value = respiratoryRate,
          onValueChange = { respiratoryRate = it; onClearFieldError("respiratoryRate") },
          error = uiState.fieldErrors["respiratoryRate"],
          placeholder = "12–20",
          testTag = "input_respiratory_rate",
          modifier = Modifier.weight(1f)
        )
        VitalNumberField(
          label = "Temp (°C)",
          value = temperatureC,
          onValueChange = { temperatureC = it; onClearFieldError("temperatureC") },
          error = uiState.fieldErrors["temperatureC"],
          placeholder = "36.1–37.5",
          testTag = "input_temperature",
          modifier = Modifier.weight(1f)
        )
      }
    }

    item {
      VitalNumberField(
        label = "Patient Age (years)",
        value = ageText,
        onValueChange = { ageText = it; onClearFieldError("age") },
        error = uiState.fieldErrors["age"],
        placeholder = "e.g. 64",
        testTag = "input_age",
        modifier = Modifier.fillMaxWidth()
      )
    }

    item {
      Button(
        onClick = {
          if (selectedPatient != null) {
            val recordedByLabel = if (isPatientSelfEntry) {
              "Patient (${selectedPatient.name} - Self)"
            } else {
              val staffName = uiState.userProfile?.displayName?.takeIf { it.isNotBlank() } ?: "Authorized Nurse"
              "Nurse-Assisted ($staffName)"
            }
            onSubmit(
              selectedPatient,
              RawVitalInput(
                heartRate = heartRate,
                systolicBp = systolicBp,
                diastolicBp = diastolicBp,
                spo2 = spo2,
                respiratoryRate = respiratoryRate,
                temperatureC = temperatureC,
                age = ageText
              ),
              uiState.selectedModel,
              isSimulated,
              recordedByLabel
            )
          }
        },
        enabled = !uiState.isSubmitting && selectedPatient != null,
        modifier = Modifier
          .fillMaxWidth()
          .height(52.dp)
          .testTag("submit_vitals_button"),
        shape = RoundedCornerShape(14.dp)
      ) {
        if (uiState.isSubmitting) {
          CircularProgressIndicator(
            modifier = Modifier.size(22.dp),
            color = MaterialTheme.colorScheme.onPrimary,
            strokeWidth = 2.dp
          )
        } else {
          Icon(Icons.Filled.Analytics, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Submit & Run AI Assessment")
        }
      }
    }
  }
}

@Composable
private fun VitalNumberField(
  label: String,
  value: String,
  onValueChange: (String) -> Unit,
  error: String?,
  placeholder: String,
  testTag: String,
  modifier: Modifier = Modifier
) {
  OutlinedTextField(
    value = value,
    onValueChange = onValueChange,
    label = { Text(label) },
    placeholder = { Text(placeholder) },
    isError = error != null,
    supportingText = error?.let { msg -> { Text(msg) } },
    singleLine = true,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    shape = RoundedCornerShape(12.dp),
    modifier = modifier.testTag(testTag)
  )
}

@Composable
fun PredictionResultScreen(
  result: VitalSubmissionResult,
  patient: Patient?,
  onViewPatient: () -> Unit,
  onViewAlerts: () -> Unit,
  onRecordAnother: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier
) {
  BackHandler(onBack = onBack)
  val pred = result.prediction
  val (fg, bg) = riskColors(pred.riskCategory.label)

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    item {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Column {
          Text("AI Risk Assessment Result", style = MaterialTheme.typography.titleLarge)
          Text(
            text = patient?.name ?: "Patient Assessment",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }
    }

    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = bg),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(
          modifier = Modifier.padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = pred.modelName,
              style = MaterialTheme.typography.labelLarge,
              color = fg
            )
            RiskCategoryBadge(pred.riskCategory.label)
          }
          Text(
            text = formatRiskPercent(pred.riskProbability),
            style = MaterialTheme.typography.headlineMedium.copy(
              fontFamily = JetBrainsMonoFamily,
              fontWeight = FontWeight.Bold
            ),
            color = fg
          )
          Text(
            text = "Prototype alert threshold: ${String.format("%.4f", pred.prototypeThreshold)} (project-defined prototype threshold) • Status: ${pred.predictionStatus}",
            style = MaterialTheme.typography.bodyMedium,
            color = fg
          )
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
          modifier = Modifier.padding(14.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(
            imageVector = if (result.alertId != null) Icons.Filled.NotificationsActive else Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = if (result.alertId != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
          )
          Column {
            val statusTitle = when {
              result.alertId == null -> "No Alert Triggered"
              result.alertDeduplicated -> "Active Episode Alert Updated (Deduplicated)"
              else -> "New Clinical Alert Created"
            }
            val statusDesc = when {
              result.alertId == null -> "Risk probability is below the prototype alert threshold."
              result.alertDeduplicated -> "Reused existing active alert (${result.alertId}) to prevent duplicate NEW alerts."
              else -> "Alert ${result.alertId} is now live on the Doctor dashboard."
            }
            Text(statusTitle, style = MaterialTheme.typography.titleMedium)
            Text(statusDesc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Text("Observed Physiological Signals (Rule-Based)", style = MaterialTheme.typography.titleMedium)
          if (pred.abnormalSignals.isEmpty()) {
            Text(
              "All 6 physiological measurements fall within configured reference ranges.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          } else {
            pred.abnormalSignals.forEach { signal ->
              Text("• $signal", style = MaterialTheme.typography.bodyMedium)
            }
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
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Text("Model Feature Contributions (${pred.modelName})", style = MaterialTheme.typography.titleMedium)
          pred.modelContributions.forEach { contrib ->
            Text("• $contrib", style = MaterialTheme.typography.bodyMedium)
          }
          Text(
            text = "Engineered Features: ${pred.featureSummary}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }
    }

    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
          onClick = onViewAlerts,
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
        ) {
          Text("Open Alerts")
        }
        OutlinedButton(
          onClick = onViewPatient,
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
        ) {
          Text("Patient Trends")
        }
      }
    }

    item {
      OutlinedButton(
        onClick = onRecordAnother,
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
      ) {
        Text("Record Another Observation")
      }
    }
  }
}
