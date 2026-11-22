package br.com.contasalfa.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.contasAlfaPreferences by preferencesDataStore(name = "contas_alfa_settings")

class PreferencesRepository internal constructor(context: Context) {
    private val preferences = context.applicationContext.contasAlfaPreferences
    private val mascotEnabledKey = booleanPreferencesKey("mascot_enabled")

    val mascotEnabled: Flow<Boolean> = preferences.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { it[mascotEnabledKey] ?: true }

    private val lightKey = booleanPreferencesKey("light_theme")
    val lightTheme: Flow<Boolean> = preferences.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { it[lightKey] ?: false }

    suspend fun setLightTheme(light: Boolean) {
        preferences.edit { it[lightKey] = light }
    }

    suspend fun setMascotEnabled(enabled: Boolean) {
        preferences.edit { it[mascotEnabledKey] = enabled }
    }
}
