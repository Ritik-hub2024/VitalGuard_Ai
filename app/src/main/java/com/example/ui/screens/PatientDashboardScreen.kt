package com.example.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.SyncedSnapshot
import com.example.data.repository.VitalRepository
import com.example.model.AlertStatus
import com.example.model.Patient
import com.example.model.RiskCategory
import com.example.model.SyncStatus
import com.example.model.VitalObservation
import com.example.model.VitalRecord
import com.example.model.VitalStatusIndicator
import com.example.ui.VitalGuardUiState
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.RiskLowFg
import com.example.ui.theme.RiskLowFgDark
import com.example.ui.theme.RiskModerateFg
import com.example.ui.theme.RiskModerateFgDark
import java.util.Locale
import kotlinx.coroutines.flow.catch

/**
 * Real-time patient portal displaying live physiological measurements and a
 * visual health status indicator for the currently signed-in user fetched
 * directly from [VitalRepository.observeUserVitals].
 */
@Composable
fun PatientDashboard(
  userId: String,
  userDisplayName: String,
  vitalRepository: VitalRepository,
  uiState: VitalGuardUiState,
  onSelectPatient: (String) -> Unit,
  onOpenFullHistory: (Patient) -> Unit,
  onRecordVitals: (Patient?) -> Unit,
  onOpenAlerts: () -> Unit,
  onOpenManage: () -> Unit,
  onSeedDemo: () -> Unit,
  modifier: Modifier = Modifier
) {
  val userVitalsSnapshot by remember(userId, vitalRepository) {
    vitalRepository.observeUserVitals(userId)
      .catch { emit(SyncedSnapshot(emptyList(), SyncStatus.OFFLINE)) }
  }.collectAsStateWithLifecycle(initialValue = SyncedSnapshot(emptyList(), SyncStatus.SYNCING))

  val userVitals = userVitalsSnapshot.data
  val vitalsSyncStatus = userVitalsSnapshot.syncStatus
  val patient = uiState.selectedPatient

  val patientObservations = remember(uiState.observations, patient?.id) {
    if (patient == null) emptyList()
    else uiState.observations.filter { it.patientId == patient.id }
  }
  val latestUserVital = userVitals.firstOrNull()
  val latestPatientObs = patientObservations.lastOrNull()
  val latestPrediction = remember(uiState.predictions, patient?.id) {
    if (patient == null) null
    else uiState.predictions.firstOrNull { it.patientId == patient.id }
  }
  val patientAlerts = remember(uiState.alerts, patient?.id) {
    if (patient == null) emptyList()
    else uiState.alerts.filter { it.patientId == patient.id }
  }
  val latestAlert = patientAlerts.firstOrNull()

  val activeStatusLabel = latestUserVital?.riskCategory
    ?: latestPrediction?.riskCategory
    ?: patient?.latestRiskCategory
    ?: RiskCategory.NONE.label
  val activeProbability = latestUserVital?.riskProbability
    ?: latestPrediction?.riskProbability
    ?: patient?.latestRiskProbability
    ?: 0.0
  val activeIndicator = when {
    latestUserVital != null -> VitalStatusIndicator.fromString(latestUserVital.statusIndicator)
    activeStatusLabel != RiskCategory.NONE.label -> VitalStatusIndicator.fromRiskCategory(
      RiskCategory.fromString(activeStatusLabel)
    )
    else -> null
  }

  val chartObservations = remember(userVitals, patientObservations) {
    if (userVitals.isNotEmpty()) {
      userVitals.asReversed().map { rec ->
        VitalObservation(
          id = rec.id,
          patientId = rec.patientId,
          heartRate = rec.heartRate,
          systolicBp = rec.systolicBp,
          diastolicBp = rec.diastolicBp,
          spo2 = rec.spo2,
          respiratoryRate = rec.respiratoryRate,
          temperatureC = rec.temperatureC,
          recordedByName = rec.recordedByName,
          createdAt = rec.createdAt
        )
      }
    } else {
      patientObservations
    }
  }

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .testTag("patient_dashboard"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    item {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Surface(
          color = MaterialTheme.colorScheme.secondaryContainer,
          shape = RoundedCornerShape(8.dp)
        ) {
          Text(
            text = "MY HEALTH PORTAL • LIVE VITALS",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
          )
        }
        Text(
          text = "Welcome, ${patient?.name ?: userDisplayName}",
          style = MaterialTheme.typography.headlineMedium
        )
        Text(
          text = "Live physiological measurements and real-time early-warning status synced with Firestore.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    }

    item {
      VisualStatusIndicatorCard(
        indicator = activeIndicator,
        riskCategoryLabel = activeStatusLabel,
        riskProbability = activeProbability,
        syncStatus = vitalsSyncStatus,
        lastUpdated = latestUserVital?.createdAt ?: latestPatientObs?.createdAt,
        abnormalSignals = latestUserVital?.abnormalSignals ?: latestPrediction?.abnormalSignals.orEmpty()
      )
    }

    if (uiState.patients.size > 1) {
      item {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(uiState.patients, key = { it.id }) { pt ->
            FilterChip(
              selected = pt.id == patient?.id,
              onClick = { onSelectPatient(pt.id) },
              label = { Text(pt.name) }
            )
          }
        }
      }
    }

    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
          onClick = { onRecordVitals(patient) },
          modifier = Modifier
            .weight(1f)
            .height(50.dp)
            .testTag("patient_record_vitals_button"),
          shape = RoundedCornerShape(12.dp)
        ) {
          Icon(Icons.Filled.MonitorHeart, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.size(6.dp))
          Text("Record Vitals")
        }
        if (patient != null) {
          OutlinedButton(
            onClick = { onOpenFullHistory(patient) },
            modifier = Modifier
              .weight(1f)
              .height(50.dp),
            shape = RoundedCornerShape(12.dp)
          ) {
            Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.size(6.dp))
            Text("Full History")
          }
        }
      }
    }

    // Real-time vitals snapshot card
    item {
      val hr = latestUserVital?.heartRate ?: latestPatientObs?.heartRate
      val bpText = latestUserVital?.bloodPressure?.takeIf { it.isNotBlank() }
        ?: latestPatientObs?.let { "${it.systolicBp.toInt()}/${it.diastolicBp.toInt()}" }
      val spo2 = latestUserVital?.spo2 ?: latestPatientObs?.spo2
      val rr = latestUserVital?.respiratoryRate ?: latestPatientObs?.respiratoryRate
      val temp = latestUserVital?.temperatureC ?: latestPatientObs?.temperatureC
      val sbpCheck = latestUserVital?.systolicBp ?: latestPatientObs?.systolicBp

      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("patient_latest_vitals_card")
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Filled.Favorite, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Text("Real-Time Vital Signs", style = MaterialTheme.typography.titleMedium)
            }
            if (latestUserVital != null || latestPatientObs != null) {
              Text(
                text = formatTimestamp(latestUserVital?.createdAt ?: latestPatientObs?.createdAt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }

          if (hr == null || bpText == null || spo2 == null || rr == null || temp == null) {
            Text(
              text = "No vital signs recorded for your account yet. Tap Record Vitals above to log Heart Rate, Blood Pressure, SpO₂, Respiratory Rate, and Temperature.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              VitalTile("Heart Rate", "${hr.toInt()} BPM", hr in 50.0..100.0, Modifier.weight(1f))
              VitalTile("Blood Pressure", "$bpText mmHg", (sbpCheck ?: 120.0) in 95.0..145.0, Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              VitalTile("Oxygen (SpO₂)", String.format(Locale.US, "%.1f%%", spo2), spo2 >= 94.0, Modifier.weight(1f))
              VitalTile(
                "Resp & Temp",
                String.format(Locale.US, "%d/m • %.1f°C", rr.toInt(), temp),
                temp in 36.0..37.8 && rr in 11.0..21.0,
                Modifier.weight(1f)
              )
            }
          }
        }
      }
    }

    if (patient == null && userVitals.isEmpty()) {
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Filled.Science, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
              Text("Optional Clinical Demo Roster", style = MaterialTheme.typography.titleMedium)
            }
            Text(
              text = "You can record your own vitals immediately above, or load synthetic demonstration patients for multi-patient trends.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Button(
                onClick = onSeedDemo,
                enabled = !uiState.isSubmitting,
                modifier = Modifier
                  .height(48.dp)
                  .testTag("load_demo_workspace_button")
              ) {
                Text("Load Sample Data")
              }
              OutlinedButton(onClick = onOpenManage, modifier = Modifier.height(48.dp)) {
                Text("Manage Roster")
              }
            }
          }
        }
      }
    }

    if (patient != null) {
      item {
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
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                  imageVector = if (latestAlert != null && latestAlert.status != AlertStatus.RESOLVED.label) {
                    Icons.Filled.NotificationsActive
                  } else {
                    Icons.Filled.MedicalServices
                  },
                  contentDescription = null,
                  tint = if (latestAlert != null && latestAlert.status != AlertStatus.RESOLVED.label) {
                    MaterialTheme.colorScheme.error
                  } else {
                    MaterialTheme.colorScheme.primary
                  }
                )
                Text("Care Team & Health Alerts", style = MaterialTheme.typography.titleMedium)
              }
              if (latestAlert != null) {
                AlertStatusBadge(latestAlert.status)
              }
            }
            val doctorText = patient.assignedDoctorName.ifBlank { "your care team" }
            val summary = when (latestAlert?.status) {
              AlertStatus.NEW.label -> "Yes — $doctorText has been notified about your ${latestAlert.riskCategory} reading."
              AlertStatus.ACKNOWLEDGED.label -> "Reviewed — ${latestAlert.acknowledgedBy.ifBlank { doctorText }} acknowledged your alert."
              AlertStatus.RESOLVED.label -> "Resolved — ${latestAlert.resolutionNote.ifBlank { "Vitals stabilized." }}"
              else -> "No active alert. Your care team ($doctorText) receives live Firestore updates."
            }
            Text(text = summary, style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = onOpenAlerts, modifier = Modifier.height(42.dp)) {
              Text("View Health Alerts (${patientAlerts.size})")
            }
          }
        }
      }
    }

    if (chartObservations.isNotEmpty()) {
      item {
        val chartColors = vitalChartPalette()
        VitalTrendCanvasChart(
          title = "My Heart Rate & SpO₂ Over Time",
          unit = "BPM / %",
          observations = chartObservations,
          valueExtractor = { it.heartRate },
          secondaryExtractor = { it.spo2 },
          primaryLabel = "Heart Rate",
          secondaryLabel = "SpO₂ (%)",
          primaryColor = chartColors.heartRate,
          secondaryColor = chartColors.spo2
        )
      }
    }

    if (userVitals.isNotEmpty()) {
      item {
        Text("Recent Submissions (${userVitals.size})", style = MaterialTheme.typography.titleMedium)
      }
      items(userVitals.take(5), key = { it.id }) { rec ->
        UserVitalHistoryCard(rec)
      }
    }

    item { ClinicalDisclaimerFooter() }
  }
}

