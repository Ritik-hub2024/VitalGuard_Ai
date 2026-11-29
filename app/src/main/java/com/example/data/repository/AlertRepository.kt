package com.example.data.repository

import com.example.data.FirestoreSnapshotSupport.buildAuditPayload
import com.example.data.FirestoreSnapshotSupport.requireUserId
import com.example.data.FirestoreSnapshotSupport.snapshotSyncStatus
import com.example.data.FirestoreSnapshotSupport.withFirestoreLogging
import com.example.data.OperationType
import com.example.data.SyncedSnapshot
import com.example.data.handleFirestoreError
import com.example.model.AlertStatus
import com.example.model.ClinicalAlert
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
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

interface AlertDataSource {
  fun observeAlerts(uid: String): Flow<SyncedSnapshot<List<ClinicalAlert>>>
  fun observeActiveAlerts(uid: String): Flow<SyncedSnapshot<List<ClinicalAlert>>>
  suspend fun acknowledgeAlert(
    alert: ClinicalAlert,
    actorName: String,
    actorRole: WorkspaceRole
  )

  suspend fun resolveAlert(
    alert: ClinicalAlert,
    actorName: String,
    actorRole: WorkspaceRole,
    resolutionNote: String
  )
}

class AlertRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth
) : AlertDataSource {

  override fun observeAlerts(uid: String): Flow<SyncedSnapshot<List<ClinicalAlert>>> =
    db.collection("alerts")
      .whereArrayContains("authorizedUids", uid)
      .snapshots(MetadataChanges.INCLUDE)
      .map { snap ->
        val items = snap.toObjects(ClinicalAlert::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
        SyncedSnapshot(
          data = items,
          syncStatus = snapshotSyncStatus(snap.metadata.isFromCache, snap.metadata.hasPendingWrites())
        )
      }
      .withFirestoreLogging(auth, uid, OperationType.LIST, "alerts")

  override fun observeActiveAlerts(uid: String): Flow<SyncedSnapshot<List<ClinicalAlert>>> =
    observeAlerts(uid).map { snapshot ->
      snapshot.copy(
        data = snapshot.data.filter { it.status != AlertStatus.RESOLVED.label }
      )
    }

  override suspend fun acknowledgeAlert(
    alert: ClinicalAlert,
    actorName: String,
    actorRole: WorkspaceRole
  ) {
    val uid = requireUserId(auth)
    val alertRef = db.collection("alerts").document(alert.id)
    val auditRef = db.collection("audit_logs").document("audit_${UUID.randomUUID().toString().replace("-", "").take(12)}")
    val auditPayload = buildAuditPayload(
      uid = uid,
      actorName = actorName,
      actorRole = actorRole,
      action = "ACKNOWLEDGE_ALERT",
      targetType = "ClinicalAlert",
      targetId = alert.id,
      summary = "Acknowledged ${alert.riskCategory} alert for ${alert.patientName} (Ep #${alert.episodeNumber})"
    )

    try {
      db.runTransaction { transaction ->
        val snap = transaction.get(alertRef)
        val status = snap.getString("status") ?: AlertStatus.NEW.label
        if (status == AlertStatus.NEW.label) {
          transaction.update(
            alertRef,
            mapOf(
              "status" to AlertStatus.ACKNOWLEDGED.label,
              "acknowledgedBy" to actorName.ifBlank { "Doctor" }.take(80),
              "updatedAt" to FieldValue.serverTimestamp()
            )
          )
          transaction.set(auditRef, auditPayload)
        }
      }.await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, alertRef.path)
      throw e
    }
  }

  override suspend fun resolveAlert(
    alert: ClinicalAlert,
    actorName: String,
    actorRole: WorkspaceRole,
    resolutionNote: String
  ) {
    val uid = requireUserId(auth)
    val alertRef = db.collection("alerts").document(alert.id)
    val patientRef = db.collection("patients").document(alert.patientId)
    val auditRef = db.collection("audit_logs").document("audit_${UUID.randomUUID().toString().replace("-", "").take(12)}")

    val cleanNote = resolutionNote.trim().ifBlank { "Reviewed and resolved by clinician." }.take(300)
    val auditPayload = buildAuditPayload(
      uid = uid,
      actorName = actorName,
      actorRole = actorRole,
      action = "RESOLVE_ALERT",
      targetType = "ClinicalAlert",
      targetId = alert.id,
      summary = "Resolved alert for ${alert.patientName} (Ep #${alert.episodeNumber}): $cleanNote"
    )

    try {
      db.runTransaction { transaction ->
        val alertSnap = transaction.get(alertRef)
        val patientSnap = transaction.get(patientRef)
        val currentStatus = alertSnap.getString("status") ?: AlertStatus.NEW.label
        if (currentStatus != AlertStatus.RESOLVED.label) {
          val existingAck = alertSnap.getString("acknowledgedBy").orEmpty()
          transaction.update(
            alertRef,
            mapOf(
              "status" to AlertStatus.RESOLVED.label,
              "acknowledgedBy" to existingAck.ifBlank { actorName.ifBlank { "Doctor" }.take(80) },
              "resolutionNote" to cleanNote,
              "updatedAt" to FieldValue.serverTimestamp()
            )
          )
          if (patientSnap.exists() && patientSnap.getString("activeAlertId") == alert.id) {
            transaction.update(
              patientRef,
              mapOf(
                "activeAlertId" to "",
                "updatedAt" to FieldValue.serverTimestamp()
              )
            )
          }
          transaction.set(auditRef, auditPayload)
        }
      }.await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, alertRef.path)
      throw e
    }
  }
}
