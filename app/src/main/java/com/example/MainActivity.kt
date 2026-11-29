package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.ThemePreferencesRepository
import com.example.data.repository.VitalRepository
import com.example.ui.AppNavigation
import com.example.ui.theme.VitalGuardTheme
import com.example.viewmodel.AuthViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

  private val vitalRepository: VitalRepository by lazy {
    VitalRepository(applicationContext)
  }

  private val themePreferences: ThemePreferencesRepository by lazy {
    ThemePreferencesRepository(applicationContext)
  }

  private val authViewModel: AuthViewModel by viewModels {
    viewModelFactory {
      initializer {
        AuthViewModel(repository = vitalRepository)
      }
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    com.example.util.AppCheckHelper.configureAppCheck(this, intent)
    enableEdgeToEdge()
    setContent {
      val themeMode by themePreferences.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
      val isDarkTheme = themeMode.resolveDarkTheme(isSystemInDarkTheme())
      val scope = rememberCoroutineScope()

      LaunchedEffect(isDarkTheme) {
        enableEdgeToEdge(
          statusBarStyle = if (isDarkTheme) {
            SystemBarStyle.dark(Color.TRANSPARENT)
          } else {
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
          },
          navigationBarStyle = if (isDarkTheme) {
            SystemBarStyle.dark(Color.TRANSPARENT)
          } else {
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
          }
        )
      }

      VitalGuardTheme(darkTheme = isDarkTheme) {
        val authState by authViewModel.authState.collectAsStateWithLifecycle()
        AppNavigation(
          authState = authState,
          authViewModel = authViewModel,
          vitalRepository = vitalRepository,
          themeMode = themeMode,
          isDarkTheme = isDarkTheme,
          onToggleTheme = {
            scope.launch { themePreferences.toggleLightDark(isDarkTheme) }
          },
          onSelectThemeMode = { mode ->
            scope.launch { themePreferences.setThemeMode(mode) }
          }
        )
      }
    }
  }
}
