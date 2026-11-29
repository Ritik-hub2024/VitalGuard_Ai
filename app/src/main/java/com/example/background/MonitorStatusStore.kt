package com.example.background

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MonitorStatus(
  val lastRunEpochMs: Long = 0L,
  val scannedPatientsCount: Int = 0,
  val breachesDetectedCount: Int = 0,
  val notificationsPostedCount: Int = 0,
  val lastStatus: String = STATUS_IDLE,
  val lastSummary: String = "Periodic background monitor active (15 min interval)."
) {
  companion object {
    const val STATUS_IDLE = "IDLE"
    const val STATUS_MONITORED_OK = "MONITORED_OK"
    const val STATUS_ALERT_TRIGGERED = "ALERT_TRIGGERED"
    const val STATUS_RETRY_PENDING = "RETRY_PENDING"
    const val STATUS_UNAUTHENTICATED = "UNAUTHENTICATED"
  }
}

/**
 * SharedPreferences-backed status and deduplication store shared between
 * [VitalsThresholdMonitorWorker] and Jetpack Compose UI surfaces.
 */
object MonitorStatusStore {
  private const val PREFS_NAME = "vitalguard_monitor_status"
  private const val KEY_LAST_RUN_MS = "last_run_epoch_ms"
  private const val KEY_SCANNED_COUNT = "scanned_patients_count"
  private const val KEY_BREACHES_COUNT = "breaches_detected_count"
  private const val KEY_POSTED_COUNT = "notifications_posted_count"
  private const val KEY_LAST_STATUS = "last_status"
  private const val KEY_LAST_SUMMARY = "last_summary"
  private const val KEY_FINGERPRINTS = "notified_fingerprints"

  private val statusFlow = MutableStateFlow(MonitorStatus())

  fun observe(context: Context): StateFlow<MonitorStatus> {
    val current = read(context)
    if (statusFlow.value != current) {
      statusFlow.value = current
    }
    return statusFlow.asStateFlow()
  }

  fun read(context: Context): MonitorStatus {
    val prefs = prefs(context)
    return MonitorStatus(
      lastRunEpochMs = prefs.getLong(KEY_LAST_RUN_MS, 0L),
      scannedPatientsCount = prefs.getInt(KEY_SCANNED_COUNT, 0),
      breachesDetectedCount = prefs.getInt(KEY_BREACHES_COUNT, 0),
      notificationsPostedCount = prefs.getInt(KEY_POSTED_COUNT, 0),
      lastStatus = prefs.getString(KEY_LAST_STATUS, MonitorStatus.STATUS_IDLE)
        ?: MonitorStatus.STATUS_IDLE,
      lastSummary = prefs.getString(
        KEY_LAST_SUMMARY,
        "Periodic background monitor active (15 min interval)."
      ) ?: "Periodic background monitor active (15 min interval)."
    )
  }

  fun recordResult(
    context: Context,
    scannedPatients: Int,
    breachesDetected: Int,
    notificationsPosted: Int,
    status: String,
    summary: String
  ): MonitorStatus {
    val now = System.currentTimeMillis()
    prefs(context).edit()
      .putLong(KEY_LAST_RUN_MS, now)
      .putInt(KEY_SCANNED_COUNT, scannedPatients)
      .putInt(KEY_BREACHES_COUNT, breachesDetected)
      .putInt(KEY_POSTED_COUNT, notificationsPosted)
      .putString(KEY_LAST_STATUS, status)
      .putString(KEY_LAST_SUMMARY, summary)
      .commit()

    val updated = MonitorStatus(
      lastRunEpochMs = now,
      scannedPatientsCount = scannedPatients,
      breachesDetectedCount = breachesDetected,
      notificationsPostedCount = notificationsPosted,
      lastStatus = status,
      lastSummary = summary
    )
    statusFlow.value = updated
    return updated
  }

  fun shouldNotifyFingerprint(context: Context, fingerprint: String): Boolean {
    if (fingerprint.isBlank()) return false
    val notified = prefs(context).getStringSet(KEY_FINGERPRINTS, emptySet()).orEmpty()
    return fingerprint !in notified
  }

  fun markFingerprintNotified(context: Context, fingerprint: String) {
    if (fingerprint.isBlank()) return
    val existing = prefs(context).getStringSet(KEY_FINGERPRINTS, emptySet()).orEmpty().toMutableList()
    if (fingerprint in existing) return
    existing.add(0, fingerprint)
    val capped = existing.take(40).toSet()
    prefs(context).edit().putStringSet(KEY_FINGERPRINTS, capped).commit()
  }

  fun clearAll(context: Context) {
    prefs(context).edit().clear().commit()
    statusFlow.value = MonitorStatus()
  }

  private fun prefs(context: Context): SharedPreferences =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
