package com.example.data.repository

import com.example.data.FirestoreSnapshotSupport.buildAuditPayload
import com.example.data.FirestoreSnapshotSupport.requireUserId
import com.example.data.FirestoreSnapshotSupport.snapshotSyncStatus
import com.example.data.FirestoreSnapshotSupport.withFirestoreLogging
import com.example.data.OperationType
import com.example.data.SyncedSnapshot
import com.example.data.handleFirestoreError
import com.example.model.Doctor
import com.example.model.Patient
import com.example.model.WorkspaceRole
import com.google.firebase.Firebase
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

interface PatientDataSource {
  fun observePatients(uid: String): Flow<SyncedSnapshot<List<Patient>>>
  fun observePatient(uid: String, patientId: String): Flow<Patient?>
  fun observeDoctors(uid: String): Flow<SyncedSnapshot<List<Doctor>>>
  suspend fun createDoctor(
    name: String,
    specialty: String,
    doctorCode: String,
    actorName: String,
    actorRole: WorkspaceRole,
    isSimulated: Boolean = false
  ): String

  suspend fun createPatient(
    name: String,
    age: Int,
    ward: String,
    patientCode: String,
    assignedDoctor: Doctor?,
    actorName: String,
    actorRole: WorkspaceRole,
    isSimulated: Boolean = false
  ): String

  suspend fun assignPatientToDoctor(
    patient: Patient,
    doctor: Doctor,
    actorName: String,
    actorRole: WorkspaceRole
  )
}

class PatientRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth
) : PatientDataSource {

  override fun observePatients(uid: String): Flow<SyncedSnapshot<List<Patient>>> =
    db.collection("patients")
      .whereArrayContains("authorizedUids", uid)
      .snapshots(MetadataChanges.INCLUDE)
      .map { snap ->
        val items = snap.toObjects(Patient::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedBy { it.patientCode }
        SyncedSnapshot(
          data = items,
          syncStatus = snapshotSyncStatus(snap.metadata.isFromCache, snap.metadata.hasPendingWrites())
        )
      }
      .withFirestoreLogging(auth, uid, OperationType.LIST, "patients")

  override fun observePatient(uid: String, patientId: String): Flow<Patient?> =
    db.collection("patients").document(patientId)
      .snapshots(MetadataChanges.INCLUDE)
      .map { snap ->
        if (snap.exists()) {
          snap.toObject(Patient::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } else {
          null
        }
      }
      .withFirestoreLogging(auth, uid, OperationType.GET, "patients/$patientId")

  override fun observeDoctors(uid: String): Flow<SyncedSnapshot<List<Doctor>>> =
    db.collection("doctors")
      .whereArrayContains("authorizedUids", uid)
      .snapshots(MetadataChanges.INCLUDE)
      .map { snap ->
        val items = snap.toObjects(Doctor::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedBy { it.doctorCode }
        SyncedSnapshot(
          data = items,
          syncStatus = snapshotSyncStatus(snap.metadata.isFromCache, snap.metadata.hasPendingWrites())
        )
      }
      .withFirestoreLogging(auth, uid, OperationType.LIST, "doctors")

  override suspend fun createDoctor(
    name: String,
    specialty: String,
    doctorCode: String,
    actorName: String,
    actorRole: WorkspaceRole,
    isSimulated: Boolean
  ): String {
    val uid = requireUserId(auth)
    val docId = "doc_${UUID.randomUUID().toString().replace("-", "").take(12)}"
    val docRef = db.collection("doctors").document(docId)
    val auditRef = db.collection("audit_logs").document("audit_${UUID.randomUUID().toString().replace("-", "").take(12)}")

    val payload = mapOf(
      "ownerId" to uid,
      "authorizedUids" to listOf(uid),
      "doctorCode" to doctorCode.trim().take(32),
      "name" to name.trim().take(80),
      "specialty" to specialty.trim().take(80),
      "linkedUserId" to uid,
      "isSimulated" to isSimulated,
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp()
    )

    val auditPayload = buildAuditPayload(
      uid = uid,
      actorName = actorName,
      actorRole = actorRole,
      action = "CREATE_DOCTOR",
      targetType = "Doctor",
      targetId = docId,
      summary = "Registered doctor ${name.trim()} ($doctorCode)"
    )

    try {
      db.runBatch { batch ->
        batch.set(docRef, payload)
        batch.set(auditRef, auditPayload)
      }.await()
      return docId
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docRef.path)
      throw e
    }
  }

  override suspend fun createPatient(
    name: String,
    age: Int,
    ward: String,
    patientCode: String,
    assignedDoctor: Doctor?,
    actorName: String,
    actorRole: WorkspaceRole,
    isSimulated: Boolean
  ): String {
    val uid = requireUserId(auth)
    val patientId = "pt_${UUID.randomUUID().toString().replace("-", "").take(12)}"
    val patientRef = db.collection("patients").document(patientId)
    val auditRef = db.collection("audit_logs").document("audit_${UUID.randomUUID().toString().replace("-", "").take(12)}")

    val authUids = buildList {
      add(uid)
      val linked = assignedDoctor?.linkedUserId.orEmpty()
      if (linked.isNotBlank() && linked != uid) add(linked)
    }

    val payload = mapOf(
      "ownerId" to uid,
      "authorizedUids" to authUids,
      "patientCode" to patientCode.trim().take(32),
      "name" to name.trim().take(80),
      "age" to age,
      "ward" to ward.trim().take(64),
      "assignedDoctorId" to (assignedDoctor?.id ?: ""),
      "assignedDoctorName" to (assignedDoctor?.name ?: ""),
      "activeAlertId" to "",
      "alertEpisodeCounter" to 0,
      "latestRiskProbability" to 0.0,
      "latestRiskCategory" to "NONE",
      "latestVitalsSummary" to "No observations recorded",
      "isSimulated" to isSimulated,
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp()
    )

    val auditPayload = buildAuditPayload(
      uid = uid,
      actorName = actorName,
      actorRole = actorRole,
      action = "CREATE_PATIENT",
      targetType = "Patient",
      targetId = patientId,
      summary = "Created patient ${name.trim()} ($patientCode) in ${ward.trim()}"
    )

    try {
      db.runBatch { batch ->
        batch.set(patientRef, payload)
        batch.set(auditRef, auditPayload)
      }.await()
      return patientId
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, patientRef.path)
      throw e
    }
  }

  override suspend fun assignPatientToDoctor(
    patient: Patient,
    doctor: Doctor,
    actorName: String,
    actorRole: WorkspaceRole
  ) {
    val uid = requireUserId(auth)
    val patientRef = db.collection("patients").document(patient.id)
    val auditRef = db.collection("audit_logs").document("audit_${UUID.randomUUID().toString().replace("-", "").take(12)}")

    val updatedAuthUids = (patient.authorizedUids + listOfNotNull(doctor.linkedUserId.takeIf { it.isNotBlank() }))
      .distinct()
      .take(20)

    val auditPayload = buildAuditPayload(
      uid = uid,
      actorName = actorName,
      actorRole = actorRole,
      action = "ASSIGN_DOCTOR",
      targetType = "Patient",
      targetId = patient.id,
      summary = "Assigned ${patient.name} to ${doctor.name} (${doctor.specialty})"
    )

    try {
      db.runBatch { batch ->
        batch.update(
          patientRef,
          mapOf(
            "assignedDoctorId" to doctor.id,
            "assignedDoctorName" to doctor.name,
            "authorizedUids" to updatedAuthUids,
            "updatedAt" to FieldValue.serverTimestamp()
          )
        )
        batch.set(auditRef, auditPayload)
      }.await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, patientRef.path)
      throw e
    }
  }
}