@Composable
private fun VisualStatusIndicatorCard(
  indicator: VitalStatusIndicator?,
  riskCategoryLabel: String,
  riskProbability: Double,
  syncStatus: SyncStatus,
  lastUpdated: com.google.firebase.Timestamp?,
  abnormalSignals: List<String>
) {
  val (fg, bg) = riskColors(riskCategoryLabel)
  val infiniteTransition = rememberInfiniteTransition(label = "statusPulse")
  val pulseAlpha by infiniteTransition.animateFloat(
    initialValue = 0.35f,
    targetValue = 1.0f,
    animationSpec = infiniteRepeatable(animation = tween(900), repeatMode = RepeatMode.Reverse),
    label = "pulseAlpha"
  )

  Card(
    colors = CardDefaults.cardColors(containerColor = bg),
    shape = RoundedCornerShape(18.dp),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("patient_visual_status_indicator")
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Box(
            modifier = Modifier
              .size(12.dp)
              .alpha(if (indicator != null) pulseAlpha else 0.7f)
              .clip(CircleShape)
              .background(fg)
          )
          Text(
            text = indicator?.displayTitle ?: "Awaiting First Reading",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = fg
          )
        }
        SyncStatusBadge(syncStatus = syncStatus)
      }

      if (indicator != null) {
        Text(
          text = "Prototype Risk: $riskCategoryLabel (${formatRiskPercent(riskProbability)})" +
            if (lastUpdated != null) " • Updated ${formatTimestamp(lastUpdated)}" else "",
          style = MaterialTheme.typography.bodyMedium,
          color = fg
        )
        if (abnormalSignals.isNotEmpty()) {
          Text(
            text = abnormalSignals.take(2).joinToString(" • "),
            style = MaterialTheme.typography.bodySmall,
            color = fg
          )
        }
      } else {
        Text(
          text = "Record your vital signs to activate live status monitoring.",
          style = MaterialTheme.typography.bodyMedium,
          color = fg
        )
      }
    }
  }
}

