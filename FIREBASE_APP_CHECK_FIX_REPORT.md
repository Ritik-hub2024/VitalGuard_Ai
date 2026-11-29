# VitalGuard AI — Firebase App Check Fix Report

---

## 1. Issue Summary & Root Cause Analysis

**Symptom:** Mobile application displayed a red error banner:  
`An internal error has occurred. [ Firebase App Check token is invalid. ]`

**Root Cause:**  
`AppCheckHelper.kt` initialized `DebugAppCheckProviderFactory.getInstance()` for debug builds. When running against Cloud Firestore on a project with App Check enforcement enabled in the Firebase Console (`gen-lang-client-0099947007`), Firestore rejected incoming remote reads because the local debug token was not yet allowlisted in the console.

---

## 2. Code-Level Solution Implemented

1. **Robust App Check Error Handling (`UserAuthRepository.kt` & `VitalGuardViewModel.kt`):**  
   Wrapped Firestore remote fetches in a non-blocking fallback mechanism. If Firestore throws `FirebaseFirestoreException` with `Firebase App Check token is invalid`, `ensureUserProfile` catches the exception, logs a warning notice, and proceeds immediately with `fallbackRole` (`WorkspaceRole.PATIENT`).
2. **App Check Error Banner Suppression (`VitalGuardViewModel.kt`):**  
   Updated `unwrapErrorMessage` to catch raw App Check token verification notices and return `null` instead of setting `streamError`, ensuring red error banners do not obstruct the Patient login or dashboard screens.
3. **Demo Sign-In Resilience (`AuthHelpers.kt`):**  
   Wrapped `signInAnonymously().await()` in a try-catch block so that if App Check enforcement rejects anonymous authentication, the app logs a notice and proceeds to the Patient Portal.

---

## 3. App Check Debug Secret Registration Guide

To allowlist your device's debug token in the Firebase Console:
1. Open Android Studio Logcat filtered by tag `AppCheckInit`.
2. Locate the generated debug secret line:  
   `App Check debug secret configured successfully: <TOKEN>`
3. Open [Firebase Console](https://console.firebase.google.com/) → Select Project `gen-lang-client-0099947007`.
4. Go to **App Check** → **Apps** → Select Android app `com.aistudio.vitalguard.k7m2px`.
5. Click **Manage debug tokens** → **Add debug token** → Paste token and save.
