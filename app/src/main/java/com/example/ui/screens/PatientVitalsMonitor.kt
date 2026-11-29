package com.example.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.SyncedSnapshot
import com.example.data.repository.VitalRepository
import com.example.model.HistoricalTrendRange
import com.example.model.Patient
import com.example.model.SyncStatus
import com.example.model.VitalObservation
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.viewmodel.PatientListViewModel
import java.util.Locale
import kotlinx.coroutines.flow.catch

/**
 * Standalone Composable screen powered by [PatientListViewModel] that fetches and displays
 * a real-time list of patients from Firestore, allowing users to select a patient to
 * inspect their live [PatientVitalsMonitor] telemetry.
 */
@Composable
fun PatientListScreen(
  viewModel: PatientListViewModel,
  vitalRepository: VitalRepository,
  currentUserId: String,
  onPatientSelected: (Patient) -> Unit,
  onRecordVitals: (Patient) -> Unit,
  onOpenManage: () -> Unit,
  modifier: Modifier = Modifier
) {
  val listState by viewModel.uiState.collectAsStateWithLifecycle()

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .testTag("patient_list_screen"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Real-Time Patient Roster", style = MaterialTheme.typography.titleLarge)
          Text(
            text = "Live Firestore directory — select a patient to stream physiological telemetry.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        SyncStatusBadge(syncStatus = listState.syncStatus)
      }
    }

    item {
      OutlinedTextField(
        value = listState.searchQuery,
        onValueChange = viewModel::onSearchQueryChange,
        placeholder = { Text("Search name, code, ward, or doctor") },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
          if (listState.searchQuery.isNotEmpty()) {
            IconButton(
              onClick = { viewModel.onSearchQueryChange("") },
              modifier = Modifier.size(48.dp)
            ) {
              Icon(Icons.Filled.Close, contentDescription = "Clear search")
            }
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("patient_list_search_input")
      )
    }

    item {
      val filters = listOf(
        "ALL" to "All (${listState.patients.size})",
        "HIGH" to "High Risk",
        "MODERATE" to "Moderate",
        "LOW" to "Low",
        "ASSIGNED" to "Assigned"
      )
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(filters) { (key, label) ->
          FilterChip(
            selected = listState.riskFilter == key,
            onClick = { viewModel.onRiskFilterChange(key) },
            label = { Text(label) }
          )
        }
      }
    }

    if (listState.isLoading) {
      item {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
          contentAlignment = Alignment.Center
        ) {
          CircularProgressIndicator()
        }
      }
    } else if (listState.filteredPatients.isEmpty()) {
      item {
        EmptyClinicalState(
          title = "No Patients Found",
          description = "Register or seed patients in Manage to begin real-time physiological monitoring.",
          actionLabel = "Open Manage",
          onAction = onOpenManage
        )
      }
    } else {
      items(listState.filteredPatients, key = { it.id }) { patient ->
        PatientSummaryCard(
          patient = patient,
          isSelected = listState.selectedPatientId == patient.id,
          hasActiveAlert = listState.activeAlerts.any { it.patientId == patient.id },
          onClick = {
            viewModel.selectPatient(patient.id)
            onPatientSelected(patient)
          },
          onRecordVitals = {
            viewModel.selectPatient(patient.id)
            onRecordVitals(patient)
          }
        )
      }
    }

    val selected = listState.selectedPatient
    if (selected != null) {
      item {
        Spacer(modifier = Modifier.height(4.dp))
        PatientVitalsMonitor(
          patient = selected,
          userId = currentUserId,
          vitalRepository = vitalRepository,
          selectedRange = listState.selectedRange,
          onSelectRange = viewModel::selectRange
        )
      }
    }
  }
}

private enum class MonitorChannel(val label: String, val unit: String) {
  HR_SPO2("HR & SpO₂", "BPM / %"),
  BP("Blood Pressure", "mmHg"),
  RR_TEMP("Resp & Temp", "rpm / °C")
}

/**
 * Connects directly to Firestore via [VitalRepository.observeObservationsForPatient] and renders
 * real-time physiological time-series telemetry for [patient] using Jetpack Compose Canvas drawing.
 */