@Composable
private fun UserVitalHistoryCard(rec: VitalRecord) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(12.dp),
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(formatTimestamp(rec.createdAt), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        RiskCategoryBadge(rec.riskCategory)
      }
      Text(
        text = String.format(
          Locale.US,
          "HR %d BPM • BP %s • SpO₂ %.1f%% • RR %d • %.1f°C",
          rec.heartRate.toInt(),
          rec.bloodPressure,
          rec.spo2,
          rec.respiratoryRate.toInt(),
          rec.temperatureC
        ),
        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily)
      )
      Text(
        text = "Status: ${rec.statusIndicator} • Recorded by ${rec.recordedByName}",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
  }
}

@Composable
private fun VitalTile(
  label: String,
  value: String,
  isNormal: Boolean,
  modifier: Modifier = Modifier
) {
  val dark = LocalIsDarkTheme.current
  val indicatorTint = if (isNormal) {
    if (dark) RiskLowFgDark else RiskLowFg
  } else {
    if (dark) RiskModerateFgDark else RiskModerateFg
  }

  Surface(
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    shape = RoundedCornerShape(12.dp),
    modifier = modifier
  ) {
    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Icon(
          imageVector = Icons.Filled.CheckCircle,
          contentDescription = null,
          tint = indicatorTint,
          modifier = Modifier.size(14.dp)
        )
      }
      Text(
        text = value,
        style = MaterialTheme.typography.titleMedium.copy(
          fontFamily = JetBrainsMonoFamily,
          fontWeight = FontWeight.Bold
        )
      )
      Text(
        text = if (isNormal) "Typical range" else "Outside typical range",
        style = MaterialTheme.typography.labelSmall,
        color = indicatorTint
      )
    }
  }
}
