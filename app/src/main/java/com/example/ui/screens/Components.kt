package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AlertStatus
import com.example.model.ClinicalAlert
import com.example.model.RiskCategory
import com.example.model.SyncStatus
import com.example.model.VitalObservation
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
import com.example.ui.theme.RiskModerateBg
import com.example.ui.theme.RiskModerateBgDark
import com.example.ui.theme.RiskModerateFg
import com.example.ui.theme.RiskModerateFgDark
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class VitalChartPalette(
  val heartRate: Color,
  val respiratoryRate: Color,
  val systolicBp: Color,
  val diastolicBp: Color,
  val spo2: Color,
  val temperature: Color
)

@Composable
fun vitalChartPalette(): VitalChartPalette {
  val dark = LocalIsDarkTheme.current
  return if (dark) {
    VitalChartPalette(
      heartRate = Color(0xFFF87171),
      respiratoryRate = Color(0xFF2DD4BF),
      systolicBp = Color(0xFF60A5FA),
      diastolicBp = Color(0xFFA78BFA),
      spo2 = Color(0xFF38BDF8),
      temperature = Color(0xFFFBBF24)
    )
  } else {
    VitalChartPalette(
      heartRate = Color(0xFFDC2626),
      respiratoryRate = Color(0xFF0D9488),
      systolicBp = Color(0xFF0F4C81),
      diastolicBp = Color(0xFF6366F1),
      spo2 = Color(0xFF0284C7),
      temperature = Color(0xFFD97706)
    )
  }
}

fun formatRiskPercent(probability: Double): String {
  return String.format(Locale.US, "%.2f%%", (probability * 100.0).coerceIn(0.0, 100.0))
}

fun formatTimestamp(ts: Timestamp?): String {
  val date = ts?.toDate() ?: Date()
  val fmt = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
  return fmt.format(date)
}

@Composable
fun riskColors(categoryLabel: String): Pair<Color, Color> {
  val dark = LocalIsDarkTheme.current
  return when (RiskCategory.fromString(categoryLabel)) {
    RiskCategory.HIGH -> if (dark) RiskHighFgDark to RiskHighBgDark else RiskHighFg to RiskHighBg
    RiskCategory.MODERATE -> if (dark) RiskModerateFgDark to RiskModerateBgDark else RiskModerateFg to RiskModerateBg
    RiskCategory.LOW -> if (dark) RiskLowFgDark to RiskLowBgDark else RiskLowFg to RiskLowBg
    RiskCategory.NONE -> MaterialTheme.colorScheme.onSurfaceVariant to MaterialTheme.colorScheme.surfaceVariant
  }
}

@Composable
fun SyncStatusBadge(syncStatus: SyncStatus, modifier: Modifier = Modifier) {
  val dark = LocalIsDarkTheme.current
  val (fg, bg, icon) = when (syncStatus) {
    SyncStatus.LIVE -> Triple(
      if (dark) RiskLowFgDark else RiskLowFg,
      if (dark) RiskLowBgDark else RiskLowBg,
      Icons.Filled.CloudDone
    )
    SyncStatus.SYNCING -> Triple(
      if (dark) RiskModerateFgDark else RiskModerateFg,
      if (dark) RiskModerateBgDark else RiskModerateBg,
      Icons.Filled.Sync
    )
    SyncStatus.OFFLINE -> Triple(
      MaterialTheme.colorScheme.onSurfaceVariant,
      MaterialTheme.colorScheme.surfaceVariant,
      Icons.Filled.CloudOff
    )
  }

  Surface(
    color = bg,
    shape = RoundedCornerShape(999.dp),
    modifier = modifier.testTag("sync_status_badge")
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
      Icon(
        imageVector = icon,
        contentDescription = "Backend sync status: ${syncStatus.label}",
        tint = fg,
        modifier = Modifier.size(14.dp)
      )
      Text(
        text = syncStatus.label,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
        color = fg,
        maxLines = 1
      )
    }
  }
}

