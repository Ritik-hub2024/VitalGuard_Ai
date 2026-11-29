package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.VitalRepository
import com.example.model.UserProfile
import com.example.model.WorkspaceRole
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * UI & navigation state emitted by [AuthViewModel] after reading Firebase Auth
 * and the user's Firestore `users/{uid}` profile (`workspaceRole` field).
 */
sealed interface AuthUiState {
  data class Unauthenticated(
    val preferredRole: WorkspaceRole? = null
  ) : AuthUiState

  data class ResolvingRole(
    val userId: String,
    val displayName: String,
    val email: String,
    val preferredRole: WorkspaceRole? = null
  ) : AuthUiState

  data class Authenticated(
    val userId: String,
    val displayName: String,
    val email: String,
    val role: WorkspaceRole,
    val dashboardRoute: String,
    val userProfile: UserProfile? = null
  ) : AuthUiState

  data class Error(
    val message: String,
    val preferredRole: WorkspaceRole? = null
  ) : AuthUiState
}

/**
 * Manages authentication state and role-based post-login navigation routing
 * (`admin`, `doctor`, `nurse`, `patient`) backed by Firebase Auth and Firestore `users/{uid}`.
 */
class AuthViewModel(
  private val repository: VitalRepository
) : ViewModel() {

  private val preferredRoleState = MutableStateFlow<WorkspaceRole?>(null)
  private val retryTrigger = MutableStateFlow(0)
  private val roleOverrideState = MutableStateFlow<WorkspaceRole?>(null)
  private val demoSessionState = MutableStateFlow<AuthUiState.Authenticated?>(null)

  @OptIn(ExperimentalCoroutinesApi::class)
  val authState: StateFlow<AuthUiState> = combine(
    repository.observeAuthUser(),
    retryTrigger,
    demoSessionState
  ) { user, retry, demo -> Triple(user, retry, demo) }
    .flatMapLatest { (user, _, demo) ->
      if (demo != null) {
        flowOf(demo)
      } else if (user == null) {
        roleOverrideState.value = null
        preferredRoleState.map { preferred ->
          AuthUiState.Unauthenticated(preferredRole = preferred)
        }
      } else {
        resolveAuthenticatedStateFlow(user)
      }
    }
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000L),
      initialValue = AuthUiState.Unauthenticated()
    )

  fun enterDemoPatientWorkspace() {
    val demoUid = "demo_patient_${System.currentTimeMillis()}"
    demoSessionState.value = AuthUiState.Authenticated(
      userId = demoUid,
      displayName = "Patient (Demo)",
      email = "patient.demo@vitalguard.io",
      role = WorkspaceRole.PATIENT,
      dashboardRoute = dashboardRouteForRole(WorkspaceRole.PATIENT)
    )
  }

  private fun resolveAuthenticatedStateFlow(user: FirebaseUser) = flow {
    val preferredAtSignIn = preferredRoleState.value
    val fallbackName = user.displayName?.takeIf { it.isNotBlank() } ?: "User"
    val fallbackEmail = user.email.orEmpty()
    val emergencyFallbackRole = preferredAtSignIn ?: WorkspaceRole.PATIENT

    emit(
      AuthUiState.ResolvingRole(
        userId = user.uid,
        displayName = fallbackName,
        email = fallbackEmail,
        preferredRole = preferredAtSignIn
      )
    )

    val resolvedRole = try {
      val resolved = withTimeoutOrNull(ROLE_RESOLUTION_TIMEOUT_MS) {
        repository.resolveUserRole(user = user, preferredRole = preferredAtSignIn)
      }
      resolved ?: emergencyFallbackRole
    } catch (e: Exception) {
      Log.w(TAG, "Role resolution notice (proceeding with fallback): ${e.message}")
      emergencyFallbackRole
    }

    // Consume preferred sign-in override once persisted to Firestore
    preferredRoleState.value = null

    repository.observeUserProfile(user.uid)
      .onStart { emit(null) }
      .catch { err ->
        if (err is CancellationException) throw err
        Log.w(TAG, "Profile listener fallback active: ${err.message}")
        emit(null)
      }
      .combine(roleOverrideState) { profile, localOverride ->
        val activeRole = localOverride
          ?: profile?.let { WorkspaceRole.fromString(it.workspaceRole) }
          ?: resolvedRole
        AuthUiState.Authenticated(
          userId = user.uid,
          displayName = profile?.displayName?.takeIf { it.isNotBlank() } ?: fallbackName,
          email = profile?.email?.takeIf { it.isNotBlank() } ?: fallbackEmail,
          role = activeRole,
          dashboardRoute = dashboardRouteForRole(activeRole),
          userProfile = profile
        )
      }
      .collect { state -> emit(state) }
  }

  fun selectPreferredRole(role: WorkspaceRole?) {
    preferredRoleState.value = role
  }

  fun switchRole(role: WorkspaceRole) {
    roleOverrideState.value = role
    viewModelScope.launch {
      try {
        repository.updateWorkspaceRole(role)
        if (roleOverrideState.value == role) {
          roleOverrideState.value = null
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Failed to update workspace role in Firestore", e)
        if (roleOverrideState.value == role) {
          roleOverrideState.value = null
        }
      }
    }
  }

  fun retryRoleResolution() {
    retryTrigger.update { it + 1 }
  }

  companion object {
    private const val TAG = "AuthViewModel"
    private const val ROLE_RESOLUTION_TIMEOUT_MS = 2_000L

    fun dashboardRouteForRole(role: WorkspaceRole): String = role.dashboardRoute
  }
}
