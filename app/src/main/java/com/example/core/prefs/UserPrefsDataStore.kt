package com.example.core.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.prefsDataStore by preferencesDataStore(name = "easy_bot_manager_prefs")

class UserPrefsDataStore(private val context: Context) {
  private val keyTheme = stringPreferencesKey("theme_mode")
  private val keyLang = stringPreferencesKey("language_code")
  private val keyNotifications = booleanPreferencesKey("notifications_enabled")

  val themeMode: Flow<String> = context.prefsDataStore.data.map { it[keyTheme] ?: "dark" }
  val languageCode: Flow<String> = context.prefsDataStore.data.map { it[keyLang] ?: "en" }
  val notificationsEnabled: Flow<Boolean> = context.prefsDataStore.data.map { it[keyNotifications] ?: true }

  suspend fun setThemeMode(mode: String) {
    context.prefsDataStore.edit { it[keyTheme] = mode }
  }

  suspend fun setLanguageCode(code: String) {
    context.prefsDataStore.edit { it[keyLang] = code }
  }

  suspend fun setNotificationsEnabled(enabled: Boolean) {
    context.prefsDataStore.edit { it[keyNotifications] = enabled }
  }
}
