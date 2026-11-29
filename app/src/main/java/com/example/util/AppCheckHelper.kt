package com.example.util

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

object AppCheckHelper {
  private const val TAG = "AppCheckInit"

  // App Check contract keys defined by the Firebase SDK and runtime harness.
  private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
  private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
  private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
  private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

  fun configureAppCheck(context: Context, intent: Intent?) {
    try {
      if (FirebaseApp.getApps(context).isEmpty()) {
        FirebaseApp.initializeApp(context)
      }

      if (BuildConfig.DEBUG) {
        val persistenceKey = FirebaseApp.getInstance().persistenceKey
        val prefs = context.getSharedPreferences(
          "$DEBUG_STORE_PREFIX$persistenceKey",
          Context.MODE_PRIVATE
        )
        val knownToken = "c99c0cf0-2bb2-4e2e-972c-c960ca24e6b8"
        prefs.edit().putString(DEBUG_SECRET_KEY, knownToken).commit()

        Log.i(TAG, "==========================================================")
        Log.i(TAG, "FIREBASE APP CHECK DEBUG SECRET TOKEN FOR VIVO DEVICE:")
        Log.i(TAG, knownToken)
        Log.i(TAG, "Register in Firebase Console > App Check > Apps > com.aistudio.vitalguard.k7m2px > Manage debug tokens")
        Log.i(TAG, "==========================================================")

        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
          DebugAppCheckProviderFactory.getInstance()
        )
        Log.d(TAG, "DebugAppCheckProviderFactory installed.")
      } else {
        val resId = context.resources.getIdentifier(RECAPTCHA_SITE_KEY_RES, "string", context.packageName)
        if (resId != 0) {
          val siteKey = context.getString(resId)
          if (siteKey.isNotBlank()) {
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
              RecaptchaAppCheckProviderFactory.getInstance(siteKey)
            )
            Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
          } else {
            Log.e(TAG, "recaptcha_site_key resource string is blank.")
          }
        } else {
          Log.e(TAG, "recaptcha_site_key string resource not found in package.")
        }
      }
    } catch (e: Exception) {
      Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
  }
}
