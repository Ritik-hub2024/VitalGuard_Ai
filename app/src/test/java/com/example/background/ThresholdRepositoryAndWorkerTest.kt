package com.example.background

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.workDataOf
import com.example.base.FirestoreEmulatorTestBase
import com.example.data.repository.PatientRepository
import com.example.data.repository.ThresholdRepository
import com.example.data.repository.UserAuthRepository
import com.example.data.repository.VitalSignsRepository
import com.example.ml.MlModelType
import com.example.ml.ValidatedVitals
import com.example.model.PatientThreshold
import com.example.model.WorkspaceRole
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.robolectric.Shadows

class ThresholdRepositoryAndWorkerTest : FirestoreEmulatorTestBase() {

  private lateinit var context: Application

  @Before
  fun setUpWorkerEnv() {
    context = ApplicationProvider.getApplicationContext()
    MonitorStatusStore.clearAll(context)
    val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    notificationManager.cancelAll()
    Shadows.shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    VitalsThresholdMonitorWorker.firestoreOverride = null
    VitalsThresholdMonitorWorker.authOverride = null
    VitalsThresholdMonitorWorker.uidOverride = null
  }

  @After
  fun tearDownWorkerEnv() {
    VitalsThresholdMonitorWorker.firestoreOverride = null
    VitalsThresholdMonitorWorker.authOverride = null
    VitalsThresholdMonitorWorker.uidOverride = null
    MonitorStatusStore.clearAll(context)
  }

  @Test
  fun thresholdRepository_savesUpdatesStreamsAndWritesAuditTrail(): Unit = runBlocking {
    val uid = signInTestUser("thresh_repo_${UUID.randomUUID().toString().take(6)}@test.com")
    val userRepo = UserAuthRepository(firestore, auth)
    val patientRepo = PatientRepository(firestore, auth)
    val thresholdRepo = ThresholdRepository(firestore, auth)

    userRepo.ensureUserProfile("Dr. Limits", "limits@test.com", WorkspaceRole.DOCTOR)
    val patientId = patientRepo.createPatient(
      name = "Threshold Test Patient",
      age = 61,
      ward = "CCU-2",
      patientCode = "THR-01",
      assignedDoctor = null,
      actorName = "Dr. Limits",
      actorRole = WorkspaceRole.DOCTOR
    )
    val patient = withTimeout(FLOW_TIMEOUT_MS) {
      patientRepo.observePatients(uid).first { snap -> snap.data.any { it.id == patientId } }
    }.data.first { it.id == patientId }

    val customLimit = PatientThreshold(
      patientId = patient.id,
      patientName = patient.name,
      minHeartRate = 55.0,
      maxHeartRate = 92.0,
      minSystolicBp = 100.0,
      maxSystolicBp = 148.0,
      minDiastolicBp = 55.0,
      maxDiastolicBp = 90.0,
      minSpo2 = 95.0,
      minRespiratoryRate = 11.0,
      maxRespiratoryRate = 20.0,
      minTemperatureC = 35.8,
      maxTemperatureC = 37.8,
      alertsEnabled = true
    )

    val saveResult = withTimeout(TIMEOUT_MS) {
      thresholdRepo.savePatientThreshold(
        patient = patient,
        threshold = customLimit,
        actorName = "Dr. Limits",
        actorRole = WorkspaceRole.DOCTOR
      )
    }
    assertTrue(saveResult.isSuccess)

    val streamed = withTimeout(FLOW_TIMEOUT_MS) {
      thresholdRepo.observePatientThreshold(uid, patient.id).first { it != null }
    }
    assertNotNull(streamed)
    assertEquals(92.0, streamed!!.maxHeartRate, 0.01)
    assertEquals(95.0, streamed.minSpo2, 0.01)

    // Verify patient role is blocked from altering thresholds
    val deniedForPatient = thresholdRepo.savePatientThreshold(
      patient = patient,
      threshold = customLimit.copy(minSpo2 = 88.0),
      actorName = "Self Patient",
      actorRole = WorkspaceRole.PATIENT
    )
    assertTrue(deniedForPatient.isFailure)

    // Verify audit log contains CONFIGURE_THRESHOLDS entry
    val auditLogs = withTimeout(FLOW_TIMEOUT_MS) {
      userRepo.observeAuditLogs(uid).first { snap ->
        snap.data.any { it.action == "CONFIGURE_THRESHOLDS" && it.targetId == patient.id }
      }
    }
    assertTrue(auditLogs.data.isNotEmpty())
  }

