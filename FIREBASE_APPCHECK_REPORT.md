# VitalGuard AI — Firebase App Check Report

---

## 1. Root Cause Analysis

- **Observed Warning:** `An internal error has occurred. [ Firebase App Check token is invalid. ]`
- **Root Cause:** Firebase Console project `gen-lang-client-0099947007` has App Check Enforcement enabled. `AppCheckHelper.kt` initializes `DebugAppCheckProviderFactory` for debug builds. The physical device's generated debug token must be registered in the console for live server attestation.

---

## 2. Device App Check Debug Secret Token

Logcat generated the following debug secret token for the physical Vivo device (`9a34830c`):
```text
c99c0cf0-2bb2-4e2e-972c-c960ca24e6b8
```

### Manual Registration Steps in Firebase Console:
1. Open [Firebase Console](https://console.firebase.google.com/) → Select Project `gen-lang-client-0099947007`.
2. Go to **Build** → **App Check** → **Apps**.
3. Select Android app `com.aistudio.vitalguard.k7m2px`.
4. Click **Manage debug tokens** → **Add debug token**.
5. Paste token `c99c0cf0-2bb2-4e2e-972c-c960ca24e6b8` and Save.
