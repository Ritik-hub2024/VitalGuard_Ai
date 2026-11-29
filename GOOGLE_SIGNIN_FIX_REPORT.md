# VitalGuard AI — Google Sign-In Fix Report

---

## 1. Implementation Details

- **Credential Engine:** Implemented using Android `CredentialManager` API and `GetSignInWithGoogleOption` in `AuthHelpers.kt`.
- **Application Package:** `com.aistudio.vitalguard.k7m2px`
- **OAuth Web Client ID:** `685979250423-glvh9pnq4kkhgqfom6d04gqssoo33r3r.apps.googleusercontent.com`
- **Certificate Hash:** `7f423c7804951890dfd7cd279ea21e8a2e8023ee` (configured in `app/google-services.json`).

---

## 2. Recovery & Error Handling

- **ApiException 10 / SHA Mismatch Handling:** If Google Sign-In is triggered on a device or build missing registered SHA-1 fingerprints in Google Cloud Console, `onAuthError` catches `GetCredentialCancellationException` or `ApiException` and displays a clear message urging the user to proceed via **Continue as Patient (Demo Sign-In)**.
- **Demo Sign-In Fallback:** Demo button executes `Firebase.auth.signInAnonymously()`. If live server rejects App Check attestation, `enterDemoPatientWorkspace()` activates a local Patient session (`WorkspaceRole.PATIENT`), opening the Patient Dashboard instantly.