@Composable
fun RiskCategoryBadge(categoryLabel: String, modifier: Modifier = Modifier) {
  val (fg, bg) = riskColors(categoryLabel)
  val icon = when (RiskCategory.fromString(categoryLabel)) {
    RiskCategory.HIGH -> Icons.Filled.Error
    RiskCategory.MODERATE -> Icons.Filled.Warning
    RiskCategory.LOW -> Icons.Filled.CheckCircle
    RiskCategory.NONE -> Icons.Filled.Info
  }

  Surface(
    color = bg,
    shape = RoundedCornerShape(999.dp),
    modifier = modifier
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      Icon(imageVector = icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
      Text(
        text = if (categoryLabel == "NONE") "NO DATA" else categoryLabel,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = fg,
        maxLines = 1
      )
    }
  }
}

@Composable
fun AlertStatusBadge(statusLabel: String, modifier: Modifier = Modifier) {
  val dark = LocalIsDarkTheme.current
  val (fg, bg) = when (AlertStatus.fromString(statusLabel)) {
    AlertStatus.NEW -> if (dark) RiskHighFgDark to RiskHighBgDark else RiskHighFg to RiskHighBg
    AlertStatus.ACKNOWLEDGED -> if (dark) RiskModerateFgDark to RiskModerateBgDark else RiskModerateFg to RiskModerateBg
    AlertStatus.RESOLVED -> if (dark) RiskLowFgDark to RiskLowBgDark else RiskLowFg to RiskLowBg
  }
  Surface(color = bg, shape = RoundedCornerShape(8.dp), modifier = modifier) {
    Text(
      text = statusLabel,
      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
      color = fg,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
    )
  }
}

@Composable
fun SimulatedDataTag(modifier: Modifier = Modifier) {
  Surface(
    color = MaterialTheme.colorScheme.secondaryContainer,
    shape = RoundedCornerShape(6.dp),
    modifier = modifier
  ) {
    Text(
      text = "SIMULATED DATA",
      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
      color = MaterialTheme.colorScheme.onSecondaryContainer,
      modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
    )
  }
}

@Composable
fun HighRiskAlertBanner(
  alert: ClinicalAlert?,
  onInspectAlert: (ClinicalAlert) -> Unit,
  onAcknowledgeAlert: (ClinicalAlert) -> Unit,
  onDismiss: () -> Unit
) {
  AnimatedVisibility(visible = alert != null) {
    if (alert != null) {
      val (fg, bg) = riskColors(RiskCategory.HIGH.label)
      Card(
        colors = CardDefaults.cardColors(containerColor = bg),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 8.dp)
          .testTag("high_risk_alert_banner")
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.weight(1f)
            ) {
              Icon(imageVector = Icons.Filled.Error, contentDescription = null, tint = fg)
              Text(
                text = "HIGH RISK ALERT • ${alert.patientName}",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
              Icon(imageVector = Icons.Filled.Close, contentDescription = "Dismiss high risk banner", tint = fg)
            }
          }
          Text(
            text = "Risk ${formatRiskPercent(alert.riskProbability)} • ${alert.abnormalFlags} abnormal signal(s) • ${alert.contributingSignals.firstOrNull().orEmpty()}",
            style = MaterialTheme.typography.bodyMedium,
            color = fg
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
              onClick = { onAcknowledgeAlert(alert) },
              colors = ButtonDefaults.buttonColors(containerColor = fg, contentColor = Color.White),
              modifier = Modifier.height(40.dp)
            ) {
              Text("Acknowledge")
            }
            OutlinedButton(
              onClick = { onInspectAlert(alert) },
              modifier = Modifier.height(40.dp)
            ) {
              Text("Open Alerts", color = fg)
            }
          }
        }
      }
    }
  }
}

