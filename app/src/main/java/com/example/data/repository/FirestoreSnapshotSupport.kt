package com.example.data

import com.example.ml.MlPredictionOutput
import com.example.model.SyncStatus
import com.example.model.WorkspaceRole
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch

data class SyncedSnapshot<T>(
  val data: T,
  val syncStatus: SyncStatus
)

data class VitalSubmissionResult(
  val observationId: String,
  val predictionId: String,
  val prediction: MlPredictionOutput,
  val alertId: String?,
  val alertDeduplicated: Boolean
)

internal object FirestoreSnapshotSupport {

  fun requireUserId(auth: FirebaseAuth): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
  }

  fun snapshotSyncStatus(isFromCache: Boolean, hasPendingWrites: Boolean): SyncStatus = when {
    hasPendingWrites -> SyncStatus.SYNCING
    isFromCache -> SyncStatus.OFFLINE
    else -> SyncStatus.LIVE
  }

  fun <T> Flow<T>.withFirestoreLogging(
    auth: FirebaseAuth,
    uid: String,
    operationType: OperationType,
    path: String
  ): Flow<T> = catch { error ->
    val firestoreError = generateSequence(error) { it.cause }
      .filterIsInstance<FirebaseFirestoreException>()
      .firstOrNull()
    if (firestoreError == null && error is CancellationException) throw error
    val toLog = firestoreError ?: (error as? Exception)
    if (toLog != null && auth.currentUser?.uid == uid) {
      handleFirestoreError(toLog, operationType, path)
    }
    throw error
  }

  fun buildAuditPayload(
    uid: String,
    actorName: String,
    actorRole: WorkspaceRole,
    action: String,
    targetType: String,
    targetId: String,
    summary: String
  ): Map<String, Any> = mapOf(
    "ownerId" to uid,
    "authorizedUids" to listOf(uid),
    "actorName" to actorName.ifBlank { "Clinician" }.take(80),
    "actorRole" to actorRole.label,
    "action" to action.take(64),
    "targetType" to targetType.take(40),
    "targetId" to targetId.take(128),
    "summary" to summary.take(300),
    "createdAt" to FieldValue.serverTimestamp()
  )
}
