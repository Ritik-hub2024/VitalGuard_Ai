package com.example.ui

import com.example.base.FirestoreEmulatorTestBase
import com.example.data.VitalGuardRepository
import com.example.data.repository.AlertRepository
import com.example.data.repository.PatientRepository
import com.example.data.repository.UserAuthRepository
import com.example.data.repository.VitalSignsRepository
import com.example.ml.MlModelType
import com.example.ml.ValidatedVitals
import com.example.model.AlertStatus
import com.example.model.WorkspaceRole
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoleRoutingAndRepositoryRuleTest : FirestoreEmulatorTestBase() {

  @Test
  fun workspaceRole_parsesLowercaseAndMapsDashboardRoutes() {
    assertEquals(WorkspaceRole.PATIENT, WorkspaceRole.fromString("patient"))
    assertEquals(WorkspaceRole.DOCTOR, WorkspaceRole.fromString("doctor"))
    assertEquals(WorkspaceRole.NURSE, WorkspaceRole.fromString("nurse"))

    assertEquals("dashboard/patient", WorkspaceRole.PATIENT.dashboardRoute)
    assertEquals("dashboard/doctor", WorkspaceRole.DOCTOR.dashboardRoute)
    assertEquals("dashboard/nurse", WorkspaceRole.NURSE.dashboardRoute)
  }

  @Test
  fun modularRepositories_encapsulatePatientsVitalsAlertsAndRoleResolution(): Unit = runBlocking {
    val uid = signInTestUser("doctor_case_${UUID.randomUUID().toString().take(6)}@test.com")

    val userAuthRepo = UserAuthRepository(firestore, auth)
    val patientRepo = PatientRepository(firestore, auth)
    val vitalSignsRepo = VitalSignsRepository(firestore, auth)
    val alertRepo = AlertRepository(firestore, auth)

    val resolvedRole = withTimeout(TIMEOUT_MS) {
      userAuthRepo.ensureUserProfile(
        displayName = "Dr. Role Test",
        email = "doctor@test.com",
        preferredRole = WorkspaceRole.DOCTOR
      )
    }
    assertEquals(WorkspaceRole.DOCTOR, resolvedRole)

    val profile = withTimeout(FLOW_TIMEOUT_MS) {
      userAuthRepo.observeUserProfile(uid).first { it != null }
    }
    assertEquals("DOCTOR", profile?.workspaceRole)

    val patientId = withTimeout(TIMEOUT_MS) {
      patientRepo.createPatient(
        name = "Modular Repo Patient",
        age = 58,
        ward = "ICU-3",
        patientCode = "MOD-01",
        assignedDoctor = null,
        actorName = "Dr. Role Test",
        actorRole = WorkspaceRole.DOCTOR
      )
    }

    val patient = withTimeout(FLOW_TIMEOUT_MS) {
      patientRepo.observePatients(uid).first { snap -> snap.data.any { it.id == patientId } }
    }.data.first { it.id == patientId }

    val submission = withTimeout(TIMEOUT_MS) {
      vitalSignsRepo.recordVitalsAndPredict(
        patient = patient,
        vitals = ValidatedVitals(125.0, 88.0, 56.0, 88.0, 27.0, 38.8, 58),
        priorHistory = emptyList(),
        modelType = MlModelType.RANDOM_FOREST,
        actorName = "Nurse Lead",
        actorRole = WorkspaceRole.NURSE,
        isSimulated = true
      )
    }

    val observations = withTimeout(FLOW_TIMEOUT_MS) {
      vitalSignsRepo.observeVitalObservations(uid).first { snap ->
        snap.data.any { it.id == submission.observationId }
      }
    }
    assertTrue(observations.data.any { it.patientId == patientId })

    val activeAlerts = withTimeout(FLOW_TIMEOUT_MS) {
      alertRepo.observeActiveAlerts(uid).first { snap ->
        snap.data.any { it.id == submission.alertId }
      }
    }
    val alert = activeAlerts.data.first { it.id == submission.alertId }
    assertEquals(AlertStatus.NEW.label, alert.status)

    withTimeout(TIMEOUT_MS) {
      alertRepo.acknowledgeAlert(alert, "Dr. Role Test", WorkspaceRole.DOCTOR)
    }

    val updatedAlert = withTimeout(FLOW_TIMEOUT_MS) {
      alertRepo.observeAlerts(uid).first { snap ->
        snap.data.any { it.id == alert.id && it.status == AlertStatus.ACKNOWLEDGED.label }
      }
    }.data.first { it.id == alert.id }
    assertEquals(AlertStatus.ACKNOWLEDGED.label, updatedAlert.status)

    // Switch role to PATIENT then NURSE and confirm persistence for role-based navigation
    withTimeout(TIMEOUT_MS) {
      userAuthRepo.updateWorkspaceRole(WorkspaceRole.PATIENT)
    }
    val patientRoleProfile = withTimeout(FLOW_TIMEOUT_MS) {
      userAuthRepo.observeUserProfile(uid).first { it?.workspaceRole == "PATIENT" }
    }
    assertEquals(WorkspaceRole.PATIENT, WorkspaceRole.fromString(patientRoleProfile?.workspaceRole))

    withTimeout(TIMEOUT_MS) {
      userAuthRepo.updateWorkspaceRole(WorkspaceRole.NURSE)
    }
    val nurseProfile = withTimeout(FLOW_TIMEOUT_MS) {
      userAuthRepo.observeUserProfile(uid).first { it?.workspaceRole == "NURSE" }
    }
    assertEquals(WorkspaceRole.NURSE, WorkspaceRole.fromString(nurseProfile?.workspaceRole))

    // Also confirm facade parity & centralized VitalRepository operations
    val facade = VitalGuardRepository(firestore, auth)
    val facadePatients = withTimeout(FLOW_TIMEOUT_MS) {
      facade.observePatients(uid).first { snap -> snap.data.any { it.id == patientId } }
    }
    assertTrue(facadePatients.data.isNotEmpty())
  }

  @Test
  fun vitalRepositoryAndAuthViewModel_resolveFirestoreRoleAndRedirectRoute(): Unit = runBlocking {
    val vitalRepository = com.example.data.repository.VitalRepository(firestore, auth)
    val authViewModel = com.example.viewmodel.AuthViewModel(vitalRepository)

    val initialState = authViewModel.authState.first()
    assertTrue(initialState is com.example.viewmodel.AuthUiState.Unauthenticated)

    val email = "auth_vm_${UUID.randomUUID().toString().take(6)}@test.com"
    val uid = signInTestUser(email)

    // Pre-create user profile in Firestore with DOCTOR role before checking AuthViewModel
    vitalRepository.ensureUserProfile(
      displayName = "Dr. Nav Test",
      email = email,
      preferredRole = WorkspaceRole.DOCTOR
    )

    val doctorAuthState = withTimeout(FLOW_TIMEOUT_MS) {
      authViewModel.authState.first {
        it is com.example.viewmodel.AuthUiState.Authenticated && it.role == WorkspaceRole.DOCTOR
      }
    } as com.example.viewmodel.AuthUiState.Authenticated

    assertEquals(uid, doctorAuthState.userId)
    assertEquals(WorkspaceRole.DOCTOR, doctorAuthState.role)
    assertEquals(VitalGuardRoutes.DASHBOARD_DOCTOR, doctorAuthState.dashboardRoute)

    // Switch role to NURSE -> AuthViewModel updates dashboardRoute via live Firestore listener
    authViewModel.switchRole(WorkspaceRole.NURSE)
    val nurseAuthState = withTimeout(FLOW_TIMEOUT_MS) {
      authViewModel.authState.first {
        it is com.example.viewmodel.AuthUiState.Authenticated && it.role == WorkspaceRole.NURSE
      }
    } as com.example.viewmodel.AuthUiState.Authenticated
    assertEquals(VitalGuardRoutes.DASHBOARD_NURSE, nurseAuthState.dashboardRoute)

    // Switch role to PATIENT -> redirects to patient dashboard route
    authViewModel.switchRole(WorkspaceRole.PATIENT)
    val patientAuthState = withTimeout(FLOW_TIMEOUT_MS) {
      authViewModel.authState.first {
        it is com.example.viewmodel.AuthUiState.Authenticated && it.role == WorkspaceRole.PATIENT
      }
    } as com.example.viewmodel.AuthUiState.Authenticated
    assertEquals(VitalGuardRoutes.DASHBOARD_PATIENT, patientAuthState.dashboardRoute)

    // Verify centralized VitalRepository patient, vital, and high-risk alert listeners
    val ptId = withTimeout(TIMEOUT_MS) {
      vitalRepository.createPatient(
        name = "Central Repo Patient",
        age = 71,
        ward = "ICU-4",
        patientCode = "CTR-01",
        assignedDoctor = null,
        actorName = "Dr. Nav Test",
        actorRole = WorkspaceRole.NURSE
      )
    }
    val pt = withTimeout(FLOW_TIMEOUT_MS) {
      vitalRepository.observePatients(uid).first { snap -> snap.data.any { it.id == ptId } }
    }.data.first { it.id == ptId }

    val submission = withTimeout(TIMEOUT_MS) {
      vitalRepository.recordVitalsAndPredict(
        patient = pt,
        vitals = ValidatedVitals(132.0, 86.0, 54.0, 86.0, 29.0, 39.0, 71),
        priorHistory = emptyList(),
        modelType = MlModelType.RANDOM_FOREST,
        actorName = "Nurse Duty",
        actorRole = WorkspaceRole.NURSE,
        isSimulated = true
      )
    }

    val highRiskAlerts = withTimeout(FLOW_TIMEOUT_MS) {
      vitalRepository.observeHighRiskAlerts(uid).first { snap ->
        snap.data.any { it.id == submission.alertId }
      }
    }
    assertTrue(highRiskAlerts.data.any { it.id == submission.alertId })
  }

  @Test
  fun vitalsCollection_validatesSubmitsAndStreamsRealtimeStatusForSignedInUser(): Unit = runBlocking {
    val invalidBp = com.example.ml.VitalPreprocessor.validateVitalSignEntry(
      heartRate = "80",
      bloodPressure = "80/120",
      spo2 = "98",
      respiratoryRate = "16",
      temperatureC = "36.8"
    )
    assertTrue(invalidBp is com.example.ml.ValidationResult.Invalid)

    val validInput = com.example.ml.VitalPreprocessor.validateVitalSignEntry(
      heartRate = "124",
      bloodPressure = "90/58",
      spo2 = "89",
      respiratoryRate = "27",
      temperatureC = "38.7"
    )
    assertTrue(validInput is com.example.ml.ValidationResult.Valid)
    val validated = (validInput as com.example.ml.ValidationResult.Valid).vitals

    val vitalRepository = com.example.data.repository.VitalRepository(firestore, auth)
    val uid = signInTestUser("patient_vitals_${UUID.randomUUID().toString().take(6)}@test.com")

    val saved = withTimeout(TIMEOUT_MS) {
      vitalRepository.submitVitalSignToVitalsCollection(
        vitals = validated,
        recordedByName = "Rahul Patient",
        actorRole = WorkspaceRole.PATIENT
      )
    }

    val liveVitals = withTimeout(FLOW_TIMEOUT_MS) {
      vitalRepository.observeUserVitals(uid).first { snap ->
        snap.data.any { it.id == saved.id }
      }
    }
    val fetched = liveVitals.data.first { it.id == saved.id }
    assertEquals(uid, fetched.userId)
    assertEquals("90/58", fetched.bloodPressure)
    assertEquals("CRITICAL", fetched.statusIndicator)
  }

  @Test
  fun authViewModel_doesNotHangInResolvingRoleWhenFirestoreNetworkIsDisabled(): Unit = runBlocking {
    val email = "offline_role_${UUID.randomUUID().toString().take(6)}@test.com"
    val uid = signInTestUser(email)

    // Simulate offline / stalled cellular network before resolving Firestore role
    firestore.disableNetwork().await()
    val viewModelStore = androidx.lifecycle.ViewModelStore()
    try {
      val vitalRepository = com.example.data.repository.VitalRepository(firestore, auth)
      val factory = object : androidx.lifecycle.ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
          return com.example.viewmodel.AuthViewModel(vitalRepository) as T
        }
      }
      val authViewModel = androidx.lifecycle.ViewModelProvider(
        viewModelStore,
        factory
      )[com.example.viewmodel.AuthViewModel::class.java]
      authViewModel.selectPreferredRole(WorkspaceRole.PATIENT)

      val collector = launch(Dispatchers.Default) {
        authViewModel.authState.collect {}
      }
      try {
        val deadline = System.currentTimeMillis() + 9000L
        while (
          authViewModel.authState.value !is com.example.viewmodel.AuthUiState.Authenticated &&
          System.currentTimeMillis() < deadline
        ) {
          org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
          delay(50L)
        }
        val state = authViewModel.authState.value
        assertTrue("Expected Authenticated but got $state", state is com.example.viewmodel.AuthUiState.Authenticated)
        val authenticated = state as com.example.viewmodel.AuthUiState.Authenticated
        assertEquals(uid, authenticated.userId)
        assertEquals(WorkspaceRole.PATIENT, authenticated.role)
        assertEquals(VitalGuardRoutes.DASHBOARD_PATIENT, authenticated.dashboardRoute)
      } finally {
        collector.cancel()
      }
    } finally {
      viewModelStore.clear()
      firestore.enableNetwork().await()
      kotlinx.coroutines.withTimeoutOrNull(2000L) {
        firestore.waitForPendingWrites().await()
      }
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    }
  }

  private companion object {
    const val TIMEOUT_MS = 6000L
    const val FLOW_TIMEOUT_MS = 4000L
  }
}
