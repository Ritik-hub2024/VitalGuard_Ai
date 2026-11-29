package com.example.background

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object BackgroundMonitorScheduler {
  const val UNIQUE_PERIODIC_WORK = "vitalguard_periodic_threshold_monitor"
  const val UNIQUE_IMMEDIATE_WORK = "vitalguard_immediate_threshold_monitor"

  fun schedulePeriodicMonitoring(context: Context) {
    VitalNotificationHelper.ensureNotificationChannel(context)
    val constraints = Constraints.Builder()
      .setRequiredNetworkType(NetworkType.CONNECTED)
      .build()

    val request = PeriodicWorkRequestBuilder<VitalsThresholdMonitorWorker>(
      15L,
      TimeUnit.MINUTES
    )
      .setConstraints(constraints)
      .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30L, TimeUnit.SECONDS)
      .build()

    WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
      UNIQUE_PERIODIC_WORK,
      ExistingPeriodicWorkPolicy.KEEP,
      request
    )
  }

  fun triggerImmediateCheck(context: Context, forceNotify: Boolean = false) {
    VitalNotificationHelper.ensureNotificationChannel(context)
    val input = Data.Builder()
      .putBoolean(VitalsThresholdMonitorWorker.KEY_FORCE_NOTIFY, forceNotify)
      .build()

    val request = OneTimeWorkRequestBuilder<VitalsThresholdMonitorWorker>()
      .setInputData(input)
      .build()

    WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
      UNIQUE_IMMEDIATE_WORK,
      ExistingWorkPolicy.REPLACE,
      request
    )
  }

  fun cancelMonitoring(context: Context) {
    val wm = WorkManager.getInstance(context.applicationContext)
    wm.cancelUniqueWork(UNIQUE_PERIODIC_WORK)
    wm.cancelUniqueWork(UNIQUE_IMMEDIATE_WORK)
    MonitorStatusStore.clearAll(context)
  }
}
