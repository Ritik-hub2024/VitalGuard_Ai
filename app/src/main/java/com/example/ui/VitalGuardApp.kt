package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.background.BackgroundMonitorScheduler
import com.example.data.preferences.ThemeMode
import com.example.data.repository.VitalRepository
import com.example.model.WorkspaceRole
import com.example.ui.auth.VitalGuardAuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.DoctorDashboardScreen
import com.example.ui.screens.HighRiskAlertBanner
import com.example.ui.screens.ManageAndModelsScreen
import com.example.ui.screens.NurseDashboardScreen
import com.example.ui.screens.PatientDashboard
import com.example.ui.screens.PatientDetailScreen
import com.example.ui.screens.PatientThresholdConfigScreen
import com.example.ui.screens.PatientsListScreen
import com.example.ui.screens.PredictionResultScreen
import com.example.ui.screens.SyncStatusBadge
import com.example.ui.screens.VitalEntryScreen
import com.example.viewmodel.AuthUiState
import com.example.viewmodel.AuthViewModel
import com.example.viewmodel.PatientListViewModel

object VitalGuardRoutes {
  const val DASHBOARD_PATIENT = "dashboard/patient"
  const val DASHBOARD_DOCTOR = "dashboard/doctor"
  const val DASHBOARD_NURSE = "dashboard/nurse"
  const val PATIENTS = "patients"
  const val PATIENT_DETAIL = "patients/{patientId}"
  const val VITAL_ENTRY = "vitals/entry"
  const val PREDICTION_RESULT = "vitals/result"
  const val ALERTS = "alerts"
  const val MANAGE = "manage"
  const val THRESHOLD_CONFIG = "thresholds/config"

  fun patientDetail(patientId: String): String = "patients/$patientId"
}

private enum class MainTab(val label: String, val patientLabel: String, val testTag: String) {
  HOME("Dashboard", "My Health", "nav_tab_dashboard"),
  PATIENTS("Patients", "History", "nav_tab_patients"),
  ALERTS("Alerts", "Alerts", "nav_tab_alerts"),
  MANAGE("Manage", "Account", "nav_tab_manage");

  fun labelFor(role: WorkspaceRole): String =
    if (role == WorkspaceRole.PATIENT) patientLabel else label
}

