package com.example.data.repository

import com.example.data.FirestoreSnapshotSupport.buildAuditPayload
import com.example.data.FirestoreSnapshotSupport.requireUserId
import com.example.data.FirestoreSnapshotSupport.snapshotSyncStatus
import com.example.data.FirestoreSnapshotSupport.withFirestoreLogging
import com.example.data.OperationType
import com.example.data.SyncedSnapshot
import com.example.data.VitalSubmissionResult
import com.example.data.handleFirestoreError
import com.example.ml.MlModelType
import com.example.ml.ValidatedVitals
import com.example.ml.VitalGuardMlEngine
import com.example.model.AlertStatus
import com.example.model.Patient
import com.example.model.PatientThreshold
import com.example.model.PredictionRecord
import com.example.model.VitalObservation
import com.example.model.WorkspaceRole
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.snapshots
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

interface VitalSignsDataSource {
  fun observeVitalObservations(uid: String): Flow<SyncedSnapshot<List<VitalObservation>>>
  fun observeObservationsForPatient(uid: String, patientId: String): Flow<SyncedSnapshot<List<VitalObservation>>>
  fun observePredictions(uid: String): Flow<SyncedSnapshot<List<PredictionRecord>>>
  fun observePredictionsForPatient(uid: String, patientId: String): Flow<SyncedSnapshot<List<PredictionRecord>>>
  suspend fun fetchHistoricalVitalsForPatient(uid: String, patientId: String): List<VitalObservation>
  suspend fun recordVitalsAndPredict(
    patient: Patient,
    vitals: ValidatedVitals,
    priorHistory: List<VitalObservation>,
    modelType: MlModelType,
    actorName: String,
    actorRole: WorkspaceRole,
    isSimulated: Boolean
  ): VitalSubmissionResult
}

class VitalSignsRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth
) : VitalSignsDataSource {

  override fun observeVitalObservations(uid: String): Flow<SyncedSnapshot<List<VitalObservation>>> =
    db.collection("vital_observations")
      .whereArrayContains("authorizedUids", uid)
      .snapshots(MetadataChanges.INCLUDE)
      .map { snap ->
        val items = snap.toObjects(VitalObservation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedBy { it.createdAt ?: Timestamp(0, 0) }
        SyncedSnapshot(
          data = items,
          syncStatus = snapshotSyncStatus(snap.metadata.isFromCache, snap.metadata.hasPendingWrites())
        )
      }
      .withFirestoreLogging(auth, uid, OperationType.LIST, "vital_observations")

  override fun observeObservationsForPatient(uid: String, patientId: String): Flow<SyncedSnapshot<List<VitalObservation>>> =
    db.collection("vital_observations")
      .whereArrayContains("authorizedUids", uid)
      .snapshots(MetadataChanges.INCLUDE)
      .map { snap ->
        val items = snap.toObjects(VitalObservation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .filter { it.patientId == patientId }
          .sortedBy { it.createdAt ?: Timestamp(0, 0) }
        SyncedSnapshot(
          data = items,
          syncStatus = snapshotSyncStatus(snap.metadata.isFromCache, snap.metadata.hasPendingWrites())
        )
      }
      .withFirestoreLogging(auth, uid, OperationType.LIST, "vital_observations")

  override fun observePredictions(uid: String): Flow<SyncedSnapshot<List<PredictionRecord>>> =
    db.collection("predictions")
      .whereArrayContains("authorizedUids", uid)
      .snapshots(MetadataChanges.INCLUDE)
      .map { snap ->
        val items = snap.toObjects(PredictionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        SyncedSnapshot(
          data = items,
          syncStatus = snapshotSyncStatus(snap.metadata.isFromCache, snap.metadata.hasPendingWrites())
        )
      }
      .withFirestoreLogging(auth, uid, OperationType.LIST, "predictions")

  override fun observePredictionsForPatient(uid: String, patientId: String): Flow<SyncedSnapshot<List<PredictionRecord>>> =
    db.collection("predictions")
      .whereArrayContains("authorizedUids", uid)
      .snapshots(MetadataChanges.INCLUDE)
      .map { snap ->
        val items = snap.toObjects(PredictionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .filter { it.patientId == patientId }
          .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        SyncedSnapshot(
          data = items,
          syncStatus = snapshotSyncStatus(snap.metadata.isFromCache, snap.metadata.hasPendingWrites())
        )
      }
      .withFirestoreLogging(auth, uid, OperationType.LIST, "predictions")

  override suspend fun fetchHistoricalVitalsForPatient(uid: String, patientId: String): List<VitalObservation> {
    if (uid.isBlank() || patientId.isBlank()) return emptyList()
    try {
      val obsSnap = db.collection("vital_observations")
        .whereArrayContains("authorizedUids", uid)
        .get()
        .await()
      val observations = obsSnap.toObjects(
        VitalObservation::class.java,
        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
      ).filter { it.patientId == patientId }

      return observations.sortedBy { it.createdAt ?: Timestamp(0, 0) }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.LIST, "vital_observations/$patientId")
      throw e
    }
  }

  override suspend fun recordVitalsAndPredict(
    patient: Patient,
    vitals: ValidatedVitals,
    priorHistory: List<VitalObservation>,
    modelType: MlModelType,
    actorName: String,
    actorRole: WorkspaceRole,
    isSimulated: Boolean
  ): VitalSubmissionResult {
    val uid = requireUserId(auth)
    val customThreshold = runCatching {
      val doc = db.collection("patient_thresholds").document(patient.id).get().await()
      if (doc.exists()) {
        doc.toObject(PatientThreshold::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      } else {
        null
      }
    }.getOrNull()

    val prediction = VitalGuardMlEngine.predict(
      vitals = vitals,
      priorHistory = priorHistory.sortedBy { it.createdAt ?: Timestamp(0, 0) },
      modelType = modelType,
      customThreshold = customThreshold
    )

    val obsId = "obs_${UUID.randomUUID().toString().replace("-", "").take(12)}"
    val predId = "pred_${UUID.randomUUID().toString().replace("-", "").take(12)}"
    val auditId = "audit_${UUID.randomUUID().toString().replace("-", "").take(12)}"

    val patientRef = db.collection("patients").document(patient.id)
    val obsRef = db.collection("vital_observations").document(obsId)
    val predRef = db.collection("predictions").document(predId)
    val auditRef = db.collection("audit_logs").document(auditId)

    val vitalsSummary = String.format(
      Locale.US,
      "HR %d BPM • BP %d/%d • SpO₂ %.1f%% • RR %d • %.1f°C",
      vitals.heartRate.toInt(),
      vitals.systolicBp.toInt(),
      vitals.diastolicBp.toInt(),
      vitals.spo2,
      vitals.respiratoryRate.toInt(),
      vitals.temperatureC
    )

    try {
      val (finalAlertId, wasDeduplicated) = db.runTransaction { transaction ->
        // All reads precede writes in Firestore transactions
        val patientSnap = transaction.get(patientRef)
        val authUids = (patientSnap.get("authorizedUids") as? List<*>)
          ?.filterIsInstance<String>()
          ?.ifEmpty { listOf(uid) }
          ?: listOf(uid)
        val patientName = patientSnap.getString("name") ?: patient.name
        val doctorId = patientSnap.getString("assignedDoctorId") ?: patient.assignedDoctorId
        val doctorName = patientSnap.getString("assignedDoctorName") ?: patient.assignedDoctorName
        val existingActiveAlertId = patientSnap.getString("activeAlertId").orEmpty()
        val currentEpisodeCounter = (patientSnap.getLong("alertEpisodeCounter") ?: 0L).toInt()

        val existingAlertSnap = if (existingActiveAlertId.isNotBlank()) {
          transaction.get(db.collection("alerts").document(existingActiveAlertId))
        } else {
          null
        }

        val obsPayload = mapOf(
          "ownerId" to uid,
          "authorizedUids" to authUids,
          "patientId" to patient.id,
          "heartRate" to vitals.heartRate,
          "systolicBp" to vitals.systolicBp,
          "diastolicBp" to vitals.diastolicBp,
          "spo2" to vitals.spo2,
          "respiratoryRate" to vitals.respiratoryRate,
          "temperatureC" to vitals.temperatureC,
          "patientAge" to vitals.patientAge,
          "recordedByName" to actorName.ifBlank { "Clinician" }.take(80),
          "isSimulated" to isSimulated,
          "createdAt" to FieldValue.serverTimestamp()
        )

        val predPayload = mapOf(
          "ownerId" to uid,
          "authorizedUids" to authUids,
          "patientId" to patient.id,
          "observationId" to obsId,
          "modelName" to prediction.modelName,
          "riskProbability" to prediction.riskProbability,
          "riskCategory" to prediction.riskCategory.label,
          "prototypeThreshold" to prediction.prototypeThreshold,
          "abnormalCount" to prediction.abnormalCount,
          "abnormalSignals" to prediction.abnormalSignals.take(12),
          "modelContributions" to prediction.modelContributions.take(10),
          "featureSummary" to prediction.featureSummary.take(480),
          "predictionStatus" to prediction.predictionStatus,
          "isSimulated" to isSimulated,
          "createdAt" to FieldValue.serverTimestamp()
        )

        var nextActiveAlertId = existingActiveAlertId
        var nextEpisodeCounter = currentEpisodeCounter
        var resultAlertId: String? = null
        var deduplicated = false

        if (prediction.shouldTriggerAlert) {
          val alertSignals = (prediction.abnormalSignals + prediction.modelContributions)
            .distinct()
            .take(10)
            .ifEmpty { listOf("Predicted deterioration probability exceeded prototype threshold") }

          val alertRiskLabel = if (prediction.riskCategory.label == "LOW RISK") {
            "MODERATE RISK"
          } else {
            prediction.riskCategory.label
          }

          val existingStatus = existingAlertSnap?.getString("status")
          val isActiveEpisode = existingAlertSnap != null &&
            existingAlertSnap.exists() &&
            (existingStatus == AlertStatus.NEW.label || existingStatus == AlertStatus.ACKNOWLEDGED.label)

          if (isActiveEpisode) {
            val existingCount = (existingAlertSnap!!.getLong("occurrenceCount") ?: 1L).toInt()
            val alertRef = db.collection("alerts").document(existingActiveAlertId)
            transaction.update(
              alertRef,
              mapOf(
                "latestPredictionId" to predId,
                "riskProbability" to prediction.riskProbability,
                "riskCategory" to alertRiskLabel,
                "abnormalFlags" to prediction.abnormalCount,
                "contributingSignals" to alertSignals,
                "occurrenceCount" to (existingCount + 1),
                "assignedDoctorId" to doctorId,
                "assignedDoctorName" to doctorName,
                "updatedAt" to FieldValue.serverTimestamp()
              )
            )
            resultAlertId = existingActiveAlertId
            deduplicated = true
          } else {
            nextEpisodeCounter = currentEpisodeCounter + 1
            val newAlertId = "${patient.id}_ep_${nextEpisodeCounter}"
            val alertRef = db.collection("alerts").document(newAlertId)
            transaction.set(
              alertRef,
              mapOf(
                "ownerId" to uid,
                "authorizedUids" to authUids,
                "patientId" to patient.id,
                "patientName" to patientName,
                "assignedDoctorId" to doctorId,
                "assignedDoctorName" to doctorName,
                "latestPredictionId" to predId,
                "episodeNumber" to nextEpisodeCounter,
                "riskProbability" to prediction.riskProbability,
                "riskCategory" to alertRiskLabel,
                "prototypeThreshold" to prediction.prototypeThreshold,
                "abnormalFlags" to prediction.abnormalCount,
                "contributingSignals" to alertSignals,
                "status" to AlertStatus.NEW.label,
                "occurrenceCount" to 1,
                "acknowledgedBy" to "",
                "resolutionNote" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
              )
            )
            nextActiveAlertId = newAlertId
            resultAlertId = newAlertId
            deduplicated = false
          }
        }

        transaction.set(obsRef, obsPayload)
        transaction.set(predRef, predPayload)
        transaction.update(
          patientRef,
          mapOf(
            "activeAlertId" to nextActiveAlertId,
            "alertEpisodeCounter" to nextEpisodeCounter,
            "latestRiskProbability" to prediction.riskProbability,
            "latestRiskCategory" to prediction.riskCategory.label,
            "latestVitalsSummary" to vitalsSummary.take(240),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        )

        val alertAuditTag = when {
          resultAlertId == null -> "no alert triggered"
          deduplicated -> "updated active alert $resultAlertId (deduplicated)"
          else -> "created NEW alert $resultAlertId"
        }
        transaction.set(
          auditRef,
          buildAuditPayload(
            uid = uid,
            actorName = actorName,
            actorRole = actorRole,
            action = "PREDICTION_ASSESSMENT",
            targetType = "Patient",
            targetId = patient.id,
            summary = "${prediction.modelName}: ${String.format(Locale.US, "%.2f%%", prediction.riskProbability * 100)} (${prediction.riskCategory.label}); $alertAuditTag"
          )
        )

        resultAlertId to deduplicated
      }.await()

      return VitalSubmissionResult(
        observationId = obsId,
        predictionId = predId,
        prediction = prediction,
        alertId = finalAlertId,
        alertDeduplicated = wasDeduplicated
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, "patients/${patient.id}/assessment")
      throw e
    }
  }
}
