package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.vitalGuardPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "vitalguard_preferences"
)

enum class ThemeMode(val key: String, val displayTitle: String) {
  SYSTEM("SYSTEM", "System"),
  LIGHT("LIGHT", "Light"),
  DARK("DARK", "Dark");

  fun resolveDarkTheme(isSystemInDarkTheme: Boolean): Boolean = when (this) {
    SYSTEM -> isSystemInDarkTheme
    LIGHT -> false
    DARK -> true
  }

  companion object {
    fun fromKey(raw: String?): ThemeMode =
      entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) } ?: SYSTEM
  }
}

class ThemePreferencesRepository(
  private val dataStore: DataStore<Preferences>
) {
  constructor(context: Context) : this(
    dataStore = context.applicationContext.vitalGuardPreferencesDataStore
  )

  val themeMode: Flow<ThemeMode> = dataStore.data
    .catch { _ -> emit(androidx.datastore.preferences.core.emptyPreferences()) }
    .map { prefs -> ThemeMode.fromKey(prefs[THEME_MODE_KEY]) }

  suspend fun setThemeMode(mode: ThemeMode) {
    dataStore.edit { prefs ->
      prefs[THEME_MODE_KEY] = mode.key
    }
  }

  suspend fun toggleLightDark(currentlyDark: Boolean): ThemeMode {
    val next = if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK
    setThemeMode(next)
    return next
  }

  private companion object {
    val THEME_MODE_KEY = stringPreferencesKey("theme_mode")
  }
}