@Composable
fun AppNavigation(
  authState: AuthUiState,
  authViewModel: AuthViewModel,
  vitalRepository: VitalRepository,
  themeMode: ThemeMode = ThemeMode.SYSTEM,
  isDarkTheme: Boolean = false,
  onToggleTheme: () -> Unit = {},
  onSelectThemeMode: (ThemeMode) -> Unit = {}
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  when (authState) {
    is AuthUiState.Unauthenticated -> {
      VitalGuardAuthScreen(
        selectedRole = authState.preferredRole,
        onSelectRole = authViewModel::selectPreferredRole,
        onAuthSuccess = {},
        onEnterDemoMode = authViewModel::enterDemoPatientWorkspace,
        isDarkTheme = isDarkTheme,
        onToggleTheme = onToggleTheme
      )
    }

    is AuthUiState.ResolvingRole -> {
      Surface(
        modifier = Modifier
          .fillMaxSize()
          .testTag("auth_resolving_role"),
        color = MaterialTheme.colorScheme.background
      ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(24.dp)
          ) {
            CircularProgressIndicator()
            Text(
              text = "Signing in & checking Firestore role for ${authState.displayName}…",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
              text = "Connecting to VitalGuard sync…",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
              onClick = { signOutUser(credentialManager, scope) },
              modifier = Modifier.testTag("resolving_role_sign_out")
            ) {
              Text("Sign Out")
            }
          }
        }
      }
    }

    is AuthUiState.Error -> {
      Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(24.dp)
          ) {
            Text(
              text = authState.message,
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.error
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              Button(onClick = authViewModel::retryRoleResolution) {
                Text("Retry")
              }
              OutlinedButton(onClick = { signOutUser(credentialManager, scope) }) {
                Text("Sign Out")
              }
            }
          }
        }
      }
    }

    is AuthUiState.Authenticated -> {
      key(authState.userId) {
        VitalGuardWorkspace(
          authState = authState,
          vitalRepository = vitalRepository,
          themeMode = themeMode,
          isDarkTheme = isDarkTheme,
          onToggleTheme = onToggleTheme,
          onSelectThemeMode = onSelectThemeMode
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VitalGuardWorkspace(
  authState: AuthUiState.Authenticated,
  vitalRepository: VitalRepository,
  themeMode: ThemeMode,
  isDarkTheme: Boolean,
  onToggleTheme: () -> Unit,
  onSelectThemeMode: (ThemeMode) -> Unit
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  val viewModel: VitalGuardViewModel = viewModel(
    key = authState.userId,
    factory = viewModelFactory {
      initializer {
        VitalGuardViewModel(
          repository = vitalRepository,
          currentUserId = authState.userId,
          userDisplayName = authState.displayName,
          userEmail = authState.email,
          initialResolvedRole = authState.role
        )
      }
    }
  )

  val patientListViewModel: PatientListViewModel = viewModel(
    key = "patient_list_${authState.userId}",
    factory = viewModelFactory {
      initializer {
        PatientListViewModel(
          repository = vitalRepository,
          currentUserId = authState.userId
        )
      }
    }
  )

  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route
  var roleMenuExpanded by remember { mutableStateOf(false) }
  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(authState.userId) {
    BackgroundMonitorScheduler.schedulePeriodicMonitoring(context)
  }

  LaunchedEffect(uiState.feedbackMessage, uiState.errorMessage) {
    val msg = uiState.errorMessage ?: uiState.feedbackMessage
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      viewModel.clearMessages()
    }
  }

  val activeTab = when {
    currentRoute?.startsWith("dashboard/") == true -> MainTab.HOME
    currentRoute == VitalGuardRoutes.PATIENTS ||
      currentRoute == VitalGuardRoutes.PATIENT_DETAIL ||
      currentRoute == VitalGuardRoutes.VITAL_ENTRY ||
      currentRoute == VitalGuardRoutes.PREDICTION_RESULT -> MainTab.PATIENTS
    currentRoute == VitalGuardRoutes.ALERTS -> MainTab.ALERTS
    currentRoute == VitalGuardRoutes.MANAGE ||
      currentRoute == VitalGuardRoutes.THRESHOLD_CONFIG -> MainTab.MANAGE
    else -> MainTab.HOME
  }

  fun navigateToTab(tab: MainTab) {
    val targetRoute = when (tab) {
      MainTab.HOME -> uiState.activeRole.dashboardRoute
      MainTab.PATIENTS -> {
        val selectedId = uiState.selectedPatient?.id
        if (uiState.activeRole == WorkspaceRole.PATIENT && selectedId != null) {
          VitalGuardRoutes.patientDetail(selectedId)
        } else {
          VitalGuardRoutes.PATIENTS
        }
      }
      MainTab.ALERTS -> VitalGuardRoutes.ALERTS
      MainTab.MANAGE -> VitalGuardRoutes.MANAGE
    }
    runCatching {
      navController.navigate(targetRoute) {
        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
      }
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavigationRail = maxWidth >= 680.dp
    val isExpandedDetailLayout = maxWidth >= 720.dp

    Scaffold(
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(snackbarHostState) },
      topBar = {
        TopAppBar(
          title = {
            Column {
              Text("VitalGuard AI", style = MaterialTheme.typography.titleLarge)
              Text(
                text = "Patient Portal",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          },
          colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface
          ),
          actions = {
            IconButton(
              onClick = onToggleTheme,
              modifier = Modifier
                .size(48.dp)
                .testTag("theme_toggle_button")
            ) {
              Icon(
                imageVector = if (isDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                contentDescription = if (isDarkTheme) "Switch to light mode" else "Switch to dark mode",
                tint = MaterialTheme.colorScheme.primary
              )
            }
            SyncStatusBadge(syncStatus = uiState.syncStatus)
            TextButton(
              onClick = {
                BackgroundMonitorScheduler.cancelMonitoring(context)
                signOutUser(credentialManager, scope)
              },
              modifier = Modifier.testTag("menu_sign_out")
            ) {
              Text("Sign Out")
            }
          }
        )
      },
      bottomBar = {
        if (!useNavigationRail && uiState.isRoleResolved) {
          NavigationBar {
            MainTab.entries.forEach { tab ->
              NavigationBarItem(
                selected = activeTab == tab,
                onClick = { navigateToTab(tab) },
                icon = { TabIcon(tab = tab, newAlertsCount = uiState.activeNewAlertsCount) },
                label = { Text(tab.labelFor(uiState.activeRole)) },
                modifier = Modifier.testTag(tab.testTag)
              )
            }
          }
        }
      }
    ) { innerPadding ->
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding)
      ) {
        if (useNavigationRail && uiState.isRoleResolved) {
          NavigationRail(modifier = Modifier.fillMaxHeight()) {
            MainTab.entries.forEach { tab ->
              NavigationRailItem(
                selected = activeTab == tab,
                onClick = { navigateToTab(tab) },
                icon = { TabIcon(tab = tab, newAlertsCount = uiState.activeNewAlertsCount) },
                label = { Text(tab.labelFor(uiState.activeRole)) },
                modifier = Modifier.testTag(tab.testTag)
              )
            }
          }
        }

        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
          HighRiskAlertBanner(
            alert = uiState.highRiskBannerAlert,
            onInspectAlert = {
              viewModel.dismissHighRiskBanner()
              navigateToTab(MainTab.ALERTS)
            },
            onAcknowledgeAlert = { alert -> viewModel.acknowledgeAlert(alert) },
            onDismiss = { viewModel.dismissHighRiskBanner() }
          )

          if (!uiState.isRoleResolved || uiState.isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
              ) {
                CircularProgressIndicator()
                Text(
                  text = "Resolving clinical role & workspace…",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
          } else {
            VitalGuardNavHost(
              navController = navController,
              startDestination = authState.dashboardRoute,
              currentUserId = authState.userId,
              currentUserDisplayName = authState.displayName,
              vitalRepository = vitalRepository,
              uiState = uiState,
              viewModel = viewModel,
              patientListViewModel = patientListViewModel,
              isExpandedDetailLayout = isExpandedDetailLayout,
              themeMode = themeMode,
              isDarkTheme = isDarkTheme,
              onToggleTheme = onToggleTheme,
              onSelectThemeMode = onSelectThemeMode,
              onSwitchRole = viewModel::switchRole,
              onSignOut = {
                BackgroundMonitorScheduler.cancelMonitoring(context)
                signOutUser(credentialManager, scope)
              }
            )
          }
        }
      }
    }
  }
}

@Composable
private fun VitalGuardNavHost(
  navController: NavHostController,
  startDestination: String,
  currentUserId: String,
  currentUserDisplayName: String,
  vitalRepository: VitalRepository,
  uiState: VitalGuardUiState,
  viewModel: VitalGuardViewModel,
  patientListViewModel: PatientListViewModel,
  isExpandedDetailLayout: Boolean,
  themeMode: ThemeMode,
  isDarkTheme: Boolean,
  onToggleTheme: () -> Unit,
  onSelectThemeMode: (ThemeMode) -> Unit,
  onSwitchRole: (WorkspaceRole) -> Unit,
  onSignOut: () -> Unit
) {
  val startRoute = remember { startDestination }
  val context = LocalContext.current

  NavHost(
    navController = navController,
    startDestination = startRoute,
    modifier = Modifier.fillMaxSize()
  ) {
    composable(VitalGuardRoutes.DASHBOARD_PATIENT) {
      PatientDashboard(
        userId = currentUserId,
        userDisplayName = currentUserDisplayName,
        vitalRepository = vitalRepository,
        uiState = uiState,
        onSelectPatient = { id -> viewModel.selectPatient(id) },
        onOpenFullHistory = { pt ->
          viewModel.selectPatient(pt.id)
          navController.navigate(VitalGuardRoutes.patientDetail(pt.id))
        },
        onRecordVitals = { pt ->
          if (pt != null) viewModel.selectPatient(pt.id)
          navController.navigate(VitalGuardRoutes.VITAL_ENTRY)
        },
        onOpenAlerts = { navController.navigate(VitalGuardRoutes.ALERTS) },
        onOpenManage = { navController.navigate(VitalGuardRoutes.MANAGE) },
        onSeedDemo = { viewModel.seedDemoWorkspace() }
      )
    }

    composable(VitalGuardRoutes.DASHBOARD_NURSE) {
      NurseDashboardScreen(
        uiState = uiState,
        onOpenPatient = { pt ->
          viewModel.selectPatient(pt.id)
          navController.navigate(VitalGuardRoutes.patientDetail(pt.id))
        },
        onRecordVitals = { pt ->
          if (pt != null) viewModel.selectPatient(pt.id)
          navController.navigate(VitalGuardRoutes.VITAL_ENTRY)
        },
        onOpenAlerts = { navController.navigate(VitalGuardRoutes.ALERTS) },
        onOpenManage = { navController.navigate(VitalGuardRoutes.MANAGE) },
        onSeedDemo = { viewModel.seedDemoWorkspace() },
        onOpenThresholds = { navController.navigate(VitalGuardRoutes.THRESHOLD_CONFIG) }
      )
    }

    composable(VitalGuardRoutes.DASHBOARD_DOCTOR) {
      DoctorDashboardScreen(
        uiState = uiState,
        onOpenPatient = { pt ->
          viewModel.selectPatient(pt.id)
          navController.navigate(VitalGuardRoutes.patientDetail(pt.id))
        },
        onAcknowledgeAlert = { alert -> viewModel.acknowledgeAlert(alert) },
        onOpenAlerts = { navController.navigate(VitalGuardRoutes.ALERTS) },
        onOpenManage = { navController.navigate(VitalGuardRoutes.MANAGE) },
        onSeedDemo = { viewModel.seedDemoWorkspace() },
        onOpenThresholds = { navController.navigate(VitalGuardRoutes.THRESHOLD_CONFIG) }
      )
    }

    composable(VitalGuardRoutes.PATIENTS) {
      PatientsListScreen(
        uiState = uiState,
        onSelectPatient = { pt ->
          viewModel.selectPatient(pt.id)
          if (!isExpandedDetailLayout) {
            navController.navigate(VitalGuardRoutes.patientDetail(pt.id))
          }
        },
        onRecordVitals = { pt ->
          viewModel.selectPatient(pt.id)
          navController.navigate(VitalGuardRoutes.VITAL_ENTRY)
        },
        onSelectHistoryRange = viewModel::selectHistoryRange,
        onRefreshHistory = viewModel::refreshSelectedPatientHistory,
        onOpenManage = { navController.navigate(VitalGuardRoutes.MANAGE) },
        patientListViewModel = patientListViewModel,
        vitalRepository = vitalRepository,
        currentUserId = currentUserId,
        onConfigureThresholds = { pt ->
          viewModel.selectPatient(pt.id)
          navController.navigate(VitalGuardRoutes.THRESHOLD_CONFIG)
        }
      )
    }

    composable(
      route = VitalGuardRoutes.PATIENT_DETAIL,
      arguments = listOf(navArgument("patientId") { type = NavType.StringType })
    ) { entry ->
      val patientId = entry.arguments?.getString("patientId")
      LaunchedEffect(patientId) {
        if (!patientId.isNullOrBlank() && uiState.selectedPatientId != patientId) {
          viewModel.selectPatient(patientId)
        }
      }
      val patient = uiState.patients.firstOrNull { it.id == patientId } ?: uiState.selectedPatient
      if (patient != null) {
        val detailObs = if (uiState.selectedPatientId == null || uiState.selectedPatientId == patient.id) {
          uiState.patientHistoryObservations
        } else {
          uiState.selectedHistoryRange.filterObservations(
            uiState.observations.filter { it.patientId == patient.id }
          )
        }
        val detailPreds = if (uiState.selectedPatientId == null || uiState.selectedPatientId == patient.id) {
          uiState.patientHistoryPredictions
        } else {
          uiState.selectedHistoryRange.filterPredictions(
            uiState.predictions.filter { it.patientId == patient.id }
          )
        }
        PatientDetailScreen(
          patient = patient,
          observations = detailObs,
          allObservationsCount = if (uiState.selectedPatientId == patient.id) {
            uiState.allPatientHistoryObservationsCount
          } else {
            uiState.observations.count { it.patientId == patient.id }
          },
          predictions = detailPreds,
          trendSummary = uiState.patientTrendSummary,
          selectedRange = uiState.selectedHistoryRange,
          isLoadingHistory = uiState.isLoadingPatientHistory,
          historySyncStatus = uiState.patientHistorySyncStatus,
          onSelectRange = viewModel::selectHistoryRange,
          onRefreshHistory = viewModel::refreshSelectedPatientHistory,
          onBack = { navController.popBackStack() },
          onRecordVitals = {
            viewModel.selectPatient(patient.id)
            navController.navigate(VitalGuardRoutes.VITAL_ENTRY)
          },
          onAssignDoctor = { navController.navigate(VitalGuardRoutes.MANAGE) },
          vitalRepository = vitalRepository,
          currentUserId = currentUserId,
          onConfigureThresholds = {
            viewModel.selectPatient(patient.id)
            navController.navigate(VitalGuardRoutes.THRESHOLD_CONFIG)
          }
        )
      } else {
        LaunchedEffect(Unit) { navController.popBackStack() }
      }
    }

    composable(VitalGuardRoutes.VITAL_ENTRY) {
      VitalEntryScreen(
        uiState = uiState,
        vitalRepository = vitalRepository,
        onSelectPatient = { id -> viewModel.selectPatient(id) },
        onSelectModel = { model -> viewModel.selectModel(model) },
        onClearFieldError = { key -> viewModel.clearFieldError(key) },
        onSubmit = { pt, raw, model, sim, recordedBy ->
          viewModel.submitVitals(
            patient = pt,
            rawInput = raw,
            modelType = model,
            isSimulated = sim,
            recordedByOverride = recordedBy
          ) {
            BackgroundMonitorScheduler.triggerImmediateCheck(context, forceNotify = false)
            navController.navigate(VitalGuardRoutes.PREDICTION_RESULT)
          }
        },
        onBack = { navController.popBackStack() }
      )
    }

    composable(VitalGuardRoutes.PREDICTION_RESULT) {
      val res = uiState.lastSubmissionResult
      if (res != null) {
        PredictionResultScreen(
          result = res,
          patient = uiState.selectedPatient,
          onViewPatient = {
            val id = uiState.selectedPatient?.id
            if (id != null) {
              navController.navigate(VitalGuardRoutes.patientDetail(id)) {
                popUpTo(VitalGuardRoutes.VITAL_ENTRY) { inclusive = true }
              }
            } else {
              navController.navigate(VitalGuardRoutes.PATIENTS)
            }
          },
          onViewAlerts = {
            navController.navigate(VitalGuardRoutes.ALERTS) {
              popUpTo(VitalGuardRoutes.VITAL_ENTRY) { inclusive = true }
            }
          },
          onRecordAnother = {
            navController.popBackStack(VitalGuardRoutes.VITAL_ENTRY, inclusive = false)
          },
          onBack = { navController.popBackStack() }
        )
      } else {
        LaunchedEffect(Unit) { navController.popBackStack() }
      }
    }

    composable(VitalGuardRoutes.ALERTS) {
      AlertsScreen(
        uiState = uiState,
        onAcknowledge = { alert -> viewModel.acknowledgeAlert(alert) },
        onResolve = { alert, note -> viewModel.resolveAlert(alert, note) },
        onInspectPatient = { patientId ->
          viewModel.selectPatient(patientId)
          navController.navigate(VitalGuardRoutes.patientDetail(patientId))
        },
        onExplainWithAi = { alert -> viewModel.explainAlert(alert) },
        onOpenThresholds = { navController.navigate(VitalGuardRoutes.THRESHOLD_CONFIG) }
      )
    }

    composable(VitalGuardRoutes.MANAGE) {
      ManageAndModelsScreen(
        uiState = uiState,
        themeMode = themeMode,
        isDarkTheme = isDarkTheme,
        onToggleTheme = onToggleTheme,
        onSelectThemeMode = onSelectThemeMode,
        onCreateDoctor = { name, spec, code, onDone ->
          viewModel.createDoctor(name, spec, code, onDone)
        },
        onCreatePatient = { name, age, ward, code, doc, onDone ->
          viewModel.createPatient(name, age, ward, code, doc, onDone)
        },
        onAssignDoctor = { pt, doc -> viewModel.assignDoctor(pt, doc) },
        onSeedDemo = { viewModel.seedDemoWorkspace() },
        onSwitchRole = onSwitchRole,
        onSignOut = onSignOut,
        onOpenThresholds = { navController.navigate(VitalGuardRoutes.THRESHOLD_CONFIG) }
      )
    }

    composable(VitalGuardRoutes.THRESHOLD_CONFIG) {
      PatientThresholdConfigScreen(
        uiState = uiState,
        onSelectPatient = { id -> viewModel.selectPatient(id) },
        onSaveThreshold = { patient, threshold ->
          viewModel.savePatientThreshold(patient, threshold) {
            BackgroundMonitorScheduler.triggerImmediateCheck(context, forceNotify = true)
          }
        },
        onResetThreshold = { patient ->
          viewModel.resetPatientThreshold(patient) {
            BackgroundMonitorScheduler.triggerImmediateCheck(context, forceNotify = false)
          }
        },
        onRunMonitorCheck = {
          BackgroundMonitorScheduler.triggerImmediateCheck(context, forceNotify = true)
        },
        onBack = { navController.popBackStack() }
      )
    }
  }
}

@Composable
private fun TabIcon(tab: MainTab, newAlertsCount: Int) {
  val icon = when (tab) {
    MainTab.HOME -> Icons.Filled.Dashboard
    MainTab.PATIENTS -> Icons.Filled.People
    MainTab.ALERTS -> Icons.Filled.NotificationsActive
    MainTab.MANAGE -> Icons.Filled.Tune
  }
  if (tab == MainTab.ALERTS && newAlertsCount > 0) {
    BadgedBox(badge = { Badge { Text(newAlertsCount.toString()) } }) {
      Icon(imageVector = icon, contentDescription = tab.label)
    }
  } else {
    Icon(imageVector = icon, contentDescription = tab.label)
  }
}
