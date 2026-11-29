package com.example.data.repository

import com.example.data.FirestoreSnapshotSupport.buildAuditPayload
import com.example.data.FirestoreSnapshotSupport.requireUserId
import com.example.data.FirestoreSnapshotSupport.snapshotSyncStatus
import com.example.data.FirestoreSnapshotSupport.withFirestoreLogging
import com.example.data.OperationType
import com.example.data.SyncedSnapshot
import com.example.data.handleFirestoreError
import com.example.model.Patient
import com.example.model.PatientThreshold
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

interface ThresholdDataSource {
  fun observeThresholds(uid: String): Flow<SyncedSnapshot<Map<String, PatientThreshold>>>
  fun observePatientThreshold(uid: String, patientId: String): Flow<PatientThreshold?>
  suspend fun fetchThresholdsMap(uid: String): Map<String, PatientThreshold>
  suspend fun savePatientThreshold(
    patient: Patient,
    threshold: PatientThreshold,
    actorName: String,
    actorRole: WorkspaceRole
  ): Result<PatientThreshold>

  suspend fun resetPatientThresholdToDefault(
    patient: Patient,
    actorName: String,
    actorRole: WorkspaceRole
  ): Result<PatientThreshold>
}

class ThresholdRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth
) : ThresholdDataSource {

  override fun observeThresholds(uid: String): Flow<SyncedSnapshot<Map<String, PatientThreshold>>> =
    db.collection("patient_thresholds")
      .whereArrayContains("authorizedUids", uid)
      .snapshots(MetadataChanges.INCLUDE)
      .map { snap ->
        val items = snap.toObjects(
          PatientThreshold::class.java,
          DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        ).associateBy { it.patientId.ifBlank { it.id } }
        SyncedSnapshot(
          data = items,
          syncStatus = snapshotSyncStatus(snap.metadata.isFromCache, snap.metadata.hasPendingWrites())
        )
      }
      .withFirestoreLogging(auth, uid, OperationType.LIST, "patient_thresholds")

  override fun observePatientThreshold(uid: String, patientId: String): Flow<PatientThreshold?> =
    observeThresholds(uid).map { snap -> snap.data[patientId] }

  override suspend fun fetchThresholdsMap(uid: String): Map<String, PatientThreshold> {
    if (uid.isBlank()) return emptyMap()
    return try {
      val snap = db.collection("patient_thresholds")
        .whereArrayContains("authorizedUids", uid)
        .get()
        .await()
      snap.toObjects(
        PatientThreshold::class.java,
        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
      ).associateBy { it.patientId.ifBlank { it.id } }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.LIST, "patient_thresholds")
      throw e
    }
  }

  override suspend fun savePatientThreshold(
    patient: Patient,
    threshold: PatientThreshold,
    actorName: String,
    actorRole: WorkspaceRole
  ): Result<PatientThreshold> {
    if (actorRole == WorkspaceRole.PATIENT) {
      return Result.failure(
        IllegalStateException("Only clinicians (Doctor or Nurse) can modify alert thresholds.")
      )
    }
    val validationError = threshold.validateBounds()
    if (validationError != null) {
      return Result.failure(IllegalArgumentException(validationError))
    }

    val uid = try {
      requireUserId(auth)
    } catch (e: Exception) {
      return Result.failure(e)
    }

    val cleanActor = actorName.ifBlank { auth.currentUser?.displayName ?: "Clinician" }.take(80)
    val cleanPatientName = patient.name.ifBlank { threshold.patientName }.ifBlank { "Patient" }.take(80)
    val docRef = db.collection("patient_thresholds").document(patient.id)
    val auditId = "audit_${UUID.randomUUID().toString().replace("-", "").take(12)}"
    val auditRef = db.collection("audit_logs").document(auditId)

    val authUids = buildList {
      add(uid)
      patient.authorizedUids.forEach { if (it.isNotBlank() && it !in this) add(it) }
    }.take(20)

    return try {
      db.runTransaction { transaction ->
        val existing = transaction.get(docRef)
        if (!existing.exists()) {
          transaction.set(
            docRef,
            mapOf(
              "ownerId" to uid,
              "authorizedUids" to authUids,
              "patientId" to patient.id,
              "patientName" to cleanPatientName,
              "minHeartRate" to threshold.minHeartRate,
              "maxHeartRate" to threshold.maxHeartRate,
              "minSystolicBp" to threshold.minSystolicBp,
              "maxSystolicBp" to threshold.maxSystolicBp,
              "minDiastolicBp" to threshold.minDiastolicBp,
              "maxDiastolicBp" to threshold.maxDiastolicBp,
              "minSpo2" to threshold.minSpo2,
              "minRespiratoryRate" to threshold.minRespiratoryRate,
              "maxRespiratoryRate" to threshold.maxRespiratoryRate,
              "minTemperatureC" to threshold.minTemperatureC,
              "maxTemperatureC" to threshold.maxTemperatureC,
              "alertsEnabled" to threshold.alertsEnabled,
              "updatedByName" to cleanActor,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp()
            )
          )
        } else {
          val existingAuthUids = ((existing.get("authorizedUids") as? List<*>)
            ?.filterIsInstance<String>().orEmpty() + authUids)
            .filter { it.isNotBlank() }
            .distinct()
            .take(20)
          transaction.update(
            docRef,
            mapOf(
              "patientName" to cleanPatientName,
              "authorizedUids" to existingAuthUids,
              "minHeartRate" to threshold.minHeartRate,
              "maxHeartRate" to threshold.maxHeartRate,
              "minSystolicBp" to threshold.minSystolicBp,
              "maxSystolicBp" to threshold.maxSystolicBp,
              "minDiastolicBp" to threshold.minDiastolicBp,
              "maxDiastolicBp" to threshold.maxDiastolicBp,
              "minSpo2" to threshold.minSpo2,
              "minRespiratoryRate" to threshold.minRespiratoryRate,
              "maxRespiratoryRate" to threshold.maxRespiratoryRate,
              "minTemperatureC" to threshold.minTemperatureC,
              "maxTemperatureC" to threshold.maxTemperatureC,
              "alertsEnabled" to threshold.alertsEnabled,
              "updatedByName" to cleanActor,
              "updatedAt" to FieldValue.serverTimestamp()
            )
          )
        }

        val summary = String.format(
          Locale.US,
          "Thresholds %s for %s: HR %d–%d BPM, SpO₂ ≥%.0f%%, SBP %d–%d, RR %d–%d, Temp %.1f–%.1f°C",
          if (threshold.alertsEnabled) "enabled" else "paused",
          cleanPatientName,
          threshold.minHeartRate.toInt(),
          threshold.maxHeartRate.toInt(),
          threshold.minSpo2,
          threshold.minSystolicBp.toInt(),
          threshold.maxSystolicBp.toInt(),
          threshold.minRespiratoryRate.toInt(),
          threshold.maxRespiratoryRate.toInt(),
          threshold.minTemperatureC,
          threshold.maxTemperatureC
        )

        transaction.set(
          auditRef,
          buildAuditPayload(
            uid = uid,
            actorName = cleanActor,
            actorRole = actorRole,
            action = "CONFIGURE_THRESHOLDS",
            targetType = "PatientThreshold",
            targetId = patient.id,
            summary = summary
          )
        )
      }.await()

      Result.success(
        threshold.copy(
          id = patient.id,
          ownerId = threshold.ownerId.ifBlank { uid },
          authorizedUids = authUids,
          patientId = patient.id,
          patientName = cleanPatientName,
          updatedByName = cleanActor,
          updatedAt = Timestamp.now()
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      Result.failure(e)
    }
  }

  override suspend fun resetPatientThresholdToDefault(
    patient: Patient,
    actorName: String,
    actorRole: WorkspaceRole
  ): Result<PatientThreshold> = savePatientThreshold(
    patient = patient,
    threshold = PatientThreshold.forPatient(patient),
    actorName = actorName,
    actorRole = actorRole
  )
}
