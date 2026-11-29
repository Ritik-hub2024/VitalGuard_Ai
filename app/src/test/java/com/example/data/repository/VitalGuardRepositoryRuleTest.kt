package com.example.data.repository

import com.example.base.FirestoreEmulatorTestBase
import com.example.data.VitalGuardRepository
import com.example.ml.MlModelType
import com.example.ml.ValidatedVitals
import com.example.model.AlertStatus
import com.example.model.Patient
import com.example.model.WorkspaceRole
import com.google.firebase.firestore.FirebaseFirestoreException
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VitalGuardRepositoryRuleTest : FirestoreEmulatorTestBase() {

  @Test
  fun endToEndWorkflow_patientCreationAssignmentVitalsAndDeduplicatedAlerts(): Unit = runBlocking {
    val uid = signInTestUser("nurse_alice_${UUID.randomUUID().toString().take(6)}@test.com")
    val repository = VitalGuardRepository(firestore)

    val doctorId = withTimeout(TIMEOUT_MS) {
      repository.createDoctor(
        name = "Dr. Ananya Rao",
        specialty = "ICU",
        doctorCode = "DOC-900",
        actorName = "Admin",
        actorRole = WorkspaceRole.NURSE
      )
    }

    val patientId = withTimeout(TIMEOUT_MS) {
      repository.createPatient(
        name = "Test Patient",
        age = 64,
        ward = "ICU-1",
        patientCode = "PT-${UUID.randomUUID().toString().take(4)}",
        assignedDoctor = null,
        actorName = "Admin",
        actorRole = WorkspaceRole.NURSE
      )
    }

    val patientsAfterCreate = withTimeout(FLOW_TIMEOUT_MS) {
      repository.observePatients(uid).first { snap -> snap.data.any { it.id == patientId } }
    }
    val patient = patientsAfterCreate.data.first { it.id == patientId }

    val doctorsSnap = withTimeout(FLOW_TIMEOUT_MS) {
      repository.observeDoctors(uid).first { snap -> snap.data.any { it.id == doctorId } }
    }
    val doctor = doctorsSnap.data.first { it.id == doctorId }

    withTimeout(TIMEOUT_MS) {
      repository.assignPatientToDoctor(patient, doctor, "Admin", WorkspaceRole.NURSE)
    }

    val assignedPatient = withTimeout(FLOW_TIMEOUT_MS) {
      repository.observePatients(uid).first { snap ->
        snap.data.any { it.id == patientId && it.assignedDoctorId == doctorId }
      }
    }.data.first { it.id == patientId }

    // Trigger #1: Severe abnormal vitals -> creates NEW alert episode #1
    val highRiskVitals = ValidatedVitals(
      heartRate = 128.0,
      systolicBp = 88.0,
      diastolicBp = 56.0,
      spo2 = 88.0,
      respiratoryRate = 28.0,
      temperatureC = 38.9,
      patientAge = 64
    )

    val firstResult = withTimeout(TIMEOUT_MS) {
      repository.recordVitalsAndPredict(
        patient = assignedPatient,
        vitals = highRiskVitals,
        priorHistory = emptyList(),
        modelType = MlModelType.RANDOM_FOREST,
        actorName = "Nurse Alice",
        actorRole = WorkspaceRole.NURSE,
        isSimulated = true
      )
    }
    assertNotNull(firstResult.alertId)
    assertFalse(firstResult.alertDeduplicated)

    // Trigger #2: Repeated identical/high-risk submission -> MUST deduplicate, NOT create 2nd NEW alert
    val secondResult = withTimeout(TIMEOUT_MS) {
      repository.recordVitalsAndPredict(
        patient = assignedPatient,
        vitals = highRiskVitals,
        priorHistory = emptyList(),
        modelType = MlModelType.RANDOM_FOREST,
        actorName = "Nurse Alice",
        actorRole = WorkspaceRole.NURSE,
        isSimulated = true
      )
    }
    assertEquals(firstResult.alertId, secondResult.alertId)
    assertTrue(secondResult.alertDeduplicated)

    val alertsSnap = withTimeout(FLOW_TIMEOUT_MS) {
      repository.observeAlerts(uid).first { snap ->
        snap.data.any { it.id == firstResult.alertId && it.occurrenceCount == 2 }
      }
    }
    val patientAlerts = alertsSnap.data.filter { it.patientId == patientId }
    assertEquals(1, patientAlerts.size)
    assertEquals(AlertStatus.NEW.label, patientAlerts.first().status)

    // Acknowledge alert: NEW -> ACKNOWLEDGED
    withTimeout(TIMEOUT_MS) {
      repository.acknowledgeAlert(patientAlerts.first(), "Dr. Ananya Rao", WorkspaceRole.DOCTOR)
    }

    // Trigger #3 while ACKNOWLEDGED: MUST stay ACKNOWLEDGED (must not revert to NEW!)
    val thirdResult = withTimeout(TIMEOUT_MS) {
      repository.recordVitalsAndPredict(
        patient = assignedPatient,
        vitals = highRiskVitals,
        priorHistory = emptyList(),
        modelType = MlModelType.RANDOM_FOREST,
        actorName = "Nurse Alice",
        actorRole = WorkspaceRole.NURSE,
        isSimulated = true
      )
    }
    assertEquals(firstResult.alertId, thirdResult.alertId)
    assertTrue(thirdResult.alertDeduplicated)

    val ackAlerts = withTimeout(FLOW_TIMEOUT_MS) {
      repository.observeAlerts(uid).first { snap ->
        snap.data.any { it.id == firstResult.alertId && it.occurrenceCount == 3 }
      }
    }.data.filter { it.patientId == patientId }
    assertEquals(1, ackAlerts.size)
    assertEquals(AlertStatus.ACKNOWLEDGED.label, ackAlerts.first().status)

    // Resolve alert: ACKNOWLEDGED -> RESOLVED
    withTimeout(TIMEOUT_MS) {
      repository.resolveAlert(ackAlerts.first(), "Dr. Ananya Rao", WorkspaceRole.DOCTOR, "Stabilized")
    }

    // Trigger #4 after RESOLVED: new deterioration episode MUST create a brand new alert ID (episode #2)
    val fourthResult = withTimeout(TIMEOUT_MS) {
      repository.recordVitalsAndPredict(
        patient = assignedPatient,
        vitals = highRiskVitals,
        priorHistory = emptyList(),
        modelType = MlModelType.RANDOM_FOREST,
        actorName = "Nurse Alice",
        actorRole = WorkspaceRole.NURSE,
        isSimulated = true
      )
    }
    assertNotNull(fourthResult.alertId)
    assertFalse(fourthResult.alertDeduplicated)
    assertNotEquals(firstResult.alertId, fourthResult.alertId)
  }

  @Test
  fun crossUserRead_isDeniedWithPermissionDenied(): Unit = runBlocking {
    val aliceUid = signInTestUser("alice_${UUID.randomUUID().toString().take(6)}@test.com")
    val aliceRepo = VitalGuardRepository(firestore)
    val patientId = withTimeout(TIMEOUT_MS) {
      aliceRepo.createPatient(
        name = "Private Patient",
        age = 50,
        ward = "Ward A",
        patientCode = "PT-PRIV",
        assignedDoctor = null,
        actorName = "Alice",
        actorRole = WorkspaceRole.NURSE
      )
    }

    signInTestUser("bob_${UUID.randomUUID().toString().take(6)}@test.com")
    val exception = runCatching {
      withTimeout(TIMEOUT_MS) {
        firestore.collection("patients").document(patientId).get().await()
      }
    }.exceptionOrNull()

    assertNotNull(exception)
    val firestoreException = exception?.unwrapFirestoreException()
    assertNotNull(firestoreException)
    assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, firestoreException?.code)
    assertNotEquals("", aliceUid)
  }

  @Test
  fun unauthenticatedObserver_failsWithPermissionDenied(): Unit = runBlocking {
    auth.signOut()
    val repository = VitalGuardRepository(firestore)

    val exception = runCatching {
      withTimeout(FLOW_TIMEOUT_MS) {
        repository.observePatients("unauthenticated_uid").first()
      }
    }.exceptionOrNull()

    assertNotNull(exception)
    val firestoreException = exception?.unwrapFirestoreException()
    assertNotNull(firestoreException)
    assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, firestoreException?.code)
  }

  private companion object {
    const val TIMEOUT_MS = 6000L
    const val FLOW_TIMEOUT_MS = 4000L
  }
}