@Composable
fun VitalTrendCanvasChart(
  title: String,
  unit: String,
  observations: List<VitalObservation>,
  valueExtractor: (VitalObservation) -> Double,
  secondaryExtractor: ((VitalObservation) -> Double)? = null,
  primaryLabel: String,
  secondaryLabel: String? = null,
  primaryColor: Color,
  secondaryColor: Color = Color(0xFF0D9488),
  modifier: Modifier = Modifier
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(14.dp),
    modifier = modifier.fillMaxWidth()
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
        Text(text = title, style = MaterialTheme.typography.titleMedium)
        val latest = observations.lastOrNull()
        if (latest != null) {
          val latestText = if (secondaryExtractor != null) {
            "${valueExtractor(latest).toInt()}/${secondaryExtractor(latest).toInt()} $unit"
          } else {
            "${String.format(Locale.US, "%.1f", valueExtractor(latest))} $unit"
          }
          Text(
            text = latestText,
            style = MaterialTheme.typography.labelLarge.copy(
              fontFamily = JetBrainsMonoFamily,
              fontWeight = FontWeight.Bold
            ),
            color = primaryColor
          )
        }
      }

      if (observations.isEmpty()) {
        Text(
          text = "No time-ordered measurements recorded yet.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      } else {
        val values1 = observations.map(valueExtractor)
        val values2 = secondaryExtractor?.let { ext -> observations.map(ext) } ?: emptyList()
        val combined = values1 + values2
        val rawMin = combined.minOrNull() ?: 0.0
        val rawMax = combined.maxOrNull() ?: 100.0
        val minVal = rawMin - 5.0
        val maxVal = rawMax + 5.0
        val span = (maxVal - minVal).coerceAtLeast(1.0)
        val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        val dotRadiusDp = if (observations.size > 20) 2.5.dp else 4.dp

        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(136.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .padding(10.dp)
        ) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            // Subtle horizontal grid lines
            for (step in 0..2) {
              val y = size.height * (step / 2f)
              drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.dp.toPx()
              )
            }

            fun drawSeries(series: List<Double>, color: Color) {
              if (series.isEmpty()) return
              val pts = series.mapIndexed { idx, v ->
                val x = if (series.size == 1) size.width / 2f else (idx.toFloat() / (series.size - 1)) * size.width
                val normY = ((v - minVal) / span).toFloat().coerceIn(0f, 1f)
                val y = size.height - (normY * size.height)
                Offset(x, y)
              }
              if (pts.size > 1) {
                val path = Path().apply {
                  moveTo(pts.first().x, pts.first().y)
                  pts.drop(1).forEach { lineTo(it.x, it.y) }
                }
                drawPath(
                  path = path,
                  color = color,
                  style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                )
              }
              pts.forEach { pt ->
                drawCircle(color = color, radius = dotRadiusDp.toPx(), center = pt)
              }
            }

            drawSeries(values1, primaryColor)
            if (values2.isNotEmpty()) {
              drawSeries(values2, secondaryColor)
            }
          }
        }

        if (values1.size > 1) {
          val pMin = values1.min()
          val pMax = values1.max()
          val pAvg = values1.average()
          val delta = values1.last() - values1.first()
          val deltaPrefix = if (delta >= 0) "+" else ""
          Text(
            text = "$primaryLabel range: ${String.format(Locale.US, "%.1f", pMin)}–${String.format(Locale.US, "%.1f", pMax)} • Avg ${String.format(Locale.US, "%.1f", pAvg)} • Δ $deltaPrefix${String.format(Locale.US, "%.1f", delta)} $unit",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            LegendItem(color = primaryColor, label = primaryLabel)
            if (secondaryLabel != null) {
              LegendItem(color = secondaryColor, label = secondaryLabel)
            }
          }
          Text(
            text = "${observations.size} reading(s) • ${formatTimestamp(observations.first().createdAt)} → ${formatTimestamp(observations.last().createdAt)}",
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

@Composable
private fun LegendItem(color: Color, label: String) {
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
    Box(
      modifier = Modifier
        .size(8.dp)
        .clip(CircleShape)
        .background(color)
    )
    Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

@Composable
fun EmptyClinicalState(
  title: String,
  description: String,
  actionLabel: String? = null,
  onAction: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(16.dp),
    modifier = modifier.fillMaxWidth()
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Icon(
        imageVector = Icons.Filled.Info,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(34.dp)
      )
      Text(text = title, style = MaterialTheme.typography.titleMedium)
      Text(
        text = description,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
      if (actionLabel != null && onAction != null) {
        Spacer(modifier = Modifier.height(4.dp))
        Button(onClick = onAction, modifier = Modifier.height(48.dp)) {
          Text(actionLabel)
        }
      }
    }
  }
}

@Composable
fun ClinicalDisclaimerFooter() {
  Surface(
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
    shape = RoundedCornerShape(10.dp),
    modifier = Modifier.fillMaxWidth()
  ) {
    Row(
      modifier = Modifier.padding(10.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Icon(
        imageVector = Icons.Filled.Info,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(16.dp)
      )
      Text(
        text = "Early-warning prototype using project-defined thresholds (0.50). Does not diagnose disease or replace clinical judgment.",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
  }
}
