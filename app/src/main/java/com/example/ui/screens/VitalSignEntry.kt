package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.repository.VitalRepository
import com.example.ml.MlModelType
import com.example.ml.ValidationResult
import com.example.ml.VitalPreprocessor
import com.example.model.Patient
import com.example.model.VitalRecord
import com.example.model.WorkspaceRole
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Validated vital-sign capture Composable with fields for Heart Rate, Blood Pressure
 * (Systolic/Diastolic), SpO₂, Respiratory Rate, and Temperature that submits directly
 * to the Firestore `'vitals'` collection via [VitalRepository].
 */
@Composable
fun VitalSignEntry(
  vitalRepository: VitalRepository,
  linkedPatient: Patient? = null,
  priorVitals: List<VitalRecord> = emptyList(),
  recordedByName: String = "",
  actorRole: WorkspaceRole = WorkspaceRole.PATIENT,
  modelType: MlModelType = MlModelType.RANDOM_FOREST,
  onSubmitted: (VitalRecord) -> Unit = {},
  modifier: Modifier = Modifier
) {
  val scope = rememberCoroutineScope()

  var heartRate by remember { mutableStateOf("") }
  var bloodPressure by remember { mutableStateOf("") }
  var spo2 by remember { mutableStateOf("") }
  var respiratoryRate by remember { mutableStateOf("") }
  var temperature by remember { mutableStateOf("") }

  var fieldErrors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
  var formError by remember { mutableStateOf<String?>(null) }
  var isSubmitting by remember { mutableStateOf(false) }
  var lastSubmittedRecord by remember { mutableStateOf<VitalRecord?>(null) }

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(16.dp),
    modifier = modifier
      .fillMaxWidth()
      .testTag("vital_sign_entry_card")
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Icon(
          imageVector = Icons.Filled.MonitorHeart,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary
        )
        Column {
          Text(
            text = "Record Vital Signs",
            style = MaterialTheme.typography.titleMedium
          )
          Text(
            text = if (linkedPatient != null) {
              "Writes to Firestore 'vitals' & updates ${linkedPatient.name}"
            } else {
              "Validated physiological entry saved live to Firestore 'vitals'"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
          onClick = {
            heartRate = "74"
            bloodPressure = "118/76"
            spo2 = "98.0"
            respiratoryRate = "15"
            temperature = "36.8"
            fieldErrors = emptyMap()
            formError = null
          },
          modifier = Modifier.height(38.dp)
        ) {
          Text("Normal Sample")
        }
        OutlinedButton(
          onClick = {
            heartRate = "124"
            bloodPressure = "90/58"
            spo2 = "89.0"
            respiratoryRate = "27"
            temperature = "38.7"
            fieldErrors = emptyMap()
            formError = null
          },
          modifier = Modifier.height(38.dp)
        ) {
          Text("High-Risk Sample")
        }
      }

      OutlinedTextField(
        value = heartRate,
        onValueChange = {
          heartRate = it
          fieldErrors = fieldErrors - "heartRate"
          formError = null
        },
        label = { Text("Heart Rate (BPM)") },
        placeholder = { Text("e.g. 78 (range 20–250)") },
        isError = fieldErrors.containsKey("heartRate"),
        supportingText = fieldErrors["heartRate"]?.let { msg -> { Text(msg) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("vital_entry_heart_rate")
      )

      OutlinedTextField(
        value = bloodPressure,
        onValueChange = {
          bloodPressure = it
          fieldErrors = fieldErrors - "bloodPressure"
          formError = null
        },
        label = { Text("Blood Pressure (mmHg)") },
        placeholder = { Text("Systolic/Diastolic, e.g. 120/80") },
        isError = fieldErrors.containsKey("bloodPressure"),
        supportingText = fieldErrors["bloodPressure"]?.let { msg -> { Text(msg) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("vital_entry_blood_pressure")
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        OutlinedTextField(
          value = spo2,
          onValueChange = {
            spo2 = it
            fieldErrors = fieldErrors - "spo2"
            formError = null
          },
          label = { Text("SpO₂ (%)") },
          placeholder = { Text("95–100") },
          isError = fieldErrors.containsKey("spo2"),
          supportingText = fieldErrors["spo2"]?.let { msg -> { Text(msg) } },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .weight(1f)
            .testTag("vital_entry_spo2")
        )

        OutlinedTextField(
          value = respiratoryRate,
          onValueChange = {
            respiratoryRate = it
            fieldErrors = fieldErrors - "respiratoryRate"
            formError = null
          },
          label = { Text("Respiratory Rate") },
          placeholder = { Text("12–20 /min") },
          isError = fieldErrors.containsKey("respiratoryRate"),
          supportingText = fieldErrors["respiratoryRate"]?.let { msg -> { Text(msg) } },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .weight(1f)
            .testTag("vital_entry_respiratory_rate")
        )
      }

      OutlinedTextField(
        value = temperature,
        onValueChange = {
          temperature = it
          fieldErrors = fieldErrors - "temperatureC"
          formError = null
        },
        label = { Text("Temperature (°C)") },
        placeholder = { Text("e.g. 36.8 (range 30.0–43.0)") },
        isError = fieldErrors.containsKey("temperatureC"),
        supportingText = fieldErrors["temperatureC"]?.let { msg -> { Text(msg) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("vital_entry_temperature")
      )

      if (formError != null) {
        Surface(
          color = MaterialTheme.colorScheme.errorContainer,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Text(
            text = formError!!,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(10.dp)
          )
        }
      }

      if (lastSubmittedRecord != null) {
        val saved = lastSubmittedRecord!!
        val (fg, bg) = riskColors(saved.riskCategory)
        Surface(
          color = bg,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("vital_entry_success_banner")
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = fg)
            Column {
              Text(
                text = "Saved to 'vitals' • ${saved.riskCategory} (${String.format(Locale.US, "%.1f%%", saved.riskProbability * 100)})",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = fg
              )
              Text(
                text = "HR ${saved.heartRate.toInt()} • BP ${saved.bloodPressure} • SpO₂ ${String.format(Locale.US, "%.1f", saved.spo2)}% • RR ${saved.respiratoryRate.toInt()} • ${String.format(Locale.US, "%.1f", saved.temperatureC)}°C",
                style = MaterialTheme.typography.bodySmall,
                color = fg
              )
            }
          }
        }
      }

      Button(
        onClick = {
          if (isSubmitting) return@Button
          val validation = VitalPreprocessor.validateVitalSignEntry(
            heartRate = heartRate,
            bloodPressure = bloodPressure,
            spo2 = spo2,
            respiratoryRate = respiratoryRate,
            temperatureC = temperature,
            defaultAge = linkedPatient?.age ?: 45
          )
          when (validation) {
            is ValidationResult.Invalid -> {
              fieldErrors = validation.fieldErrors
              formError = validation.summary
            }
            is ValidationResult.Valid -> {
              fieldErrors = emptyMap()
              formError = null
              isSubmitting = true
              scope.launch {
                try {
                  val record = vitalRepository.submitVitalSignToVitalsCollection(
                    vitals = validation.vitals,
                    priorVitals = priorVitals,
                    linkedPatient = linkedPatient,
                    modelType = modelType,
                    recordedByName = recordedByName,
                    actorRole = actorRole
                  )
                  isSubmitting = false
                  lastSubmittedRecord = record
                  onSubmitted(record)
                } catch (e: CancellationException) {
                  throw e
                } catch (e: Exception) {
                  isSubmitting = false
                  formError = e.localizedMessage ?: "Failed to save vital signs to Firestore."
                }
              }
            }
          }
        },
        enabled = !isSubmitting,
        modifier = Modifier
          .fillMaxWidth()
          .height(52.dp)
          .testTag("vital_entry_submit_button"),
        shape = RoundedCornerShape(14.dp)
      ) {
        if (isSubmitting) {
          CircularProgressIndicator(
            modifier = Modifier.size(22.dp),
            color = MaterialTheme.colorScheme.onPrimary,
            strokeWidth = 2.dp
          )
        } else {
          Icon(Icons.Filled.CloudUpload, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "Submit Vital Signs",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
          )
        }
      }
    }
  }
}
