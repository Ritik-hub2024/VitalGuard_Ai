package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.FirestoreSnapshotSupport.requireUserId
import com.example.data.FirestoreSnapshotSupport.snapshotSyncStatus
import com.example.data.FirestoreSnapshotSupport.withFirestoreLogging
import com.example.data.OperationType
import com.example.data.SyncedSnapshot
import com.example.data.handleFirestoreError
import com.example.ml.MlModelType
import com.example.ml.ValidatedVitals
import com.example.ml.VitalGuardMlEngine
import com.example.model.AlertStatus
import com.example.model.ClinicalAlert
import com.example.model.Doctor
import com.example.model.Patient
import com.example.model.PatientThreshold
import com.example.model.RiskCategory
import com.example.model.UserProfile
import com.example.model.VitalObservation
import com.example.model.VitalRecord
import com.example.model.VitalStatusIndicator
import com.example.model.WorkspaceRole
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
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

/**
 * Centralized Firestore repository layer unifying:
 * - Patient & doctor directory operations ([PatientRepository])
 * - Physiological vital sign capture & ML prediction transactions ([VitalSignsRepository])
 * - Real-time alert listeners & triage lifecycle transitions ([AlertRepository])
 * - Personalized physiological alert threshold configurations ([ThresholdRepository])
 * - Firebase Auth state, role profile resolution & audit trails ([UserAuthRepository])
 */
class VitalRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
  val users: UserAuthDataSource = UserAuthRepository(db, auth),
  val patients: PatientDataSource = PatientRepository(db, auth),
  val vitals: VitalSignsDataSource = VitalSignsRepository(db, auth),
  val alerts: AlertDataSource = AlertRepository(db, auth),
  val thresholds: ThresholdDataSource = ThresholdRepository(db, auth)
) : UserAuthDataSource by users,
  PatientDataSource by patients,
  VitalSignsDataSource by vitals,
  AlertDataSource by alerts,
  ThresholdDataSource by thresholds {

  constructor(context: Context) : this(
    db = FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  /**
   * Real-time listener streaming the currently signed-in user's records from the
   * Firestore `'vitals'` collection, sorted newest-first with connection sync status.
   */
  fun observeUserVitals(uid: String): Flow<SyncedSnapshot<List<VitalRecord>>> =
    db.collection("vitals")
      .whereEqualTo("userId", uid)
      .snapshots(MetadataChanges.INCLUDE)
      .map { snap ->
        val items = snap.toObjects(VitalRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        SyncedSnapshot(
          data = items,
          syncStatus = snapshotSyncStatus(snap.metadata.isFromCache, snap.metadata.hasPendingWrites())
        )
      }
      .withFirestoreLogging(auth, uid, OperationType.LIST, "vitals")

  /**
   * Validates, scores via [VitalGuardMlEngine], and writes a physiological measurement
   * to the `'vitals'` Firestore collection for the currently signed-in user.
   * When a [linkedPatient] is active, also mirrors the observation & prediction into
   * the clinical alert pipeline so clinician dashboards update simultaneously.
   */
  suspend fun submitVitalSignToVitalsCollection(
    vitals: ValidatedVitals,
    priorVitals: List<VitalRecord> = emptyList(),
    linkedPatient: Patient? = null,
    modelType: MlModelType = MlModelType.RANDOM_FOREST,
    recordedByName: String = "",
    actorRole: WorkspaceRole = WorkspaceRole.PATIENT
  ): VitalRecord {
    val uid = requireUserId(auth)
    val actor = recordedByName.ifBlank { auth.currentUser?.displayName ?: "Patient" }.take(80)
    val vitalId = "vital_${UUID.randomUUID().toString().replace("-", "").take(12)}"
    val vitalRef = db.collection("vitals").document(vitalId)

    val priorObservations = priorVitals
      .sortedBy { it.createdAt ?: Timestamp(0, 0) }
      .map { rec ->
        VitalObservation(
          id = rec.id,
          patientId = rec.patientId,
          heartRate = rec.heartRate,
          systolicBp = rec.systolicBp,
          diastolicBp = rec.diastolicBp,
          spo2 = rec.spo2,
          respiratoryRate = rec.respiratoryRate,
          temperatureC = rec.temperatureC,
          patientAge = vitals.patientAge,
          createdAt = rec.createdAt
        )
      }

    val prediction = VitalGuardMlEngine.predict(
      vitals = vitals,
      priorHistory = priorObservations,
      modelType = modelType
    )
    val statusIndicator = VitalStatusIndicator.fromRiskCategory(prediction.riskCategory)
    val bpFormatted = "${vitals.systolicBp.toInt()}/${vitals.diastolicBp.toInt()}"

    val authUids = buildList {
      add(uid)
      linkedPatient?.authorizedUids?.forEach { if (it.isNotBlank() && it !in this) add(it) }
    }.take(20)

    val payload = mapOf(
      "userId" to uid,
      "authorizedUids" to authUids,
      "patientId" to (linkedPatient?.id ?: ""),
      "patientName" to (linkedPatient?.name ?: actor).take(80),
      "heartRate" to vitals.heartRate,
      "systolicBp" to vitals.systolicBp,
      "diastolicBp" to vitals.diastolicBp,
      "bloodPressure" to bpFormatted,
      "spo2" to vitals.spo2,
      "respiratoryRate" to vitals.respiratoryRate,
      "temperatureC" to vitals.temperatureC,
      "riskProbability" to prediction.riskProbability,
      "riskCategory" to prediction.riskCategory.label,
      "statusIndicator" to statusIndicator.label,
      "abnormalSignals" to prediction.abnormalSignals.take(15),
      "recordedByName" to actor,
      "createdAt" to FieldValue.serverTimestamp()
    )

    try {
      vitalRef.set(payload).await()
      if (linkedPatient != null) {
        recordVitalsAndPredict(
          patient = linkedPatient,
          vitals = vitals,
          priorHistory = priorObservations,
          modelType = modelType,
          actorName = actor,
          actorRole = actorRole,
          isSimulated = false
        )
      }
      return VitalRecord(
        id = vitalId,
        userId = uid,
        authorizedUids = authUids,
        patientId = linkedPatient?.id ?: "",
        patientName = linkedPatient?.name ?: actor,
        heartRate = vitals.heartRate,
        systolicBp = vitals.systolicBp,
        diastolicBp = vitals.diastolicBp,
        bloodPressure = bpFormatted,
        spo2 = vitals.spo2,
        respiratoryRate = vitals.respiratoryRate,
        temperatureC = vitals.temperatureC,
        riskProbability = prediction.riskProbability,
        riskCategory = prediction.riskCategory.label,
        statusIndicator = statusIndicator.label,
        abnormalSignals = prediction.abnormalSignals,
        recordedByName = actor
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, vitalRef.path)
      throw e
    }
  }

  /**
   * Real-time stream filtering active unacknowledged/acknowledged HIGH RISK alerts
   * to drive immediate high-risk banner notifications on mobile dashboards.
   */
  fun observeHighRiskAlerts(uid: String): Flow<SyncedSnapshot<List<ClinicalAlert>>> =
    observeActiveAlerts(uid).map { snapshot ->
      snapshot.copy(
        data = snapshot.data.filter { alert ->
          alert.status == AlertStatus.NEW.label &&
            alert.riskCategory == RiskCategory.HIGH.label
        }
      )
    }

  /**
   * Resolves the signed-in user's role from Firestore `users/{uid}` `workspaceRole`
   * field (with optional custom token claim fallback), creating the profile document
   * if this is the user's first login.
   */
  suspend fun resolveUserRole(
    user: FirebaseUser,
    preferredRole: WorkspaceRole? = null
  ): WorkspaceRole = ensureUserProfile(
    displayName = user.displayName ?: "Clinician",
    email = user.email ?: "",
    preferredRole = preferredRole
  )

  /**
   * One-shot fetch of the Firestore `users/{uid}` document for role-based navigation verification.
   */
  suspend fun fetchUserProfile(uid: String): UserProfile? {
    val snap = db.collection("users").document(uid).get().await()
    return if (snap.exists()) {
      snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    } else {
      null
    }
  }

  /**
   * Seeds clearly labeled synthetic demonstration patients, doctors, vitals, and alerts
   * when the workspace has no patient records yet.
   */
  suspend fun seedSyntheticDemoWorkspace(actorName: String) {
    val uid = requireUserId(auth)
    val existingPatients = db.collection("patients")
      .whereArrayContains("authorizedUids", uid)
      .limit(1)
      .get()
      .await()

    if (!existingPatients.isEmpty) return

    val doc1Id = createDoctor(
      name = "Dr. Ananya Rao",
      specialty = "Critical Care & ICU",
      doctorCode = "DOC-101",
      actorName = actorName,
      actorRole = WorkspaceRole.NURSE,
      isSimulated = true
    )
    val doc2Id = createDoctor(
      name = "Dr. Marcus Vance",
      specialty = "Pulmonology",
      doctorCode = "DOC-102",
      actorName = actorName,
      actorRole = WorkspaceRole.NURSE,
      isSimulated = true
    )

    val doc1 = Doctor(
      id = doc1Id,
      name = "Dr. Ananya Rao",
      specialty = "Critical Care & ICU",
      linkedUserId = uid
    )
    val doc2 = Doctor(
      id = doc2Id,
      name = "Dr. Marcus Vance",
      specialty = "Pulmonology",
      linkedUserId = uid
    )

    val pt1Id = createPatient(
      name = "Demo Patient #1 (Sepsis Trend)",
      age = 68,
      ward = "ICU-Bay 01",
      patientCode = "SYN-001",
      assignedDoctor = doc1,
      actorName = actorName,
      actorRole = WorkspaceRole.NURSE,
      isSimulated = true
    )
    val pt2Id = createPatient(
      name = "Demo Patient #2 (Hypoxia Watch)",
      age = 59,
      ward = "Ward-3B",
      patientCode = "SYN-002",
      assignedDoctor = doc2,
      actorName = actorName,
      actorRole = WorkspaceRole.NURSE,
      isSimulated = true
    )
    val pt3Id = createPatient(
      name = "Demo Patient #3 (Stable Post-Op)",
      age = 44,
      ward = "Ward-2A",
      patientCode = "SYN-003",
      assignedDoctor = doc1,
      actorName = actorName,
      actorRole = WorkspaceRole.NURSE,
      isSimulated = true
    )

    val pt1 = Patient(
      id = pt1Id,
      name = "Demo Patient #1 (Sepsis Trend)",
      age = 68,
      assignedDoctorId = doc1Id,
      assignedDoctorName = doc1.name
    )
    val pt2 = Patient(
      id = pt2Id,
      name = "Demo Patient #2 (Hypoxia Watch)",
      age = 59,
      assignedDoctorId = doc2Id,
      assignedDoctorName = doc2.name
    )
    val pt3 = Patient(
      id = pt3Id,
      name = "Demo Patient #3 (Stable Post-Op)",
      age = 44,
      assignedDoctorId = doc1Id,
      assignedDoctorName = doc1.name
    )

    val pt1Baseline = ValidatedVitals(88.0, 118.0, 74.0, 96.0, 18.0, 37.1, 68)
    recordVitalsAndPredict(
      patient = pt1,
      vitals = pt1Baseline,
      priorHistory = emptyList(),
      modelType = MlModelType.RANDOM_FOREST,
      actorName = actorName,
      actorRole = WorkspaceRole.NURSE,
      isSimulated = true
    )
    val pt1Worsening = ValidatedVitals(124.0, 92.0, 58.0, 89.0, 27.0, 38.7, 68)
    recordVitalsAndPredict(
      patient = pt1,
      vitals = pt1Worsening,
      priorHistory = listOf(
        VitalObservation(
          heartRate = 88.0,
          systolicBp = 118.0,
          diastolicBp = 74.0,
          spo2 = 96.0,
          respiratoryRate = 18.0,
          temperatureC = 37.1,
          patientAge = 68
        )
      ),
      modelType = MlModelType.RANDOM_FOREST,
      actorName = actorName,
      actorRole = WorkspaceRole.NURSE,
      isSimulated = true
    )

    recordVitalsAndPredict(
      patient = pt2,
      vitals = ValidatedVitals(104.0, 112.0, 70.0, 92.5, 23.0, 37.6, 59),
      priorHistory = emptyList(),
      modelType = MlModelType.RANDOM_FOREST,
      actorName = actorName,
      actorRole = WorkspaceRole.NURSE,
      isSimulated = true
    )

    recordVitalsAndPredict(
      patient = pt3,
      vitals = ValidatedVitals(74.0, 122.0, 78.0, 98.0, 15.0, 36.8, 44),
      priorHistory = emptyList(),
      modelType = MlModelType.LOGISTIC_REGRESSION,
      actorName = actorName,
      actorRole = WorkspaceRole.NURSE,
      isSimulated = true
    )
  }
}
