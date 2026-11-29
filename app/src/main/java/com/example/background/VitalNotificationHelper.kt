package com.example.background

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.ml.BreachSeverity
import com.example.ml.ThresholdEvaluationResult
import com.example.model.Patient

object VitalNotificationHelper {
  const val CHANNEL_ID = "vitalguard_threshold_alerts"
  const val CHANNEL_NAME = "Vital Threshold Alerts"
  const val EXTRA_ALERT_PATIENT_ID = "extra_alert_patient_id"

  fun ensureNotificationChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        ?: return
      val existing = manager.getNotificationChannel(CHANNEL_ID)
      if (existing == null) {
        val channel = NotificationChannel(
          CHANNEL_ID,
          CHANNEL_NAME,
          NotificationManager.IMPORTANCE_HIGH
        ).apply {
          description = "High-priority alerts triggered when patient vitals breach personalized thresholds."
          enableVibration(true)
        }
        manager.createNotificationChannel(channel)
      }
    }
  }

  fun hasNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS
      ) == PackageManager.PERMISSION_GRANTED
    } else {
      true
    }
  }

  /**
   * Builds and posts a local push notification when a patient's vitals breach personalized limits.
   * Returns true when a notification was dispatched to [NotificationManagerCompat], or false if
   * blocked by missing runtime permission / disabled notifications.
   */
  @SuppressLint("MissingPermission")
  fun postThresholdBreachNotification(
    context: Context,
    patient: Patient,
    evaluation: ThresholdEvaluationResult
  ): Boolean {
    if (!evaluation.hasBreach) return false
    ensureNotificationChannel(context)

    if (!hasNotificationPermission(context)) {
      return false
    }

    val manager = NotificationManagerCompat.from(context)
    val intent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
      putExtra(EXTRA_ALERT_PATIENT_ID, patient.id)
    }

    val notificationId = ((patient.id.hashCode() and 0x7FFFFFFF) % 900_000) + 10_000
    val pendingIntent = PendingIntent.getActivity(
      context,
      notificationId,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val titlePrefix = if (evaluation.severity == BreachSeverity.CRITICAL) {
      "CRITICAL Vital Threshold"
    } else {
      "Vital Threshold Breach"
    }
    val title = "$titlePrefix • ${patient.name}"
    val body = evaluation.breaches.take(3).joinToString(" • ") {
      "${it.parameterName} ${it.measuredDisplay} (${it.limitDisplay})"
    }

    val priority = if (evaluation.severity == BreachSeverity.CRITICAL) {
      NotificationCompat.PRIORITY_MAX
    } else {
      NotificationCompat.PRIORITY_HIGH
    }

    val notification = NotificationCompat.Builder(context, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_stat_vitalguard)
      .setContentTitle(title)
      .setContentText(body)
      .setStyle(
        NotificationCompat.BigTextStyle()
          .bigText("${patient.ward} • ${evaluation.summaryText}")
      )
      .setPriority(priority)
      .setCategory(NotificationCompat.CATEGORY_ALARM)
      .setAutoCancel(true)
      .setContentIntent(pendingIntent)
      .setGroup("vitalguard_thresholds")
      .build()

    manager.notify(notificationId, notification)
    return true
  }
}