  @Test
  fun vitalsThresholdMonitorWorker_triggersLocalNotificationOnPersonalizedBreachAndDeduplicates(): Unit = runBlocking {
    val uid = signInTestUser("worker_notify_${UUID.randomUUID().toString().take(6)}@test.com")
    val patientRepo = PatientRepository(firestore, auth)
    val vitalRepo = VitalSignsRepository(firestore, auth)
    val thresholdRepo = ThresholdRepository(firestore, auth)

    val patientId = patientRepo.createPatient(
      name = "Alert Watch Patient",
      age = 67,
      ward = "ICU-4",
      patientCode = "WRK-09",
      assignedDoctor = null,
      actorName = "Nurse Clara",
      actorRole = WorkspaceRole.NURSE
    )
    val patient = withTimeout(FLOW_TIMEOUT_MS) {
      patientRepo.observePatients(uid).first { snap -> snap.data.any { it.id == patientId } }
    }.data.first { it.id == patientId }

    // Set strict personalized threshold: maxHR = 90 BPM, minSpO2 = 96%
    val strictLimit = PatientThreshold.forPatient(patient).copy(
      maxHeartRate = 90.0,
      minSpo2 = 96.0,
      alertsEnabled = true
    )
    withTimeout(TIMEOUT_MS) {
      thresholdRepo.savePatientThreshold(
        patient = patient,
        threshold = strictLimit,
        actorName = "Nurse Clara",
        actorRole = WorkspaceRole.NURSE
      )
    }.getOrThrow()

    // Record vitals that pass default adult bounds (HR 96, SpO2 94.5) yet breach personalized limits
    withTimeout(TIMEOUT_MS) {
      vitalRepo.recordVitalsAndPredict(
        patient = patient,
        vitals = ValidatedVitals(
          heartRate = 96.0,
          systolicBp = 118.0,
          diastolicBp = 76.0,
          spo2 = 94.5,
          respiratoryRate = 18.0,
          temperatureC = 37.0,
          patientAge = 67
        ),
        priorHistory = emptyList(),
        modelType = MlModelType.RANDOM_FOREST,
        actorName = "Nurse Clara",
        actorRole = WorkspaceRole.NURSE,
        isSimulated = true
      )
    }

    VitalsThresholdMonitorWorker.firestoreOverride = firestore
    VitalsThresholdMonitorWorker.authOverride = auth
    VitalsThresholdMonitorWorker.uidOverride = uid

    val worker = TestListenableWorkerBuilder<VitalsThresholdMonitorWorker>(context)
      .setInputData(workDataOf(VitalsThresholdMonitorWorker.KEY_FORCE_NOTIFY to false))
      .build()
    val result = worker.doWork()
    assertEquals(ListenableWorker.Result.success(), result)

    val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val shadowManager = Shadows.shadowOf(notificationManager)
    assertEquals(1, shadowManager.allNotifications.size)

    val posted = shadowManager.allNotifications.first()
    val notifTitle = posted.extras.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString().orEmpty()
    assertTrue(notifTitle.contains("Alert Watch Patient"))

    val recordedStatus = MonitorStatusStore.read(context)
    assertEquals(MonitorStatus.STATUS_ALERT_TRIGGERED, recordedStatus.lastStatus)
    assertEquals(1, recordedStatus.breachesDetectedCount)
    assertEquals(1, recordedStatus.notificationsPostedCount)

    // Second pass with forceNotify = false must deduplicate the same unchanged breach
    val secondWorker = TestListenableWorkerBuilder<VitalsThresholdMonitorWorker>(context)
      .setInputData(workDataOf(VitalsThresholdMonitorWorker.KEY_FORCE_NOTIFY to false))
      .build()
    assertEquals(ListenableWorker.Result.success(), secondWorker.doWork())
    assertEquals(1, shadowManager.allNotifications.size)
    assertEquals(0, MonitorStatusStore.read(context).notificationsPostedCount)
  }

  private companion object {
    const val TIMEOUT_MS = 10_000L
    const val FLOW_TIMEOUT_MS = 10_000L
  }
}
