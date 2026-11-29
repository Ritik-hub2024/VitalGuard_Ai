package com.example.data.repository

import android.util.Log
import com.example.data.FirestoreSnapshotSupport.requireUserId
import com.example.data.FirestoreSnapshotSupport.snapshotSyncStatus
import com.example.data.FirestoreSnapshotSupport.withFirestoreLogging
import com.example.data.OperationType
import com.example.data.SyncedSnapshot
import com.example.data.handleFirestoreError
import com.example.model.AuditLog
import com.example.model.UserProfile
import com.example.model.WorkspaceRole
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

interface UserAuthDataSource {
  fun observeAuthUser(): Flow<FirebaseUser?>
  fun observeUserProfile(uid: String): Flow<UserProfile?>
  fun observeAuditLogs(uid: String): Flow<SyncedSnapshot<List<AuditLog>>>
  suspend fun ensureUserProfile(
    displayName: String,
    email: String,
    preferredRole: WorkspaceRole? = null
  ): WorkspaceRole
  suspend fun resolveCustomClaimRole(user: FirebaseUser): WorkspaceRole?
  suspend fun updateWorkspaceRole(role: WorkspaceRole)
}

class UserAuthRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth
) : UserAuthDataSource {

  override fun observeAuthUser(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
      trySend(firebaseAuth.currentUser)
    }
    auth.addAuthStateListener(listener)
    awaitClose { auth.removeAuthStateListener(listener) }
  }

  override fun observeUserProfile(uid: String): Flow<UserProfile?> =
    db.collection("users").document(uid)
      .snapshots(MetadataChanges.INCLUDE)
      .map { snap ->
        if (snap.exists()) {
          snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } else {
          null
        }
      }
      .withFirestoreLogging(auth, uid, OperationType.GET, "users/$uid")

  override fun observeAuditLogs(uid: String): Flow<SyncedSnapshot<List<AuditLog>>> =
    db.collection("audit_logs")
      .whereArrayContains("authorizedUids", uid)
      .snapshots(MetadataChanges.INCLUDE)
      .map { snap ->
        val items = snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        SyncedSnapshot(
          data = items,
          syncStatus = snapshotSyncStatus(snap.metadata.isFromCache, snap.metadata.hasPendingWrites())
        )
      }
      .withFirestoreLogging(auth, uid, OperationType.LIST, "audit_logs")

  override suspend fun resolveCustomClaimRole(user: FirebaseUser): WorkspaceRole? =
    withContext(Dispatchers.IO) {
      try {
        val token = withTimeoutOrNull(TOKEN_FETCH_TIMEOUT_MS) {
          user.getIdToken(false).await()
        } ?: return@withContext null
        val claims = token.claims
        val claimRole = claims["role"] as? String
        when {
          claimRole != null -> WorkspaceRole.fromString(claimRole)
          claims["doctor"] == true -> WorkspaceRole.DOCTOR
          claims["nurse"] == true -> WorkspaceRole.NURSE
          claims["patient"] == true -> WorkspaceRole.PATIENT
          else -> null
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.w(TAG, "Unable to read custom token claims; falling back to Firestore profile role", e)
        null
      }
    }

  override suspend fun ensureUserProfile(
    displayName: String,
    email: String,
    preferredRole: WorkspaceRole?
  ): WorkspaceRole = withContext(Dispatchers.IO) {
    val user = auth.currentUser
    val uid = requireUserId(auth)
    val ref = db.collection("users").document(uid)
    val claimRole = user?.let { resolveCustomClaimRole(it) }
    val fallbackRole = preferredRole
      ?: claimRole
      ?: WorkspaceRole.PATIENT

    try {
      // Bound remote wait so slow/stalled mobile networks fall back to local Firestore cache
      // rather than trapping the user on an indefinite loading spinner.
      val existing: DocumentSnapshot? = try {
        withTimeoutOrNull(FIRESTORE_READ_TIMEOUT_MS) {
          ref.get(Source.DEFAULT).await()
        } ?: withTimeoutOrNull(FIRESTORE_CACHE_TIMEOUT_MS) {
          runCatching { ref.get(Source.CACHE).await() }.getOrNull()
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: FirebaseFirestoreException) {
        if (isFatalAuthOrPermissionError(e)) throw e
        Log.w(TAG, "Remote profile read unavailable (${e.code}); checking cache fallback")
        withTimeoutOrNull(FIRESTORE_CACHE_TIMEOUT_MS) {
          runCatching { ref.get(Source.CACHE).await() }.getOrNull()
        }
      }

      if (existing == null) {
        // Offline or network timeout with empty cache: enqueue profile creation locally and proceed.
        val payload = buildNewProfilePayload(uid, displayName, email, fallbackRole)
        val writeTask = ref.set(payload)
        writeTask.addOnFailureListener { err ->
          Log.w(TAG, "Deferred profile creation error: ${err.message}")
        }
        withTimeoutOrNull(FIRESTORE_WRITE_ACK_TIMEOUT_MS) {
          runCatching { writeTask.await() }
        }
        return@withContext fallbackRole
      }

      if (!existing.exists()) {
        val payload = buildNewProfilePayload(uid, displayName, email, fallbackRole)
        val writeTask = ref.set(payload)
        writeTask.addOnFailureListener { err ->
          Log.w(TAG, "Profile creation sync notice: ${err.message}")
        }
        // Firestore persists locally immediately; only bound waiting for server ACK.
        withTimeoutOrNull(FIRESTORE_WRITE_ACK_TIMEOUT_MS) {
          writeTask.await()
        }
        return@withContext fallbackRole
      }

      val persistedRole = WorkspaceRole.fromString(existing.getString("workspaceRole"))
      val effectiveRole = preferredRole ?: claimRole ?: persistedRole
      if (preferredRole != null && preferredRole != persistedRole) {
        val updateTask = ref.update(
          mapOf(
            "workspaceRole" to preferredRole.label,
            "department" to defaultDepartmentForRole(preferredRole),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        )
        updateTask.addOnFailureListener { err ->
          Log.w(TAG, "Role update sync notice: ${err.message}")
        }
        withTimeoutOrNull(FIRESTORE_WRITE_ACK_TIMEOUT_MS) {
          updateTask.await()
        }
      }
      effectiveRole
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.w(TAG, "ensureUserProfile fallback active (${e.message}); proceeding as ${fallbackRole.displayTitle}")
      fallbackRole
    }
  }

  override suspend fun updateWorkspaceRole(role: WorkspaceRole) {
    val uid = requireUserId(auth)
    val ref = db.collection("users").document(uid)
    try {
      val updateTask = ref.update(
        mapOf(
          "workspaceRole" to role.label,
          "department" to defaultDepartmentForRole(role),
          "updatedAt" to FieldValue.serverTimestamp()
        )
      )
      withTimeoutOrNull(FIRESTORE_WRITE_ACK_TIMEOUT_MS) {
        updateTask.await()
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, ref.path)
      throw e
    }
  }

  private fun buildNewProfilePayload(
    uid: String,
    displayName: String,
    email: String,
    role: WorkspaceRole
  ): Map<String, Any> = mapOf(
    "userId" to uid,
    "displayName" to displayName.ifBlank { "Clinician" }.take(80),
    "email" to email.take(160),
    "workspaceRole" to role.label,
    "department" to defaultDepartmentForRole(role),
    "createdAt" to FieldValue.serverTimestamp(),
    "updatedAt" to FieldValue.serverTimestamp()
  )

  private fun isFatalAuthOrPermissionError(error: FirebaseFirestoreException): Boolean =
    error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
      error.code == FirebaseFirestoreException.Code.UNAUTHENTICATED

  private fun defaultDepartmentForRole(role: WorkspaceRole): String = when (role) {
    WorkspaceRole.PATIENT -> "My Health Portal"
    WorkspaceRole.DOCTOR -> "Physician Triage & Critical Care"
    WorkspaceRole.NURSE -> "Bedside Telemetry & Vitals"
  }

  private companion object {
    const val TAG = "UserAuthRepository"
    const val TOKEN_FETCH_TIMEOUT_MS = 2_500L
    const val FIRESTORE_READ_TIMEOUT_MS = 3_500L
    const val FIRESTORE_CACHE_TIMEOUT_MS = 1_500L
    const val FIRESTORE_WRITE_ACK_TIMEOUT_MS = 3_000L
  }
}
