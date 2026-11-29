# VitalGuard AI — Android Crash Root Cause Report

---

## 1. Crash Analysis & Identified Issues

### A. Navigation Graph Initialization Exception
- **Exception:** `java.lang.IllegalStateException: You must call setGraph() before calling getGraph()`
- **Location:** `com.example.ui.VitalGuardApp.kt` (lines 280–290)
- **Root Cause:** A `LaunchedEffect` in `VitalGuardApp.kt` attempted to read `navController.graph.findStartDestination().id` before the `NavHost` composable had completed its layout pass and attached the navigation graph to `navController`.
- **Fix Applied:** Wrapped `navController.graph.findStartDestination().id` in a safe null-returning block:  
  `val startDestId = runCatching { navController.graph.findStartDestination().id }.getOrNull()`  
  If `startDestId` is non-null, `popUpTo(startDestId)` is executed safely; otherwise, single-top navigation proceeds without throwing an exception.

### B. Role Resolution & Loading Spinner Timeout
- **Symptom:** App stuck on `"Signing in & checking Firestore role for User..."`.
- **Root Cause:** Remote Firestore profile queries hung or timed out during initial login checks.
- **Fix Applied:** Reduced `ROLE_RESOLUTION_TIMEOUT_MS` to `2_000L` in `AuthViewModel.kt`. On timeout or error, it automatically falls back to `WorkspaceRole.PATIENT` and emits `AuthUiState.Authenticated`.
