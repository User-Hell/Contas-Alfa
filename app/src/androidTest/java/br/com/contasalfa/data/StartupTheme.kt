package br.com.contasalfa.data

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import br.com.contasalfa.ContasAlfaApplication
import br.com.contasalfa.app.ContasAlfaTheme
import br.com.contasalfa.app.DefaultAccent

/** Read the same persisted settings as MainActivity without changing the selected palette. */
@Composable
internal fun StartupTheme(content: @Composable () -> Unit) {
    val prefs = (LocalContext.current.applicationContext as ContasAlfaApplication).preferencesRepository
    val system by prefs.systemTheme.collectAsState(false)
    val light by prefs.lightTheme.collectAsState(true)
    val seeds by prefs.themeSeeds.collectAsState(DefaultAccent to DefaultAccent)
    val dark = if (system) androidx.compose.foundation.isSystemInDarkTheme() else !light
    ContasAlfaTheme(dark = dark, seed = if (dark) seeds.second else seeds.first, content = content)
}
