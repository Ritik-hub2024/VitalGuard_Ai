package com.example.background

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.R
import com.example.ml.ThresholdEvaluationResult
import com.example.ml.VitalThresholdEvaluator
import com.example.model.Patient
import com.example.model.PatientThreshold
import com.example.model.VitalObservation
import com.example.model.VitalRecord
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

data class MonitorPassSummary(
  val scannedPatients: Int,
  val breachesDetected: Int,
  val notificationsPosted: Int,
  val evaluations: List<ThresholdEvaluationResult>
)

/**
 * WorkManager [CoroutineWorker] that periodically scans authorized patients' latest
 * physiological readings against their personalized Firestore [PatientThreshold]
 * limits and triggers high-priority local push notifications via [VitalNotificationHelper].
 */
class VitalsThresholdMonitorWorker(
  appContext: Context,
  workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

  override suspend fun doWork(): Result {
    val auth = authOverride ?: Firebase.auth
    val uid = uidOverride ?: auth.currentUser?.uid
    if (uid.isNullOrBlank()) {
      MonitorStatusStore.recordResult(
        context = applicationContext,
        scannedPatients = 0,
        breachesDetected = 0,
        notificationsPosted = 0,
        status = MonitorStatus.STATUS_UNAUTHENTICATED,
        summary = "Background monitor waiting for clinician sign-in."
      )
      return Result.success()
    }

    val db = firestoreOverride ?: FirebaseFirestore.getInstance(
      applicationContext.getString(R.string.firestore_database_id)
    )
    val forceNotify = inputData.getBoolean(KEY_FORCE_NOTIFY, false)

    return try {
      val pass = executeMonitorPass(
        context = applicationContext,
        db = db,
        uid = uid,
        forceNotify = forceNotify
      )
      val status = if (pass.breachesDetected > 0) {
        MonitorStatus.STATUS_ALERT_TRIGGERED
      } else {
        MonitorStatus.STATUS_MONITORED_OK
      }
      val summary = when {
        pass.scannedPatients == 0 -> "No assigned patients found in workspace yet."
        pass.breachesDetected == 0 ->
          "Scanned ${pass.scannedPatients} patient(s) — all readings within personalized thresholds."
        else ->
          "Scanned ${pass.scannedPatients} patient(s): ${pass.breachesDetected} threshold breach(es), ${pass.notificationsPosted} notification(s) dispatched."
      }
      MonitorStatusStore.recordResult(
        context = applicationContext,
        scannedPatients = pass.scannedPatients,
        breachesDetected = pass.breachesDetected,
        notificationsPosted = pass.notificationsPosted,
        status = status,
        summary = summary
      )
      Result.success()
    } catch (e: CancellationException) {
      throw e
    } catch (e: FirebaseFirestoreException) {
      Log.w(TAG, "Firestore error during threshold monitor pass: ${e.code}", e)
      val transient = e.code in setOf(
        FirebaseFirestoreException.Code.UNAVAILABLE,
        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED,
        FirebaseFirestoreException.Code.ABORTED,
        FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED
      )
      if (transient) {
        MonitorStatusStore.recordResult(
          context = applicationContext,
          scannedPatients = 0,
          breachesDetected = 0,
          notificationsPosted = 0,
          status = MonitorStatus.STATUS_RETRY_PENDING,
          summary = "Transient network error (${e.code.name}); WorkManager retry scheduled."
        )
        Result.retry()
      } else {
        Result.failure()
      }
    } catch (e: Exception) {
      Log.e(TAG, "Unexpected error during threshold monitor pass", e)
      Result.failure()
    }
  }

  companion object {
    private const val TAG = "VitalsMonitorWorker"
    const val KEY_FORCE_NOTIFY = "force_notify"

    // Optional test injection hooks used solely by local JVM Robolectric / WorkManager tests
    @Volatile
    var firestoreOverride: FirebaseFirestore? = null

    @Volatile
    var authOverride: FirebaseAuth? = null

    @Volatile
    var uidOverride: String? = null

    suspend fun executeMonitorPass(
      context: Context,
      db: FirebaseFirestore,
      uid: String,
      forceNotify: Boolean = false
    ): MonitorPassSummary {
      val patientsSnap = db.collection("patients")
        .whereArrayContains("authorizedUids", uid)
        .get()
        .await()
      val patients = patientsSnap.toObjects(
        Patient::class.java,
        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
      )

      val thresholdsSnap = db.collection("patient_thresholds")
        .whereArrayContains("authorizedUids", uid)
        .get()
        .await()
      val thresholdsByPatient = thresholdsSnap.toObjects(
        PatientThreshold::class.java,
        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
      ).associateBy { it.patientId.ifBlank { it.id } }

      val obsSnap = db.collection("vital_observations")
        .whereArrayContains("authorizedUids", uid)
        .get()
        .await()
      val latestObsByPatient = obsSnap.toObjects(
        VitalObservation::class.java,
        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
      ).groupBy { it.patientId }
        .mapValues { (_, list) ->
          list.maxByOrNull { it.createdAt ?: Timestamp(0, 0) }
        }

      // Also inspect user-scoped vitals collection for PatientDashboard self-entries
      val vitalsSnap = db.collection("vitals")
        .whereEqualTo("userId", uid)
        .get()
        .await()
      val latestVitalRecordByPatient = vitalsSnap.toObjects(
        VitalRecord::class.java,
        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
      ).filter { it.patientId.isNotBlank() }
        .groupBy { it.patientId }
        .mapValues { (_, list) ->
          list.maxByOrNull { it.createdAt ?: Timestamp(0, 0) }
        }

      val evaluationResults = mutableListOf<ThresholdEvaluationResult>()
      var breachesDetected = 0
      var notificationsPosted = 0

      for (patient in patients) {
        val threshold = thresholdsByPatient[patient.id] ?: PatientThreshold.forPatient(patient)
        val latestObs = latestObsByPatient[patient.id]
        val latestRec = latestVitalRecordByPatient[patient.id]

        val evalResult = when {
          latestObs != null && (latestRec == null ||
            (latestObs.createdAt?.seconds ?: 0L) >= (latestRec.createdAt?.seconds ?: 0L)) -> {
            VitalThresholdEvaluator.evaluate(latestObs, threshold)
          }
          latestRec != null -> {
            VitalThresholdEvaluator.evaluate(latestRec, threshold)
          }
          else -> null
        } ?: continue

        evaluationResults += evalResult

        if (evalResult.hasBreach) {
          breachesDetected += 1
          val shouldPost = forceNotify ||
            MonitorStatusStore.shouldNotifyFingerprint(context, evalResult.fingerprint)
          if (shouldPost) {
            val posted = VitalNotificationHelper.postThresholdBreachNotification(
              context = context,
              patient = patient,
              evaluation = evalResult
            )
            if (posted) {
              notificationsPosted += 1
              MonitorStatusStore.markFingerprintNotified(context, evalResult.fingerprint)
            }
          }
        }
      }

      return MonitorPassSummary(
        scannedPatients = patients.size,
        breachesDetected = breachesDetected,
        notificationsPosted = notificationsPosted,
        evaluations = evaluationResults
      )
    }
  }
}