@Composable
fun PatientVitalsMonitor(
  patient: Patient,
  userId: String,
  vitalRepository: VitalRepository,
  selectedRange: HistoricalTrendRange = HistoricalTrendRange.ALL_TIME,
  onSelectRange: ((HistoricalTrendRange) -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  val observationsSnapshot by remember(userId, patient.id, vitalRepository) {
    vitalRepository.observeObservationsForPatient(userId, patient.id)
      .catch { emit(SyncedSnapshot(emptyList(), SyncStatus.OFFLINE)) }
  }.collectAsStateWithLifecycle(initialValue = SyncedSnapshot(emptyList(), SyncStatus.SYNCING))

  val livePatient by remember(userId, patient.id, vitalRepository) {
    vitalRepository.observePatient(userId, patient.id)
      .catch { emit(null) }
  }.collectAsStateWithLifecycle(initialValue = null)

  val activePatient = livePatient ?: patient
  val filteredObservations = remember(observationsSnapshot.data, selectedRange) {
    selectedRange.filterObservations(observationsSnapshot.data)
  }

  PatientVitalsMonitorContent(
    patient = activePatient,
    observations = filteredObservations,
    totalObservationCount = observationsSnapshot.data.size,
    syncStatus = observationsSnapshot.syncStatus,
    selectedRange = selectedRange,
    onSelectRange = onSelectRange,
    modifier = modifier
  )
}

@Composable
fun PatientVitalsMonitorContent(
  patient: Patient,
  observations: List<VitalObservation>,
  totalObservationCount: Int,
  syncStatus: SyncStatus,
  selectedRange: HistoricalTrendRange = HistoricalTrendRange.ALL_TIME,
  onSelectRange: ((HistoricalTrendRange) -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  var activeChannel by remember { mutableStateOf(MonitorChannel.HR_SPO2) }
  val palette = vitalChartPalette()
  val ordered = remember(observations) {
    observations.sortedBy { it.createdAt?.toDate()?.time ?: 0L }
  }
  val latest = ordered.lastOrNull()

  val infiniteTransition = rememberInfiniteTransition(label = "liveTelemetryPulse")
  val pulseAlpha by infiniteTransition.animateFloat(
    initialValue = 0.35f,
    targetValue = 1.0f,
    animationSpec = infiniteRepeatable(animation = tween(900), repeatMode = RepeatMode.Reverse),
    label = "pulseAlpha"
  )

  val (primaryLabel, secondaryLabel, primaryColor, secondaryColor) = when (activeChannel) {
    MonitorChannel.HR_SPO2 -> Quad(
      "Heart Rate (BPM)",
      "SpO₂ (%)",
      palette.heartRate,
      palette.spo2
    )
    MonitorChannel.BP -> Quad(
      "Systolic (mmHg)",
      "Diastolic (mmHg)",
      palette.systolicBp,
      palette.diastolicBp
    )
    MonitorChannel.RR_TEMP -> Quad(
      "Resp Rate (/min)",
      "Temp (°C)",
      palette.respiratoryRate,
      palette.temperature
    )
  }

  val primaryValues = remember(ordered, activeChannel) {
    ordered.map { obs ->
      when (activeChannel) {
        MonitorChannel.HR_SPO2 -> obs.heartRate
        MonitorChannel.BP -> obs.systolicBp
        MonitorChannel.RR_TEMP -> obs.respiratoryRate
      }
    }
  }
  val secondaryValues = remember(ordered, activeChannel) {
    ordered.map { obs ->
      when (activeChannel) {
        MonitorChannel.HR_SPO2 -> obs.spo2
        MonitorChannel.BP -> obs.diastolicBp
        MonitorChannel.RR_TEMP -> obs.temperatureC
      }
    }
  }

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(18.dp),
    modifier = modifier
      .fillMaxWidth()
      .testTag("patient_vitals_monitor")
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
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
          Box(
            modifier = Modifier
              .size(10.dp)
              .alpha(if (syncStatus == SyncStatus.LIVE) pulseAlpha else 0.7f)
              .clip(CircleShape)
              .background(if (syncStatus == SyncStatus.LIVE) palette.respiratoryRate else MaterialTheme.colorScheme.primary)
          )
          Icon(
            imageVector = Icons.Filled.MonitorHeart,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
          )
          Column {
            Text(
              text = "Live Vitals Monitor • ${patient.name}",
              style = MaterialTheme.typography.titleMedium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Text(
              text = "${ordered.size} of $totalObservationCount Firestore point(s) • ${selectedRange.displayTitle}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
        SyncStatusBadge(syncStatus = syncStatus)
      }

      if (syncStatus == SyncStatus.SYNCING && ordered.isEmpty()) {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
      }

      if (latest != null) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          MonitorReadoutPill(
            label = "HR",
            value = "${latest.heartRate.toInt()} bpm",
            accent = palette.heartRate,
            modifier = Modifier.weight(1f)
          )
          MonitorReadoutPill(
            label = "BP",
            value = "${latest.systolicBp.toInt()}/${latest.diastolicBp.toInt()}",
            accent = palette.systolicBp,
            modifier = Modifier.weight(1f)
          )
          MonitorReadoutPill(
            label = "SpO₂",
            value = String.format(Locale.US, "%.1f%%", latest.spo2),
            accent = palette.spo2,
            modifier = Modifier.weight(1f)
          )
          MonitorReadoutPill(
            label = "Temp",
            value = String.format(Locale.US, "%.1f°C", latest.temperatureC),
            accent = palette.temperature,
            modifier = Modifier.weight(1f)
          )
        }
      }

      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(MonitorChannel.entries) { channel ->
          FilterChip(
            selected = activeChannel == channel,
            onClick = { activeChannel = channel },
            label = { Text(channel.label) },
            modifier = Modifier.testTag("monitor_channel_${channel.name.lowercase()}")
          )
        }
      }

      if (onSelectRange != null) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(HistoricalTrendRange.entries) { range ->
            FilterChip(
              selected = selectedRange == range,
              onClick = { onSelectRange(range) },
              label = { Text(range.shortLabel) }
            )
          }
        }
      }

      if (ordered.isEmpty()) {
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Text(
            text = "Awaiting real-time physiological readings in Firestore for ${patient.name}. Record vitals to begin live waveform plotting.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(14.dp)
          )
        }
      } else {
        val combined = primaryValues + secondaryValues
        val minVal = (combined.minOrNull() ?: 0.0) - 5.0
        val maxVal = (combined.maxOrNull() ?: 100.0) + 5.0
        val span = (maxVal - minVal).coerceAtLeast(1.0)
        val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        val dotRadiusDp = if (ordered.size > 20) 2.5.dp else 4.dp

        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(172.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .padding(horizontal = 12.dp, vertical = 14.dp)
            .testTag("patient_vitals_monitor_canvas")
        ) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            for (step in 0..3) {
              val y = size.height * (step / 3f)
              drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.dp.toPx(),
                pathEffect = dashEffect
              )
            }

            fun plotSeries(values: List<Double>, color: Color, fillArea: Boolean) {
              if (values.isEmpty()) return
              val pts = values.mapIndexed { idx, value ->
                val x = if (values.size == 1) size.width / 2f else (idx.toFloat() / (values.size - 1)) * size.width
                val normY = ((value - minVal) / span).toFloat().coerceIn(0f, 1f)
                val y = size.height - (normY * size.height)
                Offset(x, y)
              }

              if (pts.size > 1) {
                val linePath = Path().apply {
                  moveTo(pts.first().x, pts.first().y)
                  pts.drop(1).forEach { pt -> lineTo(pt.x, pt.y) }
                }
                if (fillArea) {
                  val fillPath = Path().apply {
                    addPath(linePath)
                    lineTo(pts.last().x, size.height)
                    lineTo(pts.first().x, size.height)
                    close()
                  }
                  drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                      colors = listOf(color.copy(alpha = 0.24f), Color.Transparent)
                    )
                  )
                }
                drawPath(
                  path = linePath,
                  color = color,
                  style = Stroke(
                    width = 2.75.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                  )
                )
              }

              pts.forEach { pt ->
                drawCircle(color = color, radius = dotRadiusDp.toPx(), center = pt)
              }
            }

            plotSeries(secondaryValues, secondaryColor, fillArea = false)
            plotSeries(primaryValues, primaryColor, fillArea = true)
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            MonitorLegendDot(color = primaryColor, label = primaryLabel)
            MonitorLegendDot(color = secondaryColor, label = secondaryLabel)
          }
          Text(
            text = "${formatTimestamp(ordered.first().createdAt)} → ${formatTimestamp(ordered.last().createdAt)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }
    }
  }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
private fun MonitorReadoutPill(
  label: String,
  value: String,
  accent: Color,
  modifier: Modifier = Modifier
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
    shape = RoundedCornerShape(10.dp),
    modifier = modifier
  ) {
    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
      Text(
        text = value,
        style = MaterialTheme.typography.labelLarge.copy(
          fontFamily = JetBrainsMonoFamily,
          fontWeight = FontWeight.Bold
        ),
        color = accent,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
private fun MonitorLegendDot(color: Color, label: String) {
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
    Box(
      modifier = Modifier
        .size(8.dp)
        .clip(CircleShape)
        .background(color)
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant
    )
  }
}
