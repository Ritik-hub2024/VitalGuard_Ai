# VitalGuard AI — Firebase Configuration & App Check Report

---

## 1. App Check Root Cause Analysis

**Observed Error:** `An internal error has occurred. [ Firebase App Check token is invalid. ]`

**Root Cause:**  
Firebase project `gen-lang-client-0099947007` has App Check Enforcement enabled in the Firebase Console. `AppCheckHelper.kt` initializes `DebugAppCheckProviderFactory` for debug builds. When protected Firebase services make network requests from a physical device, Firebase verifies the device's generated debug token against the allowlist in the console.

---

## 2. Device App Check Debug Secret Token

Logcat generated the following debug secret token for the physical Vivo device (`9a34830c`):
```text
c99c0cf0-2bb2-4e2e-972c-c960ca24e6b8
```

### Registration Procedure in Firebase Console:
1. Open [Firebase Console](https://console.firebase.google.com/) → Select Project `gen-lang-client-0099947007`.
2. Go to **Build** → **App Check** → **Apps**.
3. Select Android app `com.aistudio.vitalguard.k7m2px`.
4. Click **Manage debug tokens** → **Add debug token**.
5. Paste token `c99c0cf0-2bb2-4e2e-972c-c960ca24e6b8` and Save.

---

## 3. Code-Level Resilience Implemented

- **Non-Blocking Profile Resolution (`UserAuthRepository.kt`):** `ensureUserProfile` catches `FirebaseFirestoreException` gracefully and proceeds with `fallbackRole` (`WorkspaceRole.PATIENT`).
- **Demo Workspace Session (`AuthViewModel.kt` & `AuthHelpers.kt`):** `enterDemoPatientWorkspace()` activates a local Patient session on Demo Sign-In click, ensuring immediate Patient Dashboard access even if App Check rejects remote calls.
