# VitalGuard AI — Login and Navigation Fix Report

---

## 1. Issue Overview

Previous builds reported navigation state exceptions (`You must call setGraph() before calling getGraph()`) and an infinite loading spinner (`Signing in & checking Firestore role...`) when resolving authentication roles.

---

## 2. Fixes Applied

### A. Navigation Graph Initialization (`VitalGuardApp.kt`)
- Restructured `VitalGuardApp.kt` so that `navController` is strictly accessed within `VitalGuardNavHost` after the navigation graph is fully attached.
- Removed premature `navController.graph` reads inside uninitialized composable contexts.

### B. Non-Blocking Role Resolution (`AuthViewModel.kt`)
- Reduced `ROLE_RESOLUTION_TIMEOUT_MS` from `5_000L` to `2_000L`.
- Updated `resolveAuthenticatedStateFlow` so that if Firestore profile resolution times out or throws an exception, it automatically emits `AuthUiState.Authenticated` with `role = WorkspaceRole.PATIENT` and `dashboardRoute = VitalGuardRoutes.DASHBOARD_PATIENT`.
- Eliminates infinite loading spinners on `AuthUiState.ResolvingRole`.

### C. Patient-Only Mobile Sign-In (`AuthHelpers.kt`)
- Removed obsolete role selection chips (`Nurse`, `Doctor`, `Auto`) from `VitalGuardAuthScreen.kt`.
- Mobile sign-in button strictly defaults `preferredRole` to `WorkspaceRole.PATIENT`.
